package com.raj.mycrm

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Edit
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.LocalDate

/** Everything about one account: CRM state, competitors, deals, quotes, then every visit newest first. */
@Composable
fun TimelineScreen(state: AppState) {
    val x = LocalExtra.current
    val id = state.timelineCompanyId
    val company = state.companies.firstOrNull { it.id == id }
    if (id == null || company == null) {
        LaunchedEffect(Unit) { state.back() }
        return
    }
    var visits by remember(id) { mutableStateOf<List<Visit>?>(null) }
    var photos by remember(id) { mutableStateOf<List<VisitPhoto>>(emptyList()) }
    var version by remember(id) { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf(false) }
    var editingDeal by remember { mutableStateOf<Deal?>(null) }
    var editingQuote by remember { mutableStateOf<Quote?>(null) }
    var confirming by remember { mutableStateOf<Quote?>(null) }
    LaunchedEffect(id, version) {
        try {
            visits = state.api.companyVisits(id)
            photos = state.api.visitPhotos("company_id", id)
        } catch (e: Exception) {
            state.toast(e.message ?: "Couldn't load the timeline")
            if (visits == null) visits = emptyList()
        }
    }
    LaunchedEffect(Unit) { if (!state.trackingLoaded) state.loadTracking() }
    val deals = state.deals.filter { it.companyId == id }.sortedBy { !it.isOpen }
    val quotes = state.quotes.filter { it.companyId == id }
    val crm = company.crmAccountNo.ifBlank { rawDataState(company, state.contactsFor(company.id)) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            InnerBar(company.name, crm.ifBlank { null }, onBack = { state.back() }) {
                IconButton(onClick = { editing = true }) { Icon(Icons.Filled.Edit, "Edit company") }
            }
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            Busy(state)
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(key = "head") {
                    Surface(shape = MaterialTheme.shapes.large, color = x.primarySoft, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(if (company.crmAccountNo.isNotBlank()) "A/C ID ${company.crmAccountNo}" else crm, style = MaterialTheme.typography.titleSmall)
                            listOf("Cameras" to company.compCameras, "Telecom" to company.compTelecom, "Access control" to company.compAccess)
                                .filter { it.second.isNotBlank() }
                                .forEach { (k, v) -> Text("Competitor – $k: $v", style = MaterialTheme.typography.bodySmall) }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    if (company.hasLocation) "On the map" else "No location yet",
                                    style = MaterialTheme.typography.bodySmall, color = x.muted, modifier = Modifier.weight(1f),
                                )
                                if (company.lat != null && company.lng != null) TextButton(onClick = { state.openUrl(directionsUrl(company.lat, company.lng)) }) {
                                    Icon(Icons.Filled.Directions, null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Directions")
                                }
                                TextButton(onClick = { state.addToPlan(company) }) { Text("Add to plan") }
                            }
                        }
                    }
                }
                item(key = "deals-h") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SectionLabel("Deals (${deals.size})")
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { editingDeal = Deal(companyId = id) }) { Text("Add deal") }
                    }
                }
                items(deals, key = { "d-" + it.id }) { d -> DealRow(state, d, showCompany = false) { editingDeal = d } }
                item(key = "quotes-h") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SectionLabel("Quotes (${quotes.size})")
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { editingQuote = Quote(companyId = id, companyName = company.name, quoteDate = LocalDate.now().toString()) }) { Text("Add quote") }
                    }
                }
                items(quotes, key = { "q-" + it.id }) { q -> QuoteRow(state, q, showCompany = false, onConfirm = { confirming = q }) { editingQuote = q } }
                val list = visits
                item(key = "visits-h") { SectionLabel(if (list == null) "Visits (loading…)" else "Visits (${list.size})") }
                if (list != null && list.isEmpty()) item(key = "none") { Text("No visits yet.", style = MaterialTheme.typography.bodySmall, color = x.muted) }
                if (list != null) items(list, key = { "v-" + it.id }) { v ->
                    TimelineVisit(state, v, photos.filter { it.visitId == v.id }, latest = v.id == list.firstOrNull()?.id) { version++ }
                }
            }
        }
    }

    if (editing) CompanyDialog(state, company, isNew = false, onClose = { editing = false })
    editingDeal?.let { DealDialog(state, it, onClose = { editingDeal = null }) }
    editingQuote?.let { QuoteDialog(state, it, onClose = { editingQuote = null }) }
    confirming?.let { q -> ConfirmQuote(state, q) { confirming = null } }
}

@Composable
private fun TimelineVisit(state: AppState, v: Visit, photos: List<VisitPhoto>, latest: Boolean, onChanged: () -> Unit) {
    val x = LocalExtra.current
    val status = if (v.status.isBlank()) "" else crmStatus(v.status)
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, x.border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(dayText(v.planDate), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                if (status.isNotBlank()) StatusTag(status, if (status == "Held") MaterialTheme.colorScheme.primary else x.sunset)
            }
            val who = listOf(v.visitStage, v.contactName, v.designation).filter { it.isNotBlank() }.joinToString(" · ")
            if (who.isNotBlank()) Text(who, style = MaterialTheme.typography.bodySmall, color = x.muted)
            if (v.feedback.isNotBlank()) Text(v.feedback, style = MaterialTheme.typography.bodyMedium)
            if (v.nextAction.isNotBlank()) Row(verticalAlignment = Alignment.CenterVertically) {
                val overdue = !v.nextDone && v.nextDate.isNotBlank() && v.nextDate < LocalDate.now().toString()
                Text(
                    "Next: ${v.nextAction}" + (if (v.nextDate.isNotBlank()) " (due ${dayText(v.nextDate)})" else "") + (if (v.nextDone) " · done" else ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                if (!v.nextDone && v.id.isNotBlank()) TextButton(onClick = {
                    state.task {
                        state.api.setNextDone(v.id, true)
                        state.refreshRows()
                        onChanged()
                    }
                }) { Text("Done") }
            }
            val times = checkText(v.checkinAt, v.checkoutAt)
            if (times.isNotBlank()) Text(times, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            if (v.id.isNotBlank()) VisitPhotos(state, v.id, v.companyId, photos = photos, onChanged = onChanged)
            if (latest && status == "Held") ThankYouButton(state, v.contactName, v.companyName, v.contactPhone)
        }
    }
}
