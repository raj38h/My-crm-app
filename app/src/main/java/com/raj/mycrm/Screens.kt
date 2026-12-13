@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.raj.mycrm

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Work
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

internal val dayFormat = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.ENGLISH)

internal val pill = RoundedCornerShape(50)

// ---------------- Shared pieces ----------------

@Composable
internal fun Busy(state: AppState) {
    if (state.busy) LinearProgressIndicator(
        Modifier.fillMaxWidth().height(3.dp),
        color = MaterialTheme.colorScheme.primary,
        trackColor = Color.Transparent,
    )
}

@Composable
internal fun heroBrush(): Brush {
    val x = LocalExtra.current
    return Brush.linearGradient(listOf(x.heroStart, x.heroEnd))
}

@Composable
internal fun HeroIcon(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(40.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.14f)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = Color.White, modifier = Modifier.size(20.dp)) }
}

/** Plain top bar for inner screens: back button, title and an optional subtitle. */
@Composable
internal fun InnerBar(title: String, subtitle: String? = null, onBack: (() -> Unit)?, actions: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
        else Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = LocalExtra.current.muted)
        }
        actions()
    }
}

@Composable
internal fun AppField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    leading: ImageVector? = null,
    keyboard: KeyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
    password: Boolean = false,
    singleLine: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        leadingIcon = leading?.let { { Icon(it, null) } },
        trailingIcon = trailing,
        singleLine = singleLine,
        keyboardOptions = keyboard,
        visualTransformation = if (password) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        shape = MaterialTheme.shapes.small,
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedBorderColor = LocalExtra.current.border,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedContainerColor = MaterialTheme.colorScheme.surface,
        ),
        modifier = modifier,
    )
}

/**
 * A Vtiger picklist (Title, Department). Type to narrow the list; only a listed option can be picked.
 * A saved value that isn't on the list stays as it is until another option is picked.
 */
@Composable
internal fun ChoiceField(value: String, onChange: (String) -> Unit, label: String, options: List<String>) {
    var open by remember { mutableStateOf(false) }
    var typed by remember { mutableStateOf<String?>(null) }
    val shown = matchOption(options, value) ?: value
    val filter = typed?.trim().orEmpty()
    val list = if (filter.isEmpty()) options else options.filter { it.contains(filter, ignoreCase = true) }
    ExposedDropdownMenuBox(expanded = open, onExpandedChange = { open = it; if (!it) typed = null }) {
        OutlinedTextField(
            value = typed ?: shown,
            onValueChange = { typed = it; open = true },
            label = { Text(label) },
            placeholder = { Text("Choose or type to search") },
            singleLine = true,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = open) },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
            shape = MaterialTheme.shapes.small,
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedBorderColor = LocalExtra.current.border,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedContainerColor = MaterialTheme.colorScheme.surface,
            ),
            modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryEditable),
        )
        ExposedDropdownMenu(expanded = open, onDismissRequest = { open = false; typed = null }) {
            if (list.isEmpty()) DropdownMenuItem(text = { Text("No match. Try OTHERS.") }, onClick = { typed = null })
            list.forEach { o ->
                DropdownMenuItem(text = { Text(o) }, onClick = { onChange(o); typed = null; open = false })
            }
        }
    }
}

@Composable
internal fun NumberBadge(n: Int, size: Int = 34) {
    Box(
        Modifier.size(size.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center,
    ) {
        Text(n.toString().padStart(2, '0'), color = Color.White, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
internal fun Initials(name: String) {
    val x = LocalExtra.current
    val letters = name.split(" ", ".", "-").filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1).uppercase() }
    Box(
        Modifier.size(34.dp).clip(CircleShape).background(x.sand),
        contentAlignment = Alignment.Center,
    ) { Text(letters.ifBlank { "?" }, style = MaterialTheme.typography.labelLarge, color = x.navy) }
}

@Composable
internal fun TypeTag(type: String) {
    val x = LocalExtra.current
    val isNew = type == "New"
    Text(
        type,
        style = MaterialTheme.typography.labelSmall,
        color = if (isNew) x.sunset else x.success,
        modifier = Modifier
            .clip(pill)
            .background(if (isNew) x.sunset.copy(alpha = 0.12f) else x.successSoft)
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

/** A small coloured label, e.g. "In CRM" or "Over 3 days". */
@Composable
internal fun StatusTag(text: String, color: Color, solid: Boolean = false) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = if (solid) Color.White else color,
        maxLines = 1,
        modifier = Modifier
            .clip(pill)
            .background(if (solid) color else color.copy(alpha = 0.12f))
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

@Composable
private fun syncColor(s: String): Color = when (s) {
    "In CRM" -> MaterialTheme.colorScheme.primary
    "Waiting" -> LocalExtra.current.sunset
    else -> LocalExtra.current.muted
}

@Composable
private fun UpdateBanner(state: AppState) {
    val info = state.update ?: return
    val x = LocalExtra.current
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = x.sun.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, x.sun.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.SystemUpdate, null, tint = x.sunset)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("New version available", style = MaterialTheme.typography.titleSmall)
                    Text("Build ${info.build} · you have ${BuildConfig.VERSION_CODE}", style = MaterialTheme.typography.bodySmall, color = x.muted)
                }
                Button(
                    onClick = { state.installUpdate() },
                    enabled = state.updateProgress == null,
                    shape = pill,
                    colors = ButtonDefaults.buttonColors(containerColor = x.sunset),
                ) { Text("Update") }
            }
            state.updateProgress?.let {
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(progress = { it }, modifier = Modifier.fillMaxWidth(), color = x.sunset)
            }
        }
    }
}

private fun greeting(): String {
    val h = LocalTime.now().hour
    return when {
        h < 12 -> "Good morning"
        h < 17 -> "Good afternoon"
        else -> "Good evening"
    }
}

// ---------------- Login ----------------

@Composable
fun LoginScreen(state: AppState) {
    var email by remember { mutableStateOf(state.api.email ?: "") }
    var password by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())) {
        Box(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
                .background(heroBrush())
                .statusBarsPadding()
                .padding(start = 24.dp, end = 24.dp, top = 48.dp, bottom = 40.dp),
        ) {
            Column {
                Text("Visit Plan", style = MaterialTheme.typography.displaySmall, color = Color.White)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Plan today's customer visits and send the report in one tap.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.85f),
                )
            }
        }
        Busy(state)
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Sign in", style = MaterialTheme.typography.headlineSmall)
            AppField(email, { email = it.trim() }, "Email", keyboard = KeyboardOptions(keyboardType = KeyboardType.Email))
            AppField(password, { password = it }, "Password", keyboard = KeyboardOptions(keyboardType = KeyboardType.Password), password = true)
            Button(
                onClick = {
                    state.task {
                        state.api.signIn(email, password)
                        state.screen = Screen.Plan
                    }
                },
                enabled = !state.busy && email.isNotBlank() && password.isNotBlank(),
                shape = pill,
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Text("Sign in") }
            TextButton(
                onClick = {
                    state.task {
                        if (state.api.signUp(email, password)) state.screen = Screen.Plan
                        else state.toast("Check your email to confirm, then sign in")
                    }
                },
                enabled = !state.busy && email.isNotBlank() && password.length >= 6,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("First time? Create account") }
        }
        UpdateBanner(state)
    }
}

// ---------------- Plan: pick companies ----------------

