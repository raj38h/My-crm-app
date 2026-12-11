package com.raj.mycrm

import org.junit.Assert.assertEquals
import org.junit.Test

class CardParserTest {
    @Test
    fun readsATypicalCard() {
        val card = parseCard(
            """
            ACME SYSTEMS PVT LTD
            Ravi Kumar
            Sr. Manager - IT
            Mob: +91 98220 12345
            Tel: 0832 2412345
            ravi.kumar@acmesystems.in
            www.acmesystems.in
            Plot 12, Verna Industrial Estate, Goa 403722
            """.trimIndent()
        )
        assertEquals("Ravi Kumar", card.name)
        assertEquals("SR. MANAGER", card.title)
        assertEquals("ACME SYSTEMS PVT LTD", card.company)
        assertEquals(listOf("+919822012345", "08322412345"), card.phones)
        assertEquals(listOf("ravi.kumar@acmesystems.in"), card.emails)
        assertEquals("www.acmesystems.in", card.website)
    }

    @Test
    fun capsNameAndHeadIt() {
        val card = parseCard(
            """
            Bluewave Technologies
            ANITA DSOUZA
            Head - IT
            +91 99230 11111 / +91 99230 22222
            anita@gmail.com | bluewave.co.in
            """.trimIndent()
        )
        assertEquals("Anita Dsouza", card.name)
        assertEquals("IT HEAD", card.title)
        assertEquals("Bluewave Technologies", card.company)
        assertEquals(listOf("+919923011111", "+919923022222"), card.phones)
        assertEquals("bluewave.co.in", card.website)
    }

    @Test
    fun unclearTitleStaysBlank() {
        val card = parseCard("Suresh Naik\nTeam Lead\nsuresh@example.com\n9876543210 0832 2222222")
        assertEquals("Suresh Naik", card.name)
        assertEquals("", card.title)
        assertEquals("", card.company)
        assertEquals("", card.website)
        assertEquals(listOf("9876543210", "08322222222"), card.phones)
    }

    @Test
    fun mostSpecificTitleWins() {
        assertEquals("MANAGING DIRECTOR", parseCard("Managing Director").title)
        assertEquals("GENERAL MANAGER", parseCard("General Manager (Projects)").title)
        assertEquals("HR MANAGER", parseCard("Manager - HR").title)
        assertEquals("CEO", parseCard("Chief Executive Officer").title)
        assertEquals("VICE PRESIDENT", parseCard("VP Operations").title)
        assertEquals("ENGINEER/EXECUTIVE", parseCard("Sales Executive").title)
    }

    @Test
    fun fillsTheFormLikeAPhoneContact() {
        val acme = Company("c1", "Acme Systems Pvt Ltd")
        val card = parseCard("Acme Systems Pvt. Ltd.\nRavi Kumar\nPurchase Manager\nravi@gmail.com\n+91 98220 12345")
        val (c, newCo) = fillFromPhone(Contact("", null, "", "", ""), card.toPhoneContact(), listOf(acme))
        assertEquals("Ravi Kumar", c.name)
        assertEquals("PURCHASE MANAGER", c.designation)
        assertEquals("+919822012345", c.phone)
        assertEquals("", c.email) // personal email is left out
        assertEquals(null, c.companyId) // "Pvt. Ltd." with dots is not the same name, so it is offered as new
        assertEquals("Acme Systems Pvt. Ltd.", newCo)
    }
}
