package jp.meishireader.app

import android.util.Log

/**
 * Helper utilities for tracing scan callbacks and cleaning extracted business card fields
 * without depending on external model classes.
 */
object MeishiReaderDiagnostics {
    private const val UI_TAG = "MeishiReaderUi"

    fun logUiStage(stage: String) {
        Log.d(UI_TAG, "[$stage] ui event")
    }
}

object CardFieldCleaner {

    private val nonNameWords = setOf(
        // Job titles & roles
        "ceo", "cto", "cfo", "coo", "founder", "cofounder", "co-founder",
        "director", "manager", "engineer", "developer", "consultant",
        "specialist", "analyst", "president", "vp", "vice", "partner",
        "architect", "lead", "head", "officer", "executive", "coordinator",
        // Departments
        "marketing", "sales", "operations", "hr", "human", "resources",
        "finance", "accounting", "legal", "engineering", "support", "design",
        // Common company suffixes / words
        "inc", "llc", "ltd", "corp", "corporation", "company", "co",
        "group", "holdings", "technologies", "technology", "solutions",
        "systems", "enterprises", "studio", "labs", "agency", "services",
        // Address / contact / web hints
        "street", "st", "avenue", "ave", "road", "rd", "boulevard", "blvd",
        "suite", "ste", "floor", "fl", "tel", "phone", "mobile", "mob",
        "fax", "email", "mail", "web", "www", "http", "https"
    )

    /**
     * Normalizes OCR spacing around '@' and '.' and extracts a clean email address if present.
     */
    fun cleanEmail(raw: String): String {
        if (raw.isBlank()) return ""

        val normalized = raw
            .trim()
            .replace(Regex("\\s*@\\s*"), "@")
            .replace(Regex("\\s*\\.\\s*"), ".")
            .replace(Regex("\\s+"), "")
            .trim(',', ';', ':', ')', '(', ']', '[', '"', '\'')

        val match = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}").find(normalized)
        return match?.value?.lowercase() ?: ""
    }

    /**
     * Cleans phone/fax strings while keeping leading '+' and digits, returning empty if too short.
     */
    fun cleanPhone(raw: String): String {
        if (raw.isBlank()) return ""
        val strippedLabel = raw.substringAfter(":", raw).trim()
        val hasPlus = strippedLabel.trimStart().startsWith("+")
        val digitsOnly = strippedLabel.filter { it.isDigit() }
        if (digitsOnly.length < 7 || digitsOnly.length > 15) return ""
        return if (hasPlus) "+$digitsOnly" else digitsOnly
    }

    /**
     * Returns true when a line is unlikely to be a person's name (emails, URLs, phones,
     * addresses, job titles, departments, or company-style lines).
     */
    fun isLikelyNonPersonName(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.isEmpty() || trimmed.length > 60) return true

        val lower = trimmed.lowercase()
        if (
            lower.contains("@") ||
            lower.contains("http") ||
            lower.contains("www.") ||
            trimmed.contains("/") ||
            trimmed.contains("|")
        ) {
            return true
        }

        if (trimmed.count { it.isDigit() } >= 2) return true

        val tokens = lower
            .split(Regex("[^a-z0-9'-]+"))
            .filter { it.isNotBlank() }

        if (tokens.isEmpty() || tokens.size > 5) return true
        if (tokens.any { it in nonNameWords }) return true

        return false
    }

    /**
     * Picks the best person-name candidate from OCR/extracted lines, or returns "" if none fits.
     */
    fun pickBestPersonName(candidates: List<String>, email: String = ""): String {
        val emailLocalPrefix = email.substringBefore("@", "").lowercase()

        return candidates
            .map { it.trim() }
            .filter { it.isNotEmpty() && !isLikelyNonPersonName(it) }
            .maxByOrNull { line ->
                var score = 0
                val words = line.split(Regex("\\s+")).filter { it.isNotBlank() }

                // Typical person names have 2 to 3 words
                if (words.size in 2..3) score += 25 else if (words.size == 1) score += 8

                // Title-cased words ("Jane Doe") score higher than ALL CAPS or lowercase
                val titleCasedWords = words.count { w ->
                    w.firstOrNull()?.isUpperCase() == true && w.drop(1).all { !it.isUpperCase() }
                }
                score += titleCasedWords * 10

                // Bonus if any name part appears in the email local part
                if (emailLocalPrefix.isNotEmpty() && words.any { w ->
                        val cleanW = w.lowercase().filter { it.isLetter() }
                        cleanW.length >= 3 && emailLocalPrefix.contains(cleanW)
                    }
                ) {
                    score += 15
                }

                // Slight penalty for all-uppercase lines (often logos/headers)
                val letters = line.filter { it.isLetter() }
                if (letters.length >= 3 && letters.all { it.isUpperCase() }) {
                    score -= 10
                }

                score
            } ?: ""
    }
}