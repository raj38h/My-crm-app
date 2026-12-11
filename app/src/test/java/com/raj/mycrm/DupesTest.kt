package com.raj.mycrm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DupesTest {
    private val people = listOf(
        Contact("p1", "c1", "Ravi Kumar", "MANAGER", "+91 98220 12345", "ravi@acme.in"),
        Contact("p2", "c2", "Mr. Ravi  Kumar", "", "", ""),
        Contact("p3", "c1", "Dr. Anita Shah", "", "0832-241234", "ANITA@ACME.IN"),
    )
    private val companies = listOf(Company("c1", "Acme Systems Pvt Ltd"), Company("c2", "Beta Labs"))

    @Test
    fun phones() {
        assertEquals("9822012345", normPhone("+91 98220-12345"))
        assertEquals("9822012345", normPhone("098220 12345"))
        assertEquals("123", normPhone("1-2-3"))
    }

    @Test
    fun findsSamePhoneEmailAndName() {
        val c = Contact("", "c1", "ravi kumar", "", "098220 12345", " Anita@acme.in ")
        val found = findDuplicateContacts(c, people, companies)
        assertEquals(listOf("p1", "p3"), found.map { it.contact.id })
        assertEquals(listOf("phone", "name"), found[0].reasons)
        assertEquals(listOf("email"), found[1].reasons)
    }

    @Test
    fun nameOnlyAtSameCompanyAndNotItself() {
        val c = Contact("p2", "c2", "Ravi Kumar", "", "", "")
        assertTrue(findDuplicateContacts(c, people, companies).isEmpty())
        val other = Contact("", "c2", "ravi kumar", "", "", "")
        assertEquals(listOf("p2"), findDuplicateContacts(other, people, companies).map { it.contact.id })
        // Short numbers don't count as the same phone.
        assertTrue(findDuplicateContacts(Contact("", null, "X", "", "1234567", ""), listOf(Contact("q", null, "Y", "", "1234567")), companies).isEmpty())
    }

    @Test
    fun duplicateWording() {
        val d = DuplicateContact(people[0], listOf("phone", "email"))
        assertEquals("Same phone and email as Ravi Kumar (Acme)", duplicateText(d, "Acme"))
        assertEquals("Same name at this company as Ravi Kumar", duplicateText(DuplicateContact(people[0], listOf("name")), "Acme"))
    }

    @Test
    fun companyNames() {
        assertEquals("zentrix", normCompanyName("Zentrix India Pvt. Ltd."))
        assertEquals("tata steel", normCompanyName("The Tata Steel (I) Limited"))
        assertEquals("m and m", normCompanyName("M&M"))
    }

    @Test
    fun similarCompanyNames() {
        fun similar(a: String, b: String) = similarCompanies(a, listOf(Company("x", b))).isNotEmpty()
        assertTrue(similar("Zentrix India Pvt Ltd", "Zentrix India Ltd."))
        assertTrue(similar("Corvana Limited", "Corvana"))
        assertTrue(!similar("Brightwave", "Stonefield"))
        assertTrue(similar("Harbour Works", "Harbour Works Limited"))
        assertTrue(similar("Nanotech", "Nano Tech Ltd")) // spelling: one space apart
        assertTrue(!similar("ABC", "ABCD Foods")) // too short to count as "inside"
        assertTrue(similarCompanies("Corvana", listOf(Company("x", "Corvana")), excludeId = "x").isEmpty())
    }

    @Test
    fun editDistance() {
        assertEquals(3, levenshtein("kitten", "sitting"))
        assertEquals(0, levenshtein("", ""))
        assertEquals(4, levenshtein("", "abcd"))
    }
}
