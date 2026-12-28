package jp.meishireader.app

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.util.UUID

data class ScannedCard(
    val id: String = UUID.randomUUID().toString(),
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
    val address: String = "",
    val japaneseAddress: String = "",
    val notes: String = "",
    val linkedin: String = "",
    val imagePath: String = "",
    val backImagePath: String = "",
    val extractionMethod: String = "AI",
    val scannedAt: Long = System.currentTimeMillis(),
    @Transient val rawOcrLines: List<String> = emptyList(),
    val isFavorite: Boolean = false,
    val fieldConfidence: Map<String, Float?> = emptyMap(),
    val isSynced: Boolean = false
)

data class UserProfile(
    val fullName: String = "",
    val jobTitle: String = "",
    val department: String = "",
    val company: String = "",
    val phone: String = "",
    val mobile: String = "",
    val email: String = "",
    val website: String = "",
    val address: String = "",
    val linkedin: String = ""
) {
    fun toVCard(): String {
        return buildString {
            appendLine("BEGIN:VCARD")
            appendLine("VERSION:3.0")
            if (fullName.isNotBlank()) {
                appendLine("FN:${fullName.trim()}")
                appendLine("N:${fullName.trim()};;;;")
            }
            if (company.isNotBlank() || department.isNotBlank()) {
                val org = listOf(company.trim(), department.trim())
                    .filter { it.isNotBlank() }
                    .joinToString(";")
                appendLine("ORG:$org")
            }
            if (jobTitle.isNotBlank()) appendLine("TITLE:${jobTitle.trim()}")
            if (mobile.isNotBlank()) appendLine("TEL;TYPE=CELL:${mobile.trim()}")
            if (phone.isNotBlank()) appendLine("TEL;TYPE=WORK,VOICE:${phone.trim()}")
            if (email.isNotBlank()) appendLine("EMAIL;TYPE=PREF,INTERNET:${email.trim()}")
            if (website.isNotBlank()) appendLine("URL:${website.trim()}")
            if (linkedin.isNotBlank()) {
                val exportUrl = linkedinForExport(linkedin)
                if (exportUrl.isNotBlank()) {
                    appendLine("X-SOCIALPROFILE;type=linkedin:$exportUrl")
                }
            }
            if (address.isNotBlank()) {
                val cleanAddr = address.replace("\n", ", ").trim()
                appendLine("ADR;TYPE=WORK:;;$cleanAddr;;;;")
            }
            append("END:VCARD")
        }
    }
}

enum class CardAiProvider(val storageValue: String, val displayName: String) {
    GEMINI("gemini", "Gemini"),
    OPENAI("openai", "OpenAI (ChatGPT)"),
    CLAUDE("claude", "Claude");

    companion object {
        fun fromStorage(value: String?): CardAiProvider =
            entries.firstOrNull { it.storageValue.equals(value, ignoreCase = true) } ?: GEMINI
    }
}

class LocalStorage(context: Context) {
    private val prefs = context.getSharedPreferences("cardsnap_pro_prefs", Context.MODE_PRIVATE)
    private val gson = Gson()

    fun getStagedCards(): List<ScannedCard> {
        val json = prefs.getString("staged_cards", null) ?: return emptyList()
        return try {
            val type = object : TypeToken<List<ScannedCard>>() {}.type
            gson.fromJson(json, type) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveStagedCards(cards: List<ScannedCard>) {
        prefs.edit().putString("staged_cards", gson.toJson(cards)).apply()
    }

    fun getUserProfile(): UserProfile {
        val json = prefs.getString("user_profile", null) ?: return UserProfile()
        return try {
            gson.fromJson(json, UserProfile::class.java) ?: UserProfile()
        } catch (_: Exception) {
            UserProfile()
        }
    }

    fun saveUserProfile(profile: UserProfile) {
        prefs.edit().putString("user_profile", gson.toJson(profile)).apply()
    }

    var isProUnlocked: Boolean
        get() = prefs.getBoolean("verified_pro_purchased", false)
        set(value) = prefs.edit().putBoolean("verified_pro_purchased", value).apply()

    var twoSidedMode: Boolean
        get() = prefs.getBoolean("two_sided_mode", true)
        set(value) = prefs.edit().putBoolean("two_sided_mode", value).apply()

    var geminiApiKey: String
        get() = prefs.getString("gemini_api_key", "") ?: ""
        set(value) = prefs.edit().putString("gemini_api_key", value.trim()).apply()

    var aiProvider: CardAiProvider
        get() = CardAiProvider.fromStorage(
            prefs.getString("ai_provider", CardAiProvider.GEMINI.storageValue)
        )
        set(value) = prefs.edit().putString("ai_provider", value.storageValue).apply()

    var openAiApiKey: String
        get() = prefs.getString("openai_api_key", "") ?: ""
        set(value) = prefs.edit().putString("openai_api_key", value.trim()).apply()

    var claudeApiKey: String
        get() = prefs.getString("claude_api_key", "") ?: ""
        set(value) = prefs.edit().putString("claude_api_key", value.trim()).apply()

    var targetGmailAccount: String
        get() = prefs.getString("target_gmail", "") ?: ""
        set(value) = prefs.edit().putString("target_gmail", value.trim()).apply()

    var targetAccountType: String
        get() {
            val type = prefs.getString("target_account_type", null)
            if (type != null) return type
            return if (targetGmailAccount.isNotBlank()) "com.google" else ""
        }
        set(value) = prefs.edit().putString("target_account_type", value.trim()).apply()

    var debugForcePro: Boolean
        get() = prefs.getBoolean("debug_force_pro", false)
        set(value) = prefs.edit().putBoolean("debug_force_pro", value).apply()

    var isNfcSharingEnabled: Boolean
        get() = prefs.getBoolean("nfc_sharing_enabled", false)
        set(value) = prefs.edit().putBoolean("nfc_sharing_enabled", value).apply()

    var hasAcknowledgedCloudNotice: Boolean
        get() = prefs.getBoolean("has_acknowledged_cloud_notice", false)
        set(value) = prefs.edit().putBoolean("has_acknowledged_cloud_notice", value).apply()
}
