@file:OptIn(ExperimentalLayoutApi::class)

package com.raj.mycrm

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Business
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.LocalDate

/** Reloads deals and quotes (after a save). */
suspend fun AppState.reloadTrackingNow() {
    val d = api.deals()
    val q = api.quotes()
    deals.clear(); deals.addAll(d)
    quotes.clear(); quotes.addAll(q)
    trackingLoaded = true
}

private val QUOTE_FILTERS = listOf("All") + QUOTE_STATUSES + listOf("Follow-up due", "Needs review")

/** A value typed in rupees: digits (and one dot) only; null when blank. */
private fun parseValue(t: String): Double? = t.filter { it.isDigit() || it == '.' }.takeIf { it.isNotEmpty() }?.toDoubleOrNull()

private fun valueText(v: Double?): String = when {
    v == null -> ""
    v == Math.floor(v) -> v.toLong().toString()
    else -> v.toString()
}

@Composable
fun DealsScreen(state: AppState) {
    val x = LocalExtra.current
    var showQuotes by remember { mutableStateOf(false) }
    var stage by remember { mutableStateOf("All") }
    var quoteFilter by remember { mutableStateOf("All") }
    var editingDeal by remember { mutableStateOf<Deal?>(null) }
    var editingQuote by remember { mutableStateOf<Quote?>(null) }
    var confirming by remember { mutableStateOf<Quote?>(null) }
    LaunchedEffect(Unit) { state.loadTracking() }
    val today = LocalDate.now()
    fun quoteIn(q: Quote, f: String) = when (f) {
        "All" -> true
        "Follow-up due" -> quoteFollowUpDue(q, today)
        "Needs review" -> q.needsReview
        else -> q.status == f
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { InnerBar("Deals and quotes", "Only in the app, never in the CRM", onBack = { state.back() }) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { if (showQuotes) editingQuote = Quote(quoteDate = today.toString()) else editingDeal = Deal() },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                shape = CircleShape,
            ) { Icon(Icons.Filled.Add, if (showQuotes) "Add quote" else "Add deal") }
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            Busy(state)
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !showQuotes, onClick = { showQuotes = false }, label = { Text("Deals · ${state.deals.size}") }, shape = pill)
                FilterChip(selected = showQuotes, onClick = { showQuotes = true }, label = { Text("Quotes · ${state.quotes.size}") }, shape = pill)
            }
            if (!showQuotes) {
                Text(
                    "Open deals: ${rupees(openDealsTotal(state.deals)).ifBlank { "₹0" }}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (listOf("All") + DEAL_STAGES).forEach { f ->
                        val n = if (f == "All") state.deals.size else state.deals.count { it.stage == f }
                        FilterChip(selected = stage == f, onClick = { stage = f }, label = { Text("$f · $n") }, shape = pill)
                    }
                }
                val list = state.deals.filter { stage == "All" || it.stage == stage }
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (list.isEmpty() && state.trackingLoaded && !state.busy) item { EmptyState("No deals yet", "Tap + to add what a client is interested in.") }
                    items(list, key = { it.id }) { d -> DealRow(state, d, showCompany = true) { editingDeal = d } }
                }
            } else {
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    QUOTE_FILTERS.forEach { f ->
                        FilterChip(selected = quoteFilter == f, onClick = { quoteFilter = f }, label = { Text("$f · ${state.quotes.count { quoteIn(it, f) }}") }, shape = pill)
                    }
                }
                val list = state.quotes.filter { quoteIn(it, quoteFilter) }
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (list.isEmpty() && state.trackingLoaded && !state.busy) item { EmptyState("No quotes here", "Tap + to add a quotation you sent.") }
                    items(list, key = { it.id }) { q ->
                        QuoteRow(state, q, showCompany = true, onConfirm = { confirming = q }) { editingQuote = q }
                    }
                }
            }
        }
    }

    editingDeal?.let { DealDialog(state, it, onClose = { editingDeal = null }) }
    editingQuote?.let { QuoteDialog(state, it, onClose = { editingQuote = null }) }
    confirming?.let { q -> ConfirmQuote(state, q) { confirming = null } }
}

/** "Confirm" on a quote the mail check found: pick its company first when it has none. */
@Composable
fun ConfirmQuote(state: AppState, q: Quote, onClose: () -> Unit) {
    if (q.companyId != null) {
        LaunchedEffect(q.id) {
            onClose()
            state.task {
                state.api.confirmQuote(q.id, null, null)
                state.reloadTrackingNow()
            }
        }
        return
    }
    CompanyPicker(
        state,
        onPick = { co ->
            onClose()
            state.task {
                state.api.confirmQuote(q.id, co.id, co.name)
                state.reloadTrackingNow()
            }
        },
        onDismiss = onClose,
        initial = q.companyName,
    )
}