@Composable
fun PlanScreen(state: AppState) {
    val context = LocalContext.current
    val x = LocalExtra.current
    var query by remember { mutableStateOf("") }
    val filtered = state.companies.filter { it.name.contains(query.trim(), ignoreCase = true) }
    val exact = state.companies.any { it.name.equals(query.trim(), ignoreCase = true) }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            AnimatedVisibility(state.visits.isNotEmpty()) {
                Button(
                    onClick = { state.screen = Screen.Details },
                    shape = pill,
                    modifier = Modifier.fillMaxWidth().padding(16.dp).height(56.dp),
                ) {
                    Text("Continue with ${state.visits.size} visit${if (state.visits.size == 1) "" else "s"}", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, null)
                }
            }
        },
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = pad.calculateBottomPadding() + 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Box(
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
                        .background(heroBrush())
                        .statusBarsPadding()
                        .padding(start = 20.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                greeting(),
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.weight(1f),
                            )
                            HeroIcon(Icons.Filled.Search, "Search everything") { state.go(Screen.Search) }
                            Spacer(Modifier.width(8.dp))
                            HeroIcon(Icons.Filled.Map, "Map") { state.go(Screen.Map) }
                            Spacer(Modifier.width(8.dp))
                            HeroIcon(Icons.Filled.Handshake, "System integrators") { state.go(Screen.Integrators) }
                            Spacer(Modifier.width(8.dp))
                            HeroIcon(Icons.Filled.History, "History") { state.openHistory() }
                            Spacer(Modifier.width(8.dp))
                            HeroIcon(Icons.AutoMirrored.Filled.Logout, "Sign out") {
                                state.api.signOut(); state.screen = Screen.Login
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text("Today's Plan", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                        Spacer(Modifier.height(14.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Row(
                                Modifier.clip(pill).background(Color.White.copy(alpha = 0.16f)).clickable {
                                    val d = state.date
                                    DatePickerDialog(context, { _, y, m, day ->
                                        state.changeDate(LocalDate.of(y, m + 1, day))
                                    }, d.year, d.monthValue - 1, d.dayOfMonth).show()
                                }.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Filled.CalendarMonth, null, tint = Color.White, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(state.date.format(dayFormat), color = Color.White, style = MaterialTheme.typography.labelLarge)
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "${state.visits.size} selected",
                                color = x.sun,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.weight(1f),
                            )
                            Row(
                                Modifier.clip(pill).background(x.sun).clickable { state.openEveningReport() }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Filled.Assignment, null, tint = x.navy, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Day report", color = x.navy, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
                Busy(state)
            }
            item { UpdateBanner(state) }
            val unreported = state.unreportedToday()
            if (unreported > 0 && LocalTime.now().hour >= Assistant.REPORT_BANNER_HOUR) item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = x.sun.copy(alpha = 0.25f),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                ) {
                    Row(Modifier.padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Today's report isn't filled yet ($unreported visit${if (unreported == 1) "" else "s"}).",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { state.date = LocalDate.now(); state.openEveningReport() }) { Text("Fill now") }
                    }
                }
            }
            if (state.savedCount > 0 && state.visits.isNotEmpty()) item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = x.primarySoft,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                ) {
                    Row(Modifier.padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Showing the plan you saved for this date (${state.savedCount} visit${if (state.savedCount == 1) "" else "s"}).",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { state.clearSelection() }) { Text("Start fresh") }
                    }
                }
            }
            if (state.visits.isEmpty() && state.daySaved > 0) item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = x.primarySoft,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                ) {
                    Row(Modifier.padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${state.daySaved} visit${if (state.daySaved == 1) "" else "s"} already saved for this date.",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { state.openSaved() }) { Text("Open saved plan") }
                    }
                }
            }
            if (state.savedCount == 0 && state.visits.isNotEmpty()) item {
                TextButton(onClick = { state.clearSelection() }, modifier = Modifier.padding(horizontal = 8.dp)) {
                    Icon(Icons.Filled.Close, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Clear selection")
                }
            }
            item {
                OutlinedTextField(
                    query, { query = it },
                    placeholder = { Text("Search companies") },
                    leadingIcon = { Icon(Icons.Filled.Search, null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Close, "Clear") }
                    },
                    singleLine = true,
                    shape = pill,
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedBorderColor = x.border,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                    ),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
            if (query.isNotBlank() && !exact) item {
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
                    modifier = Modifier.padding(horizontal = 8.dp),
                ) {
                    Icon(Icons.Filled.Add, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Add new company \"${query.trim()}\"")
                }
            }
            if (query.isNotBlank() && !exact) item {
                Box(Modifier.padding(horizontal = 16.dp)) {
                    LookAlike(similarCompanies(query, state.companies).take(3)) { co ->
                        if (!state.isSelected(co)) state.toggle(co)
                        query = ""
                    }
                }
            }
            if (state.companies.isEmpty() && !state.busy) item {
                EmptyState("No companies yet", "Tap the building icon above to add companies or paste your whole list.")
            }
            items(filtered, key = { it.id }) { c ->
                CompanyPickRow(c, state.visits.indexOfFirst { it.companyId == c.id }) { state.toggle(c) }
            }
        }
    }
}

@Composable
internal fun EmptyState(title: String, body: String) {
    Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = LocalExtra.current.muted)
    }
}

@Composable
private fun CompanyPickRow(c: Company, idx: Int, onClick: () -> Unit) {
    val x = LocalExtra.current
    val selected = idx >= 0
    val bg by animateColorAsState(if (selected) x.primarySoft else MaterialTheme.colorScheme.surface, label = "bg")
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = bg,
        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else x.border),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (selected) NumberBadge(idx + 1) else Initials(c.name)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(c.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TypeTag(c.customerType)
                    if (c.crmAccountNo.isNotBlank()) {
                        Spacer(Modifier.width(6.dp))
                        Text(c.crmAccountNo, style = MaterialTheme.typography.labelSmall, color = x.muted)
                    }
                    if (c.contactName.isNotBlank()) {
                        Spacer(Modifier.width(6.dp))
                        Text(c.contactName, style = MaterialTheme.typography.bodySmall, color = x.muted, maxLines = 1)
                    }
                }
            }
            if (selected) Icon(Icons.Filled.Check, null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}

// ---------------- Details: fill each visit ----------------

@Composable
fun DetailsScreen(state: AppState) {
    val context = LocalContext.current
    var preview by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            InnerBar("Visit details", state.date.format(dayFormat), onBack = { state.screen = Screen.Plan }) {
                IconButton(onClick = { preview = true }) { Icon(Icons.Filled.Visibility, "Preview") }
                IconButton(onClick = { state.copy() }) { Icon(Icons.Filled.ContentCopy, "Copy report") }
            }
        },
        bottomBar = {
            Button(
                onClick = { state.openReview() },
                enabled = state.visits.isNotEmpty(),
                shape = pill,
                modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(16.dp).height(56.dp),
            ) {
                Text("Review final plan", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, null)
            }
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            Busy(state)
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                itemsIndexed(state.visits, key = { _, v -> v.companyId ?: v.companyName }) { i, v ->
                    VisitCard(
                        index = i,
                        visit = v,
                        people = state.contactsFor(v.companyId),
                        accountNo = state.accountNo(v.companyId),
                        count = state.visits.size,
                        onChange = { state.visits[i] = it },
                        onMove = { state.move(i, it) },
                        onRemove = { state.visits.removeAt(i) },
                        onPickTime = {
                            TimePickerDialog(context, { _, h, m ->
                                val hour12 = if (h % 12 == 0) 12 else h % 12
                                val ampm = if (h < 12) "AM" else "PM"
                                if (i < state.visits.size) state.visits[i] = state.visits[i].copy(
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
                Box(
                    Modifier.heightIn(max = 480.dp).clip(MaterialTheme.shapes.small)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .verticalScroll(rememberScrollState()).padding(12.dp)
                ) {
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
    people: List<Contact>,
    accountNo: String,
    count: Int,
    onChange: (Visit) -> Unit,
    onMove: (Int) -> Unit,
    onRemove: () -> Unit,
    onPickTime: () -> Unit,
) {
    val x = LocalExtra.current
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, x.border),
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NumberBadge(index + 1)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        visit.companyName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (accountNo.isNotBlank()) Text("CRM $accountNo", style = MaterialTheme.typography.labelSmall, color = x.muted)
                }
                IconButton(onClick = { onMove(-1) }, enabled = index > 0) { Icon(Icons.Filled.KeyboardArrowUp, "Move up") }
                IconButton(onClick = { onMove(1) }, enabled = index < count - 1) { Icon(Icons.Filled.KeyboardArrowDown, "Move down") }
                IconButton(onClick = onRemove) { Icon(Icons.Filled.Close, "Remove") }
            }
            SectionLabel("Type of customer")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("New", "Existing").forEach { t ->
                    FilterChip(
                        selected = visit.customerType == t,
                        onClick = { onChange(visit.copy(customerType = t)) },
                        label = { Text(t) },
                        shape = pill,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = Color.White,
                        ),
                    )
                }
            }
            SectionLabel("Type of visit / stage")
            StageChips(visit.visitStage) { onChange(visit.copy(visitStage = it)) }
            OutlinedButton(
                onClick = onPickTime,
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, x.border),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                Icon(Icons.Filled.Schedule, null)
                Spacer(Modifier.width(8.dp))
                Text(if (visit.meetingTime.isBlank()) "Set meeting time" else "Meeting at ${visit.meetingTime}")
            }
            SectionLabel("Contact person")
            if (people.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                people.forEach { p ->
                    val chosen = visit.contactName.equals(p.name, ignoreCase = true)
                    FilterChip(
                        selected = chosen,
                        onClick = { onChange(visit.copy(contactName = p.name, designation = p.designation.ifBlank { visit.designation }, department = p.department)) },
                        label = { Text(p.label()) },
                        leadingIcon = { Icon(Icons.Filled.Person, null, Modifier.size(16.dp)) },
                        shape = pill,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = x.primarySoft,
                        ),
                    )
                }
            }
            AppField(visit.contactName, { onChange(visit.copy(contactName = it)) }, "Contact person name", leading = Icons.Filled.Person)
            ChoiceField(visit.designation, { onChange(visit.copy(designation = it)) }, "Designation", CONTACT_TITLES)
            AppField(visit.consultant, { onChange(visit.copy(consultant = it)) }, "Consultant / project name")
        }
    }
}

