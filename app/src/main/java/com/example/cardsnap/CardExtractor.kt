package com.example.cardsnap

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.net.Uri
import android.util.Base64
import android.util.Log
import com.google.gson.Gson
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import kotlin.math.abs

object CardExtractor {

    private const val TAG = "CardSnapOcr"

    private val knownOrganizations = setOf(
        "mitsubishi", "mitsubishi corporation", "mitsubishi electric",
        "mitsubishi heavy industries", "mufg", "sony", "toyota", "honda", "nissan",
        "panasonic", "toshiba", "hitachi", "fujitsu", "nec", "canon", "nikon",
        "softbank", "ntt", "docomo", "kddi", "rakuten", "recruit", "dentsu",
        "hakuhodo", "itochu", "marubeni", "sumitomo", "mitsui", "nomura",
        "mizuho", "smbc", "google", "microsoft", "apple", "amazon", "meta",
        "ibm", "intel", "oracle", "salesforce", "deloitte", "pwc", "kpmg", "ey"
    )

    private val orgSuffixTokens = setOf(
        "inc", "inc.", "ltd", "ltd.", "llc", "llp", "corp", "corp.",
        "corporation", "company", "co", "co.", "co.,", "group", "holdings",
        "holding", "bank", "university", "institute", "foundation", "association",
        "enterprises", "enterprise", "industries", "systems", "solutions",
        "technologies", "technology", "partners", "advisors", "consulting",
        "consultants", "agency", "media", "networks", "network", "labs", "laboratory"
    )

    private val titleKeywords = listOf(
        "representative director", "president", "vice president", "vp", "svp", "evp",
        "ceo", "cto", "cfo", "coo", "cio", "cmo", "chief executive", "chief operating",
        "chief technology", "chief financial", "managing director", "executive director",
        "deputy director", "assistant director", "director", "general manager",
        "senior manager", "manager", "assistant manager", "senior negotiator",
        "negotiator", "senior engineer", "lead engineer", "principal engineer",
        "staff engineer", "engineer", "developer", "architect", "consultant",
        "senior consultant", "advisor", "adviser", "specialist", "analyst",
        "associate", "coordinator", "supervisor", "superintendent", "founder",
        "co-founder", "partner", "professor", "associate professor",
        "assistant professor", "researcher", "fellow", "chairman", "chairwoman",
        "chairperson", "secretary general", "secretary", "head", "lead",
        "senior", "junior", "executive"
    )

    private val deptKeywords = listOf(
        "department", "dept", "dept.", "division", "div", "section", "sec",
        "unit", "team", "bureau", "office", "branch", "center", "centre",
        "laboratory", "lab", "sales", "marketing", "engineering", "finance",
        "human resources", "hr", "legal", "operations", "product", "design",
        "customer success", "business development", "corporate affairs", "communications",
        "cooperation"
    )

    private val addressKeywords = setOf(
        "street", "st", "avenue", "ave", "road", "rd", "boulevard", "blvd",
        "drive", "dr", "lane", "ln", "way", "court", "ct", "suite", "ste",
        "building", "bldg", "floor", "fl", "chome", "ku", "shi", "ken",
        "tokyo", "osaka", "kyoto", "yokohama", "nagoya", "fukuoka", "japan",
        "usa", "uk", "singapore"
    )

    private val knownSecondLevelTlds = setOf(
        "go", "co", "ac", "or", "ne", "ed", "gov", "edu", "org", "com", "net"
    )

    private val knownTopLevelTlds = setOf(
        "jp", "uk", "us", "ca", "au", "de", "fr", "sg", "in", "kr", "cn",
        "com", "net", "org", "edu", "gov", "io", "ai", "co"
    )

    private fun logSanitizedCard(stage: String, card: ScannedCard) {
        Log.d(
            TAG,
            "[$stage] method=${card.extractionMethod} | name=${card.fullName} | " +
                    "title=${card.jobTitle} | dept=${card.department} | company=${card.company} | " +
                    "workPhone=${card.workPhone} | mobilePhone=${card.mobilePhone} | fax=${card.fax} | " +
                    "email=${card.email} | website=${card.website} | address=${card.address}"
        )
        if (card.notes.isNotBlank()) {
            val flatNotes = card.notes
                .replace(System.lineSeparator(), " // ")
                .replace('\n', ' ')
                .replace('\r', ' ')
            Log.d(TAG, "[$stage] notes=$flatNotes")
        }
    }

