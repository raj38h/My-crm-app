package com.raj.mycrm

import org.json.JSONObject
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

data class Company(
    val id: String,
    val name: String,
    val customerType: String = "Existing",
    val contactName: String = "",
    val designation: String = "",
    val consultant: String = "",
    val crmAccountNo: String = "",
    val industry: String = "",
    val subIndustry: String = "",
    val annualRevenue: Long? = null,
    val employees: Int? = null,
    val cin: String = "",
    val gstin: String = "",
    val monthPlan: String = "",
    val sr: Int? = null,
    val website: String = "",
    val ownership: String = "",
    val city: String = "",
    val pincode: String = "",
    val rawDataStatus: String = "",
    val rawDataNo: String = "",
    /** Day the Raw Data was filed (local time); filled by the database when the status becomes Sent. */
    val rawDataSentAt: LocalDate? = null,
    /** Where the company is (WGS84), for the map; null when not set. */
    val lat: Double? = null,
    val lng: Double? = null,
    /** What the account uses today per product line (free text). Never in the exports or Raw Data. */
    val compCameras: String = "",
    val compTelecom: String = "",
    val compAccess: String = "",
) {
    val hasLocation get() = lat != null && lng != null
    val hasCompetitorInfo get() = compCameras.isNotBlank() || compTelecom.isNotBlank() || compAccess.isNotBlank()

    /** "Cameras: X · Telecom: Y" for the filled competitor fields. */
    fun competitorSummary(): String = listOf("Cameras" to compCameras, "Telecom" to compTelecom, "Access" to compAccess)
        .filter { it.second.isNotBlank() }.joinToString(" · ") { "${it.first}: ${it.second.trim()}" }

    companion object {
        fun fromJson(o: JSONObject) = Company(
            id = o.getString("id"),
            name = o.optString("name"),
            customerType = o.optString("customer_type", "Existing"),
            contactName = o.optString("contact_name"),
            designation = o.optString("designation"),
            consultant = o.optString("consultant"),
            crmAccountNo = if (o.isNull("crm_account_no")) "" else o.optString("crm_account_no"),
            industry = o.optString("industry"),
            subIndustry = o.optString("sub_industry"),
            annualRevenue = if (o.isNull("annual_revenue") || !o.has("annual_revenue")) null else o.optLong("annual_revenue"),
            employees = if (o.isNull("employees") || !o.has("employees")) null else o.optInt("employees"),
            cin = o.optString("cin"),
            gstin = o.optString("gstin"),
            monthPlan = o.optString("month_plan"),
            sr = if (o.isNull("sr") || !o.has("sr")) null else o.optInt("sr"),
            website = o.str("website"),
            ownership = o.str("ownership"),
            city = o.str("city"),
            pincode = o.str("pincode"),
            rawDataStatus = o.str("raw_data_status"),
            rawDataSentAt = localDay(o.str("raw_data_sent_at")),
            rawDataNo = o.str("raw_data_no"),
            lat = o.dbl("lat"),
            lng = o.dbl("lng"),
            compCameras = o.str("comp_cameras"),
            compTelecom = o.str("comp_telecom"),
            compAccess = o.str("comp_access"),
        )
    }
}

