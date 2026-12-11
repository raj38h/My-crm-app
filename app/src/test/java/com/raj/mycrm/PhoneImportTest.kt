package com.raj.mycrm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PhoneImportTest {
    private val acme = Company("c1", "Acme  Pvt Ltd")
    private val blank = Contact("", null, "", "", "")

    @Test
    fun contactsWithoutCompanyFound() {
        val people = listOf(blank.copy(id = "a", companyId = "c1"), blank.copy(id = "b"), blank.copy(id = "c", companyId = "gone"))
        assertEquals(listOf("b", "c"), contactsWithoutCompany(people, listOf(acme)).map { it.id })
    }

    @Test
    fun companyByNameIgnoresCaseAndSpaces() {
        assertEquals("c1", companyByName(listOf(acme), " acme pvt ltd ")?.id)
        assertNull(companyByName(listOf(acme), "Acme Industries"))
        assertNull(companyByName(listOf(acme), ""))
    }

    @Test
    fun fillFromPhoneFillsEmptyFieldsOnly() {
        val p = PhoneContact("Asha Rao", listOf("+91 98220-12345"), listOf("asha@gmail.com", "asha@acme.in"), "ACME PVT LTD", "it head")
        val (c, newCo) = fillFromPhone(blank, p, listOf(acme))
        assertEquals("Asha Rao", c.name)
        assertEquals("+919822012345", c.phone)
        assertEquals("asha@acme.in", c.email)
        assertEquals("IT HEAD", c.designation)
        assertEquals("c1", c.companyId)
        assertEquals("", newCo)
        val (typed, typedNew) = fillFromPhone(blank.copy(name = "Typed", companyId = "c1"), p.copy(company = "Other Co"), listOf(acme))
        assertEquals("Typed", typed.name)
        assertEquals("", typedNew)
        assertEquals("Beta Ltd", fillFromPhone(blank, p.copy(company = "Beta Ltd"), listOf(acme)).second)
        assertEquals("", fillFromPhone(blank, p.copy(title = "Boss"), listOf(acme)).first.designation)
        assertEquals("09822012345", cleanPhone("098220 12345"))
    }
}
