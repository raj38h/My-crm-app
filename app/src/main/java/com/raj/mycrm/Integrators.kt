package com.raj.mycrm

import org.json.JSONObject
import java.time.LocalDate

// System integrators (SIs): Raj's partner list, kept apart from customer companies and contacts.
// Nothing here goes to the CRM, Raw Data, events, the Excel exports or the Assistant. (web: si.ts)

val SI_STATUSES = listOf("New", "Contacted", "Met", "Working together", "Not interested")
val SI_LOG_KINDS = listOf("Meeting", "Call", "Email", "WhatsApp", "Other")

/** One SI contact person. Dates are yyyy-mm-dd, blank when not set. */
data class Integrator(
    val id: String = "",
    val company: String = "",
    val contactName: String = "",
    val designation: String = "",
    val phone: String = "",
    val email: String = "",
    val city: String = "",
    val focus: String = "",
    val status: String = "New",
    val nextFollowUp: String = "",
    val notes: String = "",
) {
    fun toJson(): JSONObject = JSONObject()
        .put("company", company.trim())
        .put("contact_name", contactName.trim())
        .put("designation", designation.trim())
        .put("phone", phone.trim())
        .put("email", email.trim().lowercase())
        .put("city", city.trim())
        .put("focus", focus.trim())
        .put("status", status)
        .put("next_follow_up", nextFollowUp.ifBlank { null } ?: JSONObject.NULL)
        .put("notes", notes.trim())

    companion object {
        fun fromJson(o: JSONObject) = Integrator(
            id = o.str("id"),
            company = o.str("company"),
            contactName = o.str("contact_name"),
            designation = o.str("designation"),
            phone = o.str("phone"),
            email = o.str("email"),
            city = o.str("city"),
            focus = o.str("focus"),
            status = o.str("status").ifBlank { "New" },
            nextFollowUp = o.str("next_follow_up"),
            notes = o.str("notes"),
        )
    }
}

/** A meeting, call or mail with an SI. */
data class SiMeeting(
    val id: String = "",
    val siId: String = "",
    val metOn: String = LocalDate.now().toString(),
    val kind: String = "Meeting",
    val notes: String = "",
) {
    fun toJson(): JSONObject = JSONObject()
        .put("si_id", siId)
        .put("met_on", metOn.ifBlank { LocalDate.now().toString() })
        .put("kind", kind)
        .put("notes", notes.trim())

    companion object {
        fun fromJson(o: JSONObject) = SiMeeting(
            id = o.str("id"),
            siId = o.str("si_id"),
            metOn = o.str("met_on"),
            kind = o.str("kind").ifBlank { "Meeting" },
            notes = o.str("notes"),
        )
    }
}

/** An SI whose follow-up day has come, unless they said no. */
fun siFollowUpDue(i: Integrator, today: LocalDate): Boolean {
    if (i.nextFollowUp.isBlank() || i.status == "Not interested") return false
    val d = runCatching { LocalDate.parse(i.nextFollowUp) }.getOrNull() ?: return false
    return !d.isAfter(today)
}

/** Where an SI stands after logging a contact: a meeting means Met, any other contact means at least Contacted. */
fun siStatusAfterLog(status: String, kind: String): String = when {
    status == "Working together" || status == "Not interested" -> status
    kind == "Meeting" -> "Met"
    status == "New" -> "Contacted"
    else -> status
}

/** The SI matches a search across company, person, city, focus, phone and email. */
fun siMatches(i: Integrator, q: String): Boolean {
    val t = q.trim()
    if (t.isEmpty()) return true
    return listOf(i.company, i.contactName, i.designation, i.city, i.focus, i.phone, i.email).joinToString(" ").contains(t, ignoreCase = true)
}

private val EMAIL_RE = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")

/** A problem with the form, or "" when it can be saved. */
fun integratorProblem(i: Integrator): String = when {
    i.company.isBlank() -> "Add the SI company name"
    i.email.isNotBlank() && !EMAIL_RE.matches(i.email.trim()) -> "Check the email address"
    else -> ""
}
