package jp.meishireader.app

data class ParsedCardFields(
    val fullName: String = "",
    val phoneticName: String = "",
    val jobTitle: String = "",
    val department: String = "",
    val company: String = "",
    val workPhone: String = "",
    val mobilePhone: String = "",
    val fax: String = "",
    val email: String = "",
    val website: String = "",
    val linkedin: String = "",
    val address: String = "",
    val notes: String = "",
    val fieldConfidence: Map<String, Float?> = emptyMap()
)

fun normalizeLinkedInUrl(input: String): String {
    val trimmed = input.trim()
    if (trimmed.isEmpty()) return ""

    val handleRegex = Regex("""(?:https?://)?(?:www\.)?linkedin\.com/in/([a-zA-Z0-9\-_%.]+)(?:[/?#].*)?""", RegexOption.IGNORE_CASE)
    val match = handleRegex.find(trimmed)
    if (match != null) {
        val handle = match.groupValues[1].trim('/', '?', '#', '.')
        if (handle.isNotEmpty()) {
            return "https://www.linkedin.com/in/$handle"
        }
    }

    val otherLinkedinRegex = Regex("""(?:https?://)?(?:www\.)?linkedin\.com/([a-zA-Z0-9\-_%./]+)(?:[/?#].*)?""", RegexOption.IGNORE_CASE)
    val otherMatch = otherLinkedinRegex.find(trimmed)
    if (otherMatch != null) {
        val path = otherMatch.groupValues[1].trim('/', '?', '#')
        if (path.isNotEmpty()) {
            return "https://www.linkedin.com/$path"
        }
    }

    val pureHandleRegex = Regex("""^[a-zA-Z0-9\-_%.]{2,100}$""")
    if (pureHandleRegex.matches(trimmed) && !trimmed.contains("http") && !trimmed.contains("www.")) {
        return "https://www.linkedin.com/in/$trimmed"
    }

    return trimmed
}

private val invalidHandleSuffixes = setOf(
    "com", "net", "org", "jp", "co", "io", "info", "biz", "edu", "gov", "ac", "or"
)

fun isValidLinkedInInput(input: String): Boolean {
    val trimmed = input.trim()
    if (trimmed.isEmpty()) return true

    val lower = trimmed.lowercase()

    if (lower.contains("linkedin.com/")) {
        val norm = normalizeLinkedInUrl(trimmed)
        return norm.startsWith("https://www.linkedin.com/")
    }

    if (lower.contains("http") || lower.contains("www.")) {
        return false
    }

    val lastDotPart = lower.substringAfterLast(".", "")
    if (lastDotPart in invalidHandleSuffixes) {
        return false
    }

    val pureHandleRegex = Regex("""^[a-zA-Z0-9\-_%.]{2,100}$""")
    return pureHandleRegex.matches(trimmed)
}

fun linkedinForExport(input: String): String {
    val trimmed = input.trim()
    if (trimmed.isEmpty()) return ""
    if (!isValidLinkedInInput(trimmed)) return ""
    val norm = normalizeLinkedInUrl(trimmed)
    return if (norm.startsWith("https://www.linkedin.com/")) norm else ""
}

object MeishiReaderParserEngine {

    private val titleKeywords = setOf(
        "ceo", "cto", "cfo", "coo", "president", "vp", "vice president", "director",
        "deputy", "senior", "junior", "assistant", "manager", "negotiator",
        "engineer", "developer", "consultant", "specialist", "analyst",
        "partner", "founder", "co-founder", "coordinator", "officer",
        "advisor", "adviser", "lead", "head", "chief", "secretary", "executive",
        "代表取締役社長", "代表取締役", "専務取締役", "常務取締役", "取締役", "社長", "副社長",
        "専務", "常務", "理事", "部長", "課長", "係長", "主任", "技師", "代表", "創業者", "執行役員",
        "研究員", "主任研究員", "上席研究員", "フェロー", "アナリスト"
    )

