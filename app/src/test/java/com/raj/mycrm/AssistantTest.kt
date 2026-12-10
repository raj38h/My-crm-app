package com.raj.mycrm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AssistantTest {
    private val withAc = Company("a", "Alpha", crmAccountNo = "ACC1")
    private val noAc = Company("b", "Beta")
    private val sent = Company("c", "Gamma", rawDataStatus = "Sent", rawDataNo = "RD9")
    private val ready = Company("d", "Delta", gstin = "30AAA", industry = "IT", employees = 50, city = "Panaji", pincode = "403001")
    private val people = listOf(
        Contact("p1", "b", "B", "", "1", "b@gmail.com"),
        Contact("p2", "d", "D", "", "1", "d@delta.in"),
    )

    private fun row(date: String, id: String, status: String = "Held", event: String = "") =
        VisitRow(LocalDate.parse(date), id, id, "FOLLOWUP", "", "", status, crmEventId = event)

    @Test
    fun todos() {
        val t = Assistant.todos(
            listOf(withAc, noAc, sent, ready), people,
            listOf(
                row("2026-12-09", "a"), row("2026-12-09", "b"), row("2026-12-08", "a", event = "EV1"),
                row("2026-12-09", "a", "Cancelled"), row("2026-12-10", "a", ""), row("2026-12-11", "a"),
            ),
            LocalDate.parse("2026-12-10"),
        )
        assertEquals(
            listOf(TodoKind.Event to "Alpha", TodoKind.Hold to "Beta", TodoKind.Missing to "Beta", TodoKind.Approval to "Gamma", TodoKind.RawData to "Delta"),
            t.map { it.kind to it.company },
        )
        assertTrue(t[2].detail.contains("CIN or GST"))
        assertTrue(t[2].detail.contains("company email"))
    }

    @Test
    fun changes() {
        val prev = listOf(TodoSeen("event|a|2026-12-09", TodoKind.Event, "Alpha"), TodoSeen("approval|c", TodoKind.Approval, "Gamma"))
        val now = Assistant.todos(listOf(ready), people, emptyList(), LocalDate.parse("2026-12-10"))
        assertEquals(listOf("Event created: Alpha", "Raw Data approved: Gamma", "File Raw Data: Delta"), Assistant.changes(prev, now))
        assertEquals(emptyList<String>(), Assistant.changes(now.map { TodoSeen(it.key, it.kind, it.company) }, now))
    }
}