/** The CRM "Activity Types" options as chips; only these values are allowed. */
@Composable
private fun StageChips(selected: String, onPick: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        VISIT_STAGES.forEach { s ->
            FilterChip(
                selected = selected.equals(s, ignoreCase = true),
                onClick = { onPick(s) },
                label = { Text(s, style = MaterialTheme.typography.labelMedium) },
                shape = pill,
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = Color.White,
                ),
            )
        }
    }
}

@Composable
internal fun SectionLabel(text: String) {
    Text(text.uppercase(), style = MaterialTheme.typography.labelSmall, color = LocalExtra.current.muted)
}

// ---------------- Companies: manage the list ----------------

@Composable
fun CompaniesScreen(state: AppState) {
    val x = LocalExtra.current
    var editing by remember { mutableStateOf<Company?>(null) }
    var isNew by remember { mutableStateOf(false) }
    var pasting by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Company?>(null) }
    var exporting by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("All") }
    var addingContact by remember { mutableStateOf<Contact?>(null) }
    var menu by remember { mutableStateOf(false) }
    val q = query.trim()
    fun inFilter(c: Company, f: String) = when (f) {
        "All" -> true
        "No A/C ID" -> c.crmAccountNo.isBlank()
        "Has competitor info" -> c.hasCompetitorInfo
        else -> rawDataState(c, state.contactsFor(c.id)) == f
    }
    val filtered = state.companies.filter { c ->
        (c.name.contains(q, ignoreCase = true) || c.compCameras.contains(q, true) || c.compTelecom.contains(q, true) || c.compAccess.contains(q, true)) &&
            inFilter(c, filter)
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            InnerBar("Companies", "${state.companies.size} saved", onBack = null) {
                IconButton(onClick = { state.go(Screen.Search) }) { Icon(Icons.Filled.Search, "Search everything") }
                IconButton(onClick = { state.go(Screen.Map) }) { Icon(Icons.Filled.Map, "Map") }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "More") }
                    androidx.compose.material3.DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Deals and quotes") }, leadingIcon = { Icon(Icons.Filled.Work, null) },
                            onClick = { menu = false; state.go(Screen.Deals) })
                        DropdownMenuItem(text = { Text("System integrators") }, leadingIcon = { Icon(Icons.Filled.Handshake, null) },
                            onClick = { menu = false; state.go(Screen.Integrators) })
                        DropdownMenuItem(text = { Text("Download Excel") }, leadingIcon = { Icon(Icons.Filled.Download, null) },
                            onClick = { menu = false; exporting = true })
                        DropdownMenuItem(text = { Text("Paste company list") }, leadingIcon = { Icon(Icons.Filled.ContentPaste, null) },
                            onClick = { menu = false; pasting = true })
                    }
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { isNew = true; editing = Company("", "") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                shape = CircleShape,
            ) { Icon(Icons.Filled.Add, "Add company") }
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            Busy(state)
            AppField(
                query, { query = it }, "Search", leading = Icons.Filled.Search,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            )
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (COMPANY_FILTERS + "Has competitor info").forEach { f ->
                    val n = state.companies.count { inFilter(it, f) }
                    FilterChip(selected = filter == f, onClick = { filter = f }, label = { Text("$f · $n") }, shape = pill)
                }
            }
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (state.companies.isEmpty() && !state.busy) item {
                    EmptyState("No companies yet", "Tap + to add one, or the paste icon to add many at once.")
                }
                items(filtered, key = { it.id }) { c ->
                    Surface(
                        onClick = { state.openTimeline(c.id) },
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, x.border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Initials(c.name)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(c.name, style = MaterialTheme.typography.titleSmall)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TypeTag(c.customerType)
                                    val n = state.contactsFor(c.id).size
                            val crm = c.crmAccountNo.ifBlank { rawDataState(c, state.contactsFor(c.id)) }
                            val sub = listOf(crm, c.contactName, if (n > 1) "$n contacts" else "").filter { it.isNotBlank() }.joinToString(" · ")
                                    if (sub.isNotBlank()) {
                                        Spacer(Modifier.width(6.dp))
                                        Text(sub, style = MaterialTheme.typography.bodySmall, color = x.muted, maxLines = 1)
                                    }
                                }
                                if (c.hasCompetitorInfo) Text(
                                    "Uses " + c.competitorSummary(), style = MaterialTheme.typography.bodySmall,
                                    color = x.sunset, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(onClick = { addingContact = Contact("", c.id, "", "", "") }) {
                                Icon(Icons.Filled.PersonAdd, "Add contact", tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(onClick = { isNew = false; editing = c }) { Icon(Icons.Filled.Edit, "Edit") }
                            IconButton(onClick = { deleting = c }) { Icon(Icons.Filled.Delete, "Delete") }
                        }
                    }
                }
            }
        }
    }

    editing?.let { start ->
        CompanyDialog(state, start, isNew, onClose = { editing = null })
    }

    addingContact?.let { start ->
        ContactDialog(state, start, isNew = true, onClose = { addingContact = null })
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
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } },
        )
    }

    if (exporting) {
        AlertDialog(
            onDismissRequest = { exporting = false },
            title = { Text("Download Excel") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Built from your latest companies, contacts and visits. Saved to Downloads and ready to share.",
                        style = MaterialTheme.typography.bodySmall, color = x.muted)
                    Button(onClick = { exporting = false; state.exportSheet(vertical = true) }, shape = pill, modifier = Modifier.fillMaxWidth()) {
                        Text("Vertical sheet (key accounts)")
                    }
                    Button(onClick = { exporting = false; state.exportSheet(vertical = false) }, shape = pill, modifier = Modifier.fillMaxWidth()) {
                        Text("Visit tracker")
                    }
                    TextButton(onClick = { exporting = false; state.loadProfile(); settings = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Sheet settings (Emp ID, owner, quarter)")
                    }
                }
            },
            confirmButton = { TextButton(onClick = { exporting = false }) { Text("Close") } },
        )
    }

    if (settings) {
        var p by remember(state.profile) { mutableStateOf(state.profile) }
        AlertDialog(
            onDismissRequest = { settings = false },
            title = { Text("Sheet settings") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AppField(p.empId, { p = p.copy(empId = it) }, "Emp ID")
                    AppField(p.ownerName, { p = p.copy(ownerName = it) }, "Owner name")
                    AppField(p.quarter, { p = p.copy(quarter = it) }, "Quarter, e.g. Q3 OND (26-27)")
                }
            },
            confirmButton = { TextButton(onClick = { settings = false; state.saveProfile(p) }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { settings = false }) { Text("Cancel") } },
        )
    }

    if (pasting) {
        var text by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { pasting = false },
            title = { Text("Paste company list") },
            text = {
                Column {
                    Text("One company per line. Names you already have are skipped.", style = MaterialTheme.typography.bodySmall, color = x.muted)
                    Spacer(Modifier.height(8.dp))
                    AppField(
                        text, { text = it }, "Companies",
                        modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp),
                        singleLine = false,
                    )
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

@Composable
internal fun CompanyDialog(state: AppState, start: Company, isNew: Boolean, onClose: () -> Unit) {
    val x = LocalExtra.current
    var c by remember(start) { mutableStateOf(start) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(if (isNew) "Add company" else "Edit company") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AppField(c.name, { c = c.copy(name = it) }, "Company name")
                if (isNew) LookAlike(similarCompanies(c.name, state.companies).take(3))
                if (!isNew) TextButton(onClick = { onClose(); state.openTimeline(c.id) }) {
                    Icon(Icons.Filled.Timeline, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Account timeline")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("New", "Existing").forEach { t ->
                        FilterChip(selected = c.customerType == t, onClick = { c = c.copy(customerType = t) }, label = { Text(t) }, shape = pill)
                    }
                }
                AppField(c.contactName, { c = c.copy(contactName = it) }, "Contact person")
                ChoiceField(c.designation, { c = c.copy(designation = it) }, "Designation", CONTACT_TITLES)
                AppField(c.consultant, { c = c.copy(consultant = it) }, "Consultant / project")
                AppField(c.crmAccountNo, { c = c.copy(crmAccountNo = it) }, "CRM account ID (ACC…)",
                    keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Characters))
                AppField(c.industry, { c = c.copy(industry = it) }, "Industry")
                AppField(c.subIndustry, { c = c.copy(subIndustry = it) }, "Sub-industry", singleLine = false)
                AppField(c.cin, { c = c.copy(cin = it) }, "CIN",
                    keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Characters))
                AppField(c.gstin, { c = c.copy(gstin = it) }, "GSTIN",
                    keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Characters))
                Text("Ownership", style = MaterialTheme.typography.labelMedium, color = x.muted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OWNERSHIP_TYPES.forEach { t ->
                        FilterChip(selected = c.ownership == t, onClick = { c = c.copy(ownership = if (c.ownership == t) "" else t) },
                            label = { Text(t.lowercase().replaceFirstChar { it.uppercase() }) }, shape = pill)
                    }
                }
                AppField(c.annualRevenue?.toString() ?: "", { t -> c = c.copy(annualRevenue = t.filter { it.isDigit() }.take(15).toLongOrNull()) }, "Annual revenue (INR)",
                    keyboard = KeyboardOptions(keyboardType = KeyboardType.Number))
                AppField(c.employees?.toString() ?: "", { t -> c = c.copy(employees = t.filter { it.isDigit() }.take(7).toIntOrNull()) }, "Number of employees",
                    keyboard = KeyboardOptions(keyboardType = KeyboardType.Number))
                AppField(c.website, { c = c.copy(website = it) }, "Website", keyboard = KeyboardOptions(keyboardType = KeyboardType.Uri))
                AppField(c.city, { c = c.copy(city = it) }, "City",
                    keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Characters))
                AppField(c.pincode, { c = c.copy(pincode = it.filter { ch -> ch.isDigit() }.take(6)) }, "PIN code",
                    keyboard = KeyboardOptions(keyboardType = KeyboardType.Number))
                LocationEditor(c.lat, c.lng) { la, ln -> c = c.copy(lat = la, lng = ln) }
                Text("What they use today", style = MaterialTheme.typography.labelMedium, color = x.muted)
                AppField(c.compCameras, { c = c.copy(compCameras = it) }, "Competitor – Cameras")
                AppField(c.compTelecom, { c = c.copy(compTelecom = it) }, "Competitor – Telecom")
                AppField(c.compAccess, { c = c.copy(compAccess = it) }, "Competitor – Access control")
                if (c.crmAccountNo.isBlank()) {
                    val missing = rawDataMissing(c, if (isNew) emptyList() else state.contactsFor(c.id))
                    Text(
                        when {
                            c.rawDataStatus.isNotBlank() -> "CRM Raw Data: ${c.rawDataStatus}${if (c.rawDataNo.isNotBlank()) " (${c.rawDataNo})" else ""}"
                            missing.isEmpty() -> "Ready for CRM Raw Data"
                            else -> "For CRM Raw Data, still needed: " + missing.joinToString(", ")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (missing.isEmpty() || c.rawDataStatus.isNotBlank()) MaterialTheme.colorScheme.primary else x.muted,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = c.name.isNotBlank(),
                onClick = {
                    val toSave = c
                    val creating = isNew
                    onClose()
                    state.task {
                        state.api.saveCompany(toSave, creating)
                        val list = state.api.companies()
                        state.companies.clear(); state.companies.addAll(list)
                    }
                },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } },
    )
}


