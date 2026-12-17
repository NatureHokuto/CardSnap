package com.example.cardsnap

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.max

private const val CARD_EXTRACTION_PROMPT = """
Extract business card details from the provided front image (and back image if present).
Return ONLY a single valid JSON object with these exact keys (use "" if a field is missing):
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
"""

private fun encodeUriToBase64Jpeg(
    context: Context,
    uri: Uri,
    maxDimension: Int = 2048,
    quality: Int = 92
): String? {
    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)

    val longestSide = max(bounds.outWidth, bounds.outHeight)
    var sampleSize = 1
    while (longestSide / sampleSize > maxDimension) {
        sampleSize *= 2
    }

    val decoded = BitmapFactory.decodeByteArray(
        bytes,
        0,
        bytes.size,
        BitmapFactory.Options().apply { inSampleSize = sampleSize }
    ) ?: return null

    val scaled = run {
        val currentMax = max(decoded.width, decoded.height)
        if (currentMax > maxDimension) {
            val scale = maxDimension.toFloat() / currentMax.toFloat()
            val targetW = (decoded.width * scale).toInt().coerceAtLeast(1)
            val targetH = (decoded.height * scale).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                if (it != decoded) decoded.recycle()
            }
        } else {
            decoded
        }
    }

    val out = ByteArrayOutputStream()
    scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
    if (!scaled.isRecycled) scaled.recycle()
    return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
}

private fun parseScannedCardJson(rawText: String, methodLabel: String): ScannedCard {
    val cleaned = rawText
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

    return ScannedCard(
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
        extractionMethod = methodLabel
    )
}

suspend fun extractWithOpenAi(
    context: Context,
    frontUri: Uri,
    backUri: Uri? = null,
    apiKey: String,
    model: String = "gpt-6-luna"
): Result<ScannedCard> = withContext(Dispatchers.IO) {
    runCatching {
        require(apiKey.isNotBlank()) { "OpenAI API key is empty" }
        val frontB64 = encodeUriToBase64Jpeg(context, frontUri)
            ?: error("Unable to read front card image")
        val backB64 = backUri?.let { encodeUriToBase64Jpeg(context, it) }

        val contentArray = JSONArray().apply {
            put(
                JSONObject()
                    .put("type", "text")
                    .put("text", CARD_EXTRACTION_PROMPT)
            )
            put(
                JSONObject()
                    .put("type", "image_url")
                    .put("image_url", JSONObject().put("url", "data:image/jpeg;base64,$frontB64"))
            )
            if (backB64 != null) {
                put(
                    JSONObject()
                        .put("type", "image_url")
                        .put("image_url", JSONObject().put("url", "data:image/jpeg;base64,$backB64"))
                )
            }
        }

        val payload = JSONObject()
            .put("model", model)
            .put("response_format", JSONObject().put("type", "json_object"))
            .put(
                "messages",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("content", contentArray)
                )
            )

        val conn = (URL("https://api.openai.com/v1/chat/completions").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20_000
            readTimeout = 45_000
            doOutput = true
            setRequestProperty("Authorization", "Bearer ${apiKey.trim()}")
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
        }

        conn.outputStream.use { os ->
            os.write(payload.toString().toByteArray(Charsets.UTF_8))
        }

        val code = conn.responseCode
        val responseBody = (if (code in 200..299) conn.inputStream else conn.errorStream)
            ?.bufferedReader(Charsets.UTF_8)
            ?.use { it.readText() }
            .orEmpty()
        conn.disconnect()

        check(code in 200..299) { "OpenAI API error ($code)" }

        val root = JSONObject(responseBody)
        val contentText = root.optJSONArray("choices")
            ?.optJSONObject(0)
            ?.optJSONObject("message")
            ?.optString("content", "")
            .orEmpty()

        check(contentText.isNotBlank()) { "OpenAI returned empty content" }
        parseScannedCardJson(contentText, methodLabel = "OpenAI")
    }
}

