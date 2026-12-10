package com.raj.mycrm

import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** An email Raj writes once (Introduction, Follow-up ...) and sends to customers from Gmail after a visit. */
data class EmailTemplate(val id: String, val name: String, val subject: String = "", val body: String = "")

/** What a template's blanks are filled with. */
data class EmailContext(
    val name: String,
    val company: String,
    val designation: String = "",
    val date: LocalDate? = null,
    val stage: String = "",
)

/** An email ready to check in the app before Gmail opens. */
data class EmailDraft(val to: String, val ctx: EmailContext)

object EmailTemplates {
    /** Blanks a template can use; the same list is shown on the Templates screen (and in the web app). */
    val PLACEHOLDERS = listOf("{name}", "{first name}", "{company}", "{designation}", "{date}", "{stage}")

    private val dmy = DateTimeFormatter.ofPattern("dd-MM-yyyy")
    private val titles = Regex("^(mr|mrs|ms|miss|dr|shri|smt)\\.?$", RegexOption.IGNORE_CASE)
    private val blank = Regex("\\{\\s*(first\\s*name|name|company|designation|date|stage)\\s*\\}", RegexOption.IGNORE_CASE)

    /** "Mr. Rajesh Naik" -> "Rajesh". */
    fun firstName(full: String): String {
        val words = full.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val rest = if (words.size > 1 && titles.matches(words[0])) words.drop(1) else words
        return rest.firstOrNull() ?: ""
    }

    /** Fills {name}, {first name}, {company}, {designation}, {date} (dd-mm-yyyy) and {stage}. Unknown blanks stay as typed. */
    fun fill(text: String, c: EmailContext): String {
        val values = mapOf(
            "name" to c.name.trim(),
            "first name" to firstName(c.name),
            "company" to c.company.trim(),
            "designation" to c.designation.trim(),
            "date" to (c.date?.format(dmy) ?: ""),
            "stage" to c.stage.trim(),
        )
        return blank.replace(text) { m -> values[m.groupValues[1].lowercase().replace(Regex("\\s+"), " ")] ?: "" }
    }
}
