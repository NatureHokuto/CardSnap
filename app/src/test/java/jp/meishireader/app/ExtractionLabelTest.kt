package jp.meishireader.app

import org.junit.Assert.assertEquals
import org.junit.Test

class ExtractionLabelTest {

    @Test
    fun testFormatExtractionMethodLabelRemovesFailureWording() {
        assertEquals("Offline OCR", formatExtractionMethodLabel("Offline OCR (Cloud Failed)", "en"))
        assertEquals("オフラインOCR", formatExtractionMethodLabel("Offline OCR (Cloud Failed)", "ja"))

        assertEquals("Offline OCR", formatExtractionMethodLabel("Offline (Failed)", "en"))
        assertEquals("オフラインOCR", formatExtractionMethodLabel("Offline (Failed)", "ja"))

        assertEquals("Offline OCR (2-Sided)", formatExtractionMethodLabel("Offline OCR (2-Sided)", "en"))
        assertEquals("オフラインOCR（両面）", formatExtractionMethodLabel("Offline OCR (2-Sided)", "ja"))

        assertEquals("Gemini AI", formatExtractionMethodLabel("Gemini AI", "en"))
        assertEquals("Gemini AI", formatExtractionMethodLabel("Gemini AI", "ja"))
    }
}
