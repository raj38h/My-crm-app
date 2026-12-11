package com.raj.mycrm

import org.json.JSONObject
import java.time.LocalDate

// Raj's own tracking in the app: deals, quotes, site photos, next actions and thank-you messages.
// None of this goes to the CRM, Raw Data, the day report text or the Excel exports.

val DEAL_CATEGORIES = listOf("Cameras", "Telecom", "Access control", "Other")
val DEAL_STAGES = listOf("Interested", "Demo", "Quote", "Won", "Lost")
val QUOTE_STATUSES = listOf("Sent", "Revised", "Won", "Lost")

/** A product a client is interested in (an "opportunity"). Dates are yyyy-mm-dd, blank when not set. */
data class Deal(
    val id: String = "",
    val companyId: String = "",
    val category: String = "",
    val product: String = "",
    val value: Double? = null,
    val stage: String = "Interested",
    val expectedClose: String = "",
    val notes: String = "",
) {
    val isOpen get() = stage != "Won" && stage != "Lost"

    fun toJson(): JSONObject = JSONObject()
        .put("company_id", companyId)
        .put("category", category)
        .put("product", product.trim())
        .put("value", value ?: JSONObject.NULL)
        .put("stage", stage)
        .put("expected_close", expectedClose.ifBlank { null } ?: JSONObject.NULL)
        .put("notes", notes.trim())

    companion object {
        fun fromJson(o: JSONObject) = Deal(
            id = o.str("id"),
            companyId = o.str("company_id"),
            category = o.str("category"),
            product = o.str("product"),
            value = o.dbl("value"),
            stage = o.str("stage").ifBlank { "Interested" },
            expectedClose = o.str("expected_close"),
            notes = o.str("notes"),
        )
    }
}

/** A quotation sent. Rows found by the mail check come with needsReview until Raj confirms them. */
data class Quote(
    val id: String = "",
    val companyId: String? = null,
    val companyName: String = "",
    val opportunityId: String? = null,
    val quoteDate: String = "",
    val quoteNo: String = "",
    val products: String = "",
    val value: Double? = null,
    val status: String = "Sent",
    val followUp: String = "",
    val notes: String = "",
    val source: String = "manual",
    val needsReview: Boolean = false,
) {
    /** What the app writes. source and needs_review are left to their defaults (manual, false) on a new row. */
    fun toJson(): JSONObject = JSONObject()
        .put("company_id", companyId ?: JSONObject.NULL)
        .put("company_name", companyName.trim())
        .put("opportunity_id", opportunityId ?: JSONObject.NULL)
        .put("quote_date", quoteDate.ifBlank { LocalDate.now().toString() })
        .put("quote_no", quoteNo.trim())
        .put("products", products.trim())
        .put("value", value ?: JSONObject.NULL)
        .put("status", status)
        .put("follow_up", followUp.ifBlank { null } ?: JSONObject.NULL)
        .put("notes", notes.trim())

    companion object {
        fun fromJson(o: JSONObject) = Quote(
            id = o.str("id"),
            companyId = o.str("company_id").ifBlank { null },
            companyName = o.str("company_name"),
            opportunityId = o.str("opportunity_id").ifBlank { null },
            quoteDate = o.str("quote_date"),
            quoteNo = o.str("quote_no"),
            products = o.str("products"),
            value = o.dbl("value"),
            status = o.str("status").ifBlank { "Sent" },
            followUp = o.str("follow_up"),
            notes = o.str("notes"),
            source = o.str("source").ifBlank { "manual" },
            needsReview = o.optBoolean("needs_review", false),
        )
    }
}

/** A site photo of a visit; the file is at [path] in the private visit-photos bucket. */
data class VisitPhoto(val id: String, val visitId: String, val companyId: String?, val path: String, val createdAt: String = "") {
    companion object {
        fun fromJson(o: JSONObject) = VisitPhoto(o.str("id"), o.str("visit_id"), o.str("company_id").ifBlank { null }, o.str("path"), o.str("created_at"))
    }
}

/** Total value of deals that are still open (not Won or Lost). */
fun openDealsTotal(deals: List<Deal>): Double = deals.filter { it.isOpen }.sumOf { it.value ?: 0.0 }

/** A quote whose follow-up day has come and that is still waiting (Sent or Revised). */
fun quoteFollowUpDue(q: Quote, today: LocalDate): Boolean =
    q.followUp.isNotBlank() && q.followUp <= today.toString() && (q.status == "Sent" || q.status == "Revised")

/** Indian digit grouping with the rupee sign: 1234567 -> "₹12,34,567". Paise are dropped. */
fun rupees(v: Double?): String {
    if (v == null) return ""
    val n = kotlin.math.round(v).toLong()
    val neg = n < 0
    val s = kotlin.math.abs(n).toString()
    val grouped = if (s.length <= 3) s else {
        val head = s.dropLast(3)
        head.reversed().chunked(2).joinToString(",").reversed() + "," + s.takeLast(3)
    }
    return (if (neg) "-₹" else "₹") + grouped
}

/** A visit's next action that is still open, and whether its due day has passed. */
data class NextActionItem(val row: VisitRow, val overdue: Boolean)

/** Next actions not done yet, soonest due first (no due day last). */
fun openNextActions(visits: List<VisitRow>, today: LocalDate): List<NextActionItem> =
    visits.filter { it.nextAction.isNotBlank() && !it.nextDone }
        .sortedWith(compareBy<VisitRow> { it.nextDate.isBlank() }.thenBy { it.nextDate })
        .map { NextActionItem(it, it.nextDate.isNotBlank() && it.nextDate < today.toString()) }

/** The first name of a contact, without Mr/Ms/Dr. */
fun firstName(name: String): String =
    name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        .dropWhile { it.trimEnd('.').lowercase() in setOf("mr", "ms", "mrs", "dr") }
        .firstOrNull() ?: ""

/** The WhatsApp thank-you after a visit. Raj edits it before it opens in WhatsApp. */
fun thankYouText(firstName: String, company: String, ownerName: String): String {
    val hi = if (firstName.isBlank()) "Hi," else "Hi ${firstName.trim()},"
    val meet = if (company.isBlank()) "It was good to meet you." else "It was good to meet you at ${company.trim()}."
    val body = "$hi thank you for your time today. $meet I'll stay in touch on the next steps."
    return if (ownerName.isBlank()) body else "$body\n\nRegards,\n${ownerName.trim()}"
}

/** A phone number for a wa.me link: digits with the India code; "" when it is too short to be a number. */
fun waNumber(phone: String): String {
    val d = phone.filter { it.isDigit() }
    return when {
        d.length < 10 -> ""
        d.length == 10 -> "91$d"
        d.length == 11 && d.startsWith("0") -> "91" + d.drop(1)
        else -> d
    }
}
