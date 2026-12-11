package com.raj.mycrm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TrackingTest {
    private val today = LocalDate.of(2026, 12, 11)

    @Test
    fun thankYou() {
        assertEquals(
            "Hi Ravi, thank you for your time today. It was good to meet you at Acme Systems. I'll stay in touch on the next steps.\n\nRegards,\nSam Rao",
            thankYouText("Ravi", "Acme Systems", "Sam Rao"),
        )
        assertEquals(
            "Hi, thank you for your time today. It was good to meet you at Acme Systems. I'll stay in touch on the next steps.",
            thankYouText("", "Acme Systems", ""),
        )
        assertEquals("Ravi", firstName("Mr. Ravi Kumar"))
        assertEquals("Anita", firstName(" Dr Anita "))
        assertEquals("", firstName(""))
    }

    @Test
    fun whatsAppNumbers() {
        assertEquals("919822012345", waNumber("98220 12345"))
        assertEquals("919822012345", waNumber("098220-12345"))
        assertEquals("919822012345", waNumber("+91 98220 12345"))
        assertEquals("447700900123", waNumber("+44 7700 900123"))
        assertEquals("", waNumber("12345"))
        assertEquals("", waNumber(""))
    }

    private fun row(id: String, action: String, due: String = "", done: Boolean = false) =
        VisitRow(today, "c1", "Acme", "", "", "", id = id, nextAction = action, nextDate = due, nextDone = done)

    @Test
    fun nextActionsSortedWithOverdue() {
        val list = openNextActions(
            listOf(row("a", "Send quote", ""), row("b", "Call back", "2026-12-12"), row("c", "Demo", "2026-12-01"),
                row("d", "", "2026-12-01"), row("e", "Done one", "2026-12-01", done = true)),
            today,
        )
        assertEquals(listOf("c", "b", "a"), list.map { it.row.id })
        assertEquals(listOf(true, false, false), list.map { it.overdue })
    }

    @Test
    fun dealsAndQuotes() {
        val deals = listOf(Deal(value = 100000.0), Deal(value = 50000.0, stage = "Demo"), Deal(value = 9.0, stage = "Won"), Deal(stage = "Lost", value = 7.0), Deal())
        assertEquals(150000.0, openDealsTotal(deals), 0.0)
        assertTrue(quoteFollowUpDue(Quote(followUp = "2026-12-11"), today))
        assertTrue(quoteFollowUpDue(Quote(followUp = "2026-12-01", status = "Revised"), today))
        assertFalse(quoteFollowUpDue(Quote(followUp = "2026-12-12"), today))
        assertFalse(quoteFollowUpDue(Quote(followUp = "2026-12-01", status = "Won"), today))
        assertFalse(quoteFollowUpDue(Quote(), today))
    }

    @Test
    fun rupeeFormat() {
        assertEquals("₹12,34,567", rupees(1234567.0))
        assertEquals("₹999", rupees(999.0))
        assertEquals("₹1,000", rupees(1000.4))
        assertEquals("₹1,00,00,000", rupees(10000000.0))
        assertEquals("", rupees(null))
    }
}
