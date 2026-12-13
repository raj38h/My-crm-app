package com.raj.mycrm

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class Screen { Login, Plan, Details, Review, Companies, Contacts, Templates, Report, History, Assistant, Map, Deals, Search, Timeline, Integrators }

/** Screens opened on top of the others; Back returns to where they were opened from. */
val STACKED = setOf(Screen.Map, Screen.Deals, Screen.Search, Screen.Timeline, Screen.Integrators)

/** All app state in one place, so the screens stay simple. */
class AppState(val api: SupabaseApi, private val scope: CoroutineScope, private val context: Context) {
    var screen by mutableStateOf(if (api.isSignedIn) Screen.Plan else Screen.Login)
    var busy by mutableStateOf(false)
    var date by mutableStateOf(LocalDate.now())

    /** The calendar day when the app last looked; see [onResume]. */
    private var today = LocalDate.now()

    /** On a new day, an app still showing yesterday moves to today, so the morning plan isn't saved over yesterday's. */
    fun onResume() {
        val now = LocalDate.now()
        if (now == today) return
        val wasToday = date == today
        today = now
        if (wasToday && screen != Screen.Login) changeDate(now)
    }

    /** How many visits are saved in the database for [date] (the plan on screen may have been cleared). */
    var daySaved by mutableStateOf(0)
    val companies = mutableStateListOf<Company>()
    val visits = mutableStateListOf<Visit>() // selected visits, in report order
    val contacts = mutableStateListOf<Contact>()

    /** Every saved visit, for the Assistant's to-do list. */
    val allRows = mutableStateListOf<VisitRow>()
    var rowsLoaded by mutableStateOf(false)

    fun todos(): List<Todo> = if (!rowsLoaded) emptyList() else Assistant.todos(companies, contacts, allRows, LocalDate.now())

    fun reloadAssistant() = task {
        val list = api.companies()
        companies.clear(); companies.addAll(list)
        contacts.clear(); contacts.addAll(api.contacts())
        val rows = api.allVisits()
        allRows.clear(); allRows.addAll(rows)
        rowsLoaded = true
    }

    /** Set while the "Sync CRM now" steps are shown: the link to Raj's CRM chat in Claude. */
    var syncUrl by mutableStateOf<String?>(null)

    /** Copies "Sync CRM now" and shows the steps: pasted in the CRM chat in Claude, it starts the CRM run right away. */
    fun syncNow() = task {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Sync", "Sync CRM now"))
        val url = try { api.profile().claudeUrl } catch (e: Exception) { "" }
        syncUrl = url.ifBlank { "https://claude.ai" }
    }