@Composable
fun DealRow(state: AppState, d: Deal, showCompany: Boolean, onClick: () -> Unit) {
    val x = LocalExtra.current
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, x.border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (showCompany) state.companyName(d.companyId).ifBlank { "Company not found" } else d.product.ifBlank { d.category },
                    style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                )
                StatusTag(d.stage, stageColor(d.stage))
            }
            val line = listOf(d.category, if (showCompany) d.product else "", rupees(d.value)).filter { it.isNotBlank() }.joinToString(" · ")
            if (line.isNotBlank()) Text(line, style = MaterialTheme.typography.bodySmall, color = x.muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (d.expectedClose.isNotBlank()) Text("Expected close ${dayText(d.expectedClose)}", style = MaterialTheme.typography.labelSmall, color = x.muted)
        }
    }
}

@Composable
private fun stageColor(stage: String): Color = when (stage) {
    "Won" -> LocalExtra.current.success
    "Lost" -> MaterialTheme.colorScheme.error
    "Quote", "Revised" -> LocalExtra.current.sunset
    else -> MaterialTheme.colorScheme.primary
}

@Composable
fun QuoteRow(state: AppState, q: Quote, showCompany: Boolean, onConfirm: () -> Unit, onClick: () -> Unit) {
    val x = LocalExtra.current
    val due = quoteFollowUpDue(q, LocalDate.now())
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (q.needsReview) x.sunset else x.border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val title = if (showCompany) (q.companyId?.let { state.companyName(it) }?.ifBlank { null } ?: q.companyName.ifBlank { "No company" })
                else q.quoteNo.ifBlank { "Quote" }
                Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                if (q.needsReview) {
                    StatusTag("Check", x.sunset, solid = true)
                    Spacer(Modifier.width(6.dp))
                }
                StatusTag(q.status, stageColor(q.status))
            }
            val line = listOf(if (showCompany) q.quoteNo else "", dayText(q.quoteDate), rupees(q.value)).filter { it.isNotBlank() }.joinToString(" · ")
            if (line.isNotBlank()) Text(line, style = MaterialTheme.typography.bodySmall, color = x.muted)
            if (q.products.isNotBlank()) Text(q.products, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (q.followUp.isNotBlank()) Text(
                (if (due) "Follow-up due " else "Follow up ") + dayText(q.followUp),
                style = MaterialTheme.typography.labelSmall,
                color = if (due) MaterialTheme.colorScheme.error else x.muted,
            )
            if (q.needsReview) TextButton(onClick = onConfirm, contentPadding = PaddingValues(0.dp)) {
                Text(if (q.companyId == null) "Confirm and pick the company" else "Confirm")
            }
        }
    }
}

/** Chips for a fixed list; tapping the picked one again leaves it picked. */
@Composable
private fun Chips(options: List<String>, selected: String, onPick: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { o -> FilterChip(selected = selected == o, onClick = { onPick(o) }, label = { Text(o) }, shape = pill) }
    }
}

/** A company button that opens the picker; shows [hint] (e.g. the name from a mail) when none is linked yet. */
@Composable
private fun CompanyButton(state: AppState, companyId: String?, hint: String, onPick: (Company) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { picking = true }, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Filled.Business, null)
        Spacer(Modifier.width(8.dp))
        Text(companyId?.let { state.companyName(it) }?.ifBlank { null } ?: hint.ifBlank { "Choose company" }, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    if (picking) CompanyPicker(state, onPick = { onPick(it); picking = false }, onDismiss = { picking = false }, initial = if (companyId == null) hint else "")
}

