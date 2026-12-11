package com.raj.mycrm

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import org.json.JSONArray
import org.json.JSONObject
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

/** One thing the CRM assistant (Claude) or Raj still has to do. Same logic as web/src/assistant.ts. */
data class Todo(
    val key: String, val kind: TodoKind, val company: String, val companyId: String?, val detail: String,
    /** Waiting longer than Raw Data approval takes (3 days): shown highlighted. */
    val late: Boolean = false,
)

enum class TodoKind(val title: String) {
    Report("Fill day report"),
    Event("Create CRM event"),
    RawData("File Raw Data"),
    Contact("Add contact to CRM"),
    Missing("Raw Data needs info"),
    Approval("Waiting for approval"),
    Hold("Event waits for A/C ID"),
}

/** What the last check remembered: enough to tell what is new and what got done. */
data class TodoSeen(val key: String, val kind: TodoKind, val company: String, val late: Boolean = false)

object Assistant {
    private val dmyShort = DateTimeFormatter.ofPattern("dd-MM-yy")

    /**
     * What still needs doing in the CRM:
     * - held visits (reported, or older than a week) with no CRM event yet: Event when the company has an A/C ID, else Hold;
     * - each contact at a company with no A/C ID whose Raw Data isn't filed yet, newest first: RawData when every
     *   Raw Data field is there, else Missing; late once it has waited more than 3 days;
     * - approvals are late too once the Raw Data was filed more than 3 days ago;
     * - Raw Data sent and not yet approved: Approval;
     * - contacts added in the app at a company that has an A/C ID but not yet in the CRM: Contact (Raw Data, Account Created = Yes);
     * - days in the last week whose plan has visits with no report status: Report.
     */
    fun todos(companies: List<Company>, contacts: List<Contact>, visits: List<VisitRow>, today: LocalDate): List<Todo> {
        val out = mutableListOf<Todo>()
        val weekAgo = today.minusDays(7)
        val unreported = visits.filter { it.status.isBlank() && it.date.isBefore(today) && !it.date.isBefore(weekAgo) }
        for ((d, list) in unreported.groupBy { it.date }.toSortedMap()) {
            out += Todo("report|$d", TodoKind.Report, d.format(dmyShort), null, "${list.size} visit${if (list.size == 1) "" else "s"} without a status")
        }
        val byId = companies.associateBy { it.id }
        val seen = mutableSetOf<String>()
        for (v in visits) {
            if (v.status in NOT_HELD || v.crmEventId.isNotBlank()) continue
            // A recent visit needs its day report first (it may not have happened); older blank ones were held.
            if (v.date.isAfter(today) || (v.status.isBlank() && !v.date.isBefore(weekAgo))) continue
            val c = v.companyId?.let { byId[it] }
            val kind = if (c != null && c.crmAccountNo.isNotBlank()) TodoKind.Event else TodoKind.Hold
            // Before the Assistant, events were made by hand: an old visit with no status is already in the CRM.
            if (kind == TodoKind.Event && v.status.isBlank() && v.date.isBefore(ASSISTANT_START)) continue
            val key = "${if (kind == TodoKind.Event) "event" else "hold"}|${v.companyId ?: v.companyName.lowercase()}|${v.date}"
            if (!seen.add(key)) continue
            val why = when {
                kind == TodoKind.Event -> v.stage.ifBlank { "stage not set" }
                c == null -> "Company not in the app"
                else -> rawDataState(c, contacts.filter { it.companyId == c.id }).ifBlank { "No A/C ID" }
            }
            out += Todo(key, kind, c?.name ?: v.companyName, v.companyId, "${v.date.format(dmyShort)} · $why")
        }
        for (c in companies) {
            if (c.crmAccountNo.isNotBlank()) {
                for (p in contacts) {
                    if (p.companyId != c.id || p.crmContactId.isNotBlank()) continue
                    val problem = emailProblem(p.email) ?: if (p.email.isBlank()) "no email" else null
                    out += Todo("contact|${p.id}", TodoKind.Contact, c.name, c.id, p.name + (problem?.let { " · $it" } ?: ""))
                }
                continue
            }
            if (rawDataState(c, contacts.filter { it.companyId == c.id }) == "Awaiting approval") {
                val days = daysSince(c.rawDataSentAt, today)
                val filed = c.rawDataSentAt?.let { " · filed ${it.format(dmyShort)}" + (days?.let { d -> ", ${daysText(d)}" } ?: "") } ?: ""
                out += Todo(
                    "approval|${c.id}", TodoKind.Approval, c.name, c.id,
                    (if (c.rawDataNo.isNotBlank()) "Raw Data ${c.rawDataNo}" else "Raw Data sent") + filed,
                    late = days != null && days > RAW_DATA_LATE_DAYS,
                )
            }
        }
        for (w in rawDataQueue(companies, contacts, today)) {
            val added = w.contact.createdAt
            val day = added?.let { " · added ${it.format(dmyShort)}" + (w.days?.let { d -> ", ${daysText(d)}" } ?: "") } ?: ""
            out += Todo(
                "raw|${w.contact.id}", if (w.missing.isEmpty()) TodoKind.RawData else TodoKind.Missing, w.company.name, w.company.id,
                w.contact.name + day + if (w.missing.isEmpty()) " · Ready to file" else " · Needs " + w.missing.joinToString(", "),
                late = w.late,
            )
        }
        return out
    }

