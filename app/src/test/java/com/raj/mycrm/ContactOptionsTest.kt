package com.raj.mycrm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactOptionsTest {
    @Test
    fun listsMatchVtiger() {
        assertEquals(49, CONTACT_TITLES.size)
        assertEquals(28, CONTACT_DEPARTMENTS.size)
        assertEquals(CONTACT_TITLES.size, CONTACT_TITLES.toSet().size)
        assertTrue(CONTACT_TITLES.containsAll(listOf("IT HEAD", "ADMIN MANAGER", "HR MANAGER")))
        assertTrue(CONTACT_DEPARTMENTS.containsAll(listOf("IT", "HR", "ADMIN")))
    }

    @Test
    fun matchOptionIgnoresCase() {
        assertEquals("IT HEAD", matchOption(CONTACT_TITLES, "it head"))
        assertEquals("Director", matchOption(CONTACT_TITLES, " director "))
        assertNull(matchOption(CONTACT_TITLES, "Head of Security"))
        assertNull(matchOption(CONTACT_DEPARTMENTS, ""))
    }
}
