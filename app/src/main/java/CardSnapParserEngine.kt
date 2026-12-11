import android.util.Log

data class ParsedCardFields(
    val fullName: String = "",
    val jobTitle: String = "",
    val department: String = "",
    val company: String = "",
    val workPhone: String = "",
    val mobilePhone: String = "",
    val fax: String = "",
    val email: String = "",
    val website: String = "",
    val address: String = "",
    val notes: String = ""
)

object CardSnapParserEngine {
    private const val TAG = "CardSnapOcr"

    private val titleKeywords = setOf(
        "ceo", "cto", "cfo", "coo", "president", "vp", "vice", "director",
        "deputy", "senior", "junior", "assistant", "manager", "negotiator",
        "engineer", "developer", "consultant", "specialist", "analyst",
        "partner", "founder", "co-founder", "coordinator", "officer",
        "advisor", "adviser", "lead", "head", "chief", "secretary"
    )

    private val orgOrDeptKeywords = setOf(
        "ministry", "bureau", "office", "department", "dept", "division",
        "section", "committee", "council", "agency", "authority", "board",
        "inc", "llc", "ltd", "corp", "corporation", "company", "co.",
        "group", "holdings", "technologies", "technology", "solutions",
        "systems", "enterprises", "university", "institute", "laboratory", "labs"
    )

    private val addressKeywords = setOf(
        "street", "st", "avenue", "ave", "road", "rd", "boulevard", "blvd",
        "lane", "ln", "drive", "dr", "floor", "fl", "building", "bldg",
        "suite", "ste", "chome", "ku", "shi", "ken", "to", "fu", "japan",
        "tokyo", "osaka", "kyoto", "yokohama", "usa", "uk"
    )

    private val knownSecondLevelTlds = setOf(
        "go", "co", "ac", "or", "ne", "ed", "gov", "edu", "org", "com", "net"
    )

    private val knownTopLevelTlds = setOf(
        "jp", "uk", "us", "ca", "au", "de", "fr", "sg", "in", "kr", "cn",
        "com", "net", "org", "edu", "gov", "io", "ai", "co"
    )

    /**
     * Repairs common OCR glitches in email addresses and preserves country/multi-part TLDs
     * such as `.go.jp` or `.co.uk`.
     */
    fun extractAndCleanEmail(text: String): String {
        if (text.isBlank()) return ""

        val afterLabel = Regex("(?i)(?:e-?mail|email|mail)\\s*[:\\-]?\\s*(.+)")
            .find(text)?.groupValues?.get(1) ?: text

        val candidateSlice = afterLabel
            .split(Regex("(?i)\\b(?:tel|phone|mob|mobile|fax|http|https|www\\.)\\b"))
            .firstOrNull() ?: afterLabel

        // Normalize spacing around '@' and '.' while preserving word boundaries before trailing TLDs
        var normalized = candidateSlice
            .trim()
            .replace(Regex("\\s*@\\s*"), "@")
            .replace(Regex("\\s*\\.\\s*"), ".")

        // If a 2-3 letter TLD was split by whitespace (e.g., "env.go jp" -> "env.go.jp"), join it
        normalized = normalized.replace(Regex("(\\.[A-Za-z]{2,4})\\s+([A-Za-z]{2,4})\\b")) { m ->
            val firstPart = m.groupValues[1].removePrefix(".").lowercase()
            val secondPart = m.groupValues[2].lowercase()
            if (firstPart in knownSecondLevelTlds || secondPart in knownTopLevelTlds) {
                ".${firstPart}.${secondPart}"
            } else {
                m.value
            }
        }

        // Collapse stray spaces inside the local part or domain without eating following words
        normalized = Regex("[A-Za-z0-9._%+\\-\\s]+@[A-Za-z0-9.\\-\\s]+")
            .find(normalized)
            ?.value
            ?.replace(Regex("\\s+"), "")
            ?.trim(',', ';', ':', ')', '(', ']', '[', '"', '\'')
            ?: return ""

        val cleaned = normalized.lowercase().trimEnd('.')
        val validEmail = Regex("^[a-z0-9._%+\\-]+@[a-z0-9.\\-]+\\.[a-z]{2,}$")
        return if (validEmail.matches(cleaned)) cleaned else ""
    }

