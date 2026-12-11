package com.raj.mycrm

/** Search results, grouped like the screen shows them (at most [SEARCH_LIMIT] per group). */
data class SearchResults(
    val companies: List<Company> = emptyList(),
    val contacts: List<Contact> = emptyList(),
    val visits: List<VisitRow> = emptyList(),
    val deals: List<Deal> = emptyList(),
    val quotes: List<Quote> = emptyList(),
) {
    val isEmpty get() = companies.isEmpty() && contacts.isEmpty() && visits.isEmpty() && deals.isEmpty() && quotes.isEmpty()
}

const val SEARCH_LIMIT = 50

/** True when every word of the query is somewhere in the record's fields (any case). */
private fun hit(words: List<String>, vararg fields: String): Boolean {
    val text = fields.joinToString(" ").lowercase()
    return words.all { text.contains(it) }
}

/** Searches everything loaded in the app. Visits come newest first. */
fun searchAll(
    q: String,
    companies: List<Company>,
    contacts: List<Contact>,
    visits: List<VisitRow>,
    opportunities: List<Deal>,
    quotes: List<Quote>,
): SearchResults {
    val words = q.lowercase().split(Regex("\\s+")).filter { it.isNotBlank() }
    if (words.isEmpty()) return SearchResults()
    return SearchResults(
        companies = companies.filter {
            hit(words, it.name, it.city, it.compCameras, it.compTelecom, it.compAccess, it.crmAccountNo)
        }.take(SEARCH_LIMIT),
        contacts = contacts.filter { hit(words, it.name, it.phone, it.email, it.designation, it.department) }.take(SEARCH_LIMIT),
        visits = visits.filter { hit(words, it.companyName, it.contact, it.stage, it.feedback, it.nextAction) }
            .sortedByDescending { it.date }.take(SEARCH_LIMIT),
        deals = opportunities.filter { hit(words, it.product, it.notes, it.category) }.take(SEARCH_LIMIT),
        quotes = quotes.filter { hit(words, it.quoteNo, it.products, it.notes, it.companyName) }.take(SEARCH_LIMIT),
    )
}
