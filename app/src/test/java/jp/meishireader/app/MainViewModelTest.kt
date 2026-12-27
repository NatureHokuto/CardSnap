package jp.meishireader.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MainViewModelTest {

    @Test
    fun testNeverPersistBeforeLoaded() {
        var diskStorage: List<ScannedCard>? = null

        val delegate = CardStorageDelegate(
            loadCardsFromDisk = {
                listOf(
                    ScannedCard(id = "c1", fullName = "Stored Contact 1"),
                    ScannedCard(id = "c2", fullName = "Stored Contact 2")
                )
            },
            saveCardsToDisk = { diskStorage = it }
        )

        assertFalse("Delegate should initially be unloaded", delegate.isLoaded)

        // Attempting to write empty list before loading
        delegate.updateCards(emptyList())

        assertFalse("isLoaded must remain false before loadCards() is invoked", delegate.isLoaded)
        assertNull("Storage on disk must NOT be overwritten when updateCards is called before load", diskStorage)
    }

    @Test
    fun testLoadCardsRestoresStateAndSetsLoaded() {
        val initialCards = listOf(
            ScannedCard(id = "c1", fullName = "Stored Contact 1"),
            ScannedCard(id = "c2", fullName = "Stored Contact 2")
        )

        val delegate = CardStorageDelegate(
            loadCardsFromDisk = { initialCards },
            saveCardsToDisk = {}
        )

        delegate.loadCards()

        assertTrue("Delegate should be loaded after loadCards()", delegate.isLoaded)
        assertEquals(2, delegate.stagedCards.size)
        assertEquals("Stored Contact 1", delegate.stagedCards[0].fullName)
    }

    @Test
    fun testUpdateCardsPersistsAfterLoaded() {
        var diskStorage: List<ScannedCard>? = null

        val delegate = CardStorageDelegate(
            loadCardsFromDisk = {
                listOf(ScannedCard(id = "c1", fullName = "Stored Contact 1"))
            },
            saveCardsToDisk = { diskStorage = it }
        )

        delegate.loadCards()

        val updated = listOf(ScannedCard(id = "c3", fullName = "New Contact"))
        delegate.updateCards(updated)

        assertEquals(1, delegate.stagedCards.size)
        assertEquals("New Contact", delegate.stagedCards[0].fullName)
        assertEquals(1, diskStorage?.size)
        assertEquals("New Contact", diskStorage?.get(0)?.fullName)
    }
}
