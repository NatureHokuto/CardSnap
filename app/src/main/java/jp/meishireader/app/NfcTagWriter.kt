package jp.meishireader.app

import android.app.Activity
import android.content.Context
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import android.util.Log
import java.nio.charset.StandardCharsets

class NfcTagWriter(private val context: Context) {

    private val TAG = "NfcTagWriter"

    fun checkNfcState(): NfcWriteResult {
        val adapter = NfcAdapter.getDefaultAdapter(context) ?: return NfcWriteResult.NfcUnavailable
        if (!adapter.isEnabled) return NfcWriteResult.NfcDisabled
        return NfcWriteResult.Success
    }

    fun enableReaderMode(activity: Activity, onTagDiscovered: (Tag) -> Unit) {
        val adapter = NfcAdapter.getDefaultAdapter(activity) ?: return
        if (!adapter.isEnabled) return
        val flags = NfcAdapter.FLAG_READER_NFC_A or
                NfcAdapter.FLAG_READER_NFC_B or
                NfcAdapter.FLAG_READER_NFC_F or
                NfcAdapter.FLAG_READER_NFC_V or
                NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK
        adapter.enableReaderMode(activity, { tag ->
            if (tag != null) {
                onTagDiscovered(tag)
            }
        }, flags, null)
    }

    fun disableReaderMode(activity: Activity) {
        val adapter = NfcAdapter.getDefaultAdapter(activity) ?: return
        try {
            adapter.disableReaderMode(activity)
        } catch (e: Exception) {
            Log.w(TAG, "Disable reader mode error")
        }
    }

    fun buildVCardNdefMessage(vCardText: String): NdefMessage {
        val payload = vCardText.toByteArray(StandardCharsets.UTF_8)
        val mimeRecord = NdefRecord.createMime("text/vcard", payload)
        return NdefMessage(arrayOf(mimeRecord))
    }

    fun writeVCardToTag(
        tag: Tag,
        vCardText: String,
        userConfirmedOverwrite: Boolean = false
    ): NfcWriteResult {
        val stateCheck = checkNfcState()
        if (stateCheck != NfcWriteResult.Success) {
            return stateCheck
        }

        val message = buildVCardNdefMessage(vCardText)
        val messageBytes = message.toByteArray()
        val requiredBytes = messageBytes.size

        val ndef = Ndef.get(tag)
        if (ndef != null) {
            return writeToNdefTag(ndef, message, messageBytes, requiredBytes, userConfirmedOverwrite)
        }

        val ndefFormatable = NdefFormatable.get(tag)
        if (ndefFormatable != null) {
            return formatAndWriteNdefTag(ndefFormatable, message, messageBytes)
        }

        return NfcWriteResult.Unsupported
    }

    private fun writeToNdefTag(
        ndef: Ndef,
        message: NdefMessage,
        messageBytes: ByteArray,
        requiredBytes: Int,
        userConfirmedOverwrite: Boolean
    ): NfcWriteResult {
        if (!ndef.isWritable) {
            return NfcWriteResult.TagReadOnly
        }

        val maxBytes = ndef.maxSize
        val capacityCheck = NfcUtils.checkTagCapacity(requiredBytes, maxBytes)
        if (capacityCheck != null) {
            return capacityCheck
        }

        try {
            ndef.connect()

            // Check if tag already has existing NDEF content
            val existingMsg = ndef.cachedNdefMessage ?: runCatching { ndef.ndefMessage }.getOrNull()
            val hasExistingData = existingMsg != null && existingMsg.records.isNotEmpty()

            if (hasExistingData && !userConfirmedOverwrite) {
                return NfcWriteResult.OverwriteNeedsConfirm
            }

            // Write NDEF message (NEVER CALL MAKE_READ_ONLY)
            ndef.writeNdefMessage(message)

            // Read back and compare bytes to verify write
            val readBack = ndef.ndefMessage
            if (readBack == null || !readBack.toByteArray().contentEquals(messageBytes)) {
                return NfcWriteResult.VerifyFailed
            }

            return NfcWriteResult.Success
        } catch (e: Exception) {
            Log.e(TAG, "Write NDEF error")
            return NfcWriteResult.WriteFailed
        } finally {
            runCatching { ndef.close() }
        }
    }

    private fun formatAndWriteNdefTag(
        ndefFormatable: NdefFormatable,
        message: NdefMessage,
        messageBytes: ByteArray
    ): NfcWriteResult {
        try {
            ndefFormatable.connect()
            // Format tag without locking (NEVER CALL FORMAT_READ_ONLY)
            ndefFormatable.format(message)
            return NfcWriteResult.Success
        } catch (e: Exception) {
            Log.e(TAG, "Format NDEF error")
            return NfcWriteResult.WriteFailed
        } finally {
            runCatching { ndefFormatable.close() }
        }
    }
}
