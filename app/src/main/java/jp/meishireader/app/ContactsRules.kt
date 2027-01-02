package jp.meishireader.app

import java.text.Collator
import java.text.Normalizer
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

enum class ContactSort { NEWEST_FIRST, OLDEST_FIRST, NAME, COMPANY }

/** The Contacts tab lists synced contacts only; unsynced cards stay on the Scan page. */
fun contactsForTab(cards: List<ScannedCard>): List<ScannedCard> =
    cards.filter { it.isSynced }

private fun normalizeForSearch(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFKC).lowercase()

/** Search across name, reading, company, department, job title, email, notes and phone numbers. */
fun matchesContactQuery(card: ScannedCard, query: String): Boolean {
    val q = normalizeForSearch(query).trim()
    if (q.isEmpty()) return true
    val texts = listOf(
        card.fullName, card.phoneticName, card.company, card.department,
        card.jobTitle, card.email, card.notes
    )
    if (texts.any { normalizeForSearch(it).contains(q) }) return true
    val queryDigits = q.filter { it.isDigit() }
    val phoneLike = queryDigits.length >= 3 && q.all { it.isDigit() || it in "+-() " }
    return phoneLike && listOf(card.workPhone, card.mobilePhone).any { phone ->
        normalizeForSearch(phone).filter { it.isDigit() }.contains(queryDigits)
    }
}

private val japaneseCollator: Collator = Collator.getInstance(Locale.JAPANESE)

private fun List<ScannedCard>.sortedByTextKey(key: (ScannedCard) -> String): List<ScannedCard> =
    sortedWith(Comparator { a, b ->
        val ka = key(a).trim()
        val kb = key(b).trim()
        when {
            ka.isEmpty() && kb.isEmpty() -> 0
            ka.isEmpty() -> 1
            kb.isEmpty() -> -1
            else -> japaneseCollator.compare(ka, kb)
        }
    })

fun sortContacts(cards: List<ScannedCard>, sort: ContactSort): List<ScannedCard> =
    when (sort) {
        ContactSort.NEWEST_FIRST -> cards.sortedByDescending { it.scannedAt }
        ContactSort.OLDEST_FIRST -> cards.sortedBy { it.scannedAt }
        ContactSort.NAME -> cards.sortedByTextKey { it.phoneticName.ifBlank { it.fullName } }
        ContactSort.COMPANY -> cards.sortedByTextKey { it.company }
    }

/** What the Contacts tab shows: synced contacts, filtered by the search text, in the chosen order. */
fun visibleContacts(cards: List<ScannedCard>, query: String, sort: ContactSort): List<ScannedCard> =
    sortContacts(contactsForTab(cards).filter { matchesContactQuery(it, query) }, sort)

/** Date met as yyyy-MM-dd in the given time zone (the phone's zone by default). */
fun metDateIso(scannedAt: Long, zone: ZoneId = ZoneId.systemDefault()): String =
    Instant.ofEpochMilli(scannedAt).atZone(zone).toLocalDate().toString()

/** Year and month as yyyy-MM, used for month headings. */
fun metMonthKey(scannedAt: Long, zone: ZoneId = ZoneId.systemDefault()): String =
    metDateIso(scannedAt, zone).substring(0, 7)