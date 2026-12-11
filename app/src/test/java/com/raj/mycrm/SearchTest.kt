package com.raj.mycrm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SearchTest {
    private val companies = listOf(
        Company("c1", "Acme Systems", city = "MARGAO", compCameras = "Hikvision NVRs"),
        Company("c2", "Beta Labs", crmAccountNo = "ACC123"),
    )
    private val contacts = listOf(Contact("p1", "c1", "Ravi Kumar", "IT HEAD", "9822012345", "ravi@acme.in", "IT"))
    private val visits = listOf(
        VisitRow(LocalDate.of(2026, 12, 1), "c1", "Acme Systems", "FOLLOWUP", "Ravi Kumar", "", feedback = "Wants a camera demo"),
        VisitRow(LocalDate.of(2026, 12, 9), "c1", "Acme Systems", "PRODUCT DEMONSTRATION", "Ravi Kumar", "", nextAction = "Send camera quote"),
        VisitRow(LocalDate.of(2026, 12, 5), "c2", "Beta Labs", "FOLLOWUP", "", ""),
    )
    private val deals = listOf(Deal("d1", "c1", "Cameras", "IP cameras for the plant", 200000.0))
    private val quotes = listOf(Quote("q1", "c1", "Acme Systems", quoteNo = "Q-1001", products = "16 IP cameras"))

    private fun search(q: String) = searchAll(q, companies, contacts, visits, deals, quotes)

    @Test
    fun allWordsMustMatchInOneRecord() {
        assertEquals(listOf("c1"), search("hikvision margao").companies.map { it.id })
        assertTrue(search("hikvision beta").companies.isEmpty())
        assertEquals(listOf("c2"), search("acc123").companies.map { it.id })
    }

    @Test
    fun everyGroupIsSearched() {
        val r = search("CAMERA")
        assertEquals(listOf("d1"), r.deals.map { it.id })
        assertEquals(listOf("q1"), r.quotes.map { it.id })
        // Visits newest first.
        assertEquals(listOf(LocalDate.of(2026, 12, 9), LocalDate.of(2026, 12, 1)), r.visits.map { it.date })
        assertEquals(listOf("p1"), search("ravi it head").contacts.map { it.id })
        assertEquals(listOf("p1"), search("98220").contacts.map { it.id })
    }

    @Test
    fun blankFindsNothing() {
        assertTrue(search("  ").isEmpty)
    }
}