suspend fun extractWithClaude(
    context: Context,
    frontUri: Uri,
    backUri: Uri? = null,
    apiKey: String,
    model: String = "claude-sonnet-5-5"
): Result<ScannedCard> = withContext(Dispatchers.IO) {
    runCatching {
        require(apiKey.isNotBlank()) { "Claude API key is empty" }
        val frontB64 = encodeUriToBase64Jpeg(context, frontUri)
            ?: error("Unable to read front card image")
        val backB64 = backUri?.let { encodeUriToBase64Jpeg(context, it) }

        fun imageBlock(base64Data: String) = JSONObject()
            .put("type", "image")
            .put(
                "source",
                JSONObject()
                    .put("type", "base64")
                    .put("media_type", "image/jpeg")
                    .put("data", base64Data)
            )

        val contentArray = JSONArray().apply {
            put(imageBlock(frontB64))
            if (backB64 != null) {
                put(imageBlock(backB64))
            }
            put(
                JSONObject()
                    .put("type", "text")
                    .put("text", CARD_EXTRACTION_PROMPT)
            )
        }

        val payload = JSONObject()
            .put("model", model)
            .put("max_tokens", 1024)
            .put(
                "messages",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("content", contentArray)
                )
            )

        val conn = (URL("https://api.anthropic.com/v1/messages").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20_000
            readTimeout = 45_000
            doOutput = true
            setRequestProperty("x-api-key", apiKey.trim())
            setRequestProperty("anthropic-version", "2023-06-01")
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
        }

        conn.outputStream.use { os ->
            os.write(payload.toString().toByteArray(Charsets.UTF_8))
        }

        val code = conn.responseCode
        val responseBody = (if (code in 200..299) conn.inputStream else conn.errorStream)
            ?.bufferedReader(Charsets.UTF_8)
            ?.use { it.readText() }
            .orEmpty()
        conn.disconnect()

        check(code in 200..299) { "Claude API error ($code)" }

        val root = JSONObject(responseBody)
        val contentBlocks = root.optJSONArray("content")
        val combinedText = buildString {
            if (contentBlocks != null) {
                for (i in 0 until contentBlocks.length()) {
                    val block = contentBlocks.optJSONObject(i) ?: continue
                    if (block.optString("type") == "text") {
                        append(block.optString("text"))
                    }
                }
            }
        }

        check(combinedText.isNotBlank()) { "Claude returned empty content" }
        parseScannedCardJson(combinedText, methodLabel = "Claude")
    }
}

data class AiExtractionResult(
    val card: ScannedCard,
    val cloudSuccess: Boolean
)

suspend fun executeWithCloudFallback(
    cloudCall: suspend () -> ScannedCard,
    offlineCall: suspend () -> ScannedCard
): AiExtractionResult {
    return try {
        val card = cloudCall()
        AiExtractionResult(card, true)
    } catch (e: Exception) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        val fallback = offlineCall()
        AiExtractionResult(
            fallback.copy(extractionMethod = "Offline OCR (Cloud Failed)"),
            false
        )
    }
}

suspend fun extractCardWithProvider(
    context: Context,
    provider: CardAiProvider,
    frontUri: Uri,
    backUri: Uri? = null,
    apiKey: String
): AiExtractionResult = withContext(Dispatchers.IO) {
    executeWithCloudFallback(
        cloudCall = {
            when (provider) {
                CardAiProvider.OPENAI -> extractWithOpenAi(
                    context = context,
                    frontUri = frontUri,
                    backUri = backUri,
                    apiKey = apiKey
                ).getOrThrow()

                CardAiProvider.CLAUDE -> extractWithClaude(
                    context = context,
                    frontUri = frontUri,
                    backUri = backUri,
                    apiKey = apiKey
                ).getOrThrow()

                CardAiProvider.GEMINI -> {
                    require(apiKey.isNotBlank()) { "Gemini API key is empty" }
                    CardExtractor.processCardSides(
                        context = context,
                        frontUri = frontUri,
                        backUri = backUri,
                        apiKey = apiKey
                    )
                }
            }
        },
        offlineCall = {
            // Offline call does not accept an API key
            CardExtractor.processCardSides(
                context = context,
                frontUri = frontUri,
                backUri = backUri,
                apiKey = ""
            )
        }
    )
}
