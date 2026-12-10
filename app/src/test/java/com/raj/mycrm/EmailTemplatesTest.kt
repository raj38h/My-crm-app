package com.raj.mycrm

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class EmailTemplatesTest {
    private val ctx = EmailContext("Mr. Amit Kumar", "ACME LTD", "IT HEAD", LocalDate.of(2026, 12, 10), "FOLLOWUP")

    @Test
    fun fillsEveryBlank() {
        assertEquals(
            "Dear Amit, Mr. Amit Kumar ACME LTD IT HEAD 10-12-2026 FOLLOWUP",
            EmailTemplates.fill("Dear {first name}, {name} {company} {designation} {date} {stage}", ctx),
        )
    }

    @Test
    fun ignoresCaseAndSpacesKeepsUnknown() {
        assertEquals("Amit ACME LTD {other}", EmailTemplates.fill("{First Name} { COMPANY } {other}", ctx))
    }

    @Test
    fun firstNameDropsTitle() {
        assertEquals("Priya", EmailTemplates.firstName("Dr Priya Naik"))
        assertEquals("Ravi", EmailTemplates.firstName("Ravi"))
        assertEquals("", EmailTemplates.firstName(""))
    }
}