data class Visit(
    val companyId: String?,
    val companyName: String,
    val customerType: String = "Existing",
    val visitStage: String = "",
    val meetingTime: String = "",
    val contactName: String = "",
    val designation: String = "",
    val consultant: String = "",
    // Evening report
    val status: String = "",
    val feedback: String = "",
    val nextAction: String = "",
    val nextDate: String = "",
    val contactPhone: String = "",
    val contactEmail: String = "",
    val department: String = "",
    /** Set when the visit is in the CRM as an Event. */
    val crmEventId: String = "",
    /** Database row id; blank for a visit not saved yet. */
    val id: String = "",
    /** Check-in / check-out times (ISO) and whether the next action is done. Read only: PATCHed directly, never by a plan save. */
    val checkinAt: String = "",
    val checkoutAt: String = "",
    val nextDone: Boolean = false,
    /** The day of the visit (yyyy-mm-dd), when read from the database. */
    val planDate: String = "",
) {
    fun toJson(planDate: String, seq: Int): JSONObject = JSONObject().apply {
        put("plan_date", planDate)
        put("seq", seq)
        put("company_id", companyId ?: JSONObject.NULL)
        put("company_name", companyName)
        put("customer_type", customerType)
        put("visit_stage", visitStage)
        put("meeting_time", meetingTime)
        put("contact_name", contactName)
        put("designation", designation)
        put("consultant", consultant)
        put("status", status)
        put("feedback", feedback)
        put("next_action", nextAction)
        put("next_date", nextDate)
        put("contact_phone", contactPhone)
        put("contact_email", contactEmail)
        put("department", department)
        // crm_event_id is never sent: only the CRM run sets it, so a save from an old copy can't wipe it.
        // checkin_at, checkout_at and next_done are never sent either: they are PATCHed on their own.
    }

    companion object {
        fun fromCompany(c: Company) = Visit(
            companyId = c.id,
            companyName = c.name,
            customerType = c.customerType,
            contactName = c.contactName,
            designation = c.designation,
            consultant = c.consultant,
        )

        fun fromJson(o: JSONObject) = Visit(
            companyId = if (o.isNull("company_id")) null else o.getString("company_id"),
            companyName = o.optString("company_name"),
            customerType = o.optString("customer_type", "Existing"),
            visitStage = o.optString("visit_stage"),
            meetingTime = o.optString("meeting_time"),
            contactName = o.optString("contact_name"),
            designation = o.optString("designation"),
            consultant = o.optString("consultant"),
            status = o.str("status"),
            feedback = o.str("feedback"),
            nextAction = o.str("next_action"),
            nextDate = o.str("next_date"),
            contactPhone = o.str("contact_phone"),
            contactEmail = o.str("contact_email"),
            department = o.str("department"),
            crmEventId = o.str("crm_event_id"),
            id = o.str("id"),
            checkinAt = o.str("checkin_at"),
            checkoutAt = o.str("checkout_at"),
            nextDone = o.optBoolean("next_done", false),
            planDate = o.str("plan_date"),
        )
    }
}

/** Shown on chips: "Department · Name · Designation". */
fun Contact.label(): String = listOf(department, name, designation).filter { it.isNotBlank() }.joinToString(" · ")

/** Same as the CRM Event "Status" options Raj uses for visits. */
val VISIT_STATUSES = listOf("Held", "Not Held", "Rescheduled", "Cancelled")

/** Older reports said "Visited" / "Not Visited". */
fun crmStatus(s: String) = when (s) { "", "Visited" -> "Held"; "Not Visited" -> "Not Held"; else -> s }

/** Visits with these statuses did not happen, so they stay out of the sheets. */
val NOT_HELD = setOf("Not Held", "Not Visited", "Rescheduled", "Cancelled")

data class Contact(
    val id: String,
    val companyId: String?,
    val name: String,
    val designation: String,
    val phone: String,
    val email: String = "",
    val department: String = "",
    /** Vtiger contact id; "raw:<no>" once its Raw Data is sent; blank = not in the CRM yet. */
    val crmContactId: String = "",
    /** Day the contact was added to the app (local time); null when unknown. */
    val createdAt: LocalDate? = null,
) {
    companion object {
        fun fromJson(o: JSONObject) = Contact(
            id = o.getString("id"),
            companyId = if (o.isNull("company_id")) null else o.getString("company_id"),
            name = o.optString("name"),
            designation = o.optString("designation"),
            phone = o.optString("phone"),
            email = o.optString("email"),
            department = o.str("department"),
            crmContactId = o.str("vtiger_contact_id"),
            createdAt = localDay(o.str("created_at")),
        )
    }
}