    suspend fun processCardSides(
        context: Context,
        frontUri: Uri,
        backUri: Uri?,
        apiKey: String
    ): ScannedCard = withContext(Dispatchers.IO) {
        val frontPath = copyUriToInternalFile(context, frontUri)
        val backPath = backUri?.let { copyUriToInternalFile(context, it) }.orEmpty()

        val frontBitmap = if (frontPath.isNotBlank()) BitmapFactory.decodeFile(frontPath) else null
        val backBitmap = if (backPath.isNotBlank()) BitmapFactory.decodeFile(backPath) else null

        val qrPayloads = mutableListOf<String>()
        try {
            qrPayloads.addAll(scanBarcodesFromUri(context, frontUri))
            if (backUri != null) {
                qrPayloads.addAll(scanBarcodesFromUri(context, backUri))
            }
        } catch (_: Exception) {}
        val qrCard = qrPayloads.firstNotNullOfOrNull { parseQrPayloadToCard(it) }

        val baseCard = if (apiKey.isNotBlank() && frontBitmap != null) {
            Log.d(TAG, "Starting Gemini extraction (hasBack=${backBitmap != null})")
            try {
                val aiCard = extractWithGemini(
                    frontBitmap = frontBitmap,
                    backBitmap = backBitmap,
                    apiKey = apiKey
                )
                if (aiCard != null) {
                    val sanitized = sanitizeExtractedCard(aiCard).copy(
                        imagePath = frontPath,
                        backImagePath = backPath,
                        extractionMethod = if (backBitmap != null) "Gemini AI (2-Sided)" else "Gemini AI"
                    )
                    logSanitizedCard("Gemini", sanitized)
                    sanitized
                } else {
                    if (frontPath.isNotBlank()) File(frontPath).delete()
                    if (backPath.isNotBlank()) File(backPath).delete()
                    error("Gemini returned null response")
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                if (frontPath.isNotBlank()) File(frontPath).delete()
                if (backPath.isNotBlank()) File(backPath).delete()
                throw e
            }
        } else {
            Log.d(TAG, "API key blank or front bitmap null; running offline OCR")
            extractOfflineCombined(context, frontBitmap, backBitmap, frontPath, backPath)
        }

        if (qrCard != null) {
            val merged = mergeQrIntoCard(baseCard, qrCard, qrPayloads)
            logSanitizedCard("MergedQR", merged)
            merged
        } else {
            baseCard
        }
    }

    suspend fun processQrImage(
        context: Context,
        imageUri: Uri
    ): ScannedCard = withContext(Dispatchers.IO) {
        val savedPath = copyUriToInternalFile(context, imageUri)
        val payloads = scanBarcodesFromUri(context, imageUri)
        val parsed = payloads.firstNotNullOfOrNull { parseQrPayloadToCard(it) }

        if (parsed != null) {
            val sanitized = sanitizeExtractedCard(parsed).copy(
                imagePath = savedPath,
                extractionMethod = "QR Contact"
            )
            logSanitizedCard("QR", sanitized)
            sanitized
        } else {
            val joinedPayloads = payloads.joinToString("\n---\n")
            val fallbackNotes = if (payloads.isNotEmpty()) {
                "QR Content:\n" + joinedPayloads
            } else {
                "No contact QR code detected in image."
            }
            val fallbackCard = ScannedCard(
                notes = fallbackNotes,
                imagePath = savedPath,
                extractionMethod = "QR Scan"
            )
            logSanitizedCard("QR-Fallback", fallbackCard)
            fallbackCard
        }
    }

    private suspend fun scanBarcodesFromUri(context: Context, uri: Uri): List<String> {
        val scanner = BarcodeScanning.getClient()
        return try {
            val image = InputImage.fromFilePath(context, uri)
            val barcodes = scanner.process(image).await()
            barcodes.mapNotNull { barcode ->
                barcode.rawValue?.trim()?.takeIf { it.isNotEmpty() }
            }.distinct()
        } catch (_: Exception) {
            emptyList()
        } finally {
            scanner.close()
        }
    }

    private fun parseQrPayloadToCard(raw: String): ScannedCard? {
        val text = raw.trim()
        if (text.isEmpty()) return null

        if (text.contains("BEGIN:VCARD", ignoreCase = true)) {
            var fullName = ""
            var jobTitle = ""
            var department = ""
            var company = ""
            var workPhone = ""
            var mobilePhone = ""
            var email = ""
            var website = ""
            var address = ""
            val extraNotes = mutableListOf<String>()

            text.lines().forEach { rawLine ->
                val line = rawLine.trim()
                if (line.isEmpty()) return@forEach
                val colonIdx = line.indexOf(':')
                if (colonIdx <= 0) return@forEach

                val keyPart = line.substring(0, colonIdx).uppercase()
                val valuePart = line.substring(colonIdx + 1)
                    .replace("\\n", ", ")
                    .replace("\\,", ",")
                    .replace("\\;", ";")
                    .trim()

                if (valuePart.isEmpty()) return@forEach

                when {
                    keyPart == "FN" || keyPart.startsWith("FN;") -> {
                        if (fullName.isEmpty()) fullName = valuePart
                    }
                    keyPart == "N" || keyPart.startsWith("N;") -> {
                        val parts = valuePart.split(";").map { it.trim() }.filter { it.isNotEmpty() }
                        val formatted = listOfNotNull(
                            parts.getOrNull(1),
                            parts.getOrNull(0)
                        ).joinToString(" ").trim()
                        if (fullName.isEmpty() && formatted.isNotEmpty()) fullName = formatted
                    }
                    keyPart == "ORG" || keyPart.startsWith("ORG;") -> {
                        val orgParts = valuePart.split(";").map { it.trim() }.filter { it.isNotEmpty() }
                        if (orgParts.isNotEmpty() && company.isEmpty()) {
                            company = orgParts[0]
                        }
                        if (orgParts.size > 1 && department.isEmpty()) {
                            department = orgParts.drop(1).joinToString(" � ")
                        }
                    }
                    keyPart == "TITLE" || keyPart.startsWith("TITLE;") -> {
                        if (jobTitle.isEmpty()) jobTitle = valuePart
                    }
                    keyPart.startsWith("TEL") -> {
                        if (keyPart.contains("CELL") || keyPart.contains("MOBILE")) {
                            if (mobilePhone.isEmpty()) mobilePhone = valuePart
                        } else {
                            if (workPhone.isEmpty()) workPhone = valuePart
                        }
                    }
                    keyPart.startsWith("EMAIL") -> {
                        if (email.isEmpty()) email = valuePart
                    }
                    keyPart.startsWith("URL") -> {
                        if (website.isEmpty()) website = valuePart
                    }
                    keyPart.startsWith("ADR") -> {
                        val cleaned = valuePart.split(";")
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                            .joinToString(", ")
                        if (address.isEmpty() && cleaned.isNotEmpty()) address = cleaned
                    }
                    keyPart.startsWith("NOTE") -> {
                        extraNotes.add(valuePart)
                    }
                }
            }

            if (fullName.isNotEmpty() || email.isNotEmpty() || mobilePhone.isNotEmpty() ||
                workPhone.isNotEmpty() || company.isNotEmpty()
            ) {
                return ScannedCard(
                    fullName = fullName,
                    jobTitle = jobTitle,
                    department = department,
                    company = company,
                    workPhone = workPhone,
                    mobilePhone = mobilePhone,
                    email = email,
                    website = website,
                    address = address,
                    notes = extraNotes.joinToString("\n")
                )
            }
        }

        if (text.startsWith("MECARD:", ignoreCase = true)) {
            val body = text.removePrefix("MECARD:").removePrefix("mecard:")
            var fullName = ""
            var phone = ""
            var email = ""
            var org = ""
            var addr = ""
            var url = ""
            var note = ""

            body.split(";").forEach { item ->
                val idx = item.indexOf(':')
                if (idx <= 0) return@forEach
                val k = item.substring(0, idx).uppercase()
                val v = item.substring(idx + 1).trim()
                if (v.isEmpty()) return@forEach
                when (k) {
                    "N" -> {
                        val nameParts = v.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                        fullName = if (nameParts.size >= 2) "${nameParts[1]}${nameParts[0]}" else v
                    }
                    "TEL" -> if (phone.isEmpty()) phone = v
                    "EMAIL" -> if (email.isEmpty()) email = v
                    "ORG" -> if (org.isEmpty()) org = v
                    "ADR" -> if (addr.isEmpty()) addr = v
                    "URL" -> if (url.isEmpty()) url = v
                    "NOTE" -> if (note.isEmpty()) note = v
                }
            }

            if (fullName.isNotEmpty() || phone.isNotEmpty() || email.isNotEmpty() || org.isNotEmpty()) {
                return ScannedCard(
                    fullName = fullName,
                    company = org,
                    workPhone = phone,
                    email = email,
                    website = url,
                    address = addr,
                    notes = note
                )
            }
        }

        if (text.startsWith("http://", ignoreCase = true) ||
            text.startsWith("https://", ignoreCase = true)
        ) {
            return ScannedCard(website = text, notes = "Scanned from QR link")
        }

        if (text.startsWith("mailto:", ignoreCase = true)) {
            return ScannedCard(
                email = text.removePrefix("mailto:").removePrefix("MAILTO:").trim()
            )
        }

        return null
    }

    private fun mergeQrIntoCard(
        card: ScannedCard,
        qr: ScannedCard,
        allPayloads: List<String>
    ): ScannedCard {
        val safeQrName = if (looksLikeOrganization(qr.fullName)) "" else qr.fullName
        val safeQrCompany = qr.company.ifBlank {
            if (looksLikeOrganization(qr.fullName)) qr.fullName else ""
        }

        val mergedNotes = buildString {
            if (card.notes.isNotBlank()) append(card.notes.trim())
            if (qr.notes.isNotBlank() && !contains(qr.notes.trim())) {
                if (isNotEmpty()) append("\n")
                append(qr.notes.trim())
            }
            val rawSummary = allPayloads.joinToString(" | ")
            if (rawSummary.isNotBlank() && !contains(rawSummary)) {
                if (isNotEmpty()) append("\n")
                append("QR Data: $rawSummary")
            }
        }

        return card.copy(
            fullName = card.fullName.ifBlank { safeQrName },
            jobTitle = card.jobTitle.ifBlank { qr.jobTitle },
            department = card.department.ifBlank { qr.department },
            company = card.company.ifBlank { safeQrCompany },
            mobilePhone = card.mobilePhone.ifBlank { qr.mobilePhone },
            workPhone = card.workPhone.ifBlank { qr.workPhone },
            email = card.email.ifBlank { qr.email },
            website = card.website.ifBlank { qr.website },
            address = card.address.ifBlank { qr.address },
            notes = mergedNotes,
            extractionMethod = "${card.extractionMethod} + QR"
        )
    }

    private fun copyUriToInternalFile(context: Context, uri: Uri): String {
        return try {
            val dir = File(context.filesDir, "scanned_cards").apply { mkdirs() }
            val dest = File(dir, "card_${UUID.randomUUID()}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output -> input.copyTo(output) }
            }
            dest.absolutePath
        } catch (_: Exception) {
            ""
        }
    }

    private fun extractWithGemini(
        frontBitmap: Bitmap,
        backBitmap: Bitmap?,
        apiKey: String
    ): ScannedCard? {
        val parts = JSONArray()

        val prompt = """
            You are a high-precision business card parser for English business cards.
            Examine the card image(s) carefully from top to bottom and left to right, accounting for logos, stylized fonts, columns, and front/back layout.

            Field rules:
- fullName: The individual cardholder's personal name ONLY (e.g., "Jane Cooper", "Michael O'Connor"). Never put a company name, brand, logo text, slogan, job title, department, email, or phone number in fullName. Leave as "" if no human name is clearly shown.
- company: The primary organization, company, or institution name (e.g., "Acme Corp.", "Northwind Partners"). Often appears at the top, near a logo, or in email domains/addresses.
- department: The specific team, division, business unit, or group (e.g., "Enterprise Sales", "Platform Engineering"). Keep separate from company and jobTitle when possible.
- jobTitle: The person's role or title (e.g., "Senior Product Manager", "Principal Architect"). Do not put company names here.
- mobilePhone: Mobile or cell number only (labels like Mobile, Cell, M, or cellular numbers when distinct from office/landline).
- workPhone: Primary office, direct, or landline number (labels like Tel, Office, Direct, Phone, T).
- fax: Fax number only (labels like Fax or F). Do not duplicate workPhone or mobilePhone here.
- email: Primary email address only (without "mailto:"). Put extra email addresses in notes.
- website: Primary website URL only (e.g., "https://example.com" or "www.example.com"). Do not put email addresses here.
- address: Physical street or mailing address if visible.
- notes: Put secondary phone/email entries, branch/office locations, taglines, QR/social handles, or relevant back-side details that do not fit the primary fields.

            Accuracy rules:
- Extract only what is visibly supported by the image(s); never guess or invent missing details.
- If both front and back images are provided, combine complementary details cleanly and avoid duplicating identical values.

            Return ONLY a single valid JSON object with these exact keys:
            fullName, jobTitle, department, company, workPhone, mobilePhone, fax, email, website, address, notes
        """.trimIndent()

        parts.put(JSONObject().put("text", prompt))
        parts.put(bitmapToInlineDataPart(frontBitmap))
        if (backBitmap != null) {
            parts.put(bitmapToInlineDataPart(backBitmap))
        }

        val payload = JSONObject().apply {
            put("contents", JSONArray().put(JSONObject().put("parts", parts)))
            put(
                "generationConfig",
                JSONObject().apply {
                    put("response_mime_type", "application/json")
                    put("temperature", 0.0)
                }
            )
        }

        val endpoint = URL(
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey"
        )
        val conn = (endpoint.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            setRequestProperty("Content-Type", "application/json")
            connectTimeout = 15000
            readTimeout = 25000
            doOutput = true
        }

        conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }

        if (conn.responseCode !in 200..299) return null

        val responseText = conn.inputStream.bufferedReader().use { it.readText() }
        val root = JSONObject(responseText)
        val rawContent = root.getJSONArray("candidates")
            .getJSONObject(0)
            .getJSONObject("content")
            .getJSONArray("parts")
            .getJSONObject(0)
            .getString("text")

        val cleanJson = extractJsonObjectString(rawContent) ?: return null
        return Gson().fromJson(cleanJson, ScannedCard::class.java)
    }