    /**
     * Returns true if a number pattern looks like a postal/ZIP code rather than a phone number.
     */
    fun isPostalCodeToken(token: String, line: String): Boolean {
        val trimmed = token.trim()
        // Japanese postal code (e.g. 100-8975) or 5-digit ZIP without phone prefix
        if (Regex("^\\d{3}-\\d{4}$").matches(trimmed)) {
            val hasPhoneHint = Regex("(?i)\\b(tel|phone|mob|mobile|fax|call)\\b").containsMatchIn(line)
            return !hasPhoneHint
        }
        if (Regex("^\\d{5}$").matches(trimmed)) {
            val hasPhoneHint = Regex("(?i)\\b(tel|phone|mob|mobile|fax|call)\\b").containsMatchIn(line)
            val hasAddressHint = addressKeywords.any { kw ->
                Regex("(?i)\\b${Regex.escape(kw)}\\b").containsMatchIn(line)
            }
            return !hasPhoneHint && hasAddressHint
        }
        return false
    }

    fun isAddressLine(line: String): Boolean {
        val lower = line.lowercase()
        val hasPostalPattern = Regex("\\b\\d{3}-\\d{4}\\b|\\b\\d{5}(?:-\\d{4})?\\b").containsMatchIn(lower)
        val hasStreetNumberPattern = Regex("\\b\\d+[\\-–]\\d+[\\-–]?\\d*\\b").containsMatchIn(lower)
        val keywordHits = addressKeywords.count { kw ->
            Regex("(?i)\\b${Regex.escape(kw)}\\b").containsMatchIn(lower)
        }
        return hasPostalPattern || keywordHits >= 2 || (hasStreetNumberPattern && keywordHits >= 1)
    }

    fun isTitleLine(line: String): Boolean {
        val words = line.lowercase()
            .split(Regex("[^a-z0-9\\-]+"))
            .filter { it.isNotBlank() }
        if (words.isEmpty() || words.size > 7) return false
        if (line.contains("@") || line.any { it.isDigit() }) return false
        return words.any { it in titleKeywords }
    }

    fun isOrgOrDeptLine(line: String): Boolean {
        val words = line.lowercase()
            .split(Regex("[^a-z0-9.&\\-]+"))
            .filter { it.isNotBlank() }
        if (words.isEmpty()) return false
        return words.any { it in orgOrDeptKeywords }
    }

    fun isPersonNameCandidate(line: String): Boolean {
        val trimmed = line.trim().trimEnd(',')
        if (trimmed.isEmpty() || trimmed.length > 50) return false
        if (trimmed.contains("@") || trimmed.any { it.isDigit() }) return false
        if (isTitleLine(trimmed) || isOrgOrDeptLine(trimmed) || isAddressLine(trimmed)) return false

        val words = trimmed.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.size !in 2..4) return false

        // Reject lines ending with conjunctions like "and" / "&"
        val lastLower = words.last().lowercase().trim(',')
        if (lastLower == "and" || lastLower == "&" || lastLower == "of") return false

