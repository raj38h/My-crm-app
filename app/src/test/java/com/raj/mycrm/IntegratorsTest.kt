package com.raj.mycrm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class IntegratorsTest {
    private val si = Integrator(id = "a", company = "Sample Systems", contactName = "Asha Rao", city = "Margao", focus = "CCTV for hotels")
    private val today = LocalDate.of(2026, 12, 14)

    @Test
    fun followUpDueOnOrAfterItsDayNotForANo() {
        assertTrue(siFollowUpDue(si.copy(nextFollowUp = "2026-12-14"), today))
        assertFalse(siFollowUpDue(si.copy(nextFollowUp = "2026-12-15"), today))
        assertFalse(siFollowUpDue(si.copy(nextFollowUp = "2026-12-01", status = "Not interested"), today))
        assertFalse(siFollowUpDue(si, today))
    }

    @Test
    fun statusMovesForwardWhenAContactIsLogged() {
        assertEquals("Contacted", siStatusAfterLog("New", "Call"))
        assertEquals("Met", siStatusAfterLog("New", "Meeting"))
        assertEquals("Contacted", siStatusAfterLog("Contacted", "Email"))
        assertEquals("Met", siStatusAfterLog("Met", "Call"))
        assertEquals("Working together", siStatusAfterLog("Working together", "Meeting"))
        assertEquals("Not interested", siStatusAfterLog("Not interested", "Meeting"))
    }

    @Test
    fun searchCoversEveryField() {
        assertTrue(siMatches(si, "margao"))
        assertTrue(siMatches(si, "hotels"))
        assertTrue(siMatches(si, "asha"))
        assertFalse(siMatches(si, "panaji"))
        assertTrue(siMatches(si, "  "))
    }

    @Test
    fun needsACompanyAndASaneEmail() {
        assertEquals("Add the SI company name", integratorProblem(Integrator()))
        assertEquals("Check the email address", integratorProblem(si.copy(email = "not-an-email")))
        assertEquals("", integratorProblem(si.copy(email = "asha@sample.in")))
    }
}
