package jp.meishireader.app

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
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.max

const val GEMINI_MODEL_NAME = "gemini-3.5-flash"
const val OPENAI_MODEL_NAME = "gpt-6-luna"
const val CLAUDE_MODEL_NAME = "claude-sonnet-5-5"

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
    backUri: Uri?,
    apiKey: String
): Result<ScannedCard> = withContext(Dispatchers.IO) {
    runCatching {
        val frontBase64 = encodeUriToBase64Jpeg(context, frontUri)
            ?: error("Failed to read front image")
        val backBase64 = backUri?.let { encodeUriToBase64Jpeg(context, it) }

        val url = URL("https://api.openai.com/v1/chat/completions")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            setRequestProperty("Authorization", "Bearer ${apiKey.trim()}")
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            doOutput = true
            connectTimeout = 30000
            readTimeout = 30000
        }

        val contentArray = JSONArray().apply {
            put(JSONObject().put("type", "text").put("text", CARD_EXTRACTION_PROMPT))
            put(JSONObject().put("type", "image_url").put("image_url", JSONObject().put("url", "data:image/jpeg;base64,$frontBase64")))
            if (backBase64 != null) {
                put(JSONObject().put("type", "image_url").put("image_url", JSONObject().put("url", "data:image/jpeg;base64,$backBase64")))
            }
        }

        val messagesArray = JSONArray().put(
            JSONObject()
                .put("role", "user")
                .put("content", contentArray)
        )

        val requestBody = JSONObject()
            .put("model", OPENAI_MODEL_NAME)
            .put("messages", messagesArray)
            .put("max_tokens", 1000)
            .put("temperature", 0.1)

        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(requestBody.toString()) }

        val responseCode = conn.responseCode
        if (responseCode != HttpURLConnection.HTTP_OK) {
            val err = runCatching { conn.errorStream?.bufferedReader()?.readText() }.getOrNull() ?: "HTTP $responseCode"
            error("OpenAI error: $err")
        }

        val responseString = conn.inputStream.bufferedReader(Charsets.UTF_8).readText()
        val root = JSONObject(responseString)
        val choices = root.getJSONArray("choices")
        val firstChoice = choices.getJSONObject(0)
        val message = firstChoice.getJSONObject("message")
        val rawContent = message.getString("content")

        val method = if (backBase64 != null) "OpenAI $OPENAI_MODEL_NAME (2-Sided)" else "OpenAI $OPENAI_MODEL_NAME"
        parseScannedCardJson(rawContent, method)
    }
}

suspend fun extractWithClaude(
    context: Context,
    frontUri: Uri,
    backUri: Uri?,
    apiKey: String
): Result<ScannedCard> = withContext(Dispatchers.IO) {
    runCatching {
        val frontBase64 = encodeUriToBase64Jpeg(context, frontUri)
            ?: error("Failed to read front image")
        val backBase64 = backUri?.let { encodeUriToBase64Jpeg(context, it) }

        val url = URL("https://api.anthropic.com/v1/messages")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            setRequestProperty("x-api-key", apiKey.trim())
            setRequestProperty("anthropic-version", "2023-06-01")
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            doOutput = true
            connectTimeout = 30000
            readTimeout = 30000
        }

        val contentArray = JSONArray().apply {
            put(
                JSONObject()
                    .put("type", "image")
                    .put("source", JSONObject()
                        .put("type", "base64")
                        .put("media_type", "image/jpeg")
                        .put("data", frontBase64)
                    )
            )
            if (backBase64 != null) {
                put(
                    JSONObject()
                        .put("type", "image")
                        .put("source", JSONObject()
                            .put("type", "base64")
                            .put("media_type", "image/jpeg")
                            .put("data", backBase64)
                        )
                )
            }
            put(JSONObject().put("type", "text").put("text", CARD_EXTRACTION_PROMPT))
        }

        val messagesArray = JSONArray().put(
            JSONObject()
                .put("role", "user")
                .put("content", contentArray)
        )

        val requestBody = JSONObject()
            .put("model", CLAUDE_MODEL_NAME)
            .put("max_tokens", 1000)
            .put("messages", messagesArray)

        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(requestBody.toString()) }

        val responseCode = conn.responseCode
        if (responseCode != HttpURLConnection.HTTP_OK) {
            val err = runCatching { conn.errorStream?.bufferedReader()?.readText() }.getOrNull() ?: "HTTP $responseCode"
            error("Claude error: $err")
        }

        val responseString = conn.inputStream.bufferedReader(Charsets.UTF_8).readText()
        val root = JSONObject(responseString)
        val contentList = root.getJSONArray("content")
        val rawContent = contentList.getJSONObject(0).getString("text")

        val method = if (backBase64 != null) "Claude $CLAUDE_MODEL_NAME (2-Sided)" else "Claude $CLAUDE_MODEL_NAME"
        parseScannedCardJson(rawContent, method)
    }
}

data class AiExtractionResult(
    val card: ScannedCard,
    val cloudSuccess: Boolean
)

suspend fun executeWithCloudFallback(
    cloudCall: suspend () -> ScannedCard,
    offlineCall: suspend () -> ScannedCard
): AiExtractionResult = withContext(Dispatchers.IO) {
    try {
        val cloudCard = cloudCall()
        AiExtractionResult(cloudCard, true)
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
            CardExtractor.processCardSides(
                context = context,
                frontUri = frontUri,
                backUri = backUri,
                apiKey = ""
            )
        }
    )
}