        return words.all { w ->
            val letters = w.filter { it.isLetter() }
            letters.length >= 2
        }
    }

    fun parseLines(rawLines: List<String>, lineHeights: Map<String, Int> = emptyMap()): ParsedCardFields {
        val lines = rawLines.map { it.trim() }.filter { it.isNotEmpty() }

        var email = ""
        val phones = mutableListOf<String>()
        val extraPhoneNotes = mutableListOf<String>()
        val addressParts = mutableListOf<String>()
        val titleParts = mutableListOf<String>()
        val deptParts = mutableListOf<String>()
        val companyParts = mutableListOf<String>()
        val nameCandidates = mutableListOf<String>()

        for (line in lines) {
            if (email.isEmpty()) {
                val foundEmail = extractAndCleanEmail(line)
                if (foundEmail.isNotEmpty()) {
                    email = foundEmail
                }
            }

            // Extract phone numbers while skipping postal codes
            val phoneMatches = Regex("(?:\\+\\d{1,3}[\\s\\-]?|\\b0\\d{1,4}[\\s\\-]?)[\\d\\s\\-]{5,14}\\d|\\b\\d{3,4}[\\s\\-]\\d{4}\\b")
                .findAll(line)
                .map { it.value.trim() }
                .toList()

            for (pm in phoneMatches) {
                if (isPostalCodeToken(pm, line)) continue
                val normalizedPhone = pm.replace(Regex("\\s+"), "-")
                if (normalizedPhone !in phones) {
                    phones.add(normalizedPhone)
                }
            }

            when {
                isAddressLine(line) -> {
                    // Strip trailing e-mail/tel portion if OCR merged them onto one line
                    val addrOnly = line
                        .replace(Regex("(?i)\\b(?:tel|phone|e-?mail|email)\\b.*$"), "")
                        .trim()
                        .trimEnd(',')
                    if (addrOnly.isNotEmpty()) addressParts.add(addrOnly)
                }
                isTitleLine(line) -> {
                    titleParts.add(line.trim().trimEnd(','))
                }
                isPersonNameCandidate(line) -> {
                    nameCandidates.add(line.trim().trimEnd(','))
                }
                isOrgOrDeptLine(line) -> {
                    val cleanedLine = line.trim().trimEnd(',')
                    val lower = cleanedLine.lowercase()
                    val isTopOrg = lower.startsWith("ministry ") ||
                            lower.endsWith(" inc") || lower.endsWith(" inc.") ||
                            lower.endsWith(" llc") || lower.endsWith(" ltd") || lower.endsWith(" ltd.") ||
                            lower.endsWith(" corp") || lower.endsWith(" corp.") || lower.endsWith(" corporation")
                    if (isTopOrg && companyParts.isEmpty()) {
                        companyParts.add(cleanedLine)
                    } else {
                        deptParts.add(cleanedLine)
                    }
                }
                else -> {
                    // Fallback bucket for remaining lines
                    if (companyParts.isEmpty()) {
                        companyParts.add(line.trim().trimEnd(','))
                    } else {
                        deptParts.add(line.trim().trimEnd(','))
                    }
                }
            }
        }

        val emailLocal = email.substringBefore("@", "").lowercase()
        val bestName = nameCandidates.maxByOrNull { candidate ->
            var score = lineHeights[candidate] ?: 0
            val words = candidate.split(Regex("\\s+"))
            if (words.size in 2..3) score += 20
            if (emailLocal.isNotEmpty() && words.any { w ->
                    val token = w.lowercase().filter { it.isLetter() }
                    token.length >= 3 && emailLocal.contains(token)
                }
            ) {
                score += 35
            }
            score
        } ?: ""

        val workPhone = phones.firstOrNull() ?: ""
        if (phones.size > 1) {
            phones.drop(1).forEach { extraPhoneNotes.add("Extra Number: $it") }
        }

        val parsed = ParsedCardFields(
            fullName = bestName,
            jobTitle = titleParts.joinToString(" ").replace(Regex("\\s+"), " ").trim(),
            department = deptParts.joinToString(", ").replace(Regex("\\s+"), " ").trim(),
            company = companyParts.joinToString(", ").replace(Regex("\\s+"), " ").trim(),
            workPhone = workPhone,
            email = email,
            address = addressParts.joinToString(", ").replace(Regex("\\s+"), " ").trim(),
            notes = extraPhoneNotes.joinToString(" | ")
        )

        Log.d(
            TAG,
            "[FixedParser] name=${parsed.fullName} | title=${parsed.jobTitle} | dept=${parsed.department} | " +
                    "company=${parsed.company} | workPhone=${parsed.workPhone} | email=${parsed.email} | " +
                    "address=${parsed.address} | notes=${parsed.notes}"
        )
        return parsed
    }
}