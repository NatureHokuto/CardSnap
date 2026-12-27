package jp.meishireader.app

import java.nio.charset.StandardCharsets

sealed class NfcWriteResult {
    object Success : NfcWriteResult()
    object NfcUnavailable : NfcWriteResult()
    object NfcDisabled : NfcWriteResult()
    object TagReadOnly : NfcWriteResult()
    data class TooSmall(val requiredBytes: Int, val maxBytes: Int) : NfcWriteResult()
    object Unsupported : NfcWriteResult()
    object OverwriteNeedsConfirm : NfcWriteResult()
    object WriteFailed : NfcWriteResult()
    object VerifyFailed : NfcWriteResult()
}

object NfcUtils {

    fun createVCardNdefPayload(vCardText: String): ByteArray {
        return vCardText.toByteArray(StandardCharsets.UTF_8)
    }

    fun calculateVCardMessageSize(vCardText: String): Int {
        val payload = createVCardNdefPayload(vCardText)
        return 3 + 10 + payload.size
    }

    fun checkTagCapacity(requiredBytes: Int, maxBytes: Int): NfcWriteResult? {
        if (maxBytes <= 0 || requiredBytes > maxBytes) {
            return NfcWriteResult.TooSmall(requiredBytes, maxBytes)
        }
        return null
    }
}

fun shouldShareCard(switchOn: Boolean, isPro: Boolean): Boolean {
    return switchOn && isPro
}
