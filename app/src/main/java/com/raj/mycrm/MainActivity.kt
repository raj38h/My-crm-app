package com.raj.mycrm

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class Screen { Login, Plan, Details, Review, Companies, Contacts }

/** All app state in one place, so the screens stay simple. */
class AppState(val api: SupabaseApi, private val scope: CoroutineScope, private val context: Context) {
    var screen by mutableStateOf(if (api.isSignedIn) Screen.Plan else Screen.Login)
    var busy by mutableStateOf(false)
    var date by mutableStateOf(LocalDate.now())
    val companies = mutableStateListOf<Company>()
    val visits = mutableStateListOf<Visit>() // selected visits, in report order
    val contacts = mutableStateListOf<Contact>()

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
        val people = try { api.contacts() } catch (e: ApiException) { emptyList() }
        contacts.clear(); contacts.addAll(people)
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
        }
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

    fun openReview() {
        finalText = reportText()
        screen = Screen.Review
    }

    /** Saves the plan, then opens WhatsApp with the (edited) report ready to send. */
    fun saveAndShare() = task {
        val text = finalText.ifBlank { reportText() }
        api.savePlan(date.toString(), visits.toList())
        val list = api.companies()
        companies.clear(); companies.addAll(list)
        shareToWhatsApp(text)
    }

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
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val api = SupabaseApi(applicationContext)
        setContent {
            VisitPlanTheme {
                Surface(color = MaterialTheme.colorScheme.background) { App(api) }
            }
        }
    }
}

@Composable
fun App(api: SupabaseApi) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val state = remember { AppState(api, scope, context.applicationContext) }
    LaunchedEffect(Unit) { state.checkUpdate() }
    val signedIn = state.screen != Screen.Login
    LaunchedEffect(signedIn) {
        if (signedIn) state.loadAll()
    }

    BackHandler(enabled = state.screen != Screen.Plan && state.screen != Screen.Login) {
        state.screen = if (state.screen == Screen.Review) Screen.Details else Screen.Plan
    }

    when (state.screen) {
        Screen.Login -> LoginScreen(state)
        Screen.Details -> DetailsScreen(state)
        Screen.Review -> ReviewScreen(state)
        Screen.Plan, Screen.Companies, Screen.Contacts -> TabsShell(state)
    }
}
