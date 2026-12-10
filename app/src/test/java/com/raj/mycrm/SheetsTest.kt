package com.raj.mycrm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

class SheetsTest {
    @Test
    fun writesBothSheets() {
        val cos = listOf(
            Company("a", "Acme & Sons <Goa>", "New", crmAccountNo = "ACC1", industry = "IT", annualRevenue = 26457900000, employees = 12, sr = 1),
            Company("b", "Beta Ltd", "Existing", sr = 2),
        )
        val visits = listOf(
            VisitRow(LocalDate.of(2026, 12, 10), "a", "Acme & Sons <Goa>", "Demo", "Ravi", "IT Head"),
            VisitRow(LocalDate.of(2026, 12, 20), "a", "Acme & Sons <Goa>", "Follow-up", "Ravi", "IT Head"),
        )
        val p = Profile("3770", "Basavaraj Hunchali", "Q3 OND (26-27)")
        val dir = File("build/test-xlsx").apply { mkdirs() }
        val today = LocalDate.of(2026, 12, 31)
        Xlsx.write(File(dir, "vertical.xlsx"), listOf(Sheets.vertical(p, cos, visits, today)))
        Xlsx.write(File(dir, "tracker.xlsx"), listOf(Sheets.tracker(cos, visits, today)))
        assertTrue(File(dir, "vertical.xlsx").length() > 500)
    }

    @Test
    fun quarters() {
        assertEquals(LocalDate.of(2026, 10, 1)..LocalDate.of(2026, 12, 31), Sheets.quarterRange("Q3 OND (26-27)"))
        assertEquals(LocalDate.of(2027, 1, 1)..LocalDate.of(2027, 3, 31), Sheets.quarterRange("Q4 JFM (26-27)"))
        assertEquals(null, Sheets.quarterRange("Q3"))
    }
}
