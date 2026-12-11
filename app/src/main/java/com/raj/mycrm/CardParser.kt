package com.raj.mycrm

/** What was read off a business card. title is a Vtiger Title option or blank. */
data class CardInfo(
    val name: String = "",
    val phones: List<String> = emptyList(),
    val emails: List<String> = emptyList(),
    val title: String = "",
    val company: String = "",
    val website: String = "",
) {
    /** The same shape as a phone contact, so the form fills the same way (empty fields only). */
    fun toPhoneContact() = PhoneContact(name, phones, emails, company, title)
}

private val EMAIL = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
private val WEBSITE = Regex(
    "(?i)(?<![@\\w.-])((?:https?://)?(?:www\\.)?[a-z0-9][a-z0-9-]*(?:\\.[a-z0-9-]+)*\\.(?:co\\.in|com|in|net|org|biz|info|io|co)(?![a-z0-9-])(?:/[^\\s]*)?)(?![\\w.-]*@)"
)
private val PHONE = Regex("\\+?\\d[\\d\\s()-]{8,}\\d")

/**
 * Card wording -> Vtiger Title. Each rule lists ways of saying it; a way is a set of words that must all be on the
 * line. The most specific rules come first, so "Sr. Manager" wins over "Manager".
 */
private val TITLE_RULES: List<Pair<List<List<String>>, String>> = listOf(
    listOf(listOf("managing director"), listOf("md", "ceo")) to "MANAGING DIRECTOR",
    listOf(listOf("chief executive officer"), listOf("ceo")) to "CEO",
    listOf(listOf("sr vice president"), listOf("senior vice president"), listOf("svp")) to "SR. VICE PRESIDENT",
    listOf(listOf("asst vice president"), listOf("assistant vice president"), listOf("avp")) to "ASST. VICE PRESIDENT",
    listOf(listOf("vice president"), listOf("vp")) to "VICE PRESIDENT",
    listOf(listOf("assistant general manager"), listOf("asst general manager")) to "ASSISTANT GENERAL MANAGER",
    listOf(listOf("deputy general manager"), listOf("dy general manager")) to "DY. GENERAL MANAGER",
    listOf(listOf("general manager")) to "GENERAL MANAGER",
    listOf(listOf("it head"), listOf("head it"), listOf("head of it"), listOf("head", "information technology")) to "IT HEAD",
    listOf(listOf("hr", "manager"), listOf("human resource", "manager"), listOf("human resources", "manager")) to "HR MANAGER",
    listOf(listOf("purchase manager"), listOf("purchase", "manager")) to "PURCHASE MANAGER",
    listOf(listOf("purchase officer")) to "PURCHASE OFFICER",
    listOf(listOf("admin manager"), listOf("administration manager")) to "ADMIN MANAGER",
    listOf(listOf("business development manager")) to "BUSINESS DEVELOPMENT MANAGER",
    listOf(listOf("sr manager"), listOf("senior manager")) to "SR. MANAGER",
    listOf(listOf("asst manager"), listOf("assistant manager")) to "ASST. MANAGER",
    listOf(listOf("dy manager"), listOf("deputy manager")) to "DY. MANAGER",
    listOf(listOf("store manager")) to "STORE MANAGER",
    listOf(listOf("area manager")) to "AREA MANAGER",
    listOf(listOf("sales manager")) to "Sales Manager",
    listOf(listOf("sales director")) to "SALES DIRECTOR",
    listOf(listOf("executive director")) to "EXEC. DIRECTOR",
    listOf(listOf("director")) to "Director",
    listOf(listOf("manager")) to "MANAGER",
    listOf(listOf("sr engineer"), listOf("senior engineer")) to "SR. ENGINEER",
    listOf(listOf("sr executive"), listOf("senior executive")) to "SR. EXECUTIVE",
    listOf(listOf("engineer"), listOf("executive")) to "ENGINEER/EXECUTIVE",
    listOf(listOf("owner"), listOf("proprietor")) to "OWNER/PROPRIETOR",
    listOf(listOf("chairman")) to "CHAIRMAN",
    listOf(listOf("president")) to "PRESIDENT",
    listOf(listOf("principal"), listOf("dean")) to "PRINCIPAL/DEAN",
    listOf(listOf("professor")) to "PROFESSOR",
    listOf(listOf("coordinator"), listOf("co ordinator")) to "CO-ORDINATOR",
    listOf(listOf("consultant")) to "CONSULTANT",
)

