package jp.meishireader.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CardExtractorMergeTest {

    @Test
    fun testMergeOcrLinesPreservesConfidenceAndNullsWithoutDefaultingTo1() {
        val primary = listOf(
            OcrTextLine(text = "Line 1", height = 20, source = "MLKit", confidence = 0.85f),
            OcrTextLine(text = "Line 2", height = 25, source = "MLKit", confidence = null)
        )
        val secondary = listOf(
            OcrTextLine(text = "Line 2", height = 25, source = "Paddle", confidence = 0.99f),
            OcrTextLine(text = "Line 3", height = 22, source = "Paddle", confidence = null)
        )

        val merged = CardExtractor.mergeOcrLines(primary, secondary)

        assertEquals(3, merged.size)

        assertEquals("Line 1", merged[0].text)
        assertEquals(0.85f, merged[0].confidence)

        assertEquals("Line 2", merged[1].text)
        assertNull("Confidence should remain null when ML Kit gives no confidence value", merged[1].confidence)

        assertEquals("Line 3", merged[2].text)
        assertNull("Confidence should remain null for secondary line with no confidence", merged[2].confidence)
    }
}
