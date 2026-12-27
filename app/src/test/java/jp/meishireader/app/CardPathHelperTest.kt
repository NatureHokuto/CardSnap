package jp.meishireader.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CardPathHelperTest {

    @Test
    fun testGetPermanentCardFileCreatesScannedCardsDir() {
        val tempDir = File(System.getProperty("java.io.tmpdir"), "test_card_dir_${System.currentTimeMillis()}")
        val cardFile = CardPathHelper.getPermanentCardFile(tempDir, "sample-uuid-123")

        assertTrue(cardFile.parentFile?.exists() == true)
        assertEquals("scanned_cards", cardFile.parentFile?.name)
        assertEquals("card_sample-uuid-123.jpg", cardFile.name)

        tempDir.deleteRecursively()
    }

    @Test
    fun testResolveCardPathPrimaryExists() {
        val primary = "/storage/files/scanned_cards/card_1.jpg"
        val secondary = "/storage/cache/card_1.jpg"

        val resolved = CardPathHelper.resolveCardPath(
            primaryPath = primary,
            secondaryPath = secondary,
            fileExistsCheck = { path -> path == primary }
        )

        assertEquals(primary, resolved)
    }

    @Test
    fun testResolveCardPathFallbackToCacheForExistingStagedCards() {
        val primary = "/storage/files/scanned_cards/card_1.jpg"
        val cacheFallback = "/storage/cache/card_1.jpg"

        val resolved = CardPathHelper.resolveCardPath(
            primaryPath = primary,
            secondaryPath = cacheFallback,
            fileExistsCheck = { path -> path == cacheFallback }
        )

        assertEquals(cacheFallback, resolved)
    }
}