@Composable
fun DealDialog(state: AppState, start: Deal, onClose: () -> Unit) {
    var d by remember(start) { mutableStateOf(start) }
    var value by remember(start) { mutableStateOf(valueText(start.value)) }
    var deleting by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(if (start.id.isBlank()) "Add deal" else "Edit deal") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CompanyButton(state, d.companyId.ifBlank { null }, "") { d = d.copy(companyId = it.id) }
                SectionLabel("Category")
                Chips(DEAL_CATEGORIES, d.category) { d = d.copy(category = it) }
                AppField(d.product, { d = d.copy(product = it) }, "Product, e.g. 16 IP cameras", keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
                AppField(value, { value = it.filter { ch -> ch.isDigit() || ch == '.' }.take(15) }, "Value (₹)", keyboard = KeyboardOptions(keyboardType = KeyboardType.Number))
                SectionLabel("Stage")
                Chips(DEAL_STAGES, d.stage) { d = d.copy(stage = it) }
                DateButton(d.expectedClose, "Expected close date", "Close by") { d = d.copy(expectedClose = it) }
                AppField(d.notes, { d = d.copy(notes = it) }, "Notes", singleLine = false, modifier = Modifier.fillMaxWidth().heightIn(min = 90.dp),
                    keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
                if (start.id.isNotBlank()) TextButton(onClick = { deleting = true }) { Text("Delete deal", color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(enabled = d.companyId.isNotBlank(), onClick = {
                val toSave = d.copy(value = parseValue(value))
                onClose()
                state.task {
                    state.api.saveDeal(toSave)
                    state.reloadTrackingNow()
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } },
    )
    if (deleting) AlertDialog(
        onDismissRequest = { deleting = false },
        title = { Text("Delete this deal?") },
        text = { Text("Quotes linked to it stay, without the link.") },
        confirmButton = {
            TextButton(onClick = {
                deleting = false
                onClose()
                state.task {
                    state.api.deleteDeal(start.id)
                    state.reloadTrackingNow()
                }
            }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = { deleting = false }) { Text("Cancel") } },
    )
}

@Composable
fun QuoteDialog(state: AppState, start: Quote, onClose: () -> Unit) {
    var q by remember(start) { mutableStateOf(start) }
    var value by remember(start) { mutableStateOf(valueText(start.value)) }
    var deleting by remember { mutableStateOf(false) }
    val companyDeals = q.companyId?.let { id -> state.deals.filter { it.companyId == id } }.orEmpty()
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(if (start.id.isBlank()) "Add quote" else "Edit quote") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (q.needsReview) Text("Found in your mail. Check it, then Save marks it as checked.", style = MaterialTheme.typography.bodySmall, color = LocalExtra.current.sunset)
                CompanyButton(state, q.companyId, q.companyName) { co ->
                    q = q.copy(companyId = co.id, companyName = co.name, opportunityId = if (co.id == q.companyId) q.opportunityId else null)
                }
                DateButton(q.quoteDate, "Quote date", "Dated") { q = q.copy(quoteDate = it.ifBlank { LocalDate.now().toString() }) }
                AppField(q.quoteNo, { q = q.copy(quoteNo = it) }, "Quote no", keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Characters))
                AppField(q.products, { q = q.copy(products = it) }, "Products", singleLine = false,
                    keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
                AppField(value, { value = it.filter { ch -> ch.isDigit() || ch == '.' }.take(15) }, "Value (₹)", keyboard = KeyboardOptions(keyboardType = KeyboardType.Number))
                SectionLabel("Status")
                Chips(QUOTE_STATUSES, q.status) { q = q.copy(status = it) }
                DateButton(q.followUp, "Follow-up date", "Follow up") { q = q.copy(followUp = it) }
                if (companyDeals.isNotEmpty()) {
                    SectionLabel("Deal")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        companyDeals.forEach { d ->
                            FilterChip(
                                selected = q.opportunityId == d.id,
                                onClick = { q = q.copy(opportunityId = if (q.opportunityId == d.id) null else d.id) },
                                label = { Text(listOf(d.category, d.product).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { d.stage }, maxLines = 1) },
                                shape = pill,
                            )
                        }
                    }
                }
                AppField(q.notes, { q = q.copy(notes = it) }, "Notes", singleLine = false, modifier = Modifier.fillMaxWidth().heightIn(min = 90.dp),
                    keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
                if (start.id.isNotBlank()) TextButton(onClick = { deleting = true }) { Text("Delete quote", color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(enabled = q.companyId != null || q.companyName.isNotBlank(), onClick = {
                val toSave = q.copy(value = parseValue(value))
                val review = start.needsReview
                onClose()
                state.task {
                    state.api.saveQuote(toSave)
                    if (review && toSave.id.isNotBlank()) state.api.confirmQuote(toSave.id, null, null)
                    state.reloadTrackingNow()
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } },
    )
    if (deleting) AlertDialog(
        onDismissRequest = { deleting = false },
        title = { Text("Delete this quote?") },
        confirmButton = {
            TextButton(onClick = {
                deleting = false
                onClose()
                state.task {
                    state.api.deleteQuote(start.id)
                    state.reloadTrackingNow()
                }
            }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = { deleting = false }) { Text("Cancel") } },
    )
}