    private fun extractJsonObjectString(raw: String): String? {
        val trimmed = raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        if (start == -1 || end <= start) return null
        return trimmed.substring(start, end + 1)
    }

    private fun cleanEmailToken(raw: String): String {
        if (raw.isBlank()) return ""
        val afterLabel = Regex("(?i)(?:e-?mail|email|mail)\\s*[:\\-]?\\s*(.+)")
            .find(raw)?.groupValues?.get(1) ?: raw

        val slice = afterLabel
            .split(Regex("(?i)\\b(?:tel|phone|mob|mobile|fax|http|https|www\\.)\\b"))
            .firstOrNull() ?: afterLabel

        var normalized = slice
            .removePrefix("mailto:")
            .removePrefix("MAILTO:")
            .trim()
            .replace(Regex("\\s*@\\s*"), "@")
            .replace(Regex("\\s*\\.\\s*"), ".")

        normalized = normalized.replace(Regex("(\\.[A-Za-z]{2,4})\\s+([A-Za-z]{2,4})\\b")) { m ->
            val firstPart = m.groupValues[1].removePrefix(".").lowercase()
            val secondPart = m.groupValues[2].lowercase()
            if (firstPart in knownSecondLevelTlds || secondPart in knownTopLevelTlds) {
                ".$firstPart.$secondPart"
            } else {
                m.value
            }
        }

        val candidate = Regex("[A-Za-z0-9._%+\\-\\s]+@[A-Za-z0-9.\\-\\s]+")
            .find(normalized)
            ?.value
            ?.replace(Regex("\\s+"), "")
            ?.trim(',', ';', ':', ')', '(', ']', '[', '"', '\'')
            ?.lowercase()
            ?.trimEnd('.')
            ?: return ""

        val validEmail = Regex("^[a-z0-9._%+\\-]+@[a-z0-9.\\-]+\\.[a-z]{2,}$")
        return if (validEmail.matches(candidate)) candidate else ""
    }

