package jp.meishireader.app

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets

class Type4TagEmulatorTest {

    private fun selectAidApdu(): ByteArray {
        return byteArrayOf(
            0x00.toByte(), 0xA4.toByte(), 0x04.toByte(), 0x00.toByte(), 0x07.toByte(),
            0xD2.toByte(), 0x76.toByte(), 0x00.toByte(), 0x00.toByte(), 0x85.toByte(), 0x01.toByte(), 0x01.toByte()
        )
    }

    private fun selectFileApdu(fileId: ByteArray): ByteArray {
        return byteArrayOf(
            0x00.toByte(), 0xA4.toByte(), 0x00.toByte(), 0x0C.toByte(), 0x02.toByte(),
            fileId[0], fileId[1]
        )
    }

    private fun readBinaryApdu(offset: Int, le: Int): ByteArray {
        val p1 = ((offset shr 8) and 0x7F).toByte()
        val p2 = (offset and 0xFF).toByte()
        return byteArrayOf(0x00.toByte(), 0xB0.toByte(), p1, p2, le.toByte())
    }

    @Test
    fun testFullType4TagReadFlow() {
        val emulator = Type4TagEmulator()
        val profile = UserProfile(
            fullName = "Sample User",
            company = "Sample Tech Inc",
            email = "sample@example.com"
        )
        val vCardText = profile.toVCard()
        emulator.setVCardPayload(vCardText)

        // 1. SELECT AID D2760000850101
        val aidResp = emulator.processCommandApdu(selectAidApdu())
        assertArrayEquals("SELECT AID must return 90 00", Type4TagEmulator.SW_SUCCESS, aidResp)

        // 2. SELECT File E103 (CC file)
        val ccSelectResp = emulator.processCommandApdu(selectFileApdu(Type4TagEmulator.FILE_ID_CC))
        assertArrayEquals("SELECT E103 must return 90 00", Type4TagEmulator.SW_SUCCESS, ccSelectResp)

        // 3. READ BINARY CC file (15 bytes)
        val ccReadResp = emulator.processCommandApdu(readBinaryApdu(offset = 0, le = 15))
        assertTrue("CC read response must end with 90 00", ccReadResp.size >= 2)
        val statusCc = ccReadResp.copyOfRange(ccReadResp.size - 2, ccReadResp.size)
        assertArrayEquals("CC read must return 90 00", Type4TagEmulator.SW_SUCCESS, statusCc)

        val ccData = ccReadResp.copyOfRange(0, ccReadResp.size - 2)
        assertEquals(15, ccData.size)
        assertEquals(0x00.toByte(), ccData[0])
        assertEquals(0x0F.toByte(), ccData[1]) // CCLEN = 15
        assertEquals(0x20.toByte(), ccData[2]) // Version 2.0
        assertEquals(0xE1.toByte(), ccData[9]) // NDEF File ID E104
        assertEquals(0x04.toByte(), ccData[10])
        assertEquals(0x00.toByte(), ccData[13]) // Read access = 00
        assertEquals(0xFF.toByte(), ccData[14]) // Write access = FF (read-only)

        // 4. SELECT File E104 (NDEF file)
        val ndefSelectResp = emulator.processCommandApdu(selectFileApdu(Type4TagEmulator.FILE_ID_NDEF))
        assertArrayEquals("SELECT E104 must return 90 00", Type4TagEmulator.SW_SUCCESS, ndefSelectResp)

        // 5. READ BINARY NLEN (2 bytes)
        val nlenReadResp = emulator.processCommandApdu(readBinaryApdu(offset = 0, le = 2))
        val statusNlen = nlenReadResp.copyOfRange(nlenReadResp.size - 2, nlenReadResp.size)
        assertArrayEquals("NLEN read must return 90 00", Type4TagEmulator.SW_SUCCESS, statusNlen)

        val nlenHigh = nlenReadResp[0].toInt() and 0xFF
        val nlenLow = nlenReadResp[1].toInt() and 0xFF
        val nlen = (nlenHigh shl 8) or nlenLow
        assertTrue("NDEF message length must be > 0", nlen > 0)

        // 6. READ NDEF Message in chunks (offset starting at 2)
        val reassembledNdef = mutableListOf<Byte>()
        var currentOffset = 2
        val chunkSize = 40
        while (reassembledNdef.size < nlen) {
            val remaining = nlen - reassembledNdef.size
            val requestLen = minOf(chunkSize, remaining)
            val chunkResp = emulator.processCommandApdu(readBinaryApdu(offset = currentOffset, le = requestLen))
            val statusChunk = chunkResp.copyOfRange(chunkResp.size - 2, chunkResp.size)
            assertArrayEquals("Chunk read must return 90 00", Type4TagEmulator.SW_SUCCESS, statusChunk)

            val chunkData = chunkResp.copyOfRange(0, chunkResp.size - 2)
            reassembledNdef.addAll(chunkData.toList())
            currentOffset += chunkData.size
        }

        assertEquals(nlen, reassembledNdef.size)

        // Verify reassembled NDEF message
        val ndefBytes = reassembledNdef.toByteArray()
        val typeLen = ndefBytes[1].toInt() and 0xFF
        val payloadLen = ndefBytes[2].toInt() and 0xFF

        val typeStr = String(ndefBytes, 3, typeLen, StandardCharsets.UTF_8)
        val payloadStr = String(ndefBytes, 3 + typeLen, payloadLen, StandardCharsets.UTF_8)

        assertEquals("text/vcard", typeStr)
        assertEquals(vCardText, payloadStr)
    }

