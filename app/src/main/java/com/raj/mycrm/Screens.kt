@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.raj.mycrm

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dayFormat = DateTimeFormatter.ofPattern("EEE, dd MMM yyyy", Locale.ENGLISH)

@Composable
private fun Bar(title: String, onBack: (() -> Unit)? = null, actions: @Composable () -> Unit = {}) {
    TopAppBar(
        title = { Text(title) },
        navigationIcon = {
            if (onBack != null) IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
            }
        },
        actions = { actions() },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.primary,
            titleContentColor = MaterialTheme.colorScheme.onPrimary,
            navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
            actionIconContentColor = MaterialTheme.colorScheme.onPrimary,
        ),
    )
}

@Composable
private fun Busy(state: AppState) {
    if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
}

// ---------------- Login ----------------

@Composable
fun LoginScreen(state: AppState) {
    var email by remember { mutableStateOf(state.api.email ?: "") }
    var password by remember { mutableStateOf("") }
    Scaffold(topBar = { Bar("Visit Plan") }) { pad ->
        Column(
            Modifier.padding(pad).padding(24.dp).fillMaxSize().imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Busy(state)
            Text("Sign in to your visit plan", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                email, { email = it.trim() }, label = { Text("Email") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                password, { password = it }, label = { Text("Password") }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = {
                    state.task {
                        state.api.signIn(email, password)
                        state.screen = Screen.Plan
                    }
                },
                enabled = !state.busy && email.isNotBlank() && password.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Sign in") }
            OutlinedButton(
                onClick = {
                    state.task {
                        if (state.api.signUp(email, password)) state.screen = Screen.Plan
                        else state.toast("Check your email to confirm, then sign in")
                    }
                },
                enabled = !state.busy && email.isNotBlank() && password.length >= 6,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Create account (first time only)") }
        }
    }
}

// ---------------- Plan: pick companies ----------------

@Composable
fun PlanScreen(state: AppState) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    val filtered = state.companies.filter { it.name.contains(query.trim(), ignoreCase = true) }
    val exact = state.companies.any { it.name.equals(query.trim(), ignoreCase = true) }

    Scaffold(
        topBar = {
            Bar("Today's Plan") {
                IconButton(onClick = { state.screen = Screen.Companies }) {
                    Icon(Icons.Filled.Business, "Companies")
                }
                IconButton(onClick = { state.api.signOut(); state.screen = Screen.Login }) {
                    Icon(Icons.AutoMirrored.Filled.Logout, "Sign out")
                }
            }
        },
        bottomBar = {
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${state.visits.size} selected", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Button(onClick = { state.screen = Screen.Details }, enabled = state.visits.isNotEmpty()) {
                    Text("Next: visit details")
                }
            }
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            Busy(state)
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(state.date.format(dayFormat), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                OutlinedButton(onClick = {
                    val d = state.date
                    DatePickerDialog(context, { _, y, m, day ->
                        state.changeDate(LocalDate.of(y, m + 1, day))
                    }, d.year, d.monthValue - 1, d.dayOfMonth).show()
                }) {
                    Icon(Icons.Filled.CalendarMonth, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Change")
                }
            }
            OutlinedTextField(
                query, { query = it },
                placeholder = { Text("Search companies") },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Close, "Clear") }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            )
            if (query.isNotBlank() && !exact) {
                TextButton(
                    onClick = {
                        val name = query.trim()
                        state.task {
                            state.api.saveCompany(Company("", name, "New"), isNew = true)
                            val list = state.api.companies()
                            state.companies.clear(); state.companies.addAll(list)
                            list.firstOrNull { it.name == name }?.let { if (!state.isSelected(it)) state.toggle(it) }
                            query = ""
                        }
                    },
                    modifier = Modifier.padding(horizontal = 4.dp),
                ) {
                    Icon(Icons.Filled.Add, null)
                    Text("Add new company \"${query.trim()}\"")
                }
            }
            if (state.companies.isEmpty() && !state.busy) {
                Text(
                    "No companies yet. Tap the building icon at the top to add or paste your list.",
                    Modifier.padding(24.dp),
                )
            }
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
                items(filtered, key = { it.id }) { c ->
                    val idx = state.visits.indexOfFirst { it.companyId == c.id }
                    Row(
                        Modifier.fillMaxWidth().clickable { state.toggle(c) }.padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = idx >= 0, onCheckedChange = { state.toggle(c) })
                        Column(Modifier.weight(1f)) {
                            Text(c.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val sub = listOf(c.customerType, c.contactName).filter { it.isNotBlank() }.joinToString(" · ")
                            if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.bodySmall)
                        }
                        if (idx >= 0) Text(
                            (idx + 1).toString().padStart(2, '0'),
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

// ---------------- Details: fill each visit ----------------

@Composable
fun DetailsScreen(state: AppState) {
    val context = LocalContext.current
    var preview by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            Bar("Visit details", onBack = { state.screen = Screen.Plan }) {
                IconButton(onClick = { state.copy() }) { Icon(Icons.Filled.ContentCopy, "Copy report") }
            }
        },
        bottomBar = {
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(onClick = { preview = true }, modifier = Modifier.weight(1f)) { Text("Preview") }
                Button(
                    onClick = { state.saveAndShare() },
                    enabled = !state.busy && state.visits.isNotEmpty(),
                    modifier = Modifier.weight(1.4f),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Send on WhatsApp")
                }
            }
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().imePadding()) {
            Busy(state)
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                itemsIndexed(state.visits, key = { _, v -> v.companyId ?: v.companyName }) { i, v ->
                    VisitCard(
                        index = i,
                        visit = v,
                        count = state.visits.size,
                        onChange = { state.visits[i] = it },
                        onMove = { state.move(i, it) },
                        onRemove = { state.visits.removeAt(i) },
                        onPickTime = {
                            TimePickerDialog(context, { _, h, m ->
                                val hour12 = if (h % 12 == 0) 12 else h % 12
                                val ampm = if (h < 12) "AM" else "PM"
                                state.visits[i] = state.visits[i].copy(
                                    meetingTime = "%d:%02d %s".format(hour12, m, ampm)
                                )
                            }, 11, 0, false).show()
                        },
                    )
                }
            }
        }
    }

    if (preview) {
        AlertDialog(
            onDismissRequest = { preview = false },
            confirmButton = { TextButton(onClick = { preview = false }) { Text("Close") } },
            dismissButton = { TextButton(onClick = { state.copy() }) { Text("Copy") } },
            title = { Text("Report preview") },
            text = {
                Box(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState())) {
                    Text(state.reportText(), fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
                }
            },
        )
    }
}