    /**
     * Lines for a notification: events created, Raw Data approved and new to-dos since the last check.
     * "Event created" only when the visit now has a CRM event, and "approved" only when the company now has
     * an A/C ID, so a visit marked Not Held or a removed company doesn't read as done.
     */
    fun changes(prev: List<TodoSeen>, now: List<Todo>, companies: List<Company>, visits: List<VisitRow>): List<String> {
        val before = prev.map { it.key }.toSet()
        val after = now.map { it.key }.toSet()
        val withEvent = visits.filter { it.crmEventId.isNotBlank() }.map { "event|${it.companyId ?: it.companyName.lowercase()}|${it.date}" }.toSet()
        val withAc = companies.filter { it.crmAccountNo.isNotBlank() }.map { "approval|${it.id}" }.toSet()
        val out = mutableListOf<String>()
        for (p in prev) {
            if (p.key in after) continue
            if (p.kind == TodoKind.Event && p.key in withEvent) out += "Event created: ${p.company}"
            if (p.kind == TodoKind.Approval && p.key in withAc) out += "Raw Data approved: ${p.company}"
        }
        for (t in now) if (t.key !in before && t.kind != TodoKind.Hold) out += "${t.kind.title}: ${t.company}"
        val lateBefore = prev.filter { it.late }.map { it.key }.toSet()
        for (t in now) if (t.late && t.key in before && t.key !in lateBefore) out += "Raw Data over $RAW_DATA_LATE_DAYS days: ${t.company}"
        return out
    }

    /** Visits saved for [today] with no report status yet: today's day report is still to fill. */
    fun unreportedToday(visits: List<VisitRow>, today: LocalDate): Int = visits.count { it.date == today && it.status.isBlank() }

    /** From this hour the Plan screen reminds Raj to fill today's report. */
    const val REPORT_BANNER_HOUR = 18

    /** When the phone reminds Raj, if today's report is still blank. */
    val REPORT_REMINDER_TIME: LocalTime = LocalTime.of(18, 30)

    /** Where a held visit stands in the CRM, for the History screen. Same rules as the to-dos above; "" = not tracked. */
    fun syncState(v: VisitRow, accountNo: String, today: LocalDate): String = when {
        v.status in NOT_HELD -> ""
        v.crmEventId.isNotBlank() -> "In CRM"
        v.date.isAfter(today) -> ""
        v.status.isBlank() && !v.date.isBefore(today.minusDays(7)) -> "Report first"
        // Before the Assistant, events were made by hand, so an old visit with no status isn't tracked.
        v.status.isBlank() && v.date.isBefore(ASSISTANT_START) -> ""
        accountNo.isNotBlank() -> "Waiting"
        else -> "Needs A/C ID"
    }