/** Same options, same order, as "Activity Types" on CRM Events, so each visit maps 1:1. */
val VISIT_STAGES = listOf(
    "SEGMENT PRESENTATION/CUST. REQ.",
    "MATRIX ADVANTAGE PRESENTATION",
    "FOLLOWUP",
    "SALES PRESENTATION",
    "POC WITH END CUSTOMER",
    "SOLUTION PRESENTATION",
    "PRODUCT DEMONSTRATION",
    "TECHNICAL PRESENTATION",
)

/** Like optString, but a SQL null becomes "" instead of the text "null". */
fun JSONObject.str(key: String): String = if (isNull(key)) "" else optString(key)

/** A nullable number column: null when missing or SQL null. */
fun JSONObject.dbl(key: String): Double? = if (!has(key) || isNull(key)) null else optDouble(key).takeIf { !it.isNaN() }

val OWNERSHIP_TYPES = listOf("PRIVATE", "PUBLIC", "GOVERNMENT", "OTHER")

/** Contact "Title" options, same list and order as Vtiger's Contacts form. */
val CONTACT_TITLES = listOf(
    "CEO", "SUPPORT MANAGER", "SALES REPRESENTATIVE", "SUPPORT AGENT", "ADMIN MANAGER", "AREA MANAGER",
    "ASSISTANT GENERAL MANAGER", "ASST. MANAGER", "ASST. VICE PRESIDENT", "BUSINESS DEVELOPMENT MANAGER",
    "CHAIRMAN", "CHIEF EXECUTIVE", "CHIEF M.D", "CO-ORDINATOR", "CONSULTANT", "DY. GENERAL MANAGER",
    "DY. MANAGER", "ENGINEER/EXECUTIVE", "EXEC. DIRECTOR", "GENERAL MANAGER", "HOD", "HR MANAGER", "IT HEAD",
    "JT. SECRETARY", "MANAGER", "MANAGING DIRECTOR", "MKTG. ENGINEER", "OFFICE ASST.", "OTHERS",
    "OWNER/PROPRIETOR", "PRESIDENT", "PRINCIPAL/DEAN", "PROFESSOR", "PURCHASE MANAGER", "PURCHASE OFFICER",
    "REAL ESTATE MANAGER", "SALES DIRECTOR", "SCIENTIST", "SECRETARY", "SR. ENGINEER", "SR. EXECUTIVE",
    "SR. MANAGER", "SR. VICE PRESIDENT", "STORE MANAGER", "VICE PRESIDENT", "Director", "Sales Manager",
    "VICE MANAGER", "VICE DIRECTOR",
)

/** Contact "Department" options, same list and order as Vtiger's Contacts form. */
val CONTACT_DEPARTMENTS = listOf(
    "PURCHASE", "PRODUCTION", "PROCUREMENT", "WORKS / SITE", "RESEARCH & DEVELOPMENT", "DESIGN",
    "MAINTENANCE", "PLANNING", "SALES & MARKETING", "ADMIN", "IT", "QUALITY CONTROL", "MECHANICAL",
    "ELECTRICAL", "EXPORTS", "HR", "TECHNICAL", "FINANCE", "ACCOUNTS", "MATERIAL", "PROJECTS", "OUTSOURCING",
    "OPERATIONS", "SERVICE", "BUSINESS DEVELOPMENT", "WELDING", "BUSINESS SUPPORT", "OTHERS",
)

/** The Vtiger option that matches a saved value (any case), or null when the value is not on the list. */
fun matchOption(options: List<String>, value: String): String? = options.firstOrNull { it.equals(value.trim(), ignoreCase = true) }

private val PUBLIC_MAIL = setOf(
    "gmail.com", "googlemail.com", "yahoo.com", "yahoo.co.in", "yahoo.in", "hotmail.com", "outlook.com",
    "live.com", "msn.com", "rediffmail.com", "rediff.com", "icloud.com", "me.com", "aol.com",
    "protonmail.com", "proton.me", "zoho.com", "ymail.com", "mail.com", "gmx.com", "yandex.com",
)

