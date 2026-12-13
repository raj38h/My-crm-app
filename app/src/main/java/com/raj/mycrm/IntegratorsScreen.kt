@file:OptIn(ExperimentalLayoutApi::class)

package com.raj.mycrm

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.LocalDate

private val SI_FILTERS = listOf("All", "Follow-up due") + SI_STATUSES

@Composable
private fun siStatusColor(status: String): Color = when (status) {
    "Met", "Working together" -> LocalExtra.current.success
    "Not interested" -> LocalExtra.current.muted
    "Contacted" -> LocalExtra.current.sunset
    else -> MaterialTheme.colorScheme.primary
}

/** Chips for a fixed list; tapping the picked one again leaves it picked. */
@Composable
private fun PickChips(options: List<String>, selected: String, onPick: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { o -> FilterChip(selected = selected == o, onClick = { onPick(o) }, label = { Text(o) }, shape = pill) }
    }
}

/** System integrators: their own list, apart from customer companies and contacts. Never in the CRM. */
@Composable
fun IntegratorsScreen(state: AppState) {
    var filter by remember { mutableStateOf("All") }
    var query by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<Integrator?>(null) }
    var logging by remember { mutableStateOf<Pair<SiMeeting, Integrator>?>(null) }
    LaunchedEffect(Unit) { state.loadIntegrators() }
    val today = LocalDate.now()
    fun inFilter(i: Integrator, f: String) = when (f) {
        "All" -> true
        "Follow-up due" -> siFollowUpDue(i, today)
        else -> i.status == f
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { InnerBar("System integrators", "Kept apart from customers, never in the CRM", onBack = { state.back() }) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editing = Integrator() },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                shape = CircleShape,
            ) { Icon(Icons.Filled.Add, "Add SI") }
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            Busy(state)
            AppField(query, { query = it }, "Search company, person, city or what they do", leading = Icons.Filled.Search,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SI_FILTERS.forEach { f ->
                    FilterChip(selected = filter == f, onClick = { filter = f }, label = { Text("$f · ${state.integrators.count { inFilter(it, f) }}") }, shape = pill)
                }
            }
            val list = state.integrators.filter { inFilter(it, filter) && siMatches(it, query) }
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (list.isEmpty() && state.integratorsLoaded && !state.busy) item {
                    if (state.integrators.isEmpty()) EmptyState("No SIs yet", "Tap + to add a system integrator.")
                    else EmptyState("No SIs here", "Try another filter or search.")
                }
                items(list, key = { it.id }) { i ->
                    IntegratorRow(state, i, today, onLog = { logging = SiMeeting(siId = i.id) to i }) { editing = i }
                }
            }
        }
    }

    editing?.let { i ->
        IntegratorDialog(state, i, onClose = { editing = null }, onLog = { m -> logging = m to i })
    }
    logging?.let { (m, si) -> SiMeetingDialog(state, m, si, onClose = { logging = null }) }
}

@Composable
private fun IntegratorRow(state: AppState, i: Integrator, today: LocalDate, onLog: () -> Unit, onClick: () -> Unit) {
    val x = LocalExtra.current
    val context = LocalContext.current
    val due = siFollowUpDue(i, today)
    val last = state.siMeetings.firstOrNull { it.siId == i.id }
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, x.border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(i.company, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                StatusTag(i.status, siStatusColor(i.status))
            }
            val who = listOf(i.contactName, i.designation, i.city).filter { it.isNotBlank() }.joinToString(" · ")
            if (who.isNotBlank()) Text(who, style = MaterialTheme.typography.bodySmall, color = x.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (i.focus.isNotBlank()) Text(i.focus, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (last != null) Text("Last ${last.kind.lowercase()} ${dayText(last.metOn)}", style = MaterialTheme.typography.labelSmall, color = x.muted)
            if (i.nextFollowUp.isNotBlank()) Text(
                (if (due) "Follow-up due " else "Follow up ") + dayText(i.nextFollowUp),
                style = MaterialTheme.typography.labelSmall,
                color = if (due) MaterialTheme.colorScheme.error else x.muted,
            )
            if (i.email.isNotBlank()) Text(i.email, style = MaterialTheme.typography.labelSmall, color = x.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onLog, contentPadding = PaddingValues(horizontal = 0.dp)) { Text("+ Log meeting or call") }
                androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                if (i.phone.isNotBlank()) {
                    IconButton(onClick = {
                        try { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${i.phone}"))) } catch (_: Exception) { }
                    }) { Icon(Icons.Filled.Call, "Call", tint = MaterialTheme.colorScheme.primary) }
                    IconButton(onClick = {
                        try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/${waNumber(i.phone)}"))) } catch (_: Exception) { }
                    }) { Icon(Icons.AutoMirrored.Filled.Chat, "WhatsApp", tint = Color(0xFF1FA855)) }
                }
            }
        }
    }
}