// ---------------- Daily report: what happened at each visit ----------------


@Composable
fun ReportScreen(state: AppState) {
    val context = LocalContext.current
    val x = LocalExtra.current
    // Speech to text for a visit's feedback: the phone's own voice typing, added to what is already there.
    var speakingFor by remember { mutableStateOf(-1) }
    val speech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val said = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.trim().orEmpty()
        val i = speakingFor
        speakingFor = -1
        if (said.isNotEmpty() && i in state.visits.indices) {
            val v = state.visits[i]
            val text = said.replaceFirstChar { it.uppercase() }
            state.visits[i] = v.copy(feedback = if (v.feedback.isBlank()) text else v.feedback.trimEnd() + " " + text)
        }
    }
    fun speak(i: Int) {
        speakingFor = i
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
            .putExtra(RecognizerIntent.EXTRA_PROMPT, "Say what was discussed")
        try {
            speech.launch(intent)
        } catch (_: ActivityNotFoundException) {
            speakingFor = -1
            state.toast("Voice typing isn't available on this phone")
        }
    }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            InnerBar("Today's Report", state.date.format(dayFormat), onBack = { state.screen = Screen.Plan })
        },
        bottomBar = {
            Button(
                onClick = { state.openReportReview() },
                enabled = state.visits.isNotEmpty(),
                shape = pill,
                modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(16.dp).height(56.dp),
            ) {
                Text("Review report", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, null)
            }
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            Busy(state)
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = x.primarySoft,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "All visits start as Held. Change only the ones that didn't happen, tap the mic to speak each note, then save.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { state.markAllHeld() }, shape = pill) {
                                    Icon(Icons.Filled.DoneAll, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("All held")
                                }
                                Button(onClick = { state.saveReportNow() }, enabled = !state.busy, shape = pill) {
                                    Icon(Icons.Filled.Check, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Save report")
                                }
                            }
                        }
                    }
                }
                itemsIndexed(state.visits, key = { _, v -> v.companyId ?: v.companyName }) { i, v ->
                    ReportCard(
                        index = i,
                        visit = v,
                        people = state.contactsFor(v.companyId),
                        accountNo = state.accountNo(v.companyId),
                        onChange = { if (i < state.visits.size) state.visits[i] = it },
                        onEmail = { state.emailVisit(v) },
                        onSpeak = { speak(i) },
                        extra = { ReportExtras(state, i, v) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ReportCard(
    index: Int,
    visit: Visit,
    people: List<Contact>,
    accountNo: String,
    onChange: (Visit) -> Unit,
    onEmail: () -> Unit,
    onSpeak: () -> Unit,
    extra: @Composable () -> Unit = {},
) {
    val x = LocalExtra.current
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, x.border),
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NumberBadge(index + 1)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(visit.companyName, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    val sub = listOf(
                        visit.customerType,
                        visit.visitStage.takeIf { it.isNotBlank() },
                    ).filterNotNull().joinToString(" · ")
                    if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.labelSmall, color = x.muted)
                }
                OutlinedButton(onClick = onEmail, shape = pill, contentPadding = PaddingValues(horizontal = 12.dp)) {
                    Icon(Icons.Filled.Email, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Email")
                }
            }
            SectionLabel("Visit status")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                VISIT_STATUSES.forEach { st ->
                    FilterChip(
                        selected = visit.status == st,
                        onClick = { onChange(visit.copy(status = st)) },
                        label = { Text(st) },
                        shape = pill,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = if (st == "Held") MaterialTheme.colorScheme.primary else x.sunset,
                            selectedLabelColor = Color.White,
                        ),
                    )
                }
            }
            SectionLabel("Type of visit / stage")
            StageChips(visit.visitStage) { onChange(visit.copy(visitStage = it)) }
            SectionLabel("Contact details")
            if (people.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                people.forEach { p ->
                    FilterChip(
                        selected = visit.contactName.equals(p.name, ignoreCase = true),
                        onClick = {
                            onChange(visit.copy(
                                contactName = p.name,
                                designation = p.designation.ifBlank { visit.designation },
                                contactPhone = p.phone.ifBlank { visit.contactPhone },
                                contactEmail = p.email.ifBlank { visit.contactEmail },
                                department = p.department,
                            ))
                        },
                        label = { Text(p.label()) },
                        leadingIcon = { Icon(Icons.Filled.Person, null, Modifier.size(16.dp)) },
                        shape = pill,
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = x.primarySoft),
                    )
                }
            }
            AppField(visit.contactName, { onChange(visit.copy(contactName = it)) }, "Contact person name", leading = Icons.Filled.Person)
            ChoiceField(visit.department, { onChange(visit.copy(department = it)) }, "Department", CONTACT_DEPARTMENTS)
            ChoiceField(visit.designation, { onChange(visit.copy(designation = it)) }, "Designation", CONTACT_TITLES)
            AppField(
                visit.contactPhone, { onChange(visit.copy(contactPhone = it)) }, "Contact no",
                leading = Icons.Filled.Call, keyboard = KeyboardOptions(keyboardType = KeyboardType.Phone),
            )
            AppField(
                visit.contactEmail, { onChange(visit.copy(contactEmail = it)) }, "Email ID",
                leading = Icons.Filled.Email, keyboard = KeyboardOptions(keyboardType = KeyboardType.Email),
            )
            AppField(visit.consultant, { onChange(visit.copy(consultant = it)) }, "Consultant / project name")
            SectionLabel("Feedback")
            AppField(
                visit.feedback, { onChange(visit.copy(feedback = it)) }, "What was discussed",
                modifier = Modifier.fillMaxWidth().heightIn(min = 110.dp),
                keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                singleLine = false,
                trailing = {
                    IconButton(onClick = onSpeak) { Icon(Icons.Filled.Mic, "Speak the feedback", tint = MaterialTheme.colorScheme.primary) }
                },
            )
            extra()
        }
    }
}