/** Problem with a contact email for CRM Raw Data, or null when it is fine (blank is allowed). */
fun emailProblem(email: String): String? {
    val e = email.trim().lowercase()
    if (e.isEmpty()) return null
    if (!Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$").matches(e)) return "Not a valid email"
    if (e.substringAfter('@') in PUBLIC_MAIL) return "Use the company email, not a personal one"
    return null
}

/** What is still missing before a Raw Data record can be created in the CRM (the CRM's required fields). */
fun rawDataMissing(c: Company, contacts: List<Contact>): List<String> =
    rawDataMissingWith(c, contacts.firstOrNull { it.email.isNotBlank() && emailProblem(it.email) == null })

/** The same, for one contact's Raw Data: that person's details and the company's. */
fun rawDataMissingFor(c: Company, p: Contact): List<String> =
    rawDataMissingWith(c, p.takeIf { it.email.isNotBlank() && emailProblem(it.email) == null })

private fun rawDataMissingWith(c: Company, p: Contact?): List<String> {
    val out = mutableListOf<String>()
    if (c.cin.isBlank() && c.gstin.isBlank()) out += "CIN or GST"
    if (p == null) out += "contact with company email"
    else {
        if (p.phone.isBlank()) out += "contact mobile"
        if (p.designation.isBlank()) out += "contact title"
    }
    if (c.industry.isBlank()) out += "industry"
    if (c.subIndustry.isBlank()) out += "sub-industry"
    if (c.ownership.isBlank()) out += "ownership"
    if ((c.annualRevenue ?: 0) <= 0) out += "annual revenue"
    if ((c.employees ?: 0) <= 0) out += "number of employees"
    if (c.website.isBlank()) out += "website"
    if (c.city.isBlank()) out += "city"
    if (c.pincode.isBlank()) out += "PIN code"
    return out
}

/**
 * The day the Assistant started. Visits before it with no report status are taken to be in the CRM
 * already (events were made by hand then), so they never turn into "Create CRM event" to-dos.
 */
val ASSISTANT_START: java.time.LocalDate = java.time.LocalDate.of(2026, 12, 10)

/** A contact to add (id blank) or update from a visit: its person, with the details typed on the plan or report. */
data class ContactChange(val id: String, val fields: Map<String, String>)

fun contactChange(v: Visit, people: List<Contact>): ContactChange? {
    val name = v.contactName.trim()
    val companyId = v.companyId
    if (companyId == null || name.isEmpty()) return null
    val fields = linkedMapOf<String, String>()
    fun set(k: String, value: String) { if (value.isNotBlank()) fields[k] = value.trim() }
    set("designation", v.designation)
    set("phone", v.contactPhone)
    if (emailProblem(v.contactEmail) == null) set("email", v.contactEmail)
    set("department", v.department)
    val p = people.firstOrNull { it.companyId == companyId && it.name.trim().equals(name, true) }
        ?: return ContactChange("", linkedMapOf("company_id" to companyId, "name" to name) + fields)
    val cur = mapOf("designation" to p.designation, "phone" to p.phone, "email" to p.email, "department" to p.department)
    fields.entries.removeAll { (k, value) -> cur[k] == value }
    return if (fields.isNotEmpty() && p.id.isNotBlank()) ContactChange(p.id, fields) else null
}

/** Where a company stands for the CRM: an account, Raw Data waiting for approval, Raw Data to create, or no contact yet. */
fun rawDataState(c: Company, contacts: List<Contact>): String = when {
    c.crmAccountNo.isNotBlank() -> ""
    c.rawDataStatus.equals("Sent", true) -> "Awaiting approval"
    contacts.isNotEmpty() -> "Raw Data pending"
    else -> "No A/C ID"
}

val COMPANY_FILTERS = listOf("All", "Raw Data pending", "Awaiting approval", "No A/C ID")

/** A database timestamp as the local day it fell on; null when blank or unreadable. */
fun localDay(ts: String): LocalDate? = ts.takeIf { it.isNotBlank() }?.let {
    runCatching { OffsetDateTime.parse(it).atZoneSameInstant(ZoneId.systemDefault()).toLocalDate() }.getOrNull()
}

/** Whole days from a day to today; null when the day is unknown. */
fun daysSince(from: LocalDate?, today: LocalDate): Long? = from?.let { maxOf(0L, ChronoUnit.DAYS.between(it, today)) }

/** Raw Data approval takes 1-3 days, so anything waiting longer than this is late. */
const val RAW_DATA_LATE_DAYS = 3

/** A contact whose Raw Data still has to be created: their company has no A/C ID and nothing was filed yet. */
fun needsRawData(p: Contact, c: Company?): Boolean =
    c != null && c.crmAccountNo.isBlank() && p.crmContactId.isBlank() && !c.rawDataStatus.equals("Sent", true)

fun daysText(n: Long) = "$n day${if (n == 1L) "" else "s"}"

/** One contact waiting for Raw Data, and how long it has waited (null when the add date is unknown). */
data class RawDataWait(val contact: Contact, val company: Company, val days: Long?, val missing: List<String>) {
    val late get() = days != null && days > RAW_DATA_LATE_DAYS
}

/** Contacts waiting for Raw Data, newest first. */
fun rawDataQueue(companies: List<Company>, contacts: List<Contact>, today: LocalDate): List<RawDataWait> {
    val byId = companies.associateBy { it.id }
    return contacts.mapNotNull { p ->
        val c = p.companyId?.let { byId[it] }
        if (c == null || !needsRawData(p, c)) return@mapNotNull null
        RawDataWait(p, c, daysSince(p.createdAt, today), rawDataMissingFor(c, p))
    }.sortedWith(compareByDescending<RawDataWait> { it.contact.createdAt?.toString() ?: "" }.thenBy { it.company.name })
}

/** Contacts with no company: Raw Data can't be filed for them until a company is picked. */
fun contactsWithoutCompany(contacts: List<Contact>, companies: List<Company>): List<Contact> =
    contacts.filter { p -> p.companyId == null || companies.none { it.id == p.companyId } }

private fun normName(s: String) = s.trim().replace(Regex("\\s+"), " ").lowercase()

/** The company in the app with this name (any case, extra spaces ignored), if there is one. */
fun companyByName(companies: List<Company>, name: String): Company? {
    val n = normName(name)
    return if (n.isEmpty()) null else companies.firstOrNull { normName(it.name) == n }
}

/** One contact picked from the phone: what the phone gave for it. */
data class PhoneContact(
    val name: String,
    val phones: List<String> = emptyList(),
    val emails: List<String> = emptyList(),
    val company: String = "",
    val title: String = "",
)

/** A phone number as the app keeps it: digits, with a leading + kept. */
fun cleanPhone(s: String): String {
    val t = s.trim()
    val digits = t.filter { it.isDigit() }
    return if (t.startsWith("+") && digits.isNotEmpty()) "+$digits" else digits
}

/**
 * Fills a contact form from a phone contact. Empty fields only, so nothing typed is lost.
 * A personal email (gmail etc.) is left out, since Raw Data needs the company email.
 * The phone's company is matched to one in the app; otherwise it is offered as a new company.
 */
fun fillFromPhone(c: Contact, p: PhoneContact, companies: List<Company>): Pair<Contact, String> {
    var out = c
    if (out.name.isBlank() && p.name.isNotBlank()) out = out.copy(name = p.name.trim())
    val phone = p.phones.map(::cleanPhone).firstOrNull { it.isNotEmpty() }
    if (out.phone.isBlank() && phone != null) out = out.copy(phone = phone)
    val email = p.emails.map { it.trim() }.firstOrNull { it.isNotEmpty() && emailProblem(it) == null }
    if (out.email.isBlank() && email != null) out = out.copy(email = email)
    val title = matchOption(CONTACT_TITLES, p.title)
    if (out.designation.isBlank() && title != null) out = out.copy(designation = title)
    var newCompany = ""
    if (out.companyId == null && p.company.isNotBlank()) {
        val co = companyByName(companies, p.company)
        if (co != null) out = out.copy(companyId = co.id) else newCompany = p.company.trim()
    }
    return out to newCompany
}

