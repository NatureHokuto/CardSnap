package jp.meishireader.app

/** Cards waiting to be synced (shown on the Scan page). */
fun unsyncedCards(cards: List<ScannedCard>): List<ScannedCard> =
    cards.filterNot { it.isSynced }

/** Marks the given cards as synced; never removes a card. */
fun markCardsSynced(cards: List<ScannedCard>, syncedIds: Set<String>): List<ScannedCard> =
    cards.map { if (it.id in syncedIds) it.copy(isSynced = true) else it }

/** What remains after "Clear All" on the Scan page: synced contacts are kept. */
fun cardsAfterClearQueue(cards: List<ScannedCard>): List<ScannedCard> =
    cards.filter { it.isSynced }