    fun seenToJson(todos: List<Todo>): String = JSONArray().apply {
        todos.forEach { put(JSONObject().put("key", it.key).put("kind", it.kind.name).put("company", it.company).put("late", it.late)) }
    }.toString()

    fun seenFromJson(s: String): List<TodoSeen> {
        val arr = JSONArray(s)
        return (0 until arr.length()).mapNotNull {
            val o = arr.getJSONObject(it)
            val kind = TodoKind.entries.firstOrNull { k -> k.name == o.optString("kind") } ?: return@mapNotNull null
            TodoSeen(o.optString("key"), kind, o.optString("company"), o.optBoolean("late"))
        }
    }

    // ---------- Background check and phone notifications ----------

    private const val CHANNEL = "assistant"

    /** Checks every 2 hours (when online) for new CRM to-dos, created events and approvals. */
    fun schedule(context: Context) {
        val req = PeriodicWorkRequestBuilder<AssistantWorker>(2, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork("assistant", ExistingPeriodicWorkPolicy.KEEP, req)
    }

    /** Once a day at [REPORT_REMINDER_TIME] (when online): a reminder if today's report is still blank. */
    fun scheduleReportReminder(context: Context) {
        val now = LocalDateTime.now()
        var next = now.toLocalDate().atTime(REPORT_REMINDER_TIME)
        if (!next.isAfter(now)) next = next.plusDays(1)
        val req = PeriodicWorkRequestBuilder<ReportReminderWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(Duration.between(now, next).toMinutes(), TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork("report-reminder", ExistingPeriodicWorkPolicy.KEEP, req)
    }

    /** Shows "Fill today's report" when today's plan has visits with no report status. Tapping it opens the report. */
    suspend fun remindReport(context: Context, api: SupabaseApi) {
        if (!api.isSignedIn) return
        // A late run (the phone was off) mustn't remind in the morning about a day that has just started.
        if (LocalTime.now().hour < REPORT_BANNER_HOUR - 1) return
        val n = api.visitsFor(LocalDate.now().toString()).count { it.status.isBlank() }
        if (n == 0) return
        notify(
            context, id = 2, open = "report", title = "Fill today's report",
            lines = listOf("$n visit${if (n == 1) "" else "s"} from today ${if (n == 1) "has" else "have"} no report yet. Tap to fill it."),
        )
    }

    /** Compares with the last check and shows a notification for what changed. The first check only remembers. */
    suspend fun check(context: Context, api: SupabaseApi) {
        if (!api.isSignedIn) return
        val companies = api.companies()
        val visits = api.allVisits()
        val now = todos(companies, api.contacts(), visits, LocalDate.now())
        val prefs = context.getSharedPreferences("assistant", Context.MODE_PRIVATE)
        val prev = prefs.getString("seen", null)
        prefs.edit().putString("seen", seenToJson(now)).apply()
        if (prev == null) return
        val lines = changes(seenFromJson(prev), now, companies, visits)
        if (lines.isNotEmpty()) notify(context, id = 1, open = "assistant", title = "CRM assistant", lines = lines)
    }

    private fun notify(context: Context, id: Int, open: String, title: String, lines: List<String>) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "CRM assistant", NotificationManager.IMPORTANCE_DEFAULT))
        val tap = PendingIntent.getActivity(
            context, id,
            Intent(context, MainActivity::class.java).putExtra("open", open).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val style = NotificationCompat.InboxStyle()
        lines.take(6).forEach { style.addLine(it) }
        if (lines.size > 6) style.setSummaryText("+${lines.size - 6} more")
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(title)
            .setContentText(lines.first() + if (lines.size > 1) " (+${lines.size - 1})" else "")
            .setStyle(style)
            .setContentIntent(tap)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(id, n)
        } catch (_: SecurityException) {
        }
    }
}

class AssistantWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        Assistant.check(applicationContext, SupabaseApi(applicationContext))
        Result.success()
    } catch (e: Exception) {
        Result.retry()
    }
}

class ReportReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        Assistant.remindReport(applicationContext, SupabaseApi(applicationContext))
        Result.success()
    } catch (e: Exception) {
        Result.retry()
    }
}
