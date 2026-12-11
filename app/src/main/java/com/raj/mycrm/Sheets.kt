package com.raj.mycrm

import java.time.LocalDate
import java.time.format.DateTimeFormatter

data class Profile(val empId: String = "", val ownerName: String = "", val quarter: String = "", val claudeUrl: String = "")

data class VisitRow(val date: LocalDate, val companyId: String?, val companyName: String, val stage: String, val contact: String, val designation: String, val status: String = "", val feedback: String = "", val phone: String = "", val department: String = "", val crmEventId: String = "",
    // App-only tracking (next actions, timeline, search); the sheets never read these.
    val id: String = "", val nextAction: String = "", val nextDate: String = "", val nextDone: Boolean = false,
    val checkinAt: String = "", val checkoutAt: String = "")

/** Builds Raj's two report sheets from the app's data. */
object Sheets {
    private val dmy = DateTimeFormatter.ofPattern("dd-MM-yyyy")
    private val dmyShort = DateTimeFormatter.ofPattern("dd-MM-yy")

    private val QUARTERS = mapOf("AMJ" to (4 to 0), "JAS" to (7 to 0), "OND" to (10 to 0), "JFM" to (1 to 1))

    /**
     * First and last day of the quarter named in the sheet settings, e.g. "Q3 OND (26-27)" -> 1 Oct..31 Dec 2026.
     * The year is the Indian financial year (April to March). null when the name has no quarter and year.
     */
    fun quarterRange(q: String): ClosedRange<LocalDate>? {
        val m = Regex("\\b(JFM|AMJ|JAS|OND)\\b").find(q.uppercase()) ?: return null
        val y = Regex("(\\d{2})\\s*-\\s*(\\d{2})").find(q) ?: return null
        val (month, plus) = QUARTERS.getValue(m.groupValues[1])
        val start = LocalDate.of(2000 + y.groupValues[1].toInt() + plus, month, 1)
        return start..start.plusMonths(3).minusDays(1)
    }

    /** Visits that happened (not cancelled, not still in the future), grouped by company, one per day. */
    private fun visitsByCompany(visits: List<VisitRow>, today: LocalDate, range: ClosedRange<LocalDate>? = null): Map<String, List<VisitRow>> =
        visits.filter { it.status !in NOT_HELD && !it.date.isAfter(today) && (range == null || it.date in range) }.groupBy { it.companyId ?: ("name:" + it.companyName.lowercase()) }
            .mapValues { (_, v) -> v.sortedBy { it.date }.distinctBy { it.date } }

    private fun keyOf(c: Company) = c.id

    /** The key account ("vertical") sheet, same columns as Raj's quarter sheet. */
    fun vertical(profile: Profile, companies: List<Company>, visits: List<VisitRow>, today: LocalDate): XSheet {
        val q = profile.quarter.ifBlank { "Quarter" }
        val s = XSheet(q, listOf(7.0, 8.0, 20.0, 15.0, 12.0, 14.0, 40.0, 16.0, 40.0, 18.0, 12.0, 24.0, 18.0, 12.0, 14.0, 24.0, 14.0, 24.0, 14.0, 24.0))
        val headers = listOf(
            "SR.NO", "Emp ID", "OWNER", q, "A/C ID", "CUST TYPE (Existing/New)",
            "Company Name As Per Account Identification Number", "INDUSTRY", "SUB-INDUSTRY",
            "Annual Revenue (INR) Only Digit Form", "Employees Count", "Account Identification Number - CIN", "GSTIN",
            "MONTH PLAN", "FIRST MEETING DATE", "ACTION/STATUS", "SECOND MEETING DATE", "ACTION/STATUS",
            "THIRD MEETING DATE", "ACTION/STATUS",
        )
        s.row(headers.map { txt(it, 1) })
        // Meetings of the sheet's quarter only, so a new quarter starts with empty meeting columns.
        val byCo = visitsByCompany(visits, today, quarterRange(q))
        companies.sortedWith(compareBy<Company>({ it.sr ?: Int.MAX_VALUE }, { it.name.lowercase() }))
            .forEachIndexed { i, c ->
                val v = byCo[keyOf(c)] ?: emptyList()
                fun d(n: Int) = v.getOrNull(n)?.date?.format(dmy) ?: ""
                fun st(n: Int) = v.getOrNull(n)?.let { r ->
                    listOf(r.stage, listOf(r.contact, r.designation).filter { it.isNotBlank() }.joinToString(", "), r.feedback)
                        .filter { it.isNotBlank() }.joinToString(" - ")
                } ?: ""
                s.row(
                    listOf(
                        num(i + 1), txt(profile.empId), txt(profile.ownerName), txt(q), txt(c.crmAccountNo),
                        txt(c.customerType), txt(c.name), txt(c.industry), txt(c.subIndustry),
                        num(c.annualRevenue), num(c.employees), txt(c.cin), txt(c.gstin),
                        txt(c.monthPlan.ifBlank { v.firstOrNull()?.date?.month?.name?.lowercase()?.replaceFirstChar { it.uppercase() } ?: "" }),
                        txt(d(0)), txt(st(0)), txt(d(1)), txt(st(1)), txt(d(2)), txt(st(2)),
                    )
                )
            }
        return s
    }

    /** The visit tracker: one row per visited account, up to three visits with contact & designation. */
    fun tracker(companies: List<Company>, visits: List<VisitRow>, today: LocalDate): XSheet {
        val s = XSheet("Visit Tracker", listOf(7.0, 12.0, 36.0, 30.0, 30.0, 30.0, 26.0, 26.0))
        s.row(
            txt("", 1), txt("", 1), txt("", 1),
            txt("Visit 1 – Date of Visit (0-15 Days)", 1), txt("Visit 2 (15-30 days)– Date of Visit", 1),
            txt("Visit 3 (30-45 Days)– Date of Visit", 1), txt("Lead Status (If Received)", 1), txt("Lead Status (If Not Received)", 1),
        )
        s.row(
            txt("Sr No", 1), txt("Account ID", 1), txt("Customer Name", 1),
            txt("Contact Status – Name, Department, Designation & Contact No", 1), txt("Contact Status – Name, Department, Designation & Contact No", 1),
            txt("Contact Status – Name, Department, Designation & Contact No", 1),
            txt("Opportunity ID To be updated after the 3rd visit, if opp received", 1), txt("Reason", 1),
        )
        val byId = companies.associateBy { it.id }
        val groups = visitsByCompany(visits, today).values.sortedBy { it.first().date }
        groups.forEachIndexed { i, v ->
            val co = v.first().companyId?.let { byId[it] }
            fun cell(n: Int) = v.getOrNull(n)?.let { r ->
                val who = listOf(r.contact, r.department, r.designation, r.phone).filter { it.isNotBlank() }.joinToString(" – ")
                txt(listOf(r.date.format(dmyShort), who).filter { it.isNotBlank() }.joinToString("\n"), 2)
            } ?: txt("")
            s.row(num(i + 1), txt(co?.crmAccountNo ?: ""), txt(co?.name ?: v.first().companyName), cell(0), cell(1), cell(2), txt(""), txt(""))
        }
        return s
    }
}
