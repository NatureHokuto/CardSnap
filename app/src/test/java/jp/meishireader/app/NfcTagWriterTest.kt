package jp.meishireader.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NfcTagWriterTest {

    @Test
    fun testVCardSizeCalculationWithInventedShortProfile() {
        val shortProfile = UserProfile(
            fullName = "Taro Yamada",
            company = "Acme Corp",
            email = "taro@example.com"
        )
        val vCardText = shortProfile.toVCard()
        val payloadBytes = NfcUtils.createVCardNdefPayload(vCardText)
        val messageSize = NfcUtils.calculateVCardMessageSize(vCardText)

        assertTrue(vCardText.contains("BEGIN:VCARD"))
        assertTrue(vCardText.contains("FN:Taro Yamada"))
        assertEquals(vCardText.toByteArray(Charsets.UTF_8).size, payloadBytes.size)
        assertEquals(3 + 10 + payloadBytes.size, messageSize)
    }

    @Test
    fun testVCardSizeCalculationWithInventedFullProfile() {
        val fullProfile = UserProfile(
            fullName = "Hanako Sato",
            jobTitle = "Engineering Director",
            department = "R&D Division",
            company = "Global Tech Japan",
            phone = "03-1234-5678",
            mobile = "090-9876-5432",
            email = "hanako.sato@globaltech.co.jp",
            website = "https://globaltech.co.jp",
            address = "1-2-3 Marunouchi, Chiyoda-ku, Tokyo"
        )
        val vCardText = fullProfile.toVCard()
        val payloadBytes = NfcUtils.createVCardNdefPayload(vCardText)
        val messageSize = NfcUtils.calculateVCardMessageSize(vCardText)

        assertTrue(vCardText.contains("TITLE:Engineering Director"))
        assertTrue(vCardText.contains("ORG:Global Tech Japan;R&D Division"))
        assertEquals(3 + 10 + payloadBytes.size, messageSize)
    }

    @Test
    fun testTagCapacityCheckSufficientCapacity() {
        val requiredBytes = 150
        val maxBytes = 180
        val result = NfcUtils.checkTagCapacity(requiredBytes, maxBytes)

        assertNull("Sufficient capacity must return null (no error)", result)
    }

    @Test
    fun testTagCapacityCheckInsufficientCapacityReturnsTooSmall() {
        val requiredBytes = 350
        val maxBytes = 144
        val result = NfcUtils.checkTagCapacity(requiredBytes, maxBytes)

        assertTrue("Exceeding tag capacity must return TooSmall result", result is NfcWriteResult.TooSmall)
        val tooSmall = result as NfcWriteResult.TooSmall
        assertEquals(350, tooSmall.requiredBytes)
        assertEquals(144, tooSmall.maxBytes)
    }

    @Test
    fun testResultMappingTypes() {
        val results: List<NfcWriteResult> = listOf(
            NfcWriteResult.Success,
            NfcWriteResult.NfcUnavailable,
            NfcWriteResult.NfcDisabled,
            NfcWriteResult.TagReadOnly,
            NfcWriteResult.TooSmall(200, 144),
            NfcWriteResult.Unsupported,
            NfcWriteResult.OverwriteNeedsConfirm,
            NfcWriteResult.WriteFailed,
            NfcWriteResult.VerifyFailed
        )

        assertEquals(9, results.size)
        assertTrue(results[0] is NfcWriteResult.Success)
        assertTrue(results[1] is NfcWriteResult.NfcUnavailable)
        assertTrue(results[2] is NfcWriteResult.NfcDisabled)
        assertTrue(results[3] is NfcWriteResult.TagReadOnly)
        assertTrue(results[4] is NfcWriteResult.TooSmall)
        assertTrue(results[5] is NfcWriteResult.Unsupported)
        assertTrue(results[6] is NfcWriteResult.OverwriteNeedsConfirm)
        assertTrue(results[7] is NfcWriteResult.WriteFailed)
        assertTrue(results[8] is NfcWriteResult.VerifyFailed)
    }
}