    private val orgFormKeywords = setOf(
        "株式会社", "有限会社", "合同会社", "合資会社", "合名会社", "一般社団法人", "独立行政法人", "npo法人",
        "(株)", "(有)", "（株）", "（有）", "㈱", "㈲",
        "inc", "inc.", "llc", "ltd", "ltd.", "corp", "corp.", "corporation", "company", "co.", "co., ltd.",
        "group", "holdings", "technologies", "technology", "solutions", "systems", "enterprises",
        "university", "institute", "laboratory", "labs",
        "省", "庁", "府"
    )

    private val deptKeywords = setOf(
        "営業部", "開発部", "総務部", "人事部", "企画部", "技術部", "事業部", "製造部", "本部", "局", "課", "室",
        "営業課", "開発課", "総務課", "人事課", "企画課", "技術課",
        "department", "dept", "division", "section", "team", "bureau", "office", "committee", "council"
    )

    private val englishAddressKeywords = setOf(
        "street", "st", "avenue", "ave", "road", "rd", "boulevard", "blvd",
        "lane", "ln", "drive", "dr", "floor", "fl", "building", "bldg",
        "tower", "suite", "ste", "japan", "tokyo", "osaka", "kyoto", "yokohama", "usa", "uk",
        "hills", "business", "plaza", "centre", "center"
    )

    private val knownSecondLevelTlds = setOf(
        "go", "co", "ac", "or", "ne", "ed", "gov", "edu", "org", "com", "net"
    )

    private val knownTopLevelTlds = setOf(
        "jp", "uk", "us", "ca", "au", "de", "fr", "sg", "in", "kr", "cn",
        "com", "net", "org", "edu", "gov", "io", "ai", "co"
    )

    fun normalizeFullWidth(input: String): String {
        return input.map { ch ->
            when (ch) {
                in '０'..'９' -> ((ch - '０') + '0'.code).toChar()
                in 'Ａ'..'Ｚ' -> ((ch - 'Ａ') + 'A'.code).toChar()
                in 'ａ'..'ｚ' -> ((ch - 'ａ') + 'a'.code).toChar()
                '－', '‐', '–', '—' -> '-'
                '：' -> ':'
                '＠' -> '@'
                '．' -> '.'
                '　' -> ' '
                else -> ch
            }
        }.joinToString("")
    }