    private fun isPostalCodeNumber(token: String, line: String): Boolean {
        val trimmed = token.trim()
        val hasPhoneLabel = Regex("(?i)\\b(tel|phone|mob|mobile|fax|call|e-?mail)\\b").containsMatchIn(line)
        if (hasPhoneLabel) return false

        if (Regex("^\\d{3}-\\d{4}$").matches(trimmed)) return true
        if (Regex("^\\d{5}(?:-\\d{4})?$").matches(trimmed)) return true
        return false
    }

    private fun sanitizeExtractedCard(card: ScannedCard): ScannedCard {
        fun cleanSingleLine(value: String): String =
            value.replace(Regex("\\s+"), " ").trim()

        val rawName = cleanSingleLine(card.fullName)
        val rawCompany = cleanSingleLine(card.company)
        val rawTitle = cleanSingleLine(card.jobTitle)
        val rawDept = cleanSingleLine(card.department)
        val cleanedEmail = cleanEmailToken(card.email)
        val cleanWebsite = card.website
            .trim()
            .replace(Regex("\\s+"), "")
            .trimEnd('.', ',', ';')

        val extraNotes = mutableListOf<String>()

        val nameIsWrongCategory = rawName.isNotEmpty() && (
                looksLikeOrganization(rawName) ||
                        looksLikeJobTitle(rawName) ||
                        looksLikeDepartment(rawName) ||
                        rawName.contains("@")
                )

        val finalCompany = when {
            rawCompany.isNotEmpty() -> rawCompany.trimEnd(',')
            rawName.isNotEmpty() && looksLikeOrganization(rawName) -> rawName.trimEnd(',')
            else -> ""
        }

        val finalName = if (nameIsWrongCategory) {
            if (looksLikeOrganization(rawName) && finalCompany == rawName) {
                extraNotes.add("Moved organization from name field: $rawName")
            } else if (rawName.isNotEmpty()) {
                extraNotes.add("Excluded non-name text from name field: $rawName")
            }
            ""
        } else {
            rawName.trimEnd(',')
        }

        val finalDept = rawDept.trimEnd(',').let { dept ->
            if (dept.isNotEmpty() && dept.equals(finalCompany, ignoreCase = true)) "" else dept
        }

        val cleanWorkPhone = cleanSingleLine(card.workPhone)
            .removePrefix("tel:").removePrefix("TEL:").trim()
            .takeIf { it.isNotEmpty() && !isPostalCodeNumber(it, cleanSingleLine(card.address)) }
            .orEmpty()
        val cleanMobilePhone = cleanSingleLine(card.mobilePhone).removePrefix("tel:").removePrefix("TEL:").trim()
        val cleanFax = cleanSingleLine(card.fax).removePrefix("fax:").removePrefix("FAX:").trim()

        val finalNotes = buildString {
            val existingNotes = card.notes.trim()
            if (existingNotes.isNotEmpty()) append(existingNotes)
            extraNotes.forEach { note ->
                if (!contains(note)) {
                    if (isNotEmpty()) append("\n")
                    append(note)
                }
            }
        }

        return card.copy(
            fullName = finalName,
            jobTitle = rawTitle.trimEnd(','),
            department = finalDept,
            company = finalCompany,
            workPhone = cleanWorkPhone,
            mobilePhone = cleanMobilePhone,
            fax = cleanFax,
            email = cleanedEmail,
            website = cleanWebsite,
            address = cleanSingleLine(card.address).trimEnd(','),
            notes = finalNotes
        )
    }

