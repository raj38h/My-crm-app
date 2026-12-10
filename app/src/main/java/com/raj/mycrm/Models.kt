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