    fun openSyncChat() {
        val url = syncUrl ?: return
        syncUrl = null
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            toast("Paste \"Sync CRM now\" in the chat and press Send")
        } catch (_: ActivityNotFoundException) {
            toast("Couldn't open Claude")
        }
    }

    suspend fun refreshRows() {
        val rows = api.allVisits()
        allRows.clear(); allRows.addAll(rows)
        rowsLoaded = true
    }

    // ---------- Map, deals, quotes, search, timeline ----------

    private val backStack = mutableListOf<Screen>()

    /** Opens a stacked screen (map, deals, search, timeline). */
    fun go(s: Screen) {
        if (screen != s) backStack += screen
        screen = s
    }

    fun back() {
        screen = backStack.removeLastOrNull() ?: Screen.Plan
    }

    /** The company shown on the Timeline screen. */
    var timelineCompanyId by mutableStateOf<String?>(null)

    fun openTimeline(companyId: String) {
        timelineCompanyId = companyId
        go(Screen.Timeline)
    }

    val deals = mutableStateListOf<Deal>()
    val quotes = mutableStateListOf<Quote>()
    var trackingLoaded by mutableStateOf(false)

    fun loadTracking() = task {
        val d = api.deals()
        val q = api.quotes()
        deals.clear(); deals.addAll(d)
        quotes.clear(); quotes.addAll(q)
        trackingLoaded = true
    }

    // System integrators: their own list, apart from companies and contacts.
    val integrators = mutableStateListOf<Integrator>()
    val siMeetings = mutableStateListOf<SiMeeting>()
    var integratorsLoaded by mutableStateOf(false)

    suspend fun reloadIntegratorsNow() {
        val l = api.integrators()
        val m = api.siMeetings()
        integrators.clear(); integrators.addAll(l)
        siMeetings.clear(); siMeetings.addAll(m)
        integratorsLoaded = true
    }

    fun loadIntegrators() = task { reloadIntegratorsNow() }

    /** Adds a company to today's plan (opening today's saved plan first) and shows the Plan screen. */
    fun addToPlan(c: Company) = task {
        val now = LocalDate.now()
        if (date != now) {
            date = now
            today = now
            val saved = api.visitsFor(now.toString())
            visits.clear(); visits.addAll(saved)
            savedCount = saved.size
            daySaved = saved.size
        }
        if (!isSelected(c)) toggle(c)
        backStack.clear()
        screen = Screen.Plan
        toast("${c.name} is on today's plan")
    }

    /** Saves the check-in or check-out time of a report visit now (or clears it). Not part of any report or export. */
    fun setCheck(i: Int, field: String, clear: Boolean = false) {
        val v = visits.getOrNull(i) ?: return
        if (v.id.isBlank()) return
        val iso = if (clear) null else java.time.OffsetDateTime.now().withNano(0).toString()
        task {
            api.setCheck(v.id, field, iso)
            val j = visits.indexOfFirst { it.id == v.id }
            if (j >= 0) visits[j] = if (field == "checkin_at") visits[j].copy(checkinAt = iso ?: "") else visits[j].copy(checkoutAt = iso ?: "")
        }
    }

    /** Marks a next action done and refreshes the list. */
    fun markNextDone(visitId: String) = task {
        api.setNextDone(visitId, true)
        refreshRows()
    }

    /** Opens WhatsApp with a message ready; Raj presses Send there. */
    fun openWhatsApp(number: String, text: String) {
        val uri = android.net.Uri.parse("https://wa.me/$number?text=" + android.net.Uri.encode(text))
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: ActivityNotFoundException) {
            toast("Couldn't open WhatsApp")
        }
    }

    fun openUrl(url: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: ActivityNotFoundException) {
            toast("No app can open this link")
        }
    }

    suspend fun reloadCompaniesNow() {
        val list = api.companies()
        companies.clear(); companies.addAll(list)
    }

    fun contactsFor(companyId: String?) = contacts.filter { it.companyId != null && it.companyId == companyId }

    var update by mutableStateOf<UpdateInfo?>(null)
    var updateProgress by mutableStateOf<Float?>(null)

    fun checkUpdate() {
        scope.launch { update = Updater.check() }
    }

    fun installUpdate() {
        val info = update ?: return
        if (updateProgress != null) return
        scope.launch {
            updateProgress = 0f
            try {
                val file = Updater.download(context, info) { updateProgress = it }
                Updater.install(context, file)
            } catch (e: Exception) {
                toast("Update failed: ${e.message ?: "no connection"}")
            } finally {
                updateProgress = null
            }
        }
    }

    var profile by mutableStateOf(Profile())

    fun loadProfile() = task { profile = api.profile() }

    fun saveProfile(p: Profile) = task {
        api.saveProfile(p)
        profile = p
        toast("Sheet settings saved")
    }

    /** Builds an Excel file from live data, saves it to Downloads and opens the share sheet. */
    fun exportSheet(vertical: Boolean) = task {
        profile = api.profile()
        val rows = api.allVisits()
        val list = api.companies()
        companies.clear(); companies.addAll(list)
        val sheet = if (vertical) Sheets.vertical(profile, list, rows, LocalDate.now()) else Sheets.tracker(list, rows, LocalDate.now())
        val stamp = java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("dd-MM-yy"))
        val name = if (vertical) "Key Accounts ${profile.quarter.ifBlank { "List" }} $stamp.xlsx" else "Visit Tracker $stamp.xlsx"
        val dir = java.io.File(context.cacheDir, "exports").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val file = java.io.File(dir, name.replace("/", "-"))
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { Xlsx.write(file, listOf(sheet)) }
        val saved = saveToDownloads(file)
        if (saved) toast("Saved to Downloads: ${file.name}")
        val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND)
            .setType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(send, file.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }

    private fun saveToDownloads(file: java.io.File): Boolean {
        if (android.os.Build.VERSION.SDK_INT < 29) return false
        return try {
            val values = android.content.ContentValues().apply {
                put(android.provider.MediaStore.Downloads.DISPLAY_NAME, file.name)
                put(android.provider.MediaStore.Downloads.MIME_TYPE, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return false
            resolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } }
            true
        } catch (e: Exception) {
            false
        }
    }

    fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_LONG).show()

    fun task(block: suspend () -> Unit) {
        scope.launch {
            busy = true
            try {
                block()
            } catch (e: ApiException) {
                toast(e.message ?: "Something went wrong")
                if (!api.isSignedIn) screen = Screen.Login
            } catch (e: Exception) {
                toast("No connection? ${e.message ?: ""}")
            } finally {
                busy = false
            }
        }
    }

    fun loadAll() = task {
        val list = api.companies()
        companies.clear(); companies.addAll(list)
        val saved = api.visitsFor(date.toString())
        visits.clear(); visits.addAll(saved)
        savedCount = saved.size
        daySaved = saved.size
        val people = try { api.contacts() } catch (e: ApiException) { emptyList() }
        contacts.clear(); contacts.addAll(people)
        refreshRows()
        val list2 = try { api.templates() } catch (e: ApiException) { emptyList() }
        templates.clear(); templates.addAll(list2)
        profile = try { api.profile() } catch (e: ApiException) { profile }
        handleOpen()
    }

    // ---------- Email templates ----------

    val templates = mutableStateListOf<EmailTemplate>()

    /** The email being checked before Gmail opens; null when the dialog is closed. */
    var emailDraft by mutableStateOf<EmailDraft?>(null)

    fun reloadTemplates() = task {
        val list = api.templates()
        templates.clear(); templates.addAll(list)
    }

    fun emailVisit(v: Visit) {
        emailDraft = EmailDraft(v.contactEmail, EmailContext(v.contactName, v.companyName, v.designation, date, v.visitStage))
    }

    fun emailContact(c: Contact) {
        emailDraft = EmailDraft(c.email, EmailContext(c.name, companyName(c.companyId), c.designation, LocalDate.now()))
    }

    /** Opens Gmail (or another mail app if Gmail isn't there) with To, subject and message filled in. Raj presses Send. */
    fun openGmail(to: String, subject: String, body: String) {
        emailDraft = null
        val uri = android.net.Uri.parse("mailto:" + android.net.Uri.encode(to.trim(), "@"))
        val base = Intent(Intent.ACTION_SENDTO, uri)
            .putExtra(Intent.EXTRA_EMAIL, arrayOf(to.trim()))
            .putExtra(Intent.EXTRA_SUBJECT, subject)
            .putExtra(Intent.EXTRA_TEXT, body)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(Intent(base).setPackage("com.google.android.gm"))
        } catch (_: ActivityNotFoundException) {
            try {
                context.startActivity(Intent.createChooser(base, "Send email").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: ActivityNotFoundException) {
                toast("No email app found")
            }
        }
    }

    fun reloadContacts() = task {
        val people = api.contacts()
        contacts.clear(); contacts.addAll(people)
    }

    fun companyName(id: String?) = companies.firstOrNull { it.id == id }?.name ?: ""

    fun reloadCompanies() = task {
        val list = api.companies()
        companies.clear(); companies.addAll(list)
    }

    fun changeDate(d: LocalDate) {
        date = d
        task {
            val saved = api.visitsFor(d.toString())
            visits.clear(); visits.addAll(saved)
            savedCount = saved.size
            daySaved = saved.size
        }
    }

    /** Puts the plan saved for this date back on screen, to change it. */
    fun openSaved() = changeDate(date)

    /** How many visits came from a plan already saved for this date (shown so it isn't a surprise). */
    var savedCount by mutableStateOf(0)

    /** Unticks everything. The saved plan only changes when a new plan is saved. */
    fun clearSelection() {
        visits.clear()
        savedCount = 0
    }

    fun isSelected(c: Company) = visits.any { it.companyId == c.id }

    /** Adds or removes a company; a new visit is pre-filled from the company, its contacts and the last visit. */
    fun toggle(c: Company) {
        val i = visits.indexOfFirst { it.companyId == c.id }
        if (i >= 0) {
            visits.removeAt(i)
            return
        }
        var v = Visit.fromCompany(c)
        val people = contactsFor(c.id)
        if (v.contactName.isBlank() && people.isNotEmpty()) {
            v = v.copy(contactName = people[0].name, designation = v.designation.ifBlank { people[0].designation })
        }
        visits.add(v)
        scope.launch {
            val last = try { api.lastVisit(c.id, date.toString()) } catch (e: Exception) { null } ?: return@launch
            val j = visits.indexOfFirst { it.companyId == c.id }
            if (j < 0) return@launch
            val cur = visits[j]
            visits[j] = cur.copy(
                visitStage = cur.visitStage.ifBlank { last.visitStage },
                consultant = cur.consultant.ifBlank { last.consultant },
                contactName = cur.contactName.ifBlank { last.contactName },
                designation = cur.designation.ifBlank { last.designation },
            )
        }
    }

    fun accountNo(companyId: String?) = companies.firstOrNull { it.id == companyId }?.crmAccountNo ?: ""

    fun move(i: Int, delta: Int) {
        val j = i + delta
        if (j < 0 || j >= visits.size) return
        val v = visits.removeAt(i)
        visits.add(j, v)
    }

    fun reportText() = ReportFormatter.format(date, visits)

    /** The final message Raj can edit by hand before sending. */
    var finalText by mutableStateOf("")

    /** True when the review screen holds the evening report rather than the morning plan. */
    var reviewingReport by mutableStateOf(false)

    fun openReview() {
        reviewingReport = false
        finalText = reportText()
        screen = Screen.Review
    }

    fun eveningText() = ReportFormatter.report(date, visits) { accountNo(it) }

    /** Where a notification asked to open ("assistant" or "report"); handled once the data has loaded. */
    var pendingOpen: String? = null

    fun handleOpen() {
        val what = pendingOpen ?: return
        pendingOpen = null
        when (what) {
            "assistant" -> screen = Screen.Assistant
            "report" -> {
                date = LocalDate.now()
                openEveningReport()
            }
        }
    }

    /** Visits saved for today with no report status yet, for the evening reminder on the Plan screen. */
    fun unreportedToday(): Int = if (!rowsLoaded) 0 else Assistant.unreportedToday(allRows, LocalDate.now())

    /** Marks every visit in the report as Held (the default; this undoes Not Held / Rescheduled picks). */
    fun markAllHeld() {
        for (i in visits.indices) visits[i] = visits[i].copy(status = "Held")
    }

    /** Saves the day report as it is, without the review and WhatsApp step. */
    fun saveReportNow() {
        reviewingReport = true
        saveOnly()
    }

    /** Opens the evening report for the chosen date, filling contact phone/email from saved contacts. */
    fun openEveningReport() = task {
        val saved = api.visitsFor(date.toString())
        visits.clear()
        visits.addAll(saved.map { v ->
            val c = contactsFor(v.companyId).firstOrNull { it.name.equals(v.contactName, true) }
            v.copy(
                status = crmStatus(v.status),
                contactPhone = v.contactPhone.ifBlank { c?.phone ?: "" },
                contactEmail = v.contactEmail.ifBlank { c?.email ?: "" },
                department = v.department.ifBlank { c?.department ?: "" },
            )
        })
        if (visits.isEmpty()) toast("No plan saved for this date yet")
        else screen = Screen.Report
    }

    fun openReportReview() {
        reviewingReport = true
        finalText = eveningText()
        screen = Screen.Review
    }

    /** Saves the plan, then opens WhatsApp with the (edited) report ready to send. */
    fun saveAndShare() = task {
        val text = finalText.ifBlank { if (reviewingReport) eveningText() else reportText() }
        afterSave()
        screen = Screen.Plan
        shareToWhatsApp(text)
    }

    /** Saves without opening WhatsApp, e.g. for back-dated visits. */
    fun saveOnly() = task {
        afterSave()
        screen = Screen.Plan
        toast(if (reviewingReport) "Report saved" else "Plan saved for ${date.format(java.time.format.DateTimeFormatter.ofPattern("dd-MM-yy"))}")
    }

    /** Saves the day, then starts fresh: the plan screen is cleared for the next plan (the saved one is in History). */
    private suspend fun afterSave() {
        api.savePlan(date.toString(), visits.toList())
        daySaved = visits.size
        companies.clear(); companies.addAll(api.companies())
        contacts.clear(); contacts.addAll(api.contacts())
        refreshRows()
        visits.clear()
        savedCount = 0
    }

    // ---------- History ----------

    /** Past days, newest first, each with its visits. */
    val history = mutableStateListOf<Pair<LocalDate, List<VisitRow>>>()

    fun openHistory() {
        screen = Screen.History
        task {
            val rows = api.allVisits()
            history.clear()
            history.addAll(rows.groupBy { it.date }.toSortedMap(compareByDescending { it }).map { it.key to it.value })
        }
    }

    /** The plan or report text of a past day, shown read-only from History. */
    var historyText by mutableStateOf<Pair<String, String>?>(null)

    fun showHistory(day: LocalDate, report: Boolean) = task {
        val saved = api.visitsFor(day.toString())
        val text = if (report) ReportFormatter.report(day, saved) { accountNo(it) } else ReportFormatter.format(day, saved)
        historyText = (if (report) "Report" else "Plan") + " · " + day.format(java.time.format.DateTimeFormatter.ofPattern("dd-MM-yy")) to text
    }

    /** Opens a past day on the Plan screen to change it. */
    fun editDay(day: LocalDate) {
        changeDate(day)
        screen = Screen.Plan
    }

    fun shareText(text: String) = shareToWhatsApp(text)

    fun copy(text: String = reportText()) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Today's Plan", text))
        toast("Report copied")
    }

    private fun shareToWhatsApp(text: String) {
        val base = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        for (pkg in listOf("com.whatsapp", "com.whatsapp.w4b")) {
            try {
                context.startActivity(Intent(base).setPackage(pkg))
                return
            } catch (_: ActivityNotFoundException) {
            }
        }
        context.startActivity(Intent.createChooser(base, "Send plan").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

class MainActivity : ComponentActivity() {
    private var state: AppState? = null

    override fun onResume() {
        super.onResume()
        state?.onResume()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val api = SupabaseApi(applicationContext)
        Assistant.schedule(applicationContext)
        Assistant.scheduleReportReminder(applicationContext)
        // Only on a fresh start: after a rotation the same notification mustn't open the report again.
        val open = if (savedInstanceState == null) intent?.getStringExtra("open") else null
        setContent {
            VisitPlanTheme {
                Surface(color = MaterialTheme.colorScheme.background) { App(api, open) { state = it } }
            }
        }
    }

    /** A notification tapped while the app is already open. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val s = state ?: return
        s.pendingOpen = intent.getStringExtra("open") ?: return
        if (s.screen != Screen.Login) s.handleOpen()
    }
}

@Composable
fun App(api: SupabaseApi, open: String? = null, onState: (AppState) -> Unit = {}) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val state = remember {
        AppState(api, scope, context.applicationContext).also {
            it.pendingOpen = open
            if (open == "assistant" && api.isSignedIn) it.screen = Screen.Assistant
        }
    }
    LaunchedEffect(state) { onState(state) }
    val askNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        state.checkUpdate()
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) askNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    val signedIn = state.screen != Screen.Login
    LaunchedEffect(signedIn) {
        if (signedIn) state.loadAll()
    }

    BackHandler(enabled = state.screen != Screen.Plan && state.screen != Screen.Login) {
        if (state.screen in STACKED) { state.back(); return@BackHandler }
        state.screen = when {
            state.screen == Screen.Review && state.reviewingReport -> Screen.Report
            state.screen == Screen.Review -> Screen.Details
            else -> Screen.Plan
        }
    }

    when (state.screen) {
        Screen.Login -> LoginScreen(state)
        Screen.Details -> DetailsScreen(state)
        Screen.Review -> ReviewScreen(state)
        Screen.Report -> ReportScreen(state)
        Screen.History -> HistoryScreen(state)
        Screen.Map -> MapScreen(state)
        Screen.Deals -> DealsScreen(state)
        Screen.Integrators -> IntegratorsScreen(state)
        Screen.Search -> SearchScreen(state)
        Screen.Timeline -> TimelineScreen(state)
        Screen.Plan, Screen.Companies, Screen.Contacts, Screen.Templates, Screen.Assistant -> TabsShell(state)
    }
    state.emailDraft?.let { EmailDialog(state, it) }
}
