package jp.meishireader.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClearAllViewModelTest {

    @Test
    fun testUpdateCardsEmptyAfterLoadClearsListAndPersistsEmptyList() {
        var persistedCards: List<ScannedCard>? = null
        val delegate = CardStorageDelegate(
            loadCardsFromDisk = {
                listOf(
                    ScannedCard(id = "1", fullName = "Test Person 1"),
                    ScannedCard(id = "2", fullName = "Test Person 2")
                )
            },
            saveCardsToDisk = { persistedCards = it }
        )

        delegate.loadCards()
        assertTrue("Delegate must be loaded after loadCards()", delegate.isLoaded)
        assertEquals(2, delegate.stagedCards.size)

        delegate.updateCards(emptyList())

        assertEquals(0, delegate.stagedCards.size)
        assertNotNull("Persisted cards must not be null", persistedCards)
        assertEquals(0, persistedCards!!.size)
    }

    @Test
    fun testUpdateCardsBeforeLoadPersistsNothingAndKeepsList() {
        var persistedCards: List<ScannedCard>? = null
        val delegate = CardStorageDelegate(
            loadCardsFromDisk = {
                listOf(ScannedCard(id = "1", fullName = "Test Person 1"))
            },
            saveCardsToDisk = { persistedCards = it }
        )

        assertFalse("Delegate must not be loaded initially", delegate.isLoaded)

        delegate.updateCards(emptyList())

        assertFalse("Delegate must remain unloaded before loadCards()", delegate.isLoaded)
        assertEquals(0, delegate.stagedCards.size)
        assertNull("Persisted cards must remain null when updateCards is called before load", persistedCards)
    }

    @Test
    fun testUpdateCardsWithThreeCardsThenEmptyLeavesZeroCards() {
        var persistedCards: List<ScannedCard>? = null
        val delegate = CardStorageDelegate(
            loadCardsFromDisk = { emptyList() },
            saveCardsToDisk = { persistedCards = it }
        )

        delegate.loadCards()
        assertTrue("Delegate must be loaded", delegate.isLoaded)

        val threeCards = listOf(
            ScannedCard(id = "1", fullName = "Test Person 1"),
            ScannedCard(id = "2", fullName = "Test Person 2"),
            ScannedCard(id = "3", fullName = "Test Person 3")
        )

        delegate.updateCards(threeCards)
        assertEquals(3, delegate.stagedCards.size)
        assertEquals(3, persistedCards?.size)

        delegate.updateCards(emptyList())
        assertEquals(0, delegate.stagedCards.size)
        assertEquals(0, persistedCards?.size)
    }
}
