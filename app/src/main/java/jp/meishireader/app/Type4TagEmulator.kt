package jp.meishireader.app

import java.nio.charset.StandardCharsets

class Type4TagEmulator {

    enum class SelectedFile {
        NONE,
        CC,
        NDEF
    }

    private var selectedFile = SelectedFile.NONE
    private var ndefMessageBytes: ByteArray = byteArrayOf()

    companion object {
        val AID_NDEF = byteArrayOf(
            0xD2.toByte(), 0x76.toByte(), 0x00.toByte(), 0x00.toByte(),
            0x85.toByte(), 0x01.toByte(), 0x01.toByte()
        )
        val FILE_ID_CC = byteArrayOf(0xE1.toByte(), 0x03.toByte())
        val FILE_ID_NDEF = byteArrayOf(0xE1.toByte(), 0x04.toByte())

        val SW_SUCCESS = byteArrayOf(0x90.toByte(), 0x00.toByte())
        val SW_FILE_NOT_FOUND = byteArrayOf(0x6A.toByte(), 0x82.toByte())
        val SW_SECURITY_STATUS_NOT_SATISFIED = byteArrayOf(0x69.toByte(), 0x82.toByte())
        val SW_INS_NOT_SUPPORTED = byteArrayOf(0x6D.toByte(), 0x00.toByte())
        val SW_WRONG_LENGTH = byteArrayOf(0x67.toByte(), 0x00.toByte())

        // 15-byte Capability Container (CC file E103)
        val CC_CONTENT = byteArrayOf(
            0x00, 0x0F, // CCLEN (15 bytes)
            0x20,       // Mapping Version 2.0
            0x00, 0x80.toByte(), // MLe (128 bytes read buffer)
            0x00, 0x80.toByte(), // MLc (128 bytes write buffer)
            0x05, 0x06, // NDEF File Control TLV (T=05, L=06)
            0xE1.toByte(), 0x04, // File ID (E104)
            0x08, 0x00, // Maximum NDEF file size (2048 bytes)
            0x00,       // Read access = 0x00 (granted)
            0xFF.toByte() // Write access = 0xFF (read-only)
        )
    }

    fun setVCardPayload(vCardText: String) {
        val vCardBytes = vCardText.toByteArray(StandardCharsets.UTF_8)
        val typeBytes = "text/vcard".toByteArray(StandardCharsets.UTF_8)
        val payloadLen = vCardBytes.size

        val ndefRecord = if (payloadLen <= 255) {
            val header = byteArrayOf(
                0xD2.toByte(), // MB=1, ME=1, CF=0, SR=1, IL=0, TNF=2 (MIME)
                typeBytes.size.toByte(),
                payloadLen.toByte()
            )
            header + typeBytes + vCardBytes
        } else {
            val header = byteArrayOf(
                0x92.toByte(), // MB=1, ME=1, CF=0, SR=0, IL=0, TNF=2 (MIME)
                typeBytes.size.toByte(),
                ((payloadLen shr 24) and 0xFF).toByte(),
                ((payloadLen shr 16) and 0xFF).toByte(),
                ((payloadLen shr 8) and 0xFF).toByte(),
                (payloadLen and 0xFF).toByte()
            )
            header + typeBytes + vCardBytes
        }

        ndefMessageBytes = ndefRecord
    }

    fun reset() {
        selectedFile = SelectedFile.NONE
    }

    fun processCommandApdu(apdu: ByteArray): ByteArray {
        if (apdu.size < 4) return SW_WRONG_LENGTH

        val ins = apdu[1].toInt() and 0xFF
        val p1 = apdu[2].toInt() and 0xFF
        val p2 = apdu[3].toInt() and 0xFF

        return when (ins) {
            0xA4 -> processSelect(apdu, p1, p2)
            0xB0 -> processReadBinary(apdu, p1, p2)
            0xD6 -> SW_SECURITY_STATUS_NOT_SATISFIED
            else -> SW_INS_NOT_SUPPORTED
        }
    }

    private fun processSelect(apdu: ByteArray, p1: Int, p2: Int): ByteArray {
        if (p1 == 0x04 && p2 == 0x00) {
            if (apdu.size < 5) return SW_WRONG_LENGTH
            val lc = apdu[4].toInt() and 0xFF
            if (apdu.size < 5 + lc) return SW_WRONG_LENGTH
            val aid = apdu.copyOfRange(5, 5 + lc)
            return if (aid.contentEquals(AID_NDEF)) {
                selectedFile = SelectedFile.NONE
                SW_SUCCESS
            } else {
                SW_FILE_NOT_FOUND
            }
        } else if (p1 == 0x00 && p2 == 0x0C) {
            if (apdu.size < 7) return SW_WRONG_LENGTH
            val lc = apdu[4].toInt() and 0xFF
            if (lc != 2) return SW_WRONG_LENGTH
            val fileId = apdu.copyOfRange(5, 7)
            return when {
                fileId.contentEquals(FILE_ID_CC) -> {
                    selectedFile = SelectedFile.CC
                    SW_SUCCESS
                }
                fileId.contentEquals(FILE_ID_NDEF) -> {
                    selectedFile = SelectedFile.NDEF
                    SW_SUCCESS
                }
                else -> {
                    selectedFile = SelectedFile.NONE
                    SW_FILE_NOT_FOUND
                }
            }
        }
        return SW_FILE_NOT_FOUND
    }

    private fun processReadBinary(apdu: ByteArray, p1: Int, p2: Int): ByteArray {
        val offset = ((p1 and 0x7F) shl 8) or (p2 and 0xFF)
        val le = if (apdu.size > 4) apdu.last().toInt() and 0xFF else 0
        val requestLen = if (le == 0) 256 else le

        val fileData = when (selectedFile) {
            SelectedFile.CC -> CC_CONTENT
            SelectedFile.NDEF -> {
                val nlenHigh = ((ndefMessageBytes.size shr 8) and 0xFF).toByte()
                val nlenLow = (ndefMessageBytes.size and 0xFF).toByte()
                byteArrayOf(nlenHigh, nlenLow) + ndefMessageBytes
            }
            SelectedFile.NONE -> return SW_FILE_NOT_FOUND
        }

        if (offset >= fileData.size) {
            return SW_SECURITY_STATUS_NOT_SATISFIED
        }

        val available = fileData.size - offset
        val readLen = minOf(requestLen, available)
        val readChunk = fileData.copyOfRange(offset, offset + readLen)

        return readChunk + SW_SUCCESS
    }
}
