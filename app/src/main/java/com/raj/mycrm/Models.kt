package com.raj.mycrm

import org.json.JSONObject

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
) {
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
            rawDataNo = o.str("raw_data_no"),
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
        put("crm_event_id", crmEventId.ifBlank { null } ?: JSONObject.NULL)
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

val OWNERSHIP_TYPES = listOf("PRIVATE", "PUBLIC", "GOVERNMENT", "OTHER")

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

/** What is still missing before a Raw Data record can be created in the CRM. */
fun rawDataMissing(c: Company, contacts: List<Contact>): List<String> {
    val out = mutableListOf<String>()
    if (c.cin.isBlank() && c.gstin.isBlank()) out += "CIN or GST"
    if (contacts.none { it.email.isNotBlank() && emailProblem(it.email) == null }) out += "contact with company email"
    if (c.industry.isBlank()) out += "industry"
    if ((c.employees ?: 0) <= 0) out += "number of employees"
    if (c.city.isBlank()) out += "city"
    if (c.pincode.isBlank()) out += "PIN code"
    return out
}

/** Where a company stands for the CRM: an account, Raw Data waiting for approval, Raw Data to create, or no contact yet. */
fun rawDataState(c: Company, contacts: List<Contact>): String = when {
    c.crmAccountNo.isNotBlank() -> ""
    c.rawDataStatus.equals("Sent", true) -> "Awaiting approval"
    contacts.isNotEmpty() -> "Raw Data pending"
    else -> "No A/C ID"
}

val COMPANY_FILTERS = listOf("All", "Raw Data pending", "Awaiting approval", "No A/C ID")
