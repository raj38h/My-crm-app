package com.raj.mycrm

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.format.DateTimeFormatter
import java.util.Locale

private val searchDay = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

/** One search over companies, contacts, visits, deals and quotes. Tap a result to open it. */
@Composable
fun SearchScreen(state: AppState) {
    val x = LocalExtra.current
    var query by rememberSaveable { mutableStateOf("") }
    var contact by remember { mutableStateOf<Contact?>(null) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        state.loadTracking()
        if (!state.rowsLoaded) state.reloadAssistant()
        runCatching { focus.requestFocus() }
    }
    val r = searchAll(query, state.companies, state.contacts, state.allRows, state.deals, state.quotes)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { InnerBar("Search", "Companies, contacts, visits, deals, quotes", onBack = { state.back() }) },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            Busy(state)
            OutlinedTextField(
                query, { query = it },
                placeholder = { Text("Type a name, product, phone…") },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Close, "Clear") } },
                singleLine = true,
                shape = pill,
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedBorderColor = x.border,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                ),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).focusRequester(focus),
            )
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (query.isNotBlank() && r.isEmpty) item { EmptyState("Nothing found", "Try fewer or other words.") }
                if (r.companies.isNotEmpty()) item(key = "hc") { SectionLabel("Companies (${r.companies.size})") }
                items(r.companies, key = { "c-" + it.id }) { c ->
                    ResultRow(c.name, listOf(c.crmAccountNo.ifBlank { "No A/C ID" }, c.city, c.competitorSummary()).filter { it.isNotBlank() }.joinToString(" · ")) {
                        state.openTimeline(c.id)
                    }
                }
                if (r.contacts.isNotEmpty()) item(key = "hp") { SectionLabel("Contacts (${r.contacts.size})") }
                items(r.contacts, key = { "p-" + it.id }) { p ->
                    ResultRow(p.name, listOf(p.designation, state.companyName(p.companyId), p.phone).filter { it.isNotBlank() }.joinToString(" · ")) {
                        contact = p
                    }
                }
                if (r.visits.isNotEmpty()) item(key = "hv") { SectionLabel("Visits (${r.visits.size})") }
                items(r.visits, key = { "v-" + it.id.ifBlank { it.companyName + it.date } }) { v ->
                    val detail = listOf(v.date.format(searchDay), v.stage, v.contact, v.feedback, v.nextAction.takeIf { it.isNotBlank() }?.let { "Next: $it" } ?: "")
                        .filter { it.isNotBlank() }.joinToString(" · ")
                    ResultRow(v.companyName, detail) { v.companyId?.let { state.openTimeline(it) } }
                }
                if (r.deals.isNotEmpty()) item(key = "hd") { SectionLabel("Deals (${r.deals.size})") }
                items(r.deals, key = { "d-" + it.id }) { d ->
                    ResultRow(state.companyName(d.companyId).ifBlank { "Deal" }, listOf(d.category, d.product, rupees(d.value), d.stage).filter { it.isNotBlank() }.joinToString(" · ")) {
                        state.openTimeline(d.companyId)
                    }
                }
                if (r.quotes.isNotEmpty()) item(key = "hq") { SectionLabel("Quotes (${r.quotes.size})") }
                items(r.quotes, key = { "q-" + it.id }) { q ->
                    ResultRow(q.companyId?.let { state.companyName(it) }?.ifBlank { null } ?: q.companyName.ifBlank { "Quote" },
                        listOf(q.quoteNo, q.products, rupees(q.value), q.status).filter { it.isNotBlank() }.joinToString(" · ")) {
                        q.companyId?.let { state.openTimeline(it) } ?: state.go(Screen.Deals)
                    }
                }
            }
        }
    }
    contact?.let { p -> ContactDialog(state, p, isNew = false, onClose = { contact = null }) }
}

@Composable
private fun ResultRow(title: String, detail: String, onClick: () -> Unit) {
    val x = LocalExtra.current
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, x.border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (detail.isNotBlank()) Text(detail, style = MaterialTheme.typography.bodySmall, color = x.muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}
