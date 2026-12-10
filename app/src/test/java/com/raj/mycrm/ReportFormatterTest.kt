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

    @Test
    fun formatsDailyReport() {
        val text = ReportFormatter.report(
            LocalDate.of(2026, 12, 10),
            listOf(
                Visit("c1", "Acme Ltd", "New", "Demo", "11:00 AM", "A Person", "Manager",
                    feedback = "Liked the demo", nextAction = "Send quote", nextDate = "17-12-26",
                    contactPhone = "99999", contactEmail = "a@b.c"),
                Visit(null, "Beta Co", status = "Rescheduled"),
            ),
        ) { if (it == "c1") "ACC1" else "" }
        val expected = """
            Today's Report
            Date: 10-12-26

            *01.Customer Name :*Acme Ltd
            A/C ID : ACC1
            Type of Customer : New
            Type of Visit/Stage : Demo
            Visit Status : Visited
            Meeting time : 11:00 AM
            Contact Person Name : A Person
            Department : 
            Designation : Manager
            Contact No : 99999
            Email ID : a@b.c
            Consultant/Project Name: 
            Feedback : Liked the demo
            Next Action : Send quote
            Next Follow-up Date : 17-12-26

            *02.Customer Name :*Beta Co
            A/C ID : 
            Type of Customer : Existing
            Type of Visit/Stage : 
            Visit Status : Rescheduled
            Meeting time : 
            Contact Person Name : 
            Department : 
            Designation : 
            Contact No : 
            Email ID : 
            Consultant/Project Name: 
            Feedback : 
            Next Action : 
            Next Follow-up Date :
        """.trimIndent()
        assertEquals(expected, text)
    }
}
