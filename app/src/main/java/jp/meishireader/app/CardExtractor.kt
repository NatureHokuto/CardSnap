package jp.meishireader.app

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
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import kotlin.math.abs

fun getHeaderBadgeText(isPro: Boolean, isOnlyDebugPro: Boolean): String? {
    if (!isPro) return null
    return if (isOnlyDebugPro) "DEBUG PRO" else "PRO"
}

fun formatBuildLabel(versionName: String, versionCode: Int, buildTime: String = ""): String {
    val cleanVersion = versionName.ifBlank { "1.0" }
    return if (buildTime.isNotBlank()) {
        "Build $cleanVersion ($versionCode) - $buildTime"
    } else {
        "Build $cleanVersion ($versionCode)"
    }
}

fun formatExtractionMethodLabel(rawMethod: String, lang: String = "en"): String {
    if (rawMethod.isBlank()) return ""
    val lower = rawMethod.lowercase()

    return when {
        lower.contains("offline") || lower.contains("paddle") || lower.contains("failed") -> {
            if (lower.contains("2-sided")) {
                uiText(lang, "Offline OCR (2-Sided)", "オフラインOCR（両面）")
            } else {
                uiText(lang, "Offline OCR", "オフラインOCR")
            }
        }
        lower.contains("gemini") -> {
            if (lower.contains("2-sided")) {
                uiText(lang, "Gemini AI (2-Sided)", "Gemini AI（両面）")
            } else {
                uiText(lang, "Gemini AI", "Gemini AI")
            }
        }
        lower.contains("openai") || lower.contains("chatgpt") -> {
            if (lower.contains("2-sided")) {
                uiText(lang, "OpenAI (2-Sided)", "OpenAI（両面）")
            } else {
                uiText(lang, "OpenAI", "OpenAI")
            }
        }
        lower.contains("claude") -> {
            if (lower.contains("2-sided")) {
                uiText(lang, "Claude AI (2-Sided)", "Claude AI（両面）")
            } else {
                uiText(lang, "Claude AI", "Claude AI")
            }
        }
        lower.contains("manual") -> uiText(lang, "Manual Entry", "手動入力")
        lower.contains("qr") -> uiText(lang, "QR Code", "QRコード")
        else -> rawMethod
    }
}

object CardExtractor {

    private const val TAG = "MeishiReaderOcr"

    @Volatile
    var lastMlKitConfidences: List<Float?>? = null
        private set