@Composable
private fun VisitCard(
    index: Int,
    visit: Visit,
    count: Int,
    onChange: (Visit) -> Unit,
    onMove: (Int) -> Unit,
    onRemove: () -> Unit,
    onPickTime: () -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${(index + 1).toString().padStart(2, '0')}. ${visit.companyName}",
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                IconButton(onClick = { onMove(-1) }, enabled = index > 0) { Icon(Icons.Filled.KeyboardArrowUp, "Move up") }
                IconButton(onClick = { onMove(1) }, enabled = index < count - 1) { Icon(Icons.Filled.KeyboardArrowDown, "Move down") }
                IconButton(onClick = onRemove) { Icon(Icons.Filled.Close, "Remove") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Customer:")
                listOf("New", "Existing").forEach { t ->
                    FilterChip(selected = visit.customerType == t, onClick = { onChange(visit.copy(customerType = t)) }, label = { Text(t) })
                }
            }
            OutlinedTextField(
                visit.visitStage, { onChange(visit.copy(visitStage = it)) },
                label = { Text("Type of Visit/Stage") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                VISIT_STAGES.forEach { s ->
                    SuggestionChip(onClick = { onChange(visit.copy(visitStage = s)) }, label = { Text(s) })
                }
            }
            OutlinedButton(onClick = onPickTime, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Schedule, null)
                Spacer(Modifier.width(8.dp))
                Text(if (visit.meetingTime.isBlank()) "Set meeting time" else "Meeting time: ${visit.meetingTime}")
            }
            OutlinedTextField(
                visit.contactName, { onChange(visit.copy(contactName = it)) },
                label = { Text("Contact Person Name") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            )
            OutlinedTextField(
                visit.designation, { onChange(visit.copy(designation = it)) },
                label = { Text("Designation") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            )
            OutlinedTextField(
                visit.consultant, { onChange(visit.copy(consultant = it)) },
                label = { Text("Consultant/Project Name") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            )
        }
    }
}

// ---------------- Companies: manage the list ----------------

@Composable
fun CompaniesScreen(state: AppState) {
    var editing by remember { mutableStateOf<Company?>(null) }
    var isNew by remember { mutableStateOf(false) }
    var pasting by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Company?>(null) }

    Scaffold(
        topBar = {
            Bar("Companies (${state.companies.size})", onBack = { state.screen = Screen.Plan }) {
                IconButton(onClick = { pasting = true }) { Icon(Icons.Filled.ContentPaste, "Paste list") }
            }
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { isNew = true; editing = Company("", "") }) {
                Icon(Icons.Filled.Add, "Add company")
            }
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            Busy(state)
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 88.dp)) {
                items(state.companies, key = { it.id }) { c ->
                    Row(
                        Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(c.name, style = MaterialTheme.typography.bodyLarge)
                            val sub = listOf(c.customerType, c.contactName, c.designation).filter { it.isNotBlank() }.joinToString(" · ")
                            Text(sub, style = MaterialTheme.typography.bodySmall)
                        }
                        IconButton(onClick = { isNew = false; editing = c }) { Icon(Icons.Filled.Edit, "Edit") }
                        IconButton(onClick = { deleting = c }) { Icon(Icons.Filled.Delete, "Delete") }
                    }
                    HorizontalDivider()
                }
            }
        }
    }

    editing?.let { start ->
        var c by remember(start) { mutableStateOf(start) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(if (isNew) "Add company" else "Edit company") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(c.name, { c = c.copy(name = it) }, label = { Text("Company name") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("New", "Existing").forEach { t ->
                            FilterChip(selected = c.customerType == t, onClick = { c = c.copy(customerType = t) }, label = { Text(t) })
                        }
                    }
                    OutlinedTextField(c.contactName, { c = c.copy(contactName = it) }, label = { Text("Contact person") }, singleLine = true)
                    OutlinedTextField(c.designation, { c = c.copy(designation = it) }, label = { Text("Designation") }, singleLine = true)
                    OutlinedTextField(c.consultant, { c = c.copy(consultant = it) }, label = { Text("Consultant/Project") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(
                    enabled = c.name.isNotBlank(),
                    onClick = {
                        val toSave = c
                        val creating = isNew
                        editing = null
                        state.task {
                            state.api.saveCompany(toSave, creating)
                            val list = state.api.companies()
                            state.companies.clear(); state.companies.addAll(list)
                        }
                    },
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancel") } },
        )
    }

    deleting?.let { c ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete ${c.name}?") },
            text = { Text("Past visit plans keep the company name.") },
            confirmButton = {
                TextButton(onClick = {
                    deleting = null
                    state.task {
                        state.api.deleteCompany(c.id)
                        state.companies.removeAll { it.id == c.id }
                    }
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } },
        )
    }

    if (pasting) {
        var text by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { pasting = false },
            title = { Text("Paste company list") },
            text = {
                Column {
                    Text("One company per line. Names you already have are skipped.", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(text, { text = it }, modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp))
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val names = text.lines().map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
                    pasting = false
                    state.task {
                        state.api.importCompanies(names)
                        val list = state.api.companies()
                        state.companies.clear(); state.companies.addAll(list)
                        state.toast("Companies: ${list.size}")
                    }
                }) { Text("Import") }
            },
            dismissButton = { TextButton(onClick = { pasting = false }) { Text("Cancel") } },
        )
    }
}
