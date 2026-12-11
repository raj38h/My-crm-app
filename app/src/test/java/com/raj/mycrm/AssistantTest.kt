package com.raj.mycrm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AssistantTest {
    private val withAc = Company("a", "Alpha", crmAccountNo = "ACC1")
    private val noAc = Company("b", "Beta")
    private val sent = Company("c", "Gamma", rawDataStatus = "Sent", rawDataNo = "RD9")
    private val ready = Company("d", "Delta", gstin = "30AAA", industry = "IT", subIndustry = "Software", ownership = "PRIVATE", annualRevenue = 1000000, employees = 50, website = "delta.in", city = "Panaji", pincode = "403001")
    private val people = listOf(
        Contact("p1", "b", "B", "", "1", "b@gmail.com"),
        Contact("p2", "d", "D", "IT HEAD", "1", "d@delta.in"),
    )

    private fun row(date: String, id: String, status: String = "Held", event: String = "") =
        VisitRow(LocalDate.parse(date), id, id, "FOLLOWUP", "", "", status, crmEventId = event)

    @Test
    fun todos() {
        val t = Assistant.todos(
            listOf(withAc, noAc, sent, ready),
            people + Contact("p3", "a", "New Guy", "", "") + Contact("p4", "a", "Old", "", "", "o@alpha.in", crmContactId = "123"),
            listOf(
                row("2026-12-09", "a"), row("2026-12-09", "b"), row("2026-12-08", "a", event = "EV1"),
                row("2026-12-09", "a", "Cancelled"), row("2026-12-10", "a", ""), row("2026-12-11", "a"),
                row("2026-12-07", "a", ""), row("2026-11-20", "a", ""), row("2026-11-21", "a"), row("2026-11-20", "b", ""),
            ),
            LocalDate.parse("2026-12-10"),
        )
        // 20 Nov at Alpha: no status, before the Assistant started, so its event was made by hand. 21 Nov was reported Held.
        assertEquals(
            listOf(
                TodoKind.Report to "07-12-26", TodoKind.Event to "Alpha", TodoKind.Hold to "Beta", TodoKind.Event to "Alpha", TodoKind.Hold to "Beta",
                TodoKind.Contact to "Alpha", TodoKind.Approval to "Gamma", TodoKind.Missing to "Beta", TodoKind.RawData to "Delta",
            ),
            t.map { it.kind to it.company },
        )
        assertEquals("21-11-26 · FOLLOWUP", t[3].detail)
        assertEquals("New Guy · no email", t[5].detail)
        assertTrue(t[7].detail.startsWith("B · Needs"))
        assertTrue(t[7].detail.contains("CIN or GST"))
        assertTrue(t[7].detail.contains("company email"))
        assertTrue(t[7].detail.contains("annual revenue"))
        assertEquals("D · Ready to file", t[8].detail)
    }

    @Test
    fun rawDataPerContactNewestFirstAndLate() {
        val d = { s: String -> LocalDate.parse(s) }
        val ppl = listOf(
            Contact("x1", "d", "Old one", "IT HEAD", "1", "x1@delta.in", createdAt = d("2026-12-05")),
            Contact("x2", "d", "New one", "", "1", "x2@delta.in", createdAt = d("2026-12-10")),
            Contact("x3", "d", "Filed", "", "", crmContactId = "raw:RD1", createdAt = d("2026-12-01")),
            Contact("x4", "c", "At sent company", "", "", createdAt = d("2026-12-01")),
            Contact("x5", "a", "Has account", "", "", crmContactId = "9", createdAt = d("2026-12-01")),
        )
        val raw = Assistant.todos(listOf(withAc, sent, ready), ppl, emptyList(), d("2026-12-11"))
            .filter { it.kind == TodoKind.RawData || it.kind == TodoKind.Missing }
        assertEquals(
            listOf(
                Triple(TodoKind.Missing, "New one · added 10-12-26, 1 day · Needs contact title", false),
                Triple(TodoKind.RawData, "Old one · added 05-12-26, 6 days · Ready to file", true),
            ),
            raw.map { Triple(it.kind, it.detail, it.late) },
        )
        // A to-do that turns late is announced once.
        assertEquals(listOf("Raw Data over 3 days: Delta"), Assistant.changes(raw.map { TodoSeen(it.key, it.kind, it.company) }, raw, listOf(ready), emptyList()))
        assertEquals(emptyList<String>(), Assistant.changes(raw.map { TodoSeen(it.key, it.kind, it.company, it.late) }, raw, listOf(ready), emptyList()))
    }

    @Test
    fun approvalLateAfterThreeDays() {
        val d = { s: String -> LocalDate.parse(s) }
        val t = Assistant.todos(listOf(sent.copy(rawDataSentAt = d("2026-12-06")), Company("e", "Eps", rawDataStatus = "Sent", rawDataSentAt = d("2026-12-10"))), emptyList(), emptyList(), d("2026-12-11"))
        assertEquals(
            listOf("Raw Data RD9 · filed 06-12-26, 5 days" to true, "Raw Data sent · filed 10-12-26, 1 day" to false),
            t.map { it.detail to it.late },
        )
    }

    @Test
    fun syncState() {
        val t = LocalDate.parse("2026-12-11")
        assertEquals("In CRM", Assistant.syncState(row("2026-12-10", "a", event = "EV1"), "ACC1", t))
        assertEquals("Waiting", Assistant.syncState(row("2026-12-10", "a"), "ACC1", t))
        assertEquals("Needs A/C ID", Assistant.syncState(row("2026-12-10", "b"), "", t))
        assertEquals("Report first", Assistant.syncState(row("2026-12-10", "a", ""), "ACC1", t))
        assertEquals("", Assistant.syncState(row("2026-12-10", "a", "Cancelled"), "ACC1", t))
        assertEquals("", Assistant.syncState(row("2026-11-20", "a", ""), "ACC1", t))
        assertEquals("", Assistant.syncState(row("2026-12-12", "a", ""), "ACC1", t))
    }

    private val prev = listOf(TodoSeen("event|a|2026-12-09", TodoKind.Event, "Alpha"), TodoSeen("approval|c", TodoKind.Approval, "Gamma"))

    @Test
    fun changes() {
        val cos = listOf(ready, sent.copy(crmAccountNo = "ACC9"))
        val visits = listOf(row("2026-12-09", "a", event = "EV1"))
        val now = Assistant.todos(cos, people, visits, LocalDate.parse("2026-12-10"))
        assertEquals(listOf("Event created: Alpha", "Raw Data approved: Gamma", "File Raw Data: Delta"), Assistant.changes(prev, now, cos, visits))
        assertEquals(emptyList<String>(), Assistant.changes(now.map { TodoSeen(it.key, it.kind, it.company) }, now, cos, visits))
    }

    @Test
    fun notHeldIsNotDone() {
        val visits = listOf(row("2026-12-09", "a", "Not Held"))
        val now = Assistant.todos(listOf(withAc), emptyList(), visits, LocalDate.parse("2026-12-10"))
        assertEquals(emptyList<String>(), Assistant.changes(prev, now, listOf(withAc), visits))
    }

    @Test
    fun contactsFromVisit() {
        val v = Visit.fromCompany(noAc).copy(contactName = "Asha Naik", designation = "IT HEAD", contactPhone = "98", contactEmail = "asha@gmail.com")
        assertEquals(ContactChange("", mapOf("company_id" to "b", "name" to "Asha Naik", "designation" to "IT HEAD", "phone" to "98")), contactChange(v, emptyList()))
        val known = Contact("k", "b", "asha naik", "IT HEAD", "")
        assertEquals(ContactChange("k", mapOf("phone" to "98")), contactChange(v, listOf(known)))
        assertEquals(null, contactChange(v.copy(contactPhone = ""), listOf(known)))
        assertEquals(null, contactChange(v.copy(contactName = " "), emptyList()))
    }

    @Test
    fun unreportedToday() {
        val rows = listOf(row("2026-12-11", "a", ""), row("2026-12-11", "b", ""), row("2026-12-11", "c"), row("2026-12-10", "a", ""))
        assertEquals(2, Assistant.unreportedToday(rows, LocalDate.parse("2026-12-11")))
        assertEquals(0, Assistant.unreportedToday(rows, LocalDate.parse("2026-12-12")))
    }
}
