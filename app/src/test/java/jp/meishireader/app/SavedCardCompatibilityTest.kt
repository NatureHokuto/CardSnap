package jp.meishireader.app

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SavedCardCompatibilityTest {

    private val listType = object : TypeToken<List<ScannedCard>>() {}.type

    @Test
    fun cardsSavedBeforeTheSyncedFlagStillLoadAsNotSynced() {
        val oldJson = """[{"id":"test-id-1","fullName":"Test Person","company":"Example Co","scannedAt":1700000000000}]"""
        val cards: List<ScannedCard> = Gson().fromJson(oldJson, listType)
        assertEquals(1, cards.size)
        assertEquals("Test Person", cards[0].fullName)
        assertEquals(1700000000000L, cards[0].scannedAt)
        assertFalse(cards[0].isSynced)
    }

    @Test
    fun syncedFlagSurvivesSaveAndLoad() {
        val gson = Gson()
        val json = gson.toJson(listOf(ScannedCard(id = "a", isSynced = true), ScannedCard(id = "b")))
        val cards: List<ScannedCard> = gson.fromJson(json, listType)
        assertEquals(2, cards.size)
        assertTrue(cards[0].isSynced)
        assertFalse(cards[1].isSynced)
    }
}