    fun consumeLastMlKitConfidences(): List<Float?> {
        val confs = lastMlKitConfidences ?: emptyList()
        lastMlKitConfidences = null
        return confs
    }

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
        Log.d(TAG, "[$stage] extraction completed with method: ${card.extractionMethod}")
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
                "QR Payload:\n$joinedPayloads"
            } else {
                "No QR code found in image."
            }
            val fallbackCard = ScannedCard(
                notes = fallbackNotes,
                imagePath = savedPath,
                extractionMethod = "QR (Raw)"
            )
            logSanitizedCard("QRFallback", fallbackCard)
            fallbackCard
        }
    }

    private suspend fun scanBarcodesFromUri(context: Context, uri: Uri): List<String> = withContext(Dispatchers.IO) {
        val image = InputImage.fromFilePath(context, uri)
        val scanner = BarcodeScanning.getClient()
        val barcodes = scanner.process(image).await()
        barcodes.mapNotNull { it.rawValue?.trim() }.filter { it.isNotEmpty() }
    }

    private fun parseQrPayloadToCard(payload: String): ScannedCard? {
        val trimmed = payload.trim()
        val isVcard = trimmed.startsWith("BEGIN:VCARD", ignoreCase = true)
        val isMecard = trimmed.startsWith("MECARD:", ignoreCase = true)

        if (!isVcard && !isMecard) return null

        var fullName = ""
        var org = ""
        var title = ""
        var workPhone = ""
        var mobilePhone = ""
        var fax = ""
        var email = ""
        var website = ""
        var address = ""
        var notes = ""

        if (isVcard) {
            val lines = trimmed.lines()
            for (line in lines) {
                val upper = line.uppercase()
                when {
                    upper.startsWith("FN:") -> fullName = line.substring(3).trim()
                    upper.startsWith("N:") && fullName.isBlank() -> {
                        val parts = line.substring(2).split(";")
                        fullName = parts.take(2).reversed().filter { it.isNotBlank() }.joinToString(" ")
                    }
                    upper.startsWith("ORG:") -> org = line.substring(4).trim().replace(";", " ")
                    upper.startsWith("TITLE:") -> title = line.substring(6).trim()
                    upper.startsWith("TEL") -> {
                        val num = line.substringAfter(":", "").trim()
                        if (upper.contains("CELL") || upper.contains("MOBILE")) {
                            if (mobilePhone.isBlank()) mobilePhone = num
                        } else if (upper.contains("FAX")) {
                            if (fax.isBlank()) fax = num
                        } else {
                            if (workPhone.isBlank()) workPhone = num
                        }
                    }
                    upper.startsWith("EMAIL") -> email = line.substringAfter(":", "").trim()
                    upper.startsWith("URL") -> website = line.substringAfter(":", "").trim()
                    upper.startsWith("ADR") -> address = line.substringAfter(":", "").trim().replace(";", ", ")
                    upper.startsWith("NOTE") -> notes = line.substringAfter(":", "").trim()
                }
            }
        } else if (isMecard) {
            val content = trimmed.removePrefix("MECARD:")
            val fields = content.split(";")
            for (f in fields) {
                val kv = f.split(":", limit = 2)
                if (kv.size != 2) continue
                val key = kv[0].trim().uppercase()
                val value = kv[1].trim()
                when (key) {
                    "N" -> fullName = value.replace(",", " ")
                    "ORG" -> org = value
                    "TEL" -> if (mobilePhone.isBlank()) mobilePhone = value else if (workPhone.isBlank()) workPhone = value
                    "EMAIL" -> email = value
                    "URL" -> website = value
                    "ADR" -> address = value
                    "NOTE" -> notes = value
                }
            }
        }

        if (fullName.isBlank() && email.isBlank() && workPhone.isBlank() && mobilePhone.isBlank()) return null

        return ScannedCard(
            fullName = fullName,
            company = org,
            jobTitle = title,
            workPhone = workPhone,
            mobilePhone = mobilePhone,
            fax = fax,
            email = email,
            website = website,
            address = address,
            notes = notes
        )
    }

    private fun mergeQrIntoCard(base: ScannedCard, qr: ScannedCard, payloads: List<String>): ScannedCard {
        return base.copy(
            fullName = base.fullName.ifBlank { qr.fullName },
            company = base.company.ifBlank { qr.company },
            jobTitle = base.jobTitle.ifBlank { qr.jobTitle },
            workPhone = base.workPhone.ifBlank { qr.workPhone },
            mobilePhone = base.mobilePhone.ifBlank { qr.mobilePhone },
            fax = base.fax.ifBlank { qr.fax },
            email = base.email.ifBlank { qr.email },
            website = base.website.ifBlank { qr.website },
            address = base.address.ifBlank { qr.address },
            notes = listOf(base.notes, "QR Payload: ${payloads.joinToString(" | ")}")
                .filter { it.isNotBlank() }
                .joinToString("\n")
        )
    }

    private suspend fun copyUriToInternalFile(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
        if (uri.scheme == "file" && uri.path != null && File(uri.path!!).exists()) {
            return@withContext uri.path!!
        }
        val file = CardPathHelper.getPermanentCardFile(context.filesDir, UUID.randomUUID().toString())
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(file).use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext ""
            file.absolutePath
        } catch (e: Exception) {
            Log.e(TAG, "Failed to copy URI $uri to permanent file", e)
            ""
        }
    }

    private fun enhanceForOcr(bitmap: Bitmap): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint()
        val cm = ColorMatrix().apply {
            setSaturation(0f)
        }
        paint.colorFilter = ColorMatrixColorFilter(cm)
        canvas.drawBitmap(bitmap, 0f, 0f, paint)
        return bmp
    }

    private fun extractSortedMlKitLines(text: Text, sourceTag: String): List<OcrTextLine> {
        val lines = text.textBlocks.flatMap { block -> block.lines }
        if (lines.isEmpty()) return emptyList()

        val lineBoxMap = mutableMapOf<OcrBox, Text.Line>()
        val boxes = lines.map { line ->
            val rect = line.boundingBox
            val box = OcrBox(
                left = rect?.left ?: 0,
                top = rect?.top ?: 0,
                right = rect?.right ?: 0,
                bottom = rect?.bottom ?: 0,
                text = line.text.trim()
            )
            lineBoxMap[box] = line
            box
        }

        val sortedBoxes = OcrLayoutSorter.sortBoxes(boxes)

        return sortedBoxes.mapNotNull { box ->
            val line = lineBoxMap[box] ?: return@mapNotNull null
            val conf: Float? = runCatching { line.getConfidence() }.getOrNull()
            OcrTextLine(
                text = line.text.trim(),
                height = line.boundingBox?.height() ?: 0,
                source = sourceTag,
                boundingBox = line.boundingBox,
                confidence = conf
            )
        }.filter { it.text.isNotBlank() }
    }

    private fun normalizeForDedupe(text: String): String {
        return text.trim()
            .lowercase()
            .replace(Regex("[^a-z0-9\\u4E00-\\u9FFF\\u3040-\\u309F\\u30A0-\\u30FF]"), "")
    }

    fun mergeOcrLines(primary: List<OcrTextLine>, secondary: List<OcrTextLine>): List<OcrTextLine> {
        val merged = mutableListOf<OcrTextLine>()
        val seen = mutableSetOf<String>()

        for (item in primary) {
            val key = normalizeForDedupe(item.text)
            if (key.isNotEmpty() && seen.add(key)) {
                merged.add(item)
            }
        }

        for (item in secondary) {
            val key = normalizeForDedupe(item.text)
            if (key.isNotEmpty() && seen.add(key)) {
                merged.add(item)
            }
        }

        return merged
    }

    private fun cleanEmailToken(token: String): String {
        val normalized = token
            .trim()
            .replace(Regex("\\s*@\\s*"), "@")
            .replace(Regex("\\s*\\.\\s*"), ".")
            .replace(Regex("\\s+"), "")
            .trim(',', ';', ':', ')', '(', ']', '[', '"', '\'')

        val match = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}").find(normalized)
        return match?.value?.lowercase() ?: ""
    }

    private fun isPostalCodeNumber(num: String, line: String): Boolean {
        val trimmed = num.trim()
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

    private fun looksLikeAddressLine(line: String): Boolean {
        val lower = line.lowercase()
        val hasPostalPattern = Regex("\\b\\d{3}-\\d{4}\\b|\\b\\d{5}(?:-\\d{4})?\\b").containsMatchIn(lower)
        val hasStreetNumberPattern = Regex("\\b\\d+[\\-–]\\d+[\\-–]?\\d*\\b").containsMatchIn(lower)
        val keywordHits = addressKeywords.count { kw ->
            Regex("(?i)\\b${Regex.escape(kw)}\\b").containsMatchIn(lower)
        }
        return hasPostalPattern || keywordHits >= 2 || (hasStreetNumberPattern && keywordHits >= 1)
    }

    private fun looksLikeJobTitle(line: String): Boolean {
        if (line.contains("@") || line.any { it.isDigit() }) return false
        val lower = line.lowercase()
        return titleKeywords.any { kw ->
            Regex("\\b${Regex.escape(kw)}\\b", RegexOption.IGNORE_CASE).containsMatchIn(lower)
        }
    }

    private fun looksLikeDepartment(line: String): Boolean {
        if (line.contains("@")) return false
        val lower = line.lowercase()
        return deptKeywords.any { kw ->
            Regex("\\b${Regex.escape(kw)}\\b", RegexOption.IGNORE_CASE).containsMatchIn(lower)
        }
    }

    private fun looksLikeOrganization(line: String): Boolean {
        val lower = line.lowercase()
        if (lower.contains("@") || lower.contains("http") || lower.contains("www.")) return false
        val hasOrgToken = orgSuffixTokens.any { token ->
            Regex("\\b${Regex.escape(token)}\\b", RegexOption.IGNORE_CASE).containsMatchIn(lower)
        }
        val hasKnownOrg = knownOrganizations.any { org ->
            lower.contains(org)
        }
        return hasOrgToken || hasKnownOrg
    }

    private fun looksLikePersonName(line: String): Boolean {
        val trimmed = line.trim().trimEnd(',')
        if (trimmed.isEmpty() || trimmed.length > 50) return false
        if (trimmed.contains("@") || trimmed.any { it.isDigit() }) return false
        if (looksLikeJobTitle(trimmed) || looksLikeDepartment(trimmed) || looksLikeAddressLine(trimmed)) return false

        val words = trimmed.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.size !in 1..4) return false

        val lastLower = words.last().lowercase().trim(',')
        if (lastLower == "and" || lastLower == "&" || lastLower == "of") return false

        return true
    }

    private fun sanitizeExtractedCard(card: ScannedCard): ScannedCard {
        return card.copy(
            fullName = card.fullName.trim().trimEnd(','),
            company = card.company.trim().trimEnd(','),
            jobTitle = card.jobTitle.trim().trimEnd(','),
            department = card.department.trim().trimEnd(','),
            email = card.email.trim().lowercase(),
            workPhone = card.workPhone.trim(),
            mobilePhone = card.mobilePhone.trim(),
            fax = card.fax.trim(),
            website = card.website.trim(),
            address = card.address.trim()
        )
    }

    suspend fun extractWithGemini(
        frontBitmap: Bitmap,
        backBitmap: Bitmap?,
        apiKey: String
    ): ScannedCard? = withContext(Dispatchers.IO) {
        val frontStream = ByteArrayOutputStream()
        frontBitmap.compress(Bitmap.CompressFormat.JPEG, 92, frontStream)
        val frontBytes = frontStream.toByteArray()
        val frontBase64 = Base64.encodeToString(frontBytes, Base64.NO_WRAP)

        val backBase64 = if (backBitmap != null) {
            val backStream = ByteArrayOutputStream()
            backBitmap.compress(Bitmap.CompressFormat.JPEG, 92, backStream)
            val backBytes = backStream.toByteArray()
            Base64.encodeToString(backBytes, Base64.NO_WRAP)
        } else {
            null
        }

        val prompt = """
            Extract business card details from the provided front image (and back image if present).
            Return ONLY a single valid JSON object with these exact keys (use "" if missing):
            {
              "fullName": "",
              "phoneticName": "",
              "company": "",
              "department": "",
              "jobTitle": "",
              "email": "",
              "mobilePhone": "",
              "workPhone": "",
              "fax": "",
              "website": "",
              "address": "",
              "japaneseAddress": "",
              "notes": ""
            }
            Preserve Japanese kanji/kana/romaji accurately. Put furigana or reading in "phoneticName", and Japanese postal/street addresses in "japaneseAddress".
        """.trimIndent()

        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$GEMINI_MODEL_NAME:generateContent")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("x-goog-api-key", apiKey.trim())
            doOutput = true
            connectTimeout = 30000
            readTimeout = 30000
        }

        val parts = JSONArray().apply {
            put(JSONObject().put("text", prompt))
            put(JSONObject().put("inline_data", JSONObject().put("mime_type", "image/jpeg").put("data", frontBase64)))
            if (backBase64 != null) {
                put(JSONObject().put("inline_data", JSONObject().put("mime_type", "image/jpeg").put("data", backBase64)))
            }
        }

        val requestBody = JSONObject().put(
            "contents",
            JSONArray().put(JSONObject().put("parts", parts))
        )

        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(requestBody.toString()) }

        val responseCode = conn.responseCode
        if (responseCode != HttpURLConnection.HTTP_OK) {
            Log.e(TAG, "Gemini API error: HTTP $responseCode")
            return@withContext null
        }

        val responseString = conn.inputStream.bufferedReader(Charsets.UTF_8).readText()
        val root = JSONObject(responseString)
        val candidates = root.getJSONArray("candidates")
        val contentObj = candidates.getJSONObject(0).getJSONObject("content")
        val partsArr = contentObj.getJSONArray("parts")
        val textResult = partsArr.getJSONObject(0).getString("text")

        val cleaned = textResult
            .trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()

        val startIdx = cleaned.indexOf('{')
        val endIdx = cleaned.lastIndexOf('}')
        val jsonSlice = if (startIdx >= 0 && endIdx > startIdx) {
            cleaned.substring(startIdx, endIdx + 1)
        } else {
            cleaned
        }

        val obj = JSONObject(jsonSlice)
        fun str(key: String): String = obj.optString(key, "").trim()

        ScannedCard(
            fullName = str("fullName"),
            phoneticName = str("phoneticName"),
            company = str("company"),
            department = str("department"),
            jobTitle = str("jobTitle"),
            email = str("email"),
            mobilePhone = str("mobilePhone"),
            workPhone = str("workPhone"),
            fax = str("fax"),
            website = str("website"),
            address = str("address"),
            japaneseAddress = str("japaneseAddress"),
            notes = str("notes"),
            extractionMethod = "Gemini AI"
        )
    }

    suspend fun extractOfflineCombined(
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

        val recognizer = TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())
        return try {
            val frontEnhanced = enhanceForOcr(frontBitmap)
            val frontRawResult = recognizer.process(InputImage.fromBitmap(frontBitmap, 0)).await()
            val frontEnhResult = recognizer.process(InputImage.fromBitmap(frontEnhanced, 0)).await()

            val frontRawLines = extractSortedMlKitLines(frontRawResult, "MLKit-Raw")
            val frontEnhLines = extractSortedMlKitLines(frontEnhResult, "MLKit-Enhanced")

            val frontMlLines = mergeOcrLines(frontRawLines, frontEnhLines)
            if (BuildConfig.DEBUG) {
                lastMlKitConfidences = frontMlLines.map { it.confidence }
            }

            val backMlLines = if (backBitmap != null) {
                val backEnhanced = enhanceForOcr(backBitmap)
                val backRawResult = recognizer.process(InputImage.fromBitmap(backBitmap, 0)).await()
                val backEnhResult = recognizer.process(InputImage.fromBitmap(backEnhanced, 0)).await()

                val backRawLines = extractSortedMlKitLines(backRawResult, "MLKit-Raw")
                val backEnhLines = extractSortedMlKitLines(backEnhResult, "MLKit-Enhanced")

                mergeOcrLines(backRawLines, backEnhLines)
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

            val methodLabel = when {
                paddleUsed && backItems.isNotEmpty() -> "PaddleOCR + ML Kit (2-Sided)"
                paddleUsed -> "PaddleOCR + ML Kit"
                backItems.isNotEmpty() -> "Offline OCR (2-Sided)"
                else -> "Offline OCR"
            }

            parseCombinedItems(
                frontItems = frontItems,
                backItems = backItems,
                frontPath = frontPath,
                backPath = backPath,
                extractionMethod = methodLabel
            )
        } catch (_: Exception) {
            Log.e(TAG, "Offline OCR failed")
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
        frontItems: List<OcrTextLine>,
        backItems: List<OcrTextLine>,
        frontPath: String,
        backPath: String,
        extractionMethod: String
    ): ScannedCard {
        val allItems = frontItems + backItems
        val rawLines = allItems.map { it.text }
        val lineHeights = allItems.associate { it.text to it.height }
        val lineConfidencesMap = allItems.associate { it.text to it.confidence }
        val lineConfidencesList = allItems.map { it.confidence }

        val parsed = MeishiReaderParserEngine.parseLines(
            rawLines = rawLines,
            lineHeights = lineHeights,
            lineConfidences = lineConfidencesMap,
            lineConfidencesList = lineConfidencesList
        )

        val notesBuilder = StringBuilder()
        if (parsed.notes.isNotBlank()) {
            notesBuilder.append(parsed.notes)
        }
        if (backItems.isNotEmpty()) {
            if (notesBuilder.isNotEmpty()) notesBuilder.append("\n")
            notesBuilder.appendLine("Back side:")
            notesBuilder.append(backItems.joinToString(" | ") { it.text })
        }

        val result = ScannedCard(
            fullName = parsed.fullName,
            phoneticName = parsed.phoneticName,
            jobTitle = parsed.jobTitle,
            department = parsed.department,
            company = parsed.company,
            workPhone = parsed.workPhone,
            mobilePhone = parsed.mobilePhone,
            fax = parsed.fax,
            email = parsed.email,
            website = parsed.website,
            linkedin = parsed.linkedin,
            address = parsed.address,
            notes = notesBuilder.toString().trim(),
            imagePath = frontPath,
            backImagePath = backPath,
            extractionMethod = extractionMethod,
            rawOcrLines = rawLines,
            fieldConfidence = parsed.fieldConfidence
        )
        logSanitizedCard("OfflineParsed", result)
        return result
    }
}