// ---------------- History: past plans and reports ----------------

private val historyDay = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.ENGLISH)

@Composable
fun HistoryScreen(state: AppState) {
    val x = LocalExtra.current
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { InnerBar("History", "Past plans and reports", onBack = { state.screen = Screen.Plan }) },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            Busy(state)
            if (state.history.isEmpty() && !state.busy) EmptyState("No saved days yet", "Plans and reports you save will show up here.")
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(state.history, key = { it.first.toString() }) { (day, rows) ->
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, x.border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            val today = LocalDate.now()
                            val sync = rows.map { r -> Assistant.syncState(r, state.companies.firstOrNull { it.id == r.companyId }?.crmAccountNo ?: "", today) }
                            val tracked = sync.count { it.isNotBlank() }
                            val inCrm = sync.count { it == "In CRM" }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(day.format(historyDay), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                if (tracked > 0) {
                                    StatusTag("$inCrm/$tracked in CRM", if (inCrm == tracked) MaterialTheme.colorScheme.primary else x.sunset)
                                    Spacer(Modifier.width(8.dp))
                                }
                                Text("${rows.size} visit${if (rows.size == 1) "" else "s"}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            }
                            rows.forEachIndexed { i, r ->
                                val missed = r.status in NOT_HELD
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "• ${r.companyName}" + (if (missed) " (${r.status})" else "") + (if (r.feedback.isNotBlank()) " – ${r.feedback}" else ""),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (missed) x.muted else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    if (sync[i].isNotBlank()) {
                                        Spacer(Modifier.width(6.dp))
                                        StatusTag(sync[i], syncColor(sync[i]))
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { state.showHistory(day, report = false) }, shape = pill) { Text("Plan") }
                                OutlinedButton(onClick = { state.showHistory(day, report = true) }, shape = pill) { Text("Report") }
                                Spacer(Modifier.weight(1f))
                                TextButton(onClick = { state.editDay(day) }) { Text("Edit") }
                            }
                        }
                    }
                }
            }
        }
    }

    state.historyText?.let { (title, text) ->
        AlertDialog(
            onDismissRequest = { state.historyText = null },
            confirmButton = { TextButton(onClick = { state.shareText(text) }) { Text("Send on WhatsApp") } },
            dismissButton = {
                Row {
                    TextButton(onClick = { state.copy(text) }) { Text("Copy") }
                    TextButton(onClick = { state.historyText = null }) { Text("Close") }
                }
            },
            title = { Text(title) },
            text = {
                Box(
                    Modifier.heightIn(max = 480.dp).clip(MaterialTheme.shapes.small)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .verticalScroll(rememberScrollState()).padding(12.dp)
                ) {
                    Text(text, style = MaterialTheme.typography.bodySmall)
                }
            },
        )
    }
}

// ---------------- Review: edit the final message and send ----------------

@Composable
fun ReviewScreen(state: AppState) {
    val x = LocalExtra.current
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            InnerBar(
                if (state.reviewingReport) "Final report" else "Final plan",
                "Edit anything, then send",
                onBack = { state.screen = if (state.reviewingReport) Screen.Report else Screen.Details },
            ) {
                IconButton(onClick = {
                    state.finalText = if (state.reviewingReport) state.eveningText() else state.reportText()
                }) { Icon(Icons.Filled.Refresh, "Reset to generated text") }
                IconButton(onClick = { state.copy(state.finalText) }) { Icon(Icons.Filled.ContentCopy, "Copy") }
            }
        },
        bottomBar = {
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = { state.saveOnly() },
                    enabled = !state.busy,
                    shape = pill,
                    modifier = Modifier.height(56.dp),
                ) { Text("Save only") }
                Button(
                    onClick = { state.saveAndShare() },
                    enabled = !state.busy && state.finalText.isNotBlank(),
                    shape = pill,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1FA855)),
                    modifier = Modifier.weight(1f).height(56.dp),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Save & send", style = MaterialTheme.typography.titleMedium)
                }
            }
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            Busy(state)
            if (!state.reviewingReport && state.daySaved > 0 && state.savedCount == 0) Text(
                "${state.date.format(dayFormat)} already has a saved plan (${state.daySaved} visit${if (state.daySaved == 1) "" else "s"}). Saving replaces it.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            OutlinedTextField(
                value = state.finalText,
                onValueChange = { state.finalText = it },
                textStyle = MaterialTheme.typography.bodyMedium,
                shape = MaterialTheme.shapes.large,
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedBorderColor = x.border,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                ),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
    }
}

