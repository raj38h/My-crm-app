@file:OptIn(ExperimentalLayoutApi::class)

package com.raj.mycrm

import android.app.DatePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dueFormat = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
private val clockFormat = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)

/** A saved timestamp as the local clock time, e.g. "10:42"; "" when blank or unreadable. */
fun clockTime(iso: String): String =
    if (iso.isBlank()) "" else runCatching { OffsetDateTime.parse(iso).atZoneSameInstant(ZoneId.systemDefault()).format(clockFormat) }.getOrDefault("")

/** "In 10:42 · Out 11:30" for a visit's check-in and check-out; "" when neither is set. */
fun checkText(checkinAt: String, checkoutAt: String): String =
    listOf("In" to clockTime(checkinAt), "Out" to clockTime(checkoutAt)).filter { it.second.isNotBlank() }
        .joinToString(" · ") { "${it.first} ${it.second}" }

/** A yyyy-mm-dd day as "11 Dec 2026"; the text itself when it isn't a date. */
fun dayText(d: String): String = runCatching { LocalDate.parse(d).format(dueFormat) }.getOrDefault(d)

/** A button that picks a day (saved as yyyy-mm-dd), with Clear. */
@Composable
fun DateButton(value: String, empty: String, prefix: String, onPick: (String) -> Unit) {
    val context = LocalContext.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedButton(onClick = {
            val d = runCatching { LocalDate.parse(value) }.getOrDefault(LocalDate.now())
            DatePickerDialog(context, { _, y, m, day -> onPick(LocalDate.of(y, m + 1, day).toString()) }, d.year, d.monthValue - 1, d.dayOfMonth).show()
        }, shape = pill, contentPadding = PaddingValues(horizontal = 12.dp)) {
            Icon(Icons.Filled.CalendarMonth, null, Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (value.isBlank()) empty else "$prefix ${dayText(value)}")
        }
        if (value.isNotBlank()) TextButton(onClick = { onPick("") }) { Text("Clear") }
    }
}

/**
 * The app-only parts of a visit on the day report: next action and due day (saved with the report),
 * check-in / check-out times and site photos (saved at once, only for a saved visit), and the WhatsApp thank-you.
 */
@Composable
fun ReportExtras(state: AppState, i: Int, v: Visit) {
    val x = LocalExtra.current
    fun change(n: Visit) { if (i < state.visits.size) state.visits[i] = n }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionLabel("Next action")
        AppField(
            v.nextAction, { change(v.copy(nextAction = it)) }, "What you promised, e.g. send the quote",
            keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences), singleLine = false,
        )
        DateButton(v.nextDate, "Due date (optional)", "Due") { change(v.copy(nextDate = it)) }
        SectionLabel("Visit tracking (only in the app)")
        if (v.id.isBlank()) {
            Text("Save the plan first to check in, check out or add photos.", style = MaterialTheme.typography.bodySmall, color = x.muted)
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                CheckButton("Check in", "In", v.checkinAt, Icons.AutoMirrored.Filled.Login, onSet = { state.setCheck(i, "checkin_at") }, onClear = { state.setCheck(i, "checkin_at", clear = true) })
                CheckButton("Check out", "Out", v.checkoutAt, Icons.AutoMirrored.Filled.Logout, onSet = { state.setCheck(i, "checkout_at") }, onClear = { state.setCheck(i, "checkout_at", clear = true) })
            }
            VisitPhotos(state, v.id, v.companyId)
        }
        if (crmStatus(v.status) == "Held") ThankYouButton(state, v.contactName, v.companyName, v.contactPhone)
    }
}

@Composable
private fun CheckButton(label: String, short: String, at: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onSet: () -> Unit, onClear: () -> Unit) {
    if (at.isBlank()) {
        OutlinedButton(onClick = onSet, shape = pill, contentPadding = PaddingValues(horizontal = 12.dp)) {
            Icon(icon, null, Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(label)
        }
    } else {
        Surface(shape = pill, color = LocalExtra.current.primarySoft) {
            Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("$short ${clockTime(at)}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                TextButton(onClick = onClear, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("clear", style = MaterialTheme.typography.labelSmall) }
            }
        }
    }
}

/** "Thank you on WhatsApp": an editable message, then WhatsApp opens with it; Raj presses Send there. */
@Composable
fun ThankYouButton(state: AppState, contactName: String, company: String, phone: String) {
    val number = waNumber(phone)
    var text by remember { mutableStateOf<String?>(null) }
    Column {
        OutlinedButton(
            onClick = { text = thankYouText(firstName(contactName), company, state.profile.ownerName) },
            enabled = number.isNotBlank(),
            shape = pill,
            border = BorderStroke(1.dp, if (number.isNotBlank()) Color(0xFF1FA855) else LocalExtra.current.border),
        ) {
            Icon(Icons.AutoMirrored.Filled.Chat, null, Modifier.size(16.dp), tint = if (number.isNotBlank()) Color(0xFF1FA855) else LocalExtra.current.muted)
            Spacer(Modifier.width(6.dp))
            Text("Thank you on WhatsApp")
        }
        if (number.isBlank()) Text("Add the contact's phone number to send a thank-you.", style = MaterialTheme.typography.bodySmall, color = LocalExtra.current.muted)
    }
    text?.let { t ->
        AlertDialog(
            onDismissRequest = { text = null },
            title = { Text("Thank-you message") },
            text = {
                AppField(
                    t, { text = it }, "Message",
                    modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp),
                    keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    singleLine = false,
                )
            },
            confirmButton = {
                TextButton(enabled = t.isNotBlank(), onClick = { text = null; state.openWhatsApp(number, t) }) { Text("Open WhatsApp") }
            },
            dismissButton = { TextButton(onClick = { text = null }) { Text("Cancel") } },
        )
    }
}

/** The Assistant's "Next actions" list: promises from visit reports, soonest first. Separate from the CRM to-dos. */
@Composable
fun NextActionCard(state: AppState, item: NextActionItem) {
    val x = LocalExtra.current
    val r = item.row
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (item.overdue) MaterialTheme.colorScheme.error else x.border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(r.companyName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(r.nextAction, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Text(
                    if (r.nextDate.isBlank()) "No due date" else (if (item.overdue) "Overdue · due " else "Due ") + dayText(r.nextDate),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (item.overdue) MaterialTheme.colorScheme.error else x.muted,
                )
            }
            if (r.id.isNotBlank()) Button(
                onClick = { state.markNextDone(r.id) },
                enabled = !state.busy,
                shape = pill,
                contentPadding = PaddingValues(horizontal = 14.dp),
            ) { Text("Done") }
        }
    }
}