@Composable
private fun IntegratorDialog(state: AppState, start: Integrator, onClose: () -> Unit, onLog: (SiMeeting) -> Unit) {
    var i by remember(start) { mutableStateOf(start) }
    var deleting by remember { mutableStateOf(false) }
    val problem = integratorProblem(i)
    val logs = state.siMeetings.filter { it.siId == start.id }
    val words = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
    val sentences = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(if (start.id.isBlank()) "Add SI" else "Edit SI") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AppField(i.company, { i = i.copy(company = it) }, "SI company", keyboard = words)
                AppField(i.contactName, { i = i.copy(contactName = it) }, "Contact name", keyboard = words)
                AppField(i.designation, { i = i.copy(designation = it) }, "Designation", keyboard = words)
                AppField(i.phone, { i = i.copy(phone = it) }, "Phone", keyboard = KeyboardOptions(keyboardType = KeyboardType.Phone))
                AppField(i.email, { i = i.copy(email = it) }, "Email", keyboard = KeyboardOptions(keyboardType = KeyboardType.Email))
                AppField(i.city, { i = i.copy(city = it) }, "City", keyboard = words)
                AppField(i.focus, { i = i.copy(focus = it) }, "What they do, e.g. CCTV for hotels", keyboard = sentences)
                SectionLabel("Status")
                PickChips(SI_STATUSES, i.status) { i = i.copy(status = it) }
                DateButton(i.nextFollowUp, "Next follow-up date", "Follow up") { i = i.copy(nextFollowUp = it) }
                AppField(i.notes, { i = i.copy(notes = it) }, "Notes", singleLine = false, modifier = Modifier.fillMaxWidth().heightIn(min = 90.dp), keyboard = sentences)
                if (start.id.isNotBlank()) {
                    SectionLabel("Meetings and calls · ${logs.size}")
                    logs.forEach { m ->
                        Surface(
                            onClick = { onClose(); onLog(m) },
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(1.dp, LocalExtra.current.border),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.padding(8.dp)) {
                                Text("${dayText(m.metOn)} · ${m.kind}", style = MaterialTheme.typography.labelMedium)
                                if (m.notes.isNotBlank()) Text(m.notes, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    TextButton(onClick = { onClose(); onLog(SiMeeting(siId = start.id)) }) { Text("+ Log meeting or call") }
                    TextButton(onClick = { deleting = true }) { Text("Delete SI", color = MaterialTheme.colorScheme.error) }
                }
                if (problem.isNotBlank() && (i.company.isNotBlank() || i.email.isNotBlank())) {
                    Text(problem, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(enabled = problem.isBlank(), onClick = {
                val toSave = i
                onClose()
                state.task {
                    state.api.saveIntegrator(toSave)
                    state.reloadIntegratorsNow()
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } },
    )
    if (deleting) AlertDialog(
        onDismissRequest = { deleting = false },
        title = { Text("Delete this SI?") },
        text = { Text("Its meeting log goes too.") },
        confirmButton = {
            TextButton(onClick = {
                deleting = false
                onClose()
                state.task {
                    state.api.deleteIntegrator(start.id)
                    state.reloadIntegratorsNow()
                }
            }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = { deleting = false }) { Text("Cancel") } },
    )
}

/** Logs (or edits) a meeting, call or mail. A new entry moves the status forward; the follow-up date is saved on the SI. */
@Composable
private fun SiMeetingDialog(state: AppState, start: SiMeeting, si: Integrator, onClose: () -> Unit) {
    var m by remember(start) { mutableStateOf(start) }
    var next by remember(start) { mutableStateOf(si.nextFollowUp) }
    var deleting by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(if (start.id.isBlank()) "Log meeting or call" else "Edit log") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(listOf(si.company, si.contactName).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = LocalExtra.current.muted)
                DateButton(m.metOn, "Date", "On") { m = m.copy(metOn = it.ifBlank { LocalDate.now().toString() }) }
                SectionLabel("How")
                PickChips(SI_LOG_KINDS, m.kind) { m = m.copy(kind = it) }
                AppField(m.notes, { m = m.copy(notes = it) }, "What was said", singleLine = false, modifier = Modifier.fillMaxWidth().heightIn(min = 90.dp),
                    keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
                DateButton(next, "Next follow-up date", "Follow up") { next = it }
                if (start.id.isNotBlank()) TextButton(onClick = { deleting = true }) { Text("Delete entry", color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val toSave = m
                val nextDate = next
                onClose()
                state.task {
                    state.api.saveSiMeeting(toSave)
                    val current = state.integrators.firstOrNull { it.id == si.id } ?: si
                    val status = if (toSave.id.isBlank()) siStatusAfterLog(current.status, toSave.kind) else current.status
                    if (status != current.status || nextDate != current.nextFollowUp) {
                        state.api.saveIntegrator(current.copy(status = status, nextFollowUp = nextDate))
                    }
                    state.reloadIntegratorsNow()
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } },
    )
    if (deleting) AlertDialog(
        onDismissRequest = { deleting = false },
        title = { Text("Delete this entry?") },
        confirmButton = {
            TextButton(onClick = {
                deleting = false
                onClose()
                state.task {
                    state.api.deleteSiMeeting(start.id)
                    state.reloadIntegratorsNow()
                }
            }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = { deleting = false }) { Text("Cancel") } },
    )
}
