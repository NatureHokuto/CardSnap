package jp.meishireader.app

import org.junit.Assert.assertEquals
import org.junit.Test

class CardQueueRulesTest {

    private fun card(id: String, synced: Boolean = false) =
        ScannedCard(id = id, fullName = "Test $id", isSynced = synced)

    @Test
    fun unsyncedCardsKeepsOnlyUnsyncedInOrder() {
        val cards = listOf(card("a"), card("b", true), card("c"))
        assertEquals(listOf("a", "c"), unsyncedCards(cards).map { it.id })
    }

    @Test
    fun markCardsSyncedMarksOnlyTheGivenIdsAndDropsNothing() {
        val cards = listOf(card("a"), card("b"), card("c"))
        val result = markCardsSynced(cards, setOf("a", "c"))
        assertEquals(listOf("a", "b", "c"), result.map { it.id })
        assertEquals(listOf(true, false, true), result.map { it.isSynced })
    }

    @Test
    fun markedCardsLeaveTheQueueButStayStored() {
        val cards = listOf(card("a"), card("b"))
        val result = markCardsSynced(cards, setOf("a"))
        assertEquals(listOf("b"), unsyncedCards(result).map { it.id })
        assertEquals(2, result.size)
    }

    @Test
    fun clearingTheQueueKeepsSyncedContacts() {
        val cards = listOf(card("a"), card("b", true), card("c"))
        assertEquals(listOf("b"), cardsAfterClearQueue(cards).map { it.id })
    }
}