// ---------------- Tabs: Plan / Companies / Contacts ----------------

@Composable
fun TabsShell(state: AppState) {
    val x = LocalExtra.current
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                listOf(
                    Triple(Screen.Plan, "Plan", Icons.Filled.EventNote),
                    Triple(Screen.Companies, "Companies", Icons.Filled.Business),
                    Triple(Screen.Contacts, "Contacts", Icons.Filled.Contacts),
                    Triple(Screen.Templates, "Templates", Icons.Filled.Email),
                    Triple(Screen.Assistant, "Assistant", Icons.Filled.AutoAwesome),
                ).forEach { (screen, label, icon) ->
                    val count = if (screen == Screen.Assistant) state.todos().size else 0
                    NavigationBarItem(
                        selected = state.screen == screen,
                        onClick = { state.screen = screen },
                        icon = {
                            if (count > 0) BadgedBox(badge = { Badge { Text("$count") } }) { Icon(icon, null) }
                            else Icon(icon, null)
                        },
                        label = { Text(label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = x.primarySoft,
                        ),
                    )
                }
            }
        },
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (state.screen) {
                Screen.Companies -> CompaniesScreen(state)
                Screen.Contacts -> ContactsScreen(state)
                Screen.Templates -> TemplatesScreen(state)
                Screen.Assistant -> AssistantScreen(state)
                else -> PlanScreen(state)
            }
        }
    }
}

// ---------------- Assistant ----------------