/** A line as words only: lower case, punctuation as spaces. */
private fun words(line: String) = " " + line.lowercase().replace(Regex("[^a-z]+"), " ").trim() + " "

/** Index of the most specific title rule the line matches, or -1. */
private fun titleRule(line: String): Int {
    val w = words(line)
    return TITLE_RULES.indexOfFirst { (ways, _) -> ways.any { way -> way.all { w.contains(" $it ") } } }
}

private val COMPANY_WORDS = listOf(
    "ltd", "limited", "pvt", "private", "llp", "inc", "industries", "technologies", "pharma", "hospital", "hotel",
    "resort", "university", "college",
)
private val LEGAL_WORDS = setOf("ltd", "limited", "pvt", "private", "llp", "inc")

/**
 * One run of digits from the card as phone numbers (10+ digits each). Two numbers printed with single spaces
 * between them come as one run, so a long run is cut where the digits first reach 10.
 */
private fun splitPhones(run: String): List<String> {
    val all = cleanPhone(run)
    val digits = all.count { it.isDigit() }
    if (digits < 10) return emptyList()
    if (digits <= 13) return listOf(all)
    val out = mutableListOf<String>()
    var acc = ""
    for (tok in run.trim().split(Regex("\\s+"))) {
        acc += tok
        if (acc.count { it.isDigit() } >= 10) { out += cleanPhone(acc); acc = "" }
    }
    return out
}

/** Reads a business card's text (from on-device OCR) into contact fields. Anything unsure is left blank. */
fun parseCard(ocrText: String): CardInfo {
    val lines = ocrText.lines().map { it.trim() }.filter { it.isNotEmpty() }
    val emails = EMAIL.findAll(ocrText).map { it.value.trimEnd('.') }.distinct().toList()
    val noEmails = lines.map { EMAIL.replace(it, " ") }
    val website = noEmails.flatMap { l -> WEBSITE.findAll(l).map { it.groupValues[1] }.toList() }
        .map { it.trimEnd('.', ',', '/').lowercase() }
        .sortedByDescending { it.startsWith("www.") || it.startsWith("http") }
        .firstOrNull() ?: ""
    val phones = noEmails.flatMap { l ->
        WEBSITE.replace(l, " ").split(Regex("[,/|;]|\\s{3,}")).flatMap { part ->
            PHONE.findAll(part).flatMap { splitPhones(it.value) }.toList()
        }
    }.distinct()

    // Title: the most specific match on any line.
    var titleLine = -1
    var titleIdx = Int.MAX_VALUE
    lines.forEachIndexed { i, l ->
        if ('@' in l) return@forEachIndexed
        val r = titleRule(l)
        if (r >= 0 && r < titleIdx) { titleIdx = r; titleLine = i }
    }
    val title = if (titleLine >= 0) matchOption(CONTACT_TITLES, TITLE_RULES[titleIdx].second) ?: "" else ""

    // Company: a line with a company word, preferring one with Pvt/Ltd/LLP.
    fun companyWords(l: String) = words(l).trim().split(" ").filter { it in COMPANY_WORDS }
    val companyLine = lines.indices.filter { '@' !in lines[it] && companyWords(lines[it]).isNotEmpty() }
        .maxByOrNull { i -> if (companyWords(lines[i]).any { it in LEGAL_WORDS }) 2 else 1 } ?: -1
    // maxByOrNull keeps the first of equal ones, so the top line wins a tie.
    val company = if (companyLine >= 0) lines[companyLine] else ""

    // Name: the first line of 2-4 plain words that is not the company or a job title.
    val nameLine = lines.indices.firstOrNull { i ->
        val l = lines[i]
        val ws = l.split(Regex("\\s+"))
        i != companyLine && i != titleLine && titleRule(l) < 0 && ws.size in 2..4 &&
            ws.all { Regex("[A-Za-z][A-Za-z.']*").matches(it) } && companyWords(l).isEmpty()
    }
    val name = nameLine?.let { i ->
        val l = lines[i]
        if (l == l.uppercase()) l.lowercase().split(" ").joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } } else l
    } ?: ""
    return CardInfo(name, phones, emails, title, company, website)
}
