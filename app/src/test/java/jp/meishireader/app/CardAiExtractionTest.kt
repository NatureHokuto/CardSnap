package jp.meishireader.app

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CardAiExtractionTest {

    @Test
    fun testCloudFallbackRunsOfflineOnceAndMarksCloudFailed() = runTest {
        var cloudCalled = 0
        var offlineCalled = 0

        val result = executeWithCloudFallback(
            cloudCall = {
                cloudCalled++
                throw RuntimeException("Simulated cloud failure")
            },
            offlineCall = {
                offlineCalled++
                ScannedCard(fullName = "Offline Fallback Card")
            }
        )

        assertFalse(result.cloudSuccess)
        assertEquals(1, cloudCalled)
        assertEquals(1, offlineCalled)
        assertEquals("Offline Fallback Card", result.card.fullName)
        assertEquals("Offline OCR (Cloud Failed)", result.card.extractionMethod)
    }

    @Test
    fun testCloudSuccessDoesNotRunOffline() = runTest {
        var cloudCalled = 0
        var offlineCalled = 0

        val result = executeWithCloudFallback(
            cloudCall = {
                cloudCalled++
                ScannedCard(fullName = "Cloud Success Card")
            },
            offlineCall = {
                offlineCalled++
                ScannedCard(fullName = "Offline Fallback Card")
            }
        )

        assertTrue(result.cloudSuccess)
        assertEquals(1, cloudCalled)
        assertEquals(0, offlineCalled)
        assertEquals("Cloud Success Card", result.card.fullName)
    }

    @Test
    fun testScannedCardTransientRawOcrLinesNotSerialized() {
        val gson = com.google.gson.Gson()
        val card = ScannedCard(
            fullName = "Test User",
            rawOcrLines = listOf("Line 1", "Line 2", "Line 3")
        )
        val json = gson.toJson(card)
        assertFalse("JSON should not contain rawOcrLines", json.contains("rawOcrLines"))

        val deserialized = gson.fromJson(json, ScannedCard::class.java)
        assertTrue("Deserialized rawOcrLines should be empty", deserialized.rawOcrLines.isEmpty())
    }
}