@Composable
fun AssistantScreen(state: AppState) {
    val x = LocalExtra.current
    val todos = state.todos()
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            InnerBar("CRM assistant", "${todos.size} to-do${if (todos.size == 1) "" else "s"}", onBack = null) {
                IconButton(onClick = { state.reloadAssistant() }) { Icon(Icons.Filled.Refresh, "Refresh") }
            }
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            Busy(state)
            Text(
                "Claude works through this list in your Chrome every evening while your PC is on.",
                style = MaterialTheme.typography.bodySmall, color = x.muted,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            Button(
                onClick = { state.syncNow() },
                enabled = todos.isNotEmpty(),
                shape = pill,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            ) { Text("Sync CRM now") }
            if (todos.isEmpty() && state.rowsLoaded && !state.busy) EmptyState("All done", "Nothing waiting in the CRM.")
            if (state.syncUrl != null) {
                AlertDialog(
                    onDismissRequest = { state.syncUrl = null },
                    confirmButton = { TextButton(onClick = { state.openSyncChat() }) { Text("Open CRM chat") } },
                    dismissButton = { TextButton(onClick = { state.syncUrl = null }) { Text("Close") } },
                    title = { Text("Sync CRM now") },
                    text = {
                        Text(
                            "1. Copied \"Sync CRM now\".\n" +
                                "2. Open your CRM chat in Claude, paste it in the message box and press Send.\n" +
                                "3. Claude adds the data in your Chrome. Keep the PC and Chrome on."
                        )
                    },
                )
            }
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Raj's own promises from visit reports: kept apart from the CRM to-dos, their count and notifications.
                val next = if (state.rowsLoaded) openNextActions(state.allRows, LocalDate.now()) else emptyList()
                if (next.isNotEmpty()) {
                    item(key = "h-next") { SectionLabel("Next actions (${next.size})") }
                    items(next, key = { "n-" + it.row.id.ifBlank { it.row.companyName + it.row.date } }) { NextActionCard(state, it) }
                    item(key = "h-crm") { Column(Modifier.padding(top = 8.dp)) { SectionLabel("CRM to-dos") } }
                }
                TodoKind.entries.forEach { kind ->
                    val list = todos.filter { it.kind == kind }
                    if (list.isEmpty()) return@forEach
                    item(key = "h-$kind") { SectionLabel("${kind.title} (${list.size})") }
                    items(list, key = { it.key }) { t ->
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, if (t.late) MaterialTheme.colorScheme.error else x.border),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(t.company, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                    if (t.late) {
                                        Spacer(Modifier.width(6.dp))
                                        StatusTag("Over $RAW_DATA_LATE_DAYS days", MaterialTheme.colorScheme.error, solid = true)
                                    }
                                }
                                Text(t.detail, style = MaterialTheme.typography.bodySmall, color = x.muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------- Contacts ----------------

private val CONTACT_FILTERS = listOf("All", "Raw Data to create", "Over 3 days")

@Composable
fun ContactsScreen(state: AppState) {
    val x = LocalExtra.current
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<Contact?>(null) }
    var isNew by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Contact?>(null) }
    var filter by remember { mutableStateOf("All") }
    // Contacts whose company has no A/C ID and whose Raw Data isn't filed yet, newest first.
    val queue = rawDataQueue(state.companies, state.contacts, LocalDate.now())
    val waiting = queue.associateBy { it.contact.id }
    val noCompany = contactsWithoutCompany(state.contacts, state.companies)
    fun inFilter(f: String) = if (f == "All") state.contacts
        else queue.filter { f != "Over 3 days" || it.late }.map { it.contact } + (if (f == "Raw Data to create") noCompany else emptyList())
    val q = query.trim()
    val filtered = inFilter(filter).filter {
        q.isEmpty() || it.name.contains(q, true) || it.designation.contains(q, true) || it.department.contains(q, true) ||
            state.companyName(it.companyId).contains(q, true) || it.phone.contains(q)
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            InnerBar("Contacts", "${state.contacts.size} people", onBack = null) {
                TextButton(onClick = { state.go(Screen.Integrators) }) {
                    Icon(Icons.Filled.Handshake, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("System integrators")
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { isNew = true; editing = Contact("", null, "", "", "") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                shape = CircleShape,
            ) { Icon(Icons.Filled.Add, "Add contact") }
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            Busy(state)
            AppField(
                query, { query = it }, "Search name, company, phone", leading = Icons.Filled.Search,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            )
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CONTACT_FILTERS.forEach { f ->
                    FilterChip(selected = filter == f, onClick = { filter = f }, label = { Text("$f · ${inFilter(f).size}") }, shape = pill)
                }
            }
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (state.contacts.isEmpty() && !state.busy) item {
                    EmptyState("No contacts yet", "Tap + to add a contact to one of your companies.")
                }
                items(filtered, key = { it.id }) { c ->
                    Surface(
                        onClick = { isNew = false; editing = c },
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, x.border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(Modifier.padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Initials(c.name)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(c.name, style = MaterialTheme.typography.titleSmall)
                                val role = listOf(c.department, c.designation).filter { it.isNotBlank() }.joinToString(" · ")
                                if (role.isNotBlank()) Text(role, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                val co = state.companyName(c.companyId)
                                if (co.isNotBlank()) Text(co, style = MaterialTheme.typography.bodySmall, color = x.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (co.isBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    StatusTag("Pick a company for Raw Data", MaterialTheme.colorScheme.error, solid = false)
                                }
                                waiting[c.id]?.let { w ->
                                    Spacer(Modifier.height(4.dp))
                                    StatusTag(
                                        "Raw Data to create" + (w.days?.let { " · ${daysText(it)}" } ?: ""),
                                        if (w.late) MaterialTheme.colorScheme.error else x.sunset, solid = w.late,
                                    )
                                }
                            }
                            if (c.email.isNotBlank()) IconButton(onClick = { state.emailContact(c) }) {
                                Icon(Icons.Filled.Email, "Email", tint = MaterialTheme.colorScheme.primary)
                            }
                            if (c.phone.isNotBlank()) {
                                IconButton(onClick = {
                                    context.startActivity(android.content.Intent(android.content.Intent.ACTION_DIAL, android.net.Uri.parse("tel:${c.phone}")))
                                }) { Icon(Icons.Filled.Call, "Call", tint = MaterialTheme.colorScheme.primary) }
                                IconButton(onClick = {
                                    val digits = c.phone.filter { it.isDigit() }
                                    try {
                                        context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://wa.me/$digits")))
                                    } catch (_: Exception) { }
                                }) { Icon(Icons.AutoMirrored.Filled.Chat, "WhatsApp", tint = Color(0xFF1FA855)) }
                            }
                        }
                    }
                }
            }
        }
    }

    editing?.let { start ->
        ContactDialog(state, start, isNew, onClose = { editing = null }, onDelete = { deleting = it; editing = null })
    }

    deleting?.let { c ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete ${c.name}?") },
            confirmButton = {
                TextButton(onClick = {
                    deleting = null
                    state.task {
                        state.api.deleteContact(c.id)
                        state.contacts.removeAll { it.id == c.id }
                    }
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } },
        )
    }
}

@Composable
internal fun ContactDialog(state: AppState, start: Contact, isNew: Boolean, onClose: () -> Unit, onDelete: ((Contact) -> Unit)? = null) {
    val x = LocalExtra.current
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var c by remember(start) { mutableStateOf(start) }
    // "Open" on a duplicate switches the form to editing that contact.
    var creating by remember(start) { mutableStateOf(isNew) }
    var picking by remember(start) { mutableStateOf(false) }
    // A company typed in that isn't in the app yet; it is added on Save.
    var newCompany by remember(start) { mutableStateOf<String?>(null) }
    // The website on a scanned card, kept for a new company added on Save.
    var cardWebsite by remember(start) { mutableStateOf("") }
    var scanMenu by remember { mutableStateOf(false) }
    var scanning by remember { mutableStateOf(false) }
    var cardFile by remember { mutableStateOf<java.io.File?>(null) }

    fun fill(p: PhoneContact) {
        val (filled, co) = fillFromPhone(c, p, state.companies)
        // While a new company is being typed, the phone's company doesn't replace it.
        c = if (newCompany != null) filled.copy(companyId = null) else filled
        if (newCompany == null && co.isNotBlank()) newCompany = co
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val uri = res.data?.data ?: return@rememberLauncherForActivityResult
        val picked = try { PhoneContacts.read(context, uri) } catch (e: Exception) { null }
        if (picked == null) { state.toast("Couldn't read that contact"); return@rememberLauncherForActivityResult }
        fill(picked)
    }
    // Business card: the photo is read on the phone and deleted; it is never uploaded.
    fun readCard(uri: android.net.Uri, temp: java.io.File?) {
        scanning = true
        scope.launch {
            try {
                val text = CardScan.readText(context, uri)
                val card = parseCard(text)
                if (card.name.isBlank() && card.phones.isEmpty() && card.emails.isEmpty()) state.toast("Couldn't read the card. Try a sharper photo.")
                else {
                    val hadNewCompany = newCompany != null
                    fill(card.toPhoneContact())
                    if (!hadNewCompany && newCompany != null) cardWebsite = card.website
                }
            } catch (e: Exception) {
                state.toast("Couldn't read the card")
            } finally {
                temp?.delete()
                scanning = false
            }
        }
    }
    val cardCamera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val f = cardFile
        cardFile = null
        if (ok && f != null && f.length() > 0) readCard(android.net.Uri.fromFile(f), f) else f?.delete()
    }
    val cardGallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> if (uri != null) readCard(uri, null) }

    val typedCo = newCompany?.trim().orEmpty()
    val noCompany = if (newCompany == null) c.companyId == null else typedCo.isEmpty()
    val effectiveCompanyId = if (newCompany != null) companyByName(state.companies, typedCo)?.id else c.companyId
    val dups = findDuplicateContacts(c.copy(companyId = effectiveCompanyId), state.contacts, state.companies)
    val lookAlike = if (typedCo.isNotEmpty() && companyByName(state.companies, typedCo) == null) similarCompanies(typedCo, state.companies).take(3) else emptyList()
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(if (creating) "Add contact" else "Edit contact") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (creating) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                try { importer.launch(PhoneContacts.pickIntent()) } catch (e: ActivityNotFoundException) { state.toast("No contacts app on this phone") }
                            },
                            shape = MaterialTheme.shapes.small,
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Filled.Contacts, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Import from phone", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Box(Modifier.weight(1f)) {
                            OutlinedButton(
                                onClick = { scanMenu = true },
                                enabled = !scanning,
                                shape = MaterialTheme.shapes.small,
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Filled.CameraAlt, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (scanning) "Reading…" else "Scan card", maxLines = 1)
                            }
                            androidx.compose.material3.DropdownMenu(expanded = scanMenu, onDismissRequest = { scanMenu = false }) {
                                DropdownMenuItem(text = { Text("Take photo") }, onClick = {
                                    scanMenu = false
                                    val (f, uri) = Photos.cameraFile(context, "card")
                                    cardFile = f
                                    try { cardCamera.launch(uri) } catch (e: Exception) { f.delete(); cardFile = null; state.toast("No camera app on this phone") }
                                })
                                DropdownMenuItem(text = { Text("From gallery") }, onClick = {
                                    scanMenu = false
                                    try { cardGallery.launch("image/*") } catch (e: Exception) { state.toast("No gallery app on this phone") }
                                })
                            }
                        }
                    }
                }
                if (dups.isNotEmpty()) Surface(
                    shape = MaterialTheme.shapes.small,
                    color = x.sun.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, x.sunset.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(start = 10.dp, top = 6.dp, bottom = 6.dp)) {
                        Text("Possible duplicate", style = MaterialTheme.typography.labelLarge, color = x.sunset)
                        dups.take(4).forEach { d ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(duplicateText(d, state.companyName(d.contact.companyId)), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                TextButton(onClick = { c = d.contact; creating = false; newCompany = null; cardWebsite = "" }) { Text("Open") }
                            }
                        }
                    }
                }
                AppField(c.name, { c = c.copy(name = it) }, "Name")
                ChoiceField(c.department, { c = c.copy(department = it) }, "Department", CONTACT_DEPARTMENTS)
                ChoiceField(c.designation, { c = c.copy(designation = it) }, "Designation", CONTACT_TITLES)
                OutlinedButton(
                    onClick = { picking = true },
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, x.border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Filled.Business, null)
                    Spacer(Modifier.width(8.dp))
                    val label = if (newCompany != null) "New company" else state.companyName(c.companyId).ifBlank { "Choose company" }
                    Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (newCompany != null) {
                    AppField(newCompany.orEmpty(), { newCompany = it }, "New company name",
                        keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Characters))
                    if (typedCo.isNotEmpty() && companyByName(state.companies, typedCo) != null)
                        Text("$typedCo is already in your list, so the contact goes there.", style = MaterialTheme.typography.bodySmall, color = x.muted)
                    LookAlike(lookAlike) { co -> c = c.copy(companyId = co.id); newCompany = null; cardWebsite = "" }
                }
                if (noCompany) Text("Pick or add a company so Raw Data can be created for this contact.", style = MaterialTheme.typography.bodySmall, color = x.muted)
                AppField(c.phone, { c = c.copy(phone = it) }, "Phone", keyboard = KeyboardOptions(keyboardType = KeyboardType.Phone))
                AppField(c.email, { c = c.copy(email = it.trim()) }, "Company email", keyboard = KeyboardOptions(keyboardType = KeyboardType.Email))
                emailProblem(c.email)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                if (!creating && onDelete != null) TextButton(onClick = { onDelete(c) }) {
                    Text("Delete contact", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = c.name.isNotBlank() && emailProblem(c.email) == null && !(creating && noCompany),
                onClick = {
                    var toSave = c
                    val isCreate = creating
                    val coName = typedCo
                    val website = cardWebsite
                    onClose()
                    state.task {
                        var co = state.companies.firstOrNull { it.id == toSave.companyId }
                        var added = false
                        if (coName.isNotEmpty()) {
                            co = companyByName(state.companies, coName)
                            if (co == null) {
                                val id = state.api.addCompany(coName)
                                if (website.isNotBlank()) state.api.setWebsite(id, website)
                                val list = state.api.companies()
                                state.companies.clear(); state.companies.addAll(list)
                                co = state.companies.firstOrNull { it.id == id } ?: Company(id, coName)
                                added = true
                            }
                            toSave = toSave.copy(companyId = co.id)
                        }
                        state.api.saveContact(toSave, isCreate)
                        val people = state.api.contacts()
                        state.contacts.clear(); state.contacts.addAll(people)
                        if (isCreate && co != null && co.crmAccountNo.isBlank()) {
                            val extra = if (added) " with new company ${co.name}" else ""
                            state.toast("${toSave.name.trim()} added$extra. Raw Data is now on the list for ${co.name}.")
                        }
                    }
                },
            ) { Text(if (dups.isNotEmpty()) "Save anyway" else "Save") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } },
    )
    if (picking) CompanyPicker(
        state,
        onPick = { c = c.copy(companyId = it.id); newCompany = null; cardWebsite = ""; picking = false },
        onDismiss = { picking = false },
        onNew = { name -> c = c.copy(companyId = null); newCompany = name; picking = false },
    )
}

