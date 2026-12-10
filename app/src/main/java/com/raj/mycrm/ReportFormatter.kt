package com.raj.mycrm

import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Builds the WhatsApp "Today's Plan" message in Raj's reporting format. */
object ReportFormatter {
    private val dateFormat = DateTimeFormatter.ofPattern("dd-MM-yy")

    fun format(date: LocalDate, visits: List<Visit>): String {
        val sb = StringBuilder()
        sb.append("Today's Plan\n")
        sb.append("Date: ").append(date.format(dateFormat)).append('\n')
        visits.forEachIndexed { i, v ->
            val n = (i + 1).toString().padStart(2, '0')
            sb.append('\n')
            sb.append("*").append(n).append(".Customer Name :*").append(v.companyName.trim()).append('\n')
            sb.append("Type of Customer : ").append(v.customerType).append('\n')
            sb.append("Type of Visit/Stage : ").append(v.visitStage.trim()).append('\n')
            sb.append("Meeting time : ").append(v.meetingTime.trim()).append('\n')
            sb.append("Contact Person Name : ").append(v.contactName.trim()).append('\n')
            sb.append("Designation : ").append(v.designation.trim()).append('\n')
            sb.append("Consultant/Project Name: ").append(v.consultant.trim()).append('\n')
        }
        return sb.toString().trimEnd()
    }

    /** The evening "Today's Report": what happened at each visit, with contact details and feedback. */
    fun report(date: LocalDate, visits: List<Visit>, accountNo: (String?) -> String): String {
        val sb = StringBuilder()
        sb.append("Today's Report\n")
        sb.append("Date: ").append(date.format(dateFormat)).append('\n')
        visits.forEachIndexed { i, v ->
            val n = (i + 1).toString().padStart(2, '0')
            sb.append('\n')
            sb.append("*").append(n).append(".Customer Name :*").append(v.companyName.trim()).append('\n')
            sb.append("A/C ID : ").append(accountNo(v.companyId)).append('\n')
            sb.append("Type of Customer : ").append(v.customerType).append('\n')
            sb.append("Type of Visit/Stage : ").append(v.visitStage.trim()).append('\n')
            sb.append("Visit Status : ").append(v.status.ifBlank { "Visited" }).append('\n')
            sb.append("Meeting time : ").append(v.meetingTime.trim()).append('\n')
            sb.append("Contact Person Name : ").append(v.contactName.trim()).append('\n')
            sb.append("Department : ").append(v.department.trim()).append('\n')
            sb.append("Designation : ").append(v.designation.trim()).append('\n')
            sb.append("Contact No : ").append(v.contactPhone.trim()).append('\n')
            sb.append("Email ID : ").append(v.contactEmail.trim()).append('\n')
            sb.append("Consultant/Project Name: ").append(v.consultant.trim()).append('\n')
            sb.append("Feedback : ").append(v.feedback.trim()).append('\n')
            sb.append("Next Action : ").append(v.nextAction.trim()).append('\n')
            sb.append("Next Follow-up Date : ").append(v.nextDate.trim()).append('\n')
        }
        return sb.toString().trimEnd()
    }
}
