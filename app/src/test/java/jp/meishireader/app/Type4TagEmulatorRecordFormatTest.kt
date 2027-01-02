package jp.meishireader.app

import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Type4TagEmulatorRecordFormatTest {

    private class ParsedRecord(val flags: Int, val type: String, val payload: String)

    private fun b(vararg values: Int): ByteArray = ByteArray(values.size) { values[it].toByte() }

    private fun selectNdefApplication(e: Type4TagEmulator): ByteArray =
        e.processCommandApdu(b(0x00, 0xA4, 0x04, 0x00, 0x07) + Type4TagEmulator.AID_NDEF + b(0x00))

    private fun selectFile(e: Type4TagEmulator, id: ByteArray): ByteArray =
        e.processCommandApdu(b(0x00, 0xA4, 0x00, 0x0C, 0x02) + id)

    private fun readBinary(e: Type4TagEmulator, offset: Int, length: Int): ByteArray {
        val response = e.processCommandApdu(b(0x00, 0xB0, offset shr 8, offset and 0xFF, length))
        assertArrayEquals(Type4TagEmulator.SW_SUCCESS, response.copyOfRange(response.size - 2, response.size))
        return response.copyOfRange(0, response.size - 2)
    }

    /** Reads the NDEF message the way a phone acting as a reader does: NLEN first, then the message in pieces. */
    private fun readWholeNdefMessage(e: Type4TagEmulator): ByteArray {
        assertArrayEquals(Type4TagEmulator.SW_SUCCESS, selectNdefApplication(e))
        assertArrayEquals(Type4TagEmulator.SW_SUCCESS, selectFile(e, Type4TagEmulator.FILE_ID_NDEF))
        val nlenBytes = readBinary(e, 0, 2)
        val nlen = ((nlenBytes[0].toInt() and 0xFF) shl 8) or (nlenBytes[1].toInt() and 0xFF)
        val out = ByteArrayOutputStream()
        var offset = 2
        while (out.size() < nlen) {
            val chunk = minOf(100, nlen - out.size())
            out.write(readBinary(e, offset, chunk))
            offset += chunk
        }
        return out.toByteArray()
    }

    /** Parses one NDEF record exactly as the NFC Forum layout defines it. */
    private fun parse(msg: ByteArray): ParsedRecord {
        val flags = msg[0].toInt() and 0xFF
        val typeLen = msg[1].toInt() and 0xFF
        val shortRecord = (flags and 0x10) != 0
        var pos = 2
        val payloadLen: Int
        if (shortRecord) {
            payloadLen = msg[pos].toInt() and 0xFF
            pos += 1
        } else {
            payloadLen = ((msg[pos].toInt() and 0xFF) shl 24) or
                ((msg[pos + 1].toInt() and 0xFF) shl 16) or
                ((msg[pos + 2].toInt() and 0xFF) shl 8) or
                (msg[pos + 3].toInt() and 0xFF)
            pos += 4
        }
        val type = String(msg, pos, typeLen, StandardCharsets.UTF_8)
        pos += typeLen
        assertEquals("record must end exactly at the end of the message", msg.size, pos + payloadLen)
        val payload = String(msg, pos, payloadLen, StandardCharsets.UTF_8)
        return ParsedRecord(flags, type, payload)
    }

    private fun emulatorWith(vCard: String) = Type4TagEmulator().also { it.setVCardPayload(vCard) }

    private val shortCard = "BEGIN:VCARD\nVERSION:3.0\nFN:Test Person\nEND:VCARD"
    private val longCard = "BEGIN:VCARD\nVERSION:3.0\nFN:Test Person\nNOTE:" + "x".repeat(400) + "\nEND:VCARD"

    @Test
    fun shortVCardIsOneShortRecordMarkedFirstAndLast() {
        val record = parse(readWholeNdefMessage(emulatorWith(shortCard)))
        assertEquals(0xD2, record.flags)
        assertEquals("text/vcard", record.type)
        assertEquals(shortCard, record.payload)
    }

    @Test
    fun longVCardIsOneLongRecordMarkedFirstAndLast() {
        val record = parse(readWholeNdefMessage(emulatorWith(longCard)))
        assertEquals(0xC2, record.flags)
        assertEquals("text/vcard", record.type)
        assertEquals(longCard, record.payload)
    }

    @Test
    fun capabilityContainerIs15BytesAndPointsToTheNdefFile() {
        val e = Type4TagEmulator()
        assertArrayEquals(Type4TagEmulator.SW_SUCCESS, selectNdefApplication(e))
        assertArrayEquals(Type4TagEmulator.SW_SUCCESS, selectFile(e, Type4TagEmulator.FILE_ID_CC))
        val cc = readBinary(e, 0, 15)
        assertEquals(15, cc.size)
        assertEquals(0x000F, ((cc[0].toInt() and 0xFF) shl 8) or (cc[1].toInt() and 0xFF))
        assertEquals(0xE1, cc[9].toInt() and 0xFF)
        assertEquals(0x04, cc[10].toInt() and 0xFF)
    }

    @Test
    fun selectingAnotherApplicationIsRefused() {
        val e = Type4TagEmulator()
        val other = b(0x00, 0xA4, 0x04, 0x00, 0x07, 0xA0, 0x00, 0x00, 0x00, 0x03, 0x10, 0x10, 0x00)
        assertArrayEquals(Type4TagEmulator.SW_FILE_NOT_FOUND, e.processCommandApdu(other))
    }

    @Test
    fun readingWithoutSelectingAFileIsRefused() {
        val e = Type4TagEmulator()
        assertArrayEquals(Type4TagEmulator.SW_FILE_NOT_FOUND, e.processCommandApdu(b(0x00, 0xB0, 0x00, 0x00, 0x02)))
    }

    @Test
    fun aTypicalFullProfileNeedsTheLongRecord() {
        val profile = UserProfile(
            fullName = "Test Person",
            jobTitle = "Regional Sales Manager",
            department = "Sales Division",
            company = "Example Trading Co",
            phone = "03-0000-0000",
            mobile = "090-0000-0000",
            email = "test.person@example.com",
            website = "https://www.example.com",
            address = "1-2-3 Example-cho, Chiyoda-ku, Tokyo 100-0000"
        )
        val size = profile.toVCard().toByteArray(StandardCharsets.UTF_8).size
        assertTrue("vCard is $size bytes", size > 255)
    }
}