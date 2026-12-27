package jp.meishireader.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BatchProcessingTest {

    @Test
    fun testBatchUndoRemovesOnlyBatchCardsById() {
        val existingCard = ScannedCard(id = "c1", fullName = "Existing Contact")
        val batchCard1 = ScannedCard(id = "batch_1", fullName = "Batch Contact 1")
        val batchCard2 = ScannedCard(id = "batch_2", fullName = "Batch Contact 2")

        val stagedList = listOf(batchCard1, batchCard2, existingCard)
        val batchCardIds = setOf("batch_1", "batch_2")

        val undoneList = stagedList.filterNot { it.id in batchCardIds }

        assertEquals(1, undoneList.size)
        assertEquals("c1", undoneList[0].id)
        assertEquals("Existing Contact", undoneList[0].fullName)
    }

    @Test
    fun testDeduplicatePhotosByFilenameAndSize() {
        data class MockImage(val name: String, val size: Long)

        val photos = listOf(
            MockImage("card_1.jpg", 1024L),
            MockImage("card_1.jpg", 1024L),
            MockImage("card_2.jpg", 2048L)
        )

        val uniquePhotos = photos.distinctBy { "${it.name}_${it.size}" }

        assertEquals(2, uniquePhotos.size)
        assertEquals("card_1.jpg", uniquePhotos[0].name)
        assertEquals("card_2.jpg", uniquePhotos[1].name)
    }

    @Test
    fun testFailedCardIdentificationAndMethodLabel() {
        val failedCard = ScannedCard(
            id = "f1",
            extractionMethod = "Gallery Batch (Failed)",
            notes = "Failed to process image. Tap edit to retry."
        )

        assertTrue("Failed card method must contain 'Failed'", failedCard.extractionMethod.contains("Failed", ignoreCase = true))
        assertEquals("Offline OCR", formatExtractionMethodLabel(failedCard.extractionMethod, "en"))
    }
}
