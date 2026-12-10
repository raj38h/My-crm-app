package com.raj.mycrm

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class ReportFormatterTest {
    @Test
    fun formatsTwoVisits() {
        val text = ReportFormatter.format(
            LocalDate.of(2026, 12, 10),
            listOf(
                Visit(null, "Acme Ltd", "New", "Demo", "11:00 AM", "Ravi Shah", "IT Head", "Tower B"),
                Visit(null, "Beta Corp", "Existing", "Follow-up", "3:30 PM", "Meena", "Admin", ""),
            ),
        )
        val expected = """
            Today's Plan
            Date: 10-12-26

            *01.Customer Name :*Acme Ltd
            Type of Customer : New
            Type of Visit/Stage : Demo
            Meeting time : 11:00 AM
            Contact Person Name : Ravi Shah
            Designation : IT Head
            Consultant/Project Name: Tower B

            *02.Customer Name :*Beta Corp
            Type of Customer : Existing
            Type of Visit/Stage : Follow-up
            Meeting time : 3:30 PM
            Contact Person Name : Meena
            Designation : Admin
            Consultant/Project Name:
        """.trimIndent()
        assertEquals(expected, text)
    }
}
