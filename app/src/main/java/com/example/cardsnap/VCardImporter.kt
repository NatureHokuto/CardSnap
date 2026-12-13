package com.example.cardsnap

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader

object VCardImporter {

    suspend fun importFromUri(context: Context, uri: Uri): List<ScannedCard> =
        withContext(Dispatchers.IO) {
            val rawText = context.contentResolver.openInputStream(uri)?.use { stream ->
                BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).readText()
            }.orEmpty().removePrefix("\uFEFF")

            if (rawText.isBlank()) return@withContext emptyList()

            val fileName = queryDisplayName(context, uri).orEmpty().lowercase()
            val mimeType = context.contentResolver.getType(uri).orEmpty().lowercase()
            val normalizedText = rawText.replace("\r\n", "\n").replace("\r", "\n")

            val isVCard = fileName.endsWith(".vcf") ||
                    fileName.endsWith(".vcard") ||
                    mimeType.contains("vcard") ||
                    normalizedText.contains("BEGIN:VCARD", ignoreCase = true)

            val isCsv = fileName.endsWith(".csv") ||
                    mimeType.contains("csv") ||
                    (!isVCard && looksLikeCsv(normalizedText))

            return@withContext when {
                isCsv -> parseCsvContacts(normalizedText)
                isVCard -> parseVCardContacts(normalizedText)
                else -> {
                    val vcfResult = parseVCardContacts(normalizedText)
                    if (vcfResult.isNotEmpty()) vcfResult else parseCsvContacts(normalizedText)
                }
            }
        }

    fun exportToVCardString(cards: List<ScannedCard>): String {
        return cards.joinToString("\n") { card ->
            val orgField = buildList {
                if (card.company.isNotBlank()) add(escapeVCardValue(card.company))
                if (card.department.isNotBlank()) add(escapeVCardValue(card.department))
            }.joinToString(";")

            buildList {
                add("BEGIN:VCARD")
                add("VERSION:3.0")
                if (card.fullName.isNotBlank()) add("FN:\${escapeVCardValue(card.fullName)}")
                if (orgField.isNotBlank()) add("ORG:\$orgField")
                if (card.jobTitle.isNotBlank()) add("TITLE:\${escapeVCardValue(card.jobTitle)}")
                if (card.mobilePhone.isNotBlank()) add("TEL;TYPE=CELL:\${escapeVCardValue(card.mobilePhone)}")
                if (card.workPhone.isNotBlank()) add("TEL;TYPE=WORK:\${escapeVCardValue(card.workPhone)}")
                if (card.fax.isNotBlank()) add("TEL;TYPE=FAX:\${escapeVCardValue(card.fax)}")
                if (card.email.isNotBlank()) add("EMAIL;TYPE=WORK:\${escapeVCardValue(card.email)}")
                if (card.website.isNotBlank()) add("URL:\${escapeVCardValue(card.website)}")
                val combinedAddress = listOf(card.address, card.japaneseAddress)
                    .filter { it.isNotBlank() }
                    .joinToString(" / ")
                if (combinedAddress.isNotBlank()) add("ADR;TYPE=WORK:;;\${escapeVCardValue(combinedAddress)};;;;")
                if (card.notes.isNotBlank()) add("NOTE:\${escapeVCardValue(card.notes)}")
                add("END:VCARD")
            }.joinToString("\n")
        }
    }

    fun exportToCsvString(cards: List<ScannedCard>): String {
        val header = listOf(
            "Full Name",
            "Phonetic Name",
            "Company",
            "Department",
            "Job Title",
            "Mobile Phone",
            "Work Phone",
            "Fax",
            "Email",
            "Website",
            "Address",
            "Japanese Address",
            "Notes"
        ).joinToString(",") { escapeCsvField(it) }

        val lines = cards.map { card ->
            listOf(
                card.fullName,
                card.phoneticName,
                card.company,
                card.department,
                card.jobTitle,
                card.mobilePhone,
                card.workPhone,
                card.fax,
                card.email,
                card.website,
                card.address,
                card.japaneseAddress,
                card.notes
            ).joinToString(",") { escapeCsvField(it) }
        }

        return "\uFEFF" + (listOf(header) + lines).joinToString("\n")
    }

    private fun escapeCsvField(value: String): String {
        val needsQuotes = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        val escaped = value.replace("\"", "\"\"")
        return if (needsQuotes) "\"\$escaped\"" else escaped
    }

    private fun escapeVCardValue(value: String): String {
        return value
            .replace("\\", "\\\\")
            .replace("\n", "\\n")
            .replace(",", "\\,")
            .replace(";", "\\;")
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    private fun looksLikeCsv(text: String): Boolean {
        val firstNonBlank = text.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty()
        return firstNonBlank.contains(",") || firstNonBlank.contains(";")
    }

    private fun parseVCardContacts(normalizedText: String): List<ScannedCard> {
        val unfolded = normalizedText.replace(Regex("\n[ \t]"), "")
        val blocks = Regex(
            "BEGIN:VCARD(.*?)END:VCARD",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
        )
            .findAll(unfolded)
            .map { it.groupValues[1] }
            .toList()

        if (blocks.isEmpty()) {
            val single = parseSingleVCardBlock(unfolded)
            return if (single != null) listOf(single) else emptyList()
        }

        return blocks.mapNotNull { parseSingleVCardBlock(it) }
    }

    private fun parseSingleVCardBlock(block: String): ScannedCard? {
        var fullName = ""
        var structuredName = ""
        var company = ""
        var department = ""
        var jobTitle = ""
        var mobilePhone = ""
        var workPhone = ""
        var email = ""
        var website = ""
        var address = ""
        var notes = ""

        for (line in block.lines()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("BEGIN:", true) || trimmed.startsWith("END:", true)) {
                continue
            }
            val colonIdx = trimmed.indexOf(':')
            if (colonIdx <= 0) continue

            val propPart = trimmed.substring(0, colonIdx)
            val rawValue = unescapeVCardValue(trimmed.substring(colonIdx + 1).trim())
            val propName = propPart.substringBefore(';').uppercase()
            val paramsUpper = propPart.uppercase()

            when (propName) {
                "FN" -> if (fullName.isBlank()) fullName = rawValue
                "N" -> {
                    val parts = rawValue.split(';').map { it.trim() }.filter { it.isNotEmpty() }
                    if (parts.isNotEmpty()) {
                        structuredName = parts.reversed().joinToString(" ")
                    }
                }
                "ORG" -> {
                    val orgParts = rawValue.split(';').map { it.trim() }.filter { it.isNotEmpty() }
                    if (orgParts.isNotEmpty()) company = orgParts.first()
                    if (orgParts.size > 1) department = orgParts.drop(1).joinToString(" / ")
                }
                "TITLE" -> if (jobTitle.isBlank()) jobTitle = rawValue
                "TEL" -> {
                    if (rawValue.isNotBlank()) {
                        val isMobile = paramsUpper.contains("CELL") || paramsUpper.contains("MOBILE")
                        if (isMobile && mobilePhone.isBlank()) {
                            mobilePhone = rawValue
                        } else if (workPhone.isBlank()) {
                            workPhone = rawValue
                        } else if (mobilePhone.isBlank()) {
                            mobilePhone = rawValue
                        }
                    }
                }
                "EMAIL" -> if (email.isBlank() && rawValue.isNotBlank()) email = rawValue
                "URL" -> if (website.isBlank() && rawValue.isNotBlank()) website = rawValue
                "ADR" -> {
                    val adrParts = rawValue.split(';')
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                    val formatted = adrParts.joinToString(", ")
                    if (formatted.isNotBlank() && address.isBlank()) {
                        address = formatted
                    }
                }
                "NOTE" -> if (notes.isBlank() && rawValue.isNotBlank()) notes = rawValue
            }
        }

        val resolvedName = fullName.ifBlank { structuredName }
        if (resolvedName.isBlank() && email.isBlank() && mobilePhone.isBlank() && workPhone.isBlank() && company.isBlank()) {
            return null
        }

        return ScannedCard(
            fullName = resolvedName,
            company = company,
            department = department,
            jobTitle = jobTitle,
            mobilePhone = mobilePhone,
            workPhone = workPhone,
            email = email,
            website = website,
            address = address,
            notes = notes,
            extractionMethod = "vCard"
        )
    }

    private fun unescapeVCardValue(value: String): String {
        return value
            .replace("\\n", "\n")
            .replace("\\N", "\n")
            .replace("\\,", ",")
            .replace("\\;", ";")
            .replace("\\\\", "\\")
            .trim()
    }

    private fun parseCsvContacts(normalizedText: String): List<ScannedCard> {
        val rows = parseCsvRows(normalizedText)
        if (rows.isEmpty()) return emptyList()

        val firstRowLower = rows.first().map { it.trim().lowercase() }
        val hasHeader = firstRowLower.any { header ->
            header.contains("name") ||
                    header.contains("email") ||
                    header.contains("e-mail") ||
                    header.contains("phone") ||
                    header.contains("mobile") ||
                    header.contains("company") ||
                    header.contains("org") ||
                    header.contains("title") ||
                    header.contains("address") ||
                    header.contains("氏名") ||
                    header.contains("会社") ||
                    header.contains("メール") ||
                    header.contains("電話")
        }

        val headers = if (hasHeader) {
            firstRowLower
        } else {
            listOf("full name", "company", "job title", "mobile phone", "work phone", "email", "website", "address", "notes")
        }

        val dataRows = if (hasHeader) rows.drop(1) else rows
        val cards = mutableListOf<ScannedCard>()

        for (row in dataRows) {
            if (row.all { it.isBlank() }) continue

            fun valueFor(vararg keys: String): String {
                for (key in keys) {
                    val exactIdx = headers.indexOfFirst { it == key }
                    if (exactIdx >= 0 && exactIdx < row.size && row[exactIdx].isNotBlank()) {
                        return row[exactIdx].trim()
                    }
                    val partialIdx = headers.indexOfFirst { it.contains(key) }
                    if (partialIdx >= 0 && partialIdx < row.size && row[partialIdx].isNotBlank()) {
                        return row[partialIdx].trim()
                    }
                }
                return ""
            }

            val fullName = valueFor("full name", "display name", "name", "氏名").ifBlank {
                val given = valueFor("first name", "given name", "名")
                val family = valueFor("last name", "family name", "surname", "姓")
                listOf(given, family).filter { it.isNotBlank() }.joinToString(" ")
            }
            val company = valueFor("company", "organization", "org", "会社名", "会社")
            val department = valueFor("department", "dept", "部署")
            val jobTitle = valueFor("job title", "title", "role", "役職")
            val mobilePhone = valueFor("mobile phone", "mobile", "cell", "携帯番号", "携帯")
            val workPhone = valueFor("work phone", "phone", "telephone", "tel", "勤務先電話", "電話番号", "電話")
            val email = valueFor("email", "e-mail", "mail", "メール")
            val website = valueFor("website", "web", "url", "サイト")
            val address = valueFor("address", "street", "住所")
            val notes = valueFor("notes", "note", "memo", "メモ")

            if (fullName.isBlank() && email.isBlank() && mobilePhone.isBlank() && workPhone.isBlank() && company.isBlank()) {
                continue
            }

            cards.add(
                ScannedCard(
                    fullName = fullName,
                    company = company,
                    department = department,
                    jobTitle = jobTitle,
                    mobilePhone = mobilePhone,
                    workPhone = workPhone,
                    email = email,
                    website = website,
                    address = address,
                    notes = notes,
                    extractionMethod = "CSV"
                )
            )
        }

        return cards
    }

    private fun parseCsvRows(text: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val fieldBuilder = StringBuilder()
        var inQuotes = false
        var i = 0

        while (i < text.length) {
            val ch = text[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < text.length && text[i + 1] == '"') {
                        fieldBuilder.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                (ch == ',' || ch == ';') && !inQuotes -> {
                    currentRow.add(fieldBuilder.toString())
                    fieldBuilder.clear()
                }
                ch == '\n' && !inQuotes -> {
                    currentRow.add(fieldBuilder.toString())
                    fieldBuilder.clear()
                    rows.add(currentRow.toList())
                    currentRow.clear()
                }
                else -> {
                    fieldBuilder.append(ch)
                }
            }
            i++
        }

        if (fieldBuilder.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(fieldBuilder.toString())
            rows.add(currentRow.toList())
        }

        return rows
    }
}