/** "Looks like: X, Y" under a new company name, with a Use button for each when [onUse] is given. */
@Composable
internal fun LookAlike(list: List<Company>, onUse: ((Company) -> Unit)? = null) {
    if (list.isEmpty()) return
    val x = LocalExtra.current
    Column {
        Text("Looks like: " + list.joinToString(", ") { it.name }, style = MaterialTheme.typography.bodySmall, color = x.sunset)
        if (onUse != null) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            list.forEach { co ->
                TextButton(onClick = { onUse(co) }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                    Text("Use ${co.name}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

// ---------------- Email templates ----------------

@Composable
fun TemplatesScreen(state: AppState) {
    val x = LocalExtra.current
    var editing by remember { mutableStateOf<EmailTemplate?>(null) }
    var isNew by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<EmailTemplate?>(null) }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { InnerBar("Email templates", "${state.templates.size} saved", onBack = null) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { isNew = true; editing = EmailTemplate("", "") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                shape = CircleShape,
            ) { Icon(Icons.Filled.Add, "Add template") }
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            Busy(state)
            Text(
                "Write a template once, e.g. Introduction or Follow-up. After a visit, tap Email on the day report or on a contact, pick a template, and Gmail opens with it filled in.",
                style = MaterialTheme.typography.bodySmall, color = x.muted,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (state.templates.isEmpty() && !state.busy) item {
                    EmptyState("No templates yet", "Tap + to write your first one.")
                }
                items(state.templates, key = { it.id }) { t ->
                    Surface(
                        onClick = { isNew = false; editing = t },
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, x.border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Text(t.name, style = MaterialTheme.typography.titleSmall)
                            if (t.subject.isNotBlank()) Text(t.subject, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(t.body, style = MaterialTheme.typography.bodySmall, color = x.muted, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }

    editing?.let { start ->
        var t by remember(start) { mutableStateOf(start) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(if (isNew) "Add template" else "Edit template") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AppField(t.name, { t = t.copy(name = it) }, "Template name, e.g. Introduction")
                    AppField(t.subject, { t = t.copy(subject = it) }, "Subject", keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
                    AppField(
                        t.body, { t = t.copy(body = it) }, "Message",
                        modifier = Modifier.fillMaxWidth().heightIn(min = 200.dp),
                        keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        singleLine = false,
                    )
                    Text(
                        "Blanks filled in for you: ${EmailTemplates.PLACEHOLDERS.joinToString(" ")}. Your Gmail signature is added by Gmail.",
                        style = MaterialTheme.typography.bodySmall, color = x.muted,
                    )
                    if (!isNew) TextButton(onClick = { deleting = start; editing = null }) {
                        Text("Delete template", color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = t.name.isNotBlank(),
                    onClick = {
                        val toSave = t
                        val creating = isNew
                        editing = null
                        state.task {
                            state.api.saveTemplate(toSave, creating)
                            val list = state.api.templates()
                            state.templates.clear(); state.templates.addAll(list)
                        }
                    },
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancel") } },
        )
    }

    deleting?.let { t ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete the ${t.name} template?") },
            confirmButton = {
                TextButton(onClick = {
                    deleting = null
                    state.task {
                        state.api.deleteTemplate(t.id)
                        state.templates.removeAll { it.id == t.id }
                    }
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } },
        )
    }
}

/** Pick a template, check the filled-in email, then open Gmail to send it. */
@Composable
fun EmailDialog(state: AppState, draft: EmailDraft) {
    val x = LocalExtra.current
    var picked by remember(draft) { mutableStateOf<String?>(null) }
    var to by remember(draft) { mutableStateOf(draft.to) }
    var subject by remember(draft) { mutableStateOf("") }
    var body by remember(draft) { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { state.emailDraft = null },
        title = { Text("Email ${draft.ctx.company.ifBlank { draft.ctx.name }}", maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (state.templates.isEmpty()) {
                    Text("No templates yet. Add one on the Templates tab.", color = x.muted)
                    return@Column
                }
                SectionLabel("Template")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.templates.forEach { t ->
                        FilterChip(
                            selected = picked == t.id,
                            onClick = {
                                picked = t.id
                                subject = EmailTemplates.fill(t.subject, draft.ctx)
                                body = EmailTemplates.fill(t.body, draft.ctx)
                            },
                            label = { Text(t.name) },
                            shape = pill,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = Color.White,
                            ),
                        )
                    }
                }
                AppField(to, { to = it.trim() }, "To", leading = Icons.Filled.Email, keyboard = KeyboardOptions(keyboardType = KeyboardType.Email))
                if (to.isBlank()) Text("No email for this contact yet. Type it here.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                if (picked != null) {
                    AppField(subject, { subject = it }, "Subject", keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
                    AppField(
                        body, { body = it }, "Message",
                        modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp),
                        keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        singleLine = false,
                    )
                    Text("Check it, then press Send in Gmail.", style = MaterialTheme.typography.bodySmall, color = x.muted)
                }
            }
        },
        confirmButton = {
            if (state.templates.isEmpty()) TextButton(onClick = { state.emailDraft = null; state.screen = Screen.Templates }) { Text("Add template") }
            else TextButton(enabled = picked != null && to.isNotBlank(), onClick = { state.openGmail(to, subject, body) }) { Text("Open Gmail") }
        },
        dismissButton = { TextButton(onClick = { state.emailDraft = null }) { Text("Cancel") } },
    )
}

@Composable
internal fun CompanyPicker(state: AppState, onPick: (Company) -> Unit, onDismiss: () -> Unit, onNew: ((String) -> Unit)? = null, initial: String = "") {
    var query by remember { mutableStateOf(initial) }
    // No name contains the text: show look-alikes instead (e.g. "Acme Pvt Ltd" finds "Acme Private Limited").
    val list = state.companies.filter { it.name.contains(query.trim(), true) }.ifEmpty { similarCompanies(query, state.companies) }
    val canAdd = onNew != null && query.isNotBlank() && companyByName(state.companies, query) == null
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choose company") },
        text = {
            Column {
                AppField(query, { query = it }, "Search", leading = Icons.Filled.Search)
                Spacer(Modifier.height(8.dp))
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    if (canAdd) item {
                        Text(
                            "+ Add \"${query.trim()}\" as a new company",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.fillMaxWidth().clickable { onNew!!(query.trim()) }.padding(vertical = 10.dp),
                        )
                    }
                    if (onNew != null && query.isBlank()) item {
                        Text(
                            "Not in your list? Type its name to add it.",
                            style = MaterialTheme.typography.bodySmall,
                            color = LocalExtra.current.muted,
                            modifier = Modifier.padding(vertical = 6.dp),
                        )
                    }
                    items(list, key = { it.id }) { co ->
                        Text(
                            co.name,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.fillMaxWidth().clickable { onPick(co) }.padding(vertical = 10.dp),
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