    fun extractAndCleanEmail(text: String): String {
        if (text.isBlank()) return ""
        val normalizedInput = normalizeFullWidth(text)

        val afterLabel = Regex("(?i)(?:e-?mail|email|mail)\\s*[:\\-]?\\s*(.+)")
            .find(normalizedInput)?.groupValues?.get(1) ?: normalizedInput

        val candidateSlice = afterLabel
            .split(Regex("(?i)\\b(?:tel|phone|mob|mobile|fax|http|https|www\\.)\\b"))
            .firstOrNull() ?: afterLabel

        var normalized = candidateSlice
            .trim()
            .replace(Regex("\\s*@\\s*"), "@")
            .replace(Regex("\\s*\\.\\s*"), ".")

        normalized = normalized.replace(Regex("(\\.[A-Za-z]{2,4})\\s+([A-Za-z]{2,4})\\b")) { m ->
            val firstPart = m.groupValues[1].removePrefix(".").lowercase()
            val secondPart = m.groupValues[2].lowercase()
            if (firstPart in knownSecondLevelTlds || secondPart in knownTopLevelTlds) {
                ".${firstPart}.${secondPart}"
            } else {
                m.value
            }
        }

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

    fun isPostalCodeToken(token: String, line: String): Boolean {
        val trimmed = normalizeFullWidth(token.trim())
        if (Regex("^(?:〒)?\\d{3}-\\d{4}$").matches(trimmed)) {
            val hasPhoneHint = Regex("(?i)(?:tel|phone|mob|mobile|cell|fax|call|電話|携帯|ファックス)\\b").containsMatchIn(line)
            val hasAddressHint = line.contains("〒") ||
                    listOf("東京都", "大阪府", "京都府", "北海道", "県", "市", "区", "町", "村", "tokyo", "japan", "osaka", "ku", "street", "st", "tower", "building").any { line.contains(it, ignoreCase = true) }
            return !hasPhoneHint && hasAddressHint
        }
        if (Regex("^\\d{5}$").matches(trimmed)) {
            val hasPhoneHint = Regex("(?i)(?:tel|phone|mob|mobile|cell|fax|call)\\b").containsMatchIn(line)
            val hasAddressHint = englishAddressKeywords.any { kw ->
                Regex("\\b${Regex.escape(kw)}\\b", RegexOption.IGNORE_CASE).containsMatchIn(line)
            }
            return !hasPhoneHint && hasAddressHint
        }
        return false
    }

    fun isAddressLine(line: String): Boolean {
        val norm = normalizeFullWidth(line)
        val lower = norm.lowercase()
        val hasExplicitPostalSymbol = norm.contains("〒")
        val hasJpPostalCode = Regex("〒\\d{3}-\\d{4}|\\b\\d{3}-\\d{4}\\b").containsMatchIn(norm) && (hasExplicitPostalSymbol || listOf("東京都", "大阪府", "京都府", "北海道", "県", "市", "区", "町", "村", "tokyo", "japan", "minato-ku", "ku").any { norm.contains(it, ignoreCase = true) })
        val hasHyphenatedNumber = Regex("\\b\\d+[\\-–]\\d+[\\-–]?\\d*\\b").containsMatchIn(norm)
        val hasDigitPrefixAddress = Regex("(?i)\\b\\d+\\s+[A-Za-z0-9\\s.,-]*\\b(?:street|st|avenue|ave|road|rd|boulevard|blvd|lane|ln|drive|dr|way|suite|ste|floor|fl|building|bldg|tower)\\b").containsMatchIn(norm)

        val englishHits = englishAddressKeywords.count { kw ->
            Regex("\\b${Regex.escape(kw)}\\b", RegexOption.IGNORE_CASE).containsMatchIn(lower)
        }
        val explicitJapaneseHits = listOf("〒", "東京都", "大阪府", "京都府", "北海道", "丁目", "番地", "ビル", "階", "合同庁舎")
            .count { norm.contains(it) }
        val hasJpCityTownBuildingPattern = Regex("[\\u4E00-\\u9FFF]{1,6}(?:都道府県|市|区|町|村)[\\u4E00-\\u9FFF]*\\d+").containsMatchIn(norm)

        return hasJpPostalCode || hasDigitPrefixAddress || explicitJapaneseHits >= 1 || englishHits >= 2 ||
                (hasHyphenatedNumber && englishHits >= 1) ||
                hasJpCityTownBuildingPattern
    }

    fun isTitleLine(line: String): Boolean {
        if (line.contains("@") || line.contains("://") || line.contains("www.") || line.any { it.isDigit() }) return false
        val lower = line.lowercase()
        val parts = lower.split(Regex("""\s*/\s*|\s*\|\s*"""))
        return parts.any { part ->
            titleKeywords.any { kw ->
                if (kw.any { it.code > 127 }) {
                    part.contains(kw)
                } else {
                    Regex("\\b${Regex.escape(kw)}\\b", RegexOption.IGNORE_CASE).containsMatchIn(part)
                }
            }
        }
    }

    fun isOrgOrDeptLine(line: String): Boolean {
        if (line.contains("@") || line.contains("://") || line.contains("www.")) return false
        val lower = line.lowercase()
        val allOrg = orgFormKeywords + deptKeywords
        return allOrg.any { kw ->
            if (kw.any { it.code > 127 }) {
                line.contains(kw)
            } else {
                Regex("\\b${Regex.escape(kw)}\\b", RegexOption.IGNORE_CASE).containsMatchIn(lower)
            }
        }
    }

    fun isFuriganaLine(line: String, hasKanjiNameOnCard: Boolean = true): Boolean {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return false
        val isExplicitParentheses = (trimmed.startsWith("（") && trimmed.endsWith("）")) ||
                (trimmed.startsWith("(") && trimmed.endsWith(")"))
        val isExplicitFuriganaHeader = trimmed.contains("ふりがな") || trimmed.contains("フリガナ")

        val clean = trimmed.removePrefix("ふりがな").removePrefix("フリガナ").trim('(', ')', '（', '）', ' ', ':')
        val isPureKana = clean.all { ch ->
            ch.isWhitespace() || ch == '・' || (ch in '\u3040'..'\u309F') || (ch in '\u30A0'..'\u30FF')
        }

        if (!isPureKana || clean.length !in 2..30) return false

        if (isExplicitParentheses || isExplicitFuriganaHeader) return true

        return hasKanjiNameOnCard
    }

    private fun extractNumbersWithLabels(line: String): List<Pair<String, String>> {
        val results = mutableListOf<Pair<String, String>>()
        val beforeEmail = line.split(Regex("(?i)\\be-?mail\\b")).firstOrNull().orEmpty()
        val segments = beforeEmail.split(Regex("\\s*[|/]\\s*"))

        for (seg in segments) {
            val matches = Regex("""\+?\d[\d\s()./-]{5,}\d""").findAll(seg).toList()

            for (m in matches) {
                val num = m.value.trim()
                val digits = num.count { it.isDigit() }
                if (digits < 7) continue
                if (isPostalCodeToken(num, seg)) continue

                val startIndex = m.range.first
                val precedingText = seg.substring(0, startIndex).lowercase().trim()

                val faxPos = listOf(
                    precedingText.lastIndexOf("fax"), precedingText.lastIndexOf("ファックス"),
                    precedingText.lastIndexOf("f:"), precedingText.lastIndexOf("f."), precedingText.lastIndexOf("f ")
                ).maxOrNull() ?: -1

                val mobPos = listOf(
                    precedingText.lastIndexOf("携帯"), precedingText.lastIndexOf("けいたい"),
                    precedingText.lastIndexOf("cell"), precedingText.lastIndexOf("mobile"),
                    precedingText.lastIndexOf("モバイル"), precedingText.lastIndexOf("m:"), precedingText.lastIndexOf("m."), precedingText.lastIndexOf("m ")
                ).maxOrNull() ?: -1

                val telPos = listOf(
                    precedingText.lastIndexOf("tel"), precedingText.lastIndexOf("phone"),
                    precedingText.lastIndexOf("電話"), precedingText.lastIndexOf("t:"), precedingText.lastIndexOf("t."), precedingText.lastIndexOf("t ")
                ).maxOrNull() ?: -1

                val cleanDigits = num.replace(Regex("[^\\d]"), "")
                val hasMobileCode = cleanDigits.contains("090") || cleanDigits.contains("080") || cleanDigits.contains("070") ||
                        cleanDigits.contains("81070") || cleanDigits.contains("81080") || cleanDigits.contains("81090") ||
                        cleanDigits.contains("8170") || cleanDigits.contains("8180") || cleanDigits.contains("8190")

                val type = when {
                    faxPos > mobPos && faxPos > telPos -> "FAX"
                    telPos > mobPos && telPos > faxPos && !hasMobileCode -> "WORK"
                    mobPos > faxPos && mobPos > telPos -> "MOBILE"
                    hasMobileCode -> "MOBILE"
                    else -> "WORK"
                }
                results.add(type to num)
            }
        }
        return results
    }

    fun parseLines(
        rawLines: List<String>,
        lineHeights: Map<String, Int> = emptyMap(),
        lineConfidences: Map<String, Float?> = emptyMap(),
        lineConfidencesList: List<Float?> = emptyList()
    ): ParsedCardFields {
        val indexedNonBlankLines = rawLines.mapIndexedNotNull { origIdx, raw ->
            val norm = normalizeFullWidth(raw).trim()
            if (norm.isNotEmpty()) {
                val conf = if (lineConfidencesList.isNotEmpty()) {
                    lineConfidencesList.getOrNull(origIdx)
                } else {
                    lineConfidences[raw] ?: lineConfidences[norm]
                }
                Triple(norm, origIdx, conf)
            } else null
        }

        val lines = indexedNonBlankLines.map { it.first }
        val lineConfs = indexedNonBlankLines.map { it.third }
        val allJoined = lines.joinToString("\n")

        val linkedinRegex = Regex("""(?:https?://)?(?:www\.)?linkedin\.com/in/[a-zA-Z0-9\-_%/]+""", RegexOption.IGNORE_CASE)
        val linkedinMatch = linkedinRegex.find(allJoined)?.value.orEmpty()
        val linkedin = if (linkedinMatch.isNotBlank()) normalizeLinkedInUrl(linkedinMatch) else ""

        val websiteRegex = Regex(
            """(?:https?://|www\.)[A-Z0-9.-]+\.[A-Z]{2,}(?:/[^\s]*)?""",
            RegexOption.IGNORE_CASE
        )
        val website = websiteRegex.findAll(allJoined).firstOrNull { m ->
            !m.value.contains("linkedin.com/in/", ignoreCase = true)
        }?.value?.trimEnd('.', ',', ';').orEmpty()

        val allEmails = mutableListOf<String>()
        val emailLineIndices = mutableListOf<Int>()
        for ((idx, line) in lines.withIndex()) {
            val foundEmail = extractAndCleanEmail(line)
            if (foundEmail.isNotEmpty() && foundEmail !in allEmails) {
                allEmails.add(foundEmail)
                emailLineIndices.add(idx)
            }
        }
        val email = allEmails.firstOrNull().orEmpty()
        val extraEmails = if (allEmails.size > 1) allEmails.drop(1) else emptyList()

        var workPhone = ""
        var mobilePhone = ""
        var fax = ""
        val workPhoneIndices = mutableListOf<Int>()
        val mobilePhoneIndices = mutableListOf<Int>()
        val faxIndices = mutableListOf<Int>()
        val extraPhoneNotes = mutableListOf<String>()
        if (extraEmails.isNotEmpty()) {
            extraPhoneNotes.add("Other Emails: ${extraEmails.joinToString(", ")}")
        }

        val addressParts = mutableListOf<String>()
        val addressIndices = mutableListOf<Int>()

        val titleParts = mutableListOf<String>()
        val titleIndices = mutableListOf<Int>()

        val deptParts = mutableListOf<String>()
        val deptIndices = mutableListOf<Int>()

        val companyParts = mutableListOf<String>()
        val companyIndices = mutableListOf<Int>()

        val candidateLines = mutableListOf<Triple<String, Int, Int>>()
        val furiganaLines = mutableSetOf<String>()

        val processedLines = mutableSetOf<String>()

        val hasKanjiNameOnCard = lines.any { line ->
            line.any { ch -> ch in '\u4E00'..'\u9FFF' || ch in '\u3400'..'\u4DBF' } &&
                    !isAddressLine(line) && !isOrgOrDeptLine(line)
        }

        for ((lineIdx, line) in lines.withIndex()) {
            val extractedNumbers = extractNumbersWithLabels(line)
            if (extractedNumbers.isNotEmpty()) {
                for ((type, num) in extractedNumbers) {
                    when (type) {
                        "FAX" -> {
                            if (fax.isEmpty()) { fax = num; faxIndices.add(lineIdx) }
                            else extraPhoneNotes.add("Fax: $num")
                        }
                        "MOBILE" -> {
                            if (mobilePhone.isEmpty()) { mobilePhone = num; mobilePhoneIndices.add(lineIdx) }
                            else extraPhoneNotes.add("Mobile: $num")
                        }
                        else -> {
                            if (workPhone.isEmpty()) { workPhone = num; workPhoneIndices.add(lineIdx) }
                            else extraPhoneNotes.add(num)
                        }
                    }
                }
                var remainder = line
                for ((_, num) in extractedNumbers) {
                    remainder = remainder.replace(num, "")
                }
                remainder = remainder.replace(Regex("(?i)\\b(?:tel|phone|mob|mobile|cell|fax|携帯|電話|ファックス|ｔｅｌ|ｆａｘ|t|f|m)[:.]?\\s*"), "").trim()
                if (remainder.isNotBlank() && remainder.length > 2 && remainder != "|") {
                    extraPhoneNotes.add(remainder.trim('|', ' ').trim())
                }
                processedLines.add(line)
                continue
            }

            val isEmailOrUrlLine = line.contains("@") || line.contains("http://") || line.contains("https://") || line.contains("www.") || extractAndCleanEmail(line).isNotEmpty()

            when {
                isEmailOrUrlLine -> {
                    processedLines.add(line)
                }
                isAddressLine(line) -> {
                    val addrOnly = line
                        .replace(Regex("(?i)\\b(?:tel|phone|e-?mail|email|fax|携帯|電話|ファックス|ｔｅｌ|ｆａｘ)\\b.*$"), "")
                        .trim()
                        .trimEnd(',')
                    if (addrOnly.isNotEmpty()) {
                        addressParts.add(addrOnly)
                        addressIndices.add(lineIdx)
                    }
                    processedLines.add(line)
                }
                isTitleLine(line) -> {
                    val matchedTitle = titleKeywords.firstOrNull { kw ->
                        if (kw.any { it.code > 127 }) line.contains(kw)
                        else Regex("\\b${Regex.escape(kw)}\\b", RegexOption.IGNORE_CASE).containsMatchIn(line)
                    }
                    if (matchedTitle != null && matchedTitle.any { it.code > 127 } && line.length > matchedTitle.length + 1) {
                        titleParts.add(matchedTitle)
                        titleIndices.add(lineIdx)
                        val namePart = line.replace(matchedTitle, "").trim()
                        if (namePart.isNotEmpty() && !isOrgOrDeptLine(namePart) && !isAddressLine(namePart)) {
                            candidateLines.add(Triple(namePart, lineIdx, 30))
                        }
                    } else {
                        titleParts.add(line.trim().trimEnd(','))
                        titleIndices.add(lineIdx)
                    }
                    processedLines.add(line)
                }
                isOrgOrDeptLine(line) -> {
                    val cleanedLine = line.trim().trimEnd(',')
                    val lower = cleanedLine.lowercase()

                    val ministryMatch = Regex("""^([\u4E00-\u9FFF]{2,4}[省庁府])([\u4E00-\u9FFF]{2,8}[局一部])""").find(cleanedLine)
                    if (ministryMatch != null) {
                        if (companyParts.isEmpty()) {
                            companyParts.add(ministryMatch.groupValues[1])
                            companyIndices.add(lineIdx)
                        }
                        deptParts.add(ministryMatch.groupValues[2])
                        deptIndices.add(lineIdx)
                    } else {
                        val isOrgForm = orgFormKeywords.any { kw ->
                            if (kw.any { it.code > 127 }) cleanedLine.contains(kw)
                            else Regex("\\b${Regex.escape(kw)}\\b", RegexOption.IGNORE_CASE).containsMatchIn(lower)
                        }
                        val isDeptForm = deptKeywords.any { kw ->
                            if (kw.any { it.code > 127 }) cleanedLine.contains(kw)
                            else Regex("\\b${Regex.escape(kw)}\\b", RegexOption.IGNORE_CASE).containsMatchIn(lower)
                        }
                        if (isOrgForm && companyParts.isEmpty()) {
                            companyParts.add(cleanedLine)
                            companyIndices.add(lineIdx)
                        } else if (isDeptForm) {
                            deptParts.add(cleanedLine)
                            deptIndices.add(lineIdx)
                        } else {
                            extraPhoneNotes.add(cleanedLine)
                        }
                    }
                    processedLines.add(line)
                }
                isFuriganaLine(line, hasKanjiNameOnCard) -> {
                    val cleanKana = line.trim().trim('(', ')', '（', '）')
                    candidateLines.add(Triple(cleanKana, lineIdx, -20))
                    furiganaLines.add(cleanKana)
                    processedLines.add(line)
                }
                else -> {
                    val trimmed = line.trim().trimEnd(',')
                    val cleanNameCandidate = trimmed.replace(Regex("(?i),\\s*(?:Ph\\.?D\\.?|M\\.?D\\.?|MBA|PMP|B\\.?A\\.?)"), "").trim()
                    if (cleanNameCandidate.length in 2..40 && !cleanNameCandidate.any { it.isDigit() }) {
                        candidateLines.add(Triple(cleanNameCandidate, lineIdx, 0))
                    } else {
                        extraPhoneNotes.add(trimmed)
                    }
                    processedLines.add(line)
                }
            }
        }

        val emailLocal = email.substringBefore("@", "").lowercase()
        val bestCandidateTriple = candidateLines.maxByOrNull { (candidate, _, scoreMod) ->
            var score = scoreMod + (lineHeights[candidate] ?: 0)
            val words = candidate.split(Regex("\\s+")).filter { it.isNotBlank() }

            val isKanjiNameNoSpace = candidate.all { ch ->
                ch in '\u4E00'..'\u9FFF' || ch in '\u3400'..'\u4DBF' || ch in '\uF900'..'\uFAFF'
            } && candidate.length in 2..5

            val isKanjiNameWithSpace = words.size in 2..3 && candidate.all { ch ->
                ch.isWhitespace() || ch in '\u4E00'..'\u9FFF' || ch in '\u3400'..'\u4DBF' || ch in '\uF900'..'\uFAFF'
            }

            if (isKanjiNameNoSpace || isKanjiNameWithSpace) {
                score += 50
            } else if (words.size in 2..3) {
                score += 20
            }

            if (emailLocal.isNotEmpty() && candidate.lowercase().split(Regex("\\W+")).any { part ->
                    part.length >= 3 && emailLocal.contains(part)
                }
            ) {
                score += 30
            }
            score
        }

        val bestName = bestCandidateTriple?.first ?: ""
        val bestNameIdx = bestCandidateTriple?.second ?: Int.MAX_VALUE
        val addressLineIdx = lines.indexOfFirst { isAddressLine(it) }.takeIf { it >= 0 } ?: Int.MAX_VALUE

        for ((cand, idx, _) in candidateLines) {
            if (cand == bestName && idx == bestNameIdx) continue
            if (furiganaLines.contains(cand)) continue

            val isBeforeAddress = idx < addressLineIdx
            if (companyParts.isEmpty() && isBeforeAddress && !titleParts.contains(cand)) {
                companyParts.add(cand)
                companyIndices.add(idx)
            } else if (!deptParts.contains(cand) && cand != bestName) {
                extraPhoneNotes.add(cand)
            }
        }

        fun confForIndices(indices: List<Int>): Float? {
            val confs = indices.mapNotNull { lineConfs.getOrNull(it) }
            return if (confs.isEmpty()) null else confs.minOrNull()
        }

        val fieldConfidence = mutableMapOf<String, Float?>()
        if (bestName.isNotEmpty() && bestNameIdx != Int.MAX_VALUE) {
            fieldConfidence["fullName"] = confForIndices(listOf(bestNameIdx))
        }
        if (companyParts.isNotEmpty()) fieldConfidence["company"] = confForIndices(companyIndices)
        if (titleParts.isNotEmpty()) fieldConfidence["jobTitle"] = confForIndices(titleIndices)
        if (deptParts.isNotEmpty()) fieldConfidence["department"] = confForIndices(deptIndices)
        if (email.isNotEmpty()) fieldConfidence["email"] = confForIndices(emailLineIndices)
        if (workPhone.isNotEmpty()) fieldConfidence["workPhone"] = confForIndices(workPhoneIndices)
        if (mobilePhone.isNotEmpty()) fieldConfidence["mobilePhone"] = confForIndices(mobilePhoneIndices)
        if (fax.isNotEmpty()) fieldConfidence["fax"] = confForIndices(faxIndices)
        if (addressParts.isNotEmpty()) fieldConfidence["address"] = confForIndices(addressIndices)

        return ParsedCardFields(
            fullName = bestName,
            phoneticName = "",
            jobTitle = titleParts.distinct().joinToString(" ").replace(Regex("\\s+"), " ").trim(),
            department = deptParts.distinct().joinToString(", ").replace(Regex("\\s+"), " ").trim(),
            company = companyParts.distinct().joinToString(", ").replace(Regex("\\s+"), " ").trim(),
            workPhone = workPhone,
            mobilePhone = mobilePhone,
            fax = fax,
            email = email,
            website = website,
            linkedin = linkedin,
            address = addressParts.distinct().joinToString(", ").replace(Regex("\\s+"), " ").trim(),
            notes = extraPhoneNotes.distinct().joinToString(" | "),
            fieldConfidence = fieldConfidence
        )
    }
}
