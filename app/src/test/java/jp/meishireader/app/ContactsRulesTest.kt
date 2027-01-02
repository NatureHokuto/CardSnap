package jp.meishireader.app

import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactsRulesTest {

    private fun card(
        id: String,
        name: String = "",
        phonetic: String = "",
        company: String = "",
        title: String = "",
        phone: String = "",
        at: Long = 0L,
        synced: Boolean = true
    ) = ScannedCard(
        id = id, fullName = name, phoneticName = phonetic, company = company,
        jobTitle = title, workPhone = phone, scannedAt = at, isSynced = synced
    )

    @Test
    fun contactsTabShowsOnlySyncedCards() {
        val cards = listOf(card("a"), card("b", synced = false))
        assertEquals(listOf("a"), contactsForTab(cards).map { it.id })
    }

    @Test
    fun emptyQueryMatchesEveryContact() {
        val c = card("a", name = "Test Person")
        assertTrue(matchesContactQuery(c, ""))
        assertTrue(matchesContactQuery(c, "   "))
    }

    @Test
    fun queryMatchesNameCompanyAndJobTitleIgnoringCase() {
        val c = card("a", name = "Test Person", company = "Example Trading", title = "Sales Manager")
        assertTrue(matchesContactQuery(c, "person"))
        assertTrue(matchesContactQuery(c, "EXAMPLE"))
        assertTrue(matchesContactQuery(c, "manager"))
    }

    @Test
    fun fullWidthQueryMatchesHalfWidthText() {
        val c = card("a", company = "ABC Trading")
        assertTrue(matchesContactQuery(c, "\uFF41\uFF42\uFF43"))
    }

    @Test
    fun digitsOnlyQueryMatchesHyphenatedPhone() {
        val c = card("a", phone = "03-0000-1111")
        assertTrue(matchesContactQuery(c, "0300001111"))
        assertTrue(matchesContactQuery(c, "0000-1111"))
        assertTrue(matchesContactQuery(c, "03 0000"))
        assertFalse(matchesContactQuery(c, "999"))
    }

    @Test
    fun queryWithNoMatchReturnsFalse() {
        assertFalse(matchesContactQuery(card("a", name = "Test Person"), "zzz"))
    }

    @Test
    fun newestAndOldestFirstSortByDate() {
        val cards = listOf(card("a", at = 100), card("b", at = 300), card("c", at = 200))
        assertEquals(listOf("b", "c", "a"), sortContacts(cards, ContactSort.NEWEST_FIRST).map { it.id })
        assertEquals(listOf("a", "c", "b"), sortContacts(cards, ContactSort.OLDEST_FIRST).map { it.id })
    }

    @Test
    fun nameSortUsesReadingWhenPresentAndPutsBlankLast() {
        // Invented data: the kanji order and the reading order are deliberately different.
        val a = card("a", name = "\u5C71\u7530", phonetic = "\u308F\u305F\u306A\u3079")
        val b = card("b", name = "\u6E21\u8FBA", phonetic = "\u3042\u304A\u304D")
        val c = card("c")
        val e = card("e", name = "\u3044\u3068\u3046")
        assertEquals(listOf("b", "e", "a", "c"), sortContacts(listOf(a, b, c, e), ContactSort.NAME).map { it.id })
    }

    @Test
    fun companySortPutsBlankLast() {
        val cards = listOf(card("x", company = "Beta Co"), card("y", company = "alpha co"), card("z"))
        assertEquals(listOf("y", "x", "z"), sortContacts(cards, ContactSort.COMPANY).map { it.id })
    }

    @Test
    fun visibleContactsCombinesFilterAndSort() {
        val cards = listOf(
            card("a", company = "Example Trading", at = 100),
            card("b", company = "Other Co", at = 200),
            card("c", company = "Example Trading", at = 300, synced = false)
        )
        assertEquals(listOf("a"), visibleContacts(cards, "example", ContactSort.NEWEST_FIRST).map { it.id })
        assertEquals(listOf("b", "a"), visibleContacts(cards, "", ContactSort.NEWEST_FIRST).map { it.id })
    }

    @Test
    fun dateMetDependsOnTimeZone() {
        assertEquals("2023-11-14", metDateIso(1700000000000L, ZoneId.of("UTC")))
        assertEquals("2023-11-15", metDateIso(1700000000000L, ZoneId.of("Asia/Tokyo")))
    }

    @Test
    fun monthKeyIsYearAndMonth() {
        assertEquals("2023-11", metMonthKey(1700000000000L, ZoneId.of("UTC")))
    }
}