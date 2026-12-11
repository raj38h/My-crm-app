package com.raj.mycrm

import kotlin.math.min

/** A phone number reduced to its last 10 digits, so +91 98220 12345 and 098220-12345 match. */
fun normPhone(s: String): String = s.filter { it.isDigit() }.takeLast(10)

/** A person's name for comparing: lower case, no dots, no Mr/Ms/Mrs/Dr, single spaces. */
fun normPersonName(s: String): String =
    s.lowercase().replace(".", " ").replace(Regex("\\s+"), " ").trim()
        .replace(Regex("^(mr|ms|mrs|dr)\\s+"), "").trim()

/** Another contact that looks like the same person, and why ("phone", "email", "name"). */
data class DuplicateContact(val contact: Contact, val reasons: List<String>)

/** Other contacts with the same phone, the same email, or the same name at the same company. Never blocks a save. */
fun findDuplicateContacts(c: Contact, contacts: List<Contact>, companies: List<Company>): List<DuplicateContact> {
    val phone = normPhone(c.phone)
    val email = c.email.trim().lowercase()
    val name = normPersonName(c.name)
    return contacts.mapNotNull { o ->
        if (o.id == c.id && c.id.isNotEmpty()) return@mapNotNull null
        val reasons = mutableListOf<String>()
        val op = normPhone(o.phone)
        if (phone.length >= 8 && op.length >= 8 && phone == op) reasons += "phone"
        if (email.isNotEmpty() && email == o.email.trim().lowercase()) reasons += "email"
        if (name.isNotEmpty() && c.companyId != null && o.companyId == c.companyId && normPersonName(o.name) == name) reasons += "name"
        if (reasons.isEmpty()) null else DuplicateContact(o, reasons)
    }
}

/** "Same phone and email as Ravi Kumar" for a duplicate warning. */
fun duplicateText(d: DuplicateContact, companyName: String): String {
    val what = d.reasons.map { if (it == "name") "name at this company" else it }
    val joined = if (what.size <= 1) what.joinToString() else what.dropLast(1).joinToString(", ") + " and " + what.last()
    val where = if (companyName.isNotBlank() && "name" !in d.reasons) " ($companyName)" else ""
    return "Same $joined as ${d.contact.name}$where"
}

private val COMPANY_NOISE = setOf(
    "pvt", "private", "ltd", "limited", "llp", "inc", "co", "company", "corp", "corporation", "india", "the", "group",
)

/** A company name for comparing: lower case, & as "and", no punctuation, no Pvt/Ltd/India/… words. */
fun normCompanyName(s: String): String =
    s.lowercase()
        .replace("&", " and ")
        .replace("(i)", " ")
        .replace(Regex("[.']"), "")
        .replace(Regex("[^a-z0-9 ]"), " ")
        .split(" ")
        .filter { it.isNotBlank() && it !in COMPANY_NOISE }
        .joinToString(" ")

/** Edit distance between two strings (insert, delete or change one letter). */
fun levenshtein(a: String, b: String): Int {
    var prev = IntArray(b.length + 1) { it }
    for (i in 1..a.length) {
        val cur = IntArray(b.length + 1)
        cur[0] = i
        for (j in 1..b.length) {
            cur[j] = min(min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
        }
        prev = cur
    }
    return prev[b.length]
}

/** Companies that look like the typed name: same core name, one inside the other, or a typo or two apart. */
fun similarCompanies(name: String, companies: List<Company>, excludeId: String? = null): List<Company> {
    val n = normCompanyName(name)
    if (n.isEmpty()) return emptyList()
    return companies.filter { c ->
        if (excludeId != null && c.id == excludeId) return@filter false
        val m = normCompanyName(c.name)
        if (m.isEmpty()) return@filter false
        val short = if (n.length <= m.length) n else m
        val long = if (n.length <= m.length) m else n
        n == m || (short.length >= 4 && long.contains(short)) || (n.length >= 6 && m.length >= 6 && levenshtein(n, m) <= 2)
    }
}