    @Test
    fun testReadsBeforeSelectionFail() {
        val emulator = Type4TagEmulator()

        val readResp = emulator.processCommandApdu(readBinaryApdu(offset = 0, le = 16))
        assertArrayEquals("Read before selection must return SW_FILE_NOT_FOUND (6A 82)", Type4TagEmulator.SW_FILE_NOT_FOUND, readResp)
    }

    @Test
    fun testOffsetBeyondEndIsRejected() {
        val emulator = Type4TagEmulator()
        emulator.setVCardPayload("Sample vCard")

        emulator.processCommandApdu(selectAidApdu())
        emulator.processCommandApdu(selectFileApdu(Type4TagEmulator.FILE_ID_NDEF))

        val readResp = emulator.processCommandApdu(readBinaryApdu(offset = 5000, le = 16))
        assertArrayEquals("Offset beyond end must return SW_SECURITY_STATUS_NOT_SATISFIED (69 82)", Type4TagEmulator.SW_SECURITY_STATUS_NOT_SATISFIED, readResp)
    }

    @Test
    fun testUpdateBinaryIsRejected() {
        val emulator = Type4TagEmulator()
        val updateApdu = byteArrayOf(
            0x00.toByte(), 0xD6.toByte(), 0x00.toByte(), 0x00.toByte(), 0x05.toByte(),
            0x01.toByte(), 0x02.toByte(), 0x03.toByte(), 0x04.toByte(), 0x05.toByte()
        )

        val resp = emulator.processCommandApdu(updateApdu)
        assertArrayEquals("UPDATE BINARY must return SW_SECURITY_STATUS_NOT_SATISFIED (69 82)", Type4TagEmulator.SW_SECURITY_STATUS_NOT_SATISFIED, resp)
    }

    @Test
    fun testLargeVCardReadInSeveralChunks() {
        val emulator = Type4TagEmulator()
        val largeProfile = UserProfile(
            fullName = "Sample Long User Name",
            jobTitle = "Chief Technology Officer & Vice President of R&D",
            department = "Advanced Global AI Systems Research Division",
            company = "Sample International Corporate Group Solutions Inc",
            phone = "+81(0)3 1234 5678",
            mobile = "+81(0)90 9876 5432",
            email = "sample.long.user.name.for.testing.nfc@sample-international-corporate-group.co.jp",
            website = "https://www.sample-international-corporate-group.co.jp/research/ai/division",
            address = "1-2-3 Sample Building 15F, Marunouchi, Chiyoda-ku, Tokyo 100-0001 Japan"
        )
        val vCardText = largeProfile.toVCard()
        emulator.setVCardPayload(vCardText)

        emulator.processCommandApdu(selectAidApdu())
        emulator.processCommandApdu(selectFileApdu(Type4TagEmulator.FILE_ID_NDEF))

        val nlenResp = emulator.processCommandApdu(readBinaryApdu(offset = 0, le = 2))
        val nlen = ((nlenResp[0].toInt() and 0xFF) shl 8) or (nlenResp[1].toInt() and 0xFF)

        val reassembled = mutableListOf<Byte>()
        var offset = 2
        while (reassembled.size < nlen) {
            val req = minOf(64, nlen - reassembled.size)
            val resp = emulator.processCommandApdu(readBinaryApdu(offset = offset, le = req))
            val chunk = resp.copyOfRange(0, resp.size - 2)
            reassembled.addAll(chunk.toList())
            offset += chunk.size
        }

        val ndefBytes = reassembled.toByteArray()
        val typeLen = ndefBytes[1].toInt() and 0xFF
        val payloadLen = ((ndefBytes[2].toInt() and 0xFF) shl 24) or
                ((ndefBytes[3].toInt() and 0xFF) shl 16) or
                ((ndefBytes[4].toInt() and 0xFF) shl 8) or
                (ndefBytes[5].toInt() and 0xFF)

        val payloadStr = String(ndefBytes, 6 + typeLen, payloadLen, StandardCharsets.UTF_8)
        assertEquals(vCardText, payloadStr)
    }

    @Test
    fun testEmptyProfileProducesValidMessage() {
        val emulator = Type4TagEmulator()
        val emptyProfile = UserProfile()
        val vCardText = emptyProfile.toVCard()
        emulator.setVCardPayload(vCardText)

        emulator.processCommandApdu(selectAidApdu())
        val selectResp = emulator.processCommandApdu(selectFileApdu(Type4TagEmulator.FILE_ID_NDEF))
        assertArrayEquals("Select NDEF must succeed for empty profile", Type4TagEmulator.SW_SUCCESS, selectResp)

        val nlenResp = emulator.processCommandApdu(readBinaryApdu(offset = 0, le = 2))
        val nlen = ((nlenResp[0].toInt() and 0xFF) shl 8) or (nlenResp[1].toInt() and 0xFF)
        assertTrue("Empty profile vCard length must be > 0", nlen > 0)
    }
}