    private fun looksLikeOrganization(text: String): Boolean {
        val normalized = text.trim().lowercase()
        if (normalized.isEmpty()) return false

        if (knownOrganizations.any { known ->
                normalized == known ||
                        normalized.startsWith("$known ") ||
                        normalized.endsWith(" $known") ||
                        normalized.contains(" $known ")
            }
        ) {
            return true
        }

        val tokens = normalized
            .replace(",", " ")
            .replace(".", " ")
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }

        return tokens.any { it in orgSuffixTokens }
    }

    private fun looksLikeDepartment(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return false
        return deptKeywords.any { kw ->
            Regex("""\b${Regex.escape(kw)}\b""", RegexOption.IGNORE_CASE).containsMatchIn(trimmed)
        }
    }

    private fun looksLikeJobTitle(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return false
        return titleKeywords.any { kw ->
            Regex("""\b${Regex.escape(kw)}\b""", RegexOption.IGNORE_CASE).containsMatchIn(trimmed)
        }
    }

    private fun looksLikeAddressLine(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return false
        val hasPostal = Regex("""\b\d{3}-\d{4}\b|\b\d{5}(?:-\d{4})?\b""").containsMatchIn(trimmed)
        val hasBlockDash = Regex("""\b\d+[\-�]\d+(?:[\-�]\d+)?\b""").containsMatchIn(trimmed)
        val keywordHits = addressKeywords.count { kw ->
            Regex("""\b${Regex.escape(kw)}\b""", RegexOption.IGNORE_CASE).containsMatchIn(trimmed)
        }
        return hasPostal || keywordHits >= 2 || (hasBlockDash && keywordHits >= 1)
    }

    private fun looksLikePersonName(text: String): Boolean {
        val trimmed = text.trim().trimEnd(',')
        if (trimmed.length !in 2..40) return false
        if (trimmed.any { it.isDigit() }) return false
        if (trimmed.contains("@") || trimmed.contains("http", ignoreCase = true) ||
            trimmed.contains("www.", ignoreCase = true) ||
            trimmed.contains("/") || trimmed.contains("\\")
        ) {
            return false
        }
        if (looksLikeAddressLine(trimmed) || looksLikeOrganization(trimmed) ||
            looksLikeJobTitle(trimmed) || looksLikeDepartment(trimmed)
        ) {
            return false
        }

        val latinWords = trimmed.split(Regex("\\s+")).filter { it.isNotBlank() }
        val allLatin = trimmed.all { ch -> ch.isLetter() || ch == ' ' || ch == '-' || ch == '\'' || ch == '.' }
        if (!allLatin) return false
        if (latinWords.size !in 2..4) return false

        val lastLower = latinWords.last().lowercase()
        if (lastLower == "and" || lastLower == "&" || lastLower == "of") return false

        return true
    }

    private fun bitmapToInlineDataPart(bitmap: Bitmap): JSONObject {
        val scaled = scaleBitmap(bitmap, 1400)
        val baos = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 85, baos)
        val base64Image = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
        return JSONObject().put(
            "inline_data",
            JSONObject()
                .put("mime_type", "image/jpeg")
                .put("data", base64Image)
        )
    }

    private fun scaleBitmap(src: Bitmap, maxEdge: Int): Bitmap {
        val ratio = maxEdge.toFloat() / maxOf(src.width, src.height)
        if (ratio >= 1f) return src
        return Bitmap.createScaledBitmap(
            src,
            (src.width * ratio).toInt().coerceAtLeast(1),
            (src.height * ratio).toInt().coerceAtLeast(1),
            true
        )
    }

    private fun enhanceForOcr(src: Bitmap): Bitmap {
        val scaled = if (maxOf(src.width, src.height) < 1200) scaleBitmap(src, 1600) else src
        val result = Bitmap.createBitmap(scaled.width, scaled.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val contrast = 1.35f
        val translate = (-0.5f * contrast + 0.5f) * 255f
        val matrix = ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, translate,
                0f, contrast, 0f, 0f, translate,
                0f, 0f, contrast, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )
        val paint = Paint().apply {
            colorFilter = ColorMatrixColorFilter(matrix)
        }
        canvas.drawBitmap(scaled, 0f, 0f, paint)
        return result
    }

    private fun extractSortedMlKitLines(text: Text, sourceTag: String): List<OcrTextLine> {
        return text.textBlocks
            .sortedWith(
                compareBy<Text.TextBlock> { it.boundingBox?.top ?: Int.MAX_VALUE }
                    .thenBy { it.boundingBox?.left ?: Int.MAX_VALUE }
            )
            .flatMap { block ->
                block.lines
                    .sortedWith(
                        compareBy<Text.Line> { it.boundingBox?.top ?: Int.MAX_VALUE }
                            .thenBy { it.boundingBox?.left ?: Int.MAX_VALUE }
                    )
                    .map { line ->
                        OcrTextLine(
                            text = line.text.trim(),
                            height = line.boundingBox?.height() ?: 0,
                            source = sourceTag,
                            boundingBox = line.boundingBox
                        )
                    }
            }
            .filter { it.text.isNotBlank() }
    }

    private fun normalizeForDedupe(text: String): String {
        return text.trim()
            .lowercase()
            .replace(Regex("[\\s\\p{Punct}]+"), "")
    }

    private fun mergeOcrLines(
        mlKitLines: List<OcrTextLine>,
        paddleLines: List<OcrTextLine>
    ): List<Pair<String, Int>> {
        val merged = mutableListOf<Pair<String, Int>>()

        for (candidate in (mlKitLines + paddleLines)) {
            val cleanedText = candidate.text.trim()
            if (cleanedText.isBlank()) continue
            val normKey = normalizeForDedupe(cleanedText)
            if (normKey.isEmpty()) continue

            val existingIndex = merged.indexOfFirst { (existingText, _) ->
                val existingKey = normalizeForDedupe(existingText)
                existingKey == normKey ||
                        (existingKey.length >= 6 && normKey.length >= 6 &&
                                (existingKey.contains(normKey) || normKey.contains(existingKey)))
            }

            if (existingIndex == -1) {
                merged.add(Pair(cleanedText, candidate.height))
            } else {
                val (existingText, existingHeight) = merged[existingIndex]
                val keepNew = candidate.height > existingHeight ||
                        (candidate.height == existingHeight && cleanedText.length > existingText.length)
                if (keepNew) {
                    merged[existingIndex] = Pair(cleanedText, maxOf(existingHeight, candidate.height))
                }
            }
        }

        return merged
    }

    private suspend fun extractOfflineCombined(
        context: Context,
        frontBitmap: Bitmap?,
        backBitmap: Bitmap?,
        frontPath: String,
        backPath: String
    ): ScannedCard {
        if (frontBitmap == null) {
            return ScannedCard(
                imagePath = frontPath,
                backImagePath = backPath,
                extractionMethod = "Offline (Failed)"
            )
        }

        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        return try {
            val frontEnhanced = enhanceForOcr(frontBitmap)
            val frontRawResult = recognizer.process(InputImage.fromBitmap(frontBitmap, 0)).await()
            val frontEnhResult = recognizer.process(InputImage.fromBitmap(frontEnhanced, 0)).await()

            val frontRawLines = extractSortedMlKitLines(frontRawResult, "MLKit-Raw")
            val frontEnhLines = extractSortedMlKitLines(frontEnhResult, "MLKit-Enhanced")
            Log.d(TAG, "Front MLKit-Raw (${frontRawLines.size}): ${frontRawLines.map { it.text }}")
            Log.d(TAG, "Front MLKit-Enhanced (${frontEnhLines.size}): ${frontEnhLines.map { it.text }}")

            val frontMlLines = mergeOcrLines(frontRawLines, frontEnhLines)
                .map { (text, height) -> OcrTextLine(text = text, height = height, source = "MLKit") }

            val backMlLines = if (backBitmap != null) {
                val backEnhanced = enhanceForOcr(backBitmap)
                val backRawResult = recognizer.process(InputImage.fromBitmap(backBitmap, 0)).await()
                val backEnhResult = recognizer.process(InputImage.fromBitmap(backEnhanced, 0)).await()

                val backRawLines = extractSortedMlKitLines(backRawResult, "MLKit-Raw")
                val backEnhLines = extractSortedMlKitLines(backEnhResult, "MLKit-Enhanced")
                Log.d(TAG, "Back MLKit-Raw (${backRawLines.size}): ${backRawLines.map { it.text }}")
                Log.d(TAG, "Back MLKit-Enhanced (${backEnhLines.size}): ${backEnhLines.map { it.text }}")

                mergeOcrLines(backRawLines, backEnhLines)
                    .map { (text, height) -> OcrTextLine(text = text, height = height, source = "MLKit") }
            } else {
                emptyList()
            }

            val paddleUsed = PaddleOcrEngine.isAvailable(context)
            val frontPaddleLines = if (paddleUsed) {
                PaddleOcrEngine.recognizeLines(context, frontBitmap)
            } else {
                emptyList()
            }
            val backPaddleLines = if (paddleUsed && backBitmap != null) {
                PaddleOcrEngine.recognizeLines(context, backBitmap)
            } else {
                emptyList()
            }

            val frontItems = mergeOcrLines(frontMlLines, frontPaddleLines)
            val backItems = mergeOcrLines(backMlLines, backPaddleLines)

            Log.d(
                TAG,
                "PaddleOCR available=$paddleUsed | frontPaddle=${frontPaddleLines.size} | backPaddle=${backPaddleLines.size}"
            )
            if (paddleUsed && frontPaddleLines.isNotEmpty()) {
                Log.d(TAG, "Front PaddleOCR: ${frontPaddleLines.map { it.text }}")
            }
            if (paddleUsed && backPaddleLines.isNotEmpty()) {
                Log.d(TAG, "Back PaddleOCR: ${backPaddleLines.map { it.text }}")
            }
            Log.d(
                TAG,
                "Front merged items (${frontItems.size}): ${frontItems.map { "${it.first} [h=${it.second}]" }}"
            )
            if (backItems.isNotEmpty()) {
                Log.d(
                    TAG,
                    "Back merged items (${backItems.size}): ${backItems.map { "${it.first} [h=${it.second}]" }}"
                )
            }

            val methodLabel = when {
                paddleUsed && backItems.isNotEmpty() -> "PaddleOCR + Latin ML Kit (2-Sided)"
                paddleUsed -> "PaddleOCR + Latin ML Kit"
                backItems.isNotEmpty() -> "English Offline OCR (2-Sided)"
                else -> "English Offline OCR"
            }

            parseCombinedItems(
                frontItems = frontItems,
                backItems = backItems,
                frontPath = frontPath,
                backPath = backPath,
                extractionMethod = methodLabel
            )
        } catch (e: Exception) {
            Log.e(TAG, "Offline OCR failed: ${e.message}", e)
            ScannedCard(
                imagePath = frontPath,
                backImagePath = backPath,
                extractionMethod = "Offline (Failed)"
            )
        } finally {
            recognizer.close()
        }
    }

    private fun parseCombinedItems(
        frontItems: List<Pair<String, Int>>,
        backItems: List<Pair<String, Int>>,
        frontPath: String,
        backPath: String,
        extractionMethod: String
    ): ScannedCard {
        val allItems = frontItems + backItems
        val lines = allItems.map { it.first }
        val allJoined = lines.joinToString("\n")

        val allEmails = lines
            .mapNotNull { cleanEmailToken(it).takeIf { e -> e.isNotEmpty() } }
            .distinct()
        val email = allEmails.firstOrNull().orEmpty()

        val websiteRegex = Regex(
            """(?:https?://|www\.)[A-Z0-9.-]+\.[A-Z]{2,}(?:/[^\s]*)?""",
            RegexOption.IGNORE_CASE
        )
        val website = websiteRegex.find(allJoined)?.value?.trimEnd('.', ',', ';').orEmpty()

        val numberRegex = Regex("""\+?\d[\d\s()./-]{5,}\d""")

        var workPhone = ""
        var mobilePhone = ""
        var fax = ""
        val extraPhones = mutableListOf<String>()

        for (line in lines) {
            val beforeEmail = line.split(Regex("(?i)\\be-?mail\\b")).firstOrNull().orEmpty()
            val matches = numberRegex.findAll(beforeEmail).map { it.value.trim() }.toList()
            for (num in matches) {
                val digits = num.count { it.isDigit() }
                if (digits < 7) continue
                if (isPostalCodeNumber(num, beforeEmail)) continue

                val lower = beforeEmail.lowercase()
                when {
                    lower.contains("fax") || Regex("""\bf\b""", RegexOption.IGNORE_CASE).containsMatchIn(lower) -> {
                        if (fax.isEmpty()) fax = num else extraPhones.add("Fax: $num")
                    }
                    lower.contains("cell") || lower.contains("mobile") ||
                            Regex("""\bm\b""", RegexOption.IGNORE_CASE).containsMatchIn(lower) -> {
                        if (mobilePhone.isEmpty()) mobilePhone = num else extraPhones.add("Mobile: $num")
                    }
                    else -> {
                        if (workPhone.isEmpty()) workPhone = num else extraPhones.add("Phone: $num")
                    }
                }
            }
        }

        val addressLines = lines.filter { looksLikeAddressLine(it) }
        val address = addressLines.joinToString(", ") { line ->
            line.split(Regex("(?i)\\b(?:tel|phone|e-?mail|email|fax)\\b"))
                .firstOrNull()
                .orEmpty()
                .trim()
                .trimEnd(',')
        }.trim()

        val company = lines.firstOrNull { l -> looksLikeOrganization(l) }
            ?.trimEnd(',')
            ?: lines.firstOrNull()?.takeIf { first ->
                !looksLikeJobTitle(first) && !looksLikeDepartment(first) && !looksLikePersonName(first)
            }?.trimEnd(',').orEmpty()

        val titleLines = lines.filter { l ->
            l != company && l !in addressLines && looksLikeJobTitle(l)
        }.map { it.trim().trimEnd(',') }.distinct()
        val jobTitle = titleLines.joinToString(" ").replace(Regex("\\s+"), " ").trim()

        val deptLines = lines.filter { l ->
            l != company && l !in addressLines && l !in titleLines && looksLikeDepartment(l)
        }.map { it.trim().trimEnd(',') }.distinct()
        val department = deptLines.joinToString(", ").replace(Regex("\\s+"), " ").trim()

        val titleOrDeptIndices = lines.mapIndexedNotNull { idx, line ->
            if (line != company && (looksLikeJobTitle(line) || looksLikeDepartment(line))) idx else null
        }

        fun nameScore(text: String, height: Int): Int {
            val idx = lines.indexOf(text)
            val minDist = if (idx >= 0 && titleOrDeptIndices.isNotEmpty()) {
                titleOrDeptIndices.minOf { abs(it - idx) }
            } else {
                Int.MAX_VALUE
            }
            val proximityBonus = when (minDist) {
                1 -> 40
                2 -> 25
                3 -> 10
                else -> 0
            }
            val topHeaderPenalty = when {
                idx == 0 && minDist > 1 -> -35
                idx == 0 -> -15
                idx == 1 && minDist > 2 -> -10
                else -> 0
            }
            val emailLocal = email.substringBefore("@", "").lowercase()
            val emailMatchBonus = if (emailLocal.isNotEmpty() && text.lowercase().split(Regex("\\W+")).any { part ->
                    part.length >= 3 && emailLocal.contains(part)
                }
            ) {
                30
            } else {
                0
            }
            return proximityBonus + topHeaderPenalty + emailMatchBonus + (height / 4)
        }

        val excluded = setOf(company) + titleLines.toSet() + deptLines.toSet() + addressLines.toSet()
        val candidateNames = allItems.filter { (text, _) ->
            text !in excluded && looksLikePersonName(text)
        }

        val chosenName = candidateNames
            .maxByOrNull { (text, height) -> nameScore(text, height) }
            ?.first
            ?.trimEnd(',')
            .orEmpty()

        val notesBuilder = StringBuilder()
        if (allEmails.size > 1) {
            notesBuilder.appendLine("Other Emails: ${allEmails.drop(1).joinToString(", ")}")
        }
        if (extraPhones.isNotEmpty()) {
            notesBuilder.appendLine("Extra Numbers: ${extraPhones.joinToString(", ")}")
        }
        if (fax.isNotBlank()) notesBuilder.appendLine("Fax: $fax")
        if (backItems.isNotEmpty()) {
            notesBuilder.appendLine("Back side:")
            notesBuilder.appendLine(backItems.joinToString(" | ") { it.first })
        }

        val result = ScannedCard(
            fullName = chosenName,
            jobTitle = jobTitle,
            department = department,
            company = company,
            workPhone = workPhone,
            mobilePhone = mobilePhone,
            fax = fax,
            email = email,
            website = website,
            address = address,
            notes = notesBuilder.toString().trim(),
            imagePath = frontPath,
            backImagePath = backPath,
            extractionMethod = extractionMethod
        )
        logSanitizedCard("OfflineParsed", result)
        return result
    }
}