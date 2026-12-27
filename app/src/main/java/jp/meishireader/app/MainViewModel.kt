package jp.meishireader.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel

class CardStorageDelegate(
    private val loadCardsFromDisk: () -> List<ScannedCard>,
    private val saveCardsToDisk: (List<ScannedCard>) -> Unit
) {
    var isLoaded: Boolean by mutableStateOf(false)
        private set

    var stagedCards: List<ScannedCard> by mutableStateOf(emptyList())
        private set

    fun loadCards() {
        if (isLoaded) return
        stagedCards = loadCardsFromDisk()
        isLoaded = true
    }

    fun updateCards(newList: List<ScannedCard>) {
        if (!isLoaded) return // Guard: Never persist before loaded!
        stagedCards = newList
        saveCardsToDisk(newList)
    }
}

class MainViewModel : ViewModel() {

    private var delegate: CardStorageDelegate? = null

    fun initialize(storage: LocalStorage) {
        if (delegate == null) {
            delegate = CardStorageDelegate(
                loadCardsFromDisk = { storage.getStagedCards() },
                saveCardsToDisk = { storage.saveStagedCards(it) }
            ).apply { loadCards() }
        }
    }

    val stagedCards: List<ScannedCard>
        get() = delegate?.stagedCards ?: emptyList()

    val isLoaded: Boolean
        get() = delegate?.isLoaded ?: false

    fun updateCards(newList: List<ScannedCard>, storage: LocalStorage) {
        if (delegate == null) initialize(storage)
        delegate?.updateCards(newList)
    }
}
