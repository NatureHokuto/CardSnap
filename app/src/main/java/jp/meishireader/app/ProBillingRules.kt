package jp.meishireader.app

const val PRO_PRODUCT_ID = "meishi_reader_pro"

data class SimplePurchaseInfo(
    val productId: String,
    val isPurchased: Boolean,
    val isAcknowledged: Boolean,
    val isPending: Boolean = false
)

enum class ProAction {
    GRANT_PRO,
    GRANT_PRO_AND_ACKNOWLEDGE,
    PENDING,
    NONE
}

enum class RestoreResult {
    RESTORED,
    NO_PURCHASE,
    CONNECTION_FAILED,
    QUERY_FAILED
}

fun mapRestoreResultToMessageKey(result: RestoreResult): Int {
    return when (result) {
        RestoreResult.RESTORED -> R.string.billing_purchase_restored
        RestoreResult.NO_PURCHASE -> R.string.billing_no_active_purchase
        RestoreResult.CONNECTION_FAILED -> R.string.billing_network_failure
        RestoreResult.QUERY_FAILED -> R.string.billing_purchase_unavailable
    }
}

fun decideProAction(
    targetProductId: String,
    purchases: List<SimplePurchaseInfo>
): ProAction {
    val proPurchases = purchases.filter { it.productId == targetProductId }
    val purchasedItem = proPurchases.firstOrNull { it.isPurchased }

    if (purchasedItem != null) {
        return if (purchasedItem.isAcknowledged) {
            ProAction.GRANT_PRO
        } else {
            ProAction.GRANT_PRO_AND_ACKNOWLEDGE
        }
    }

    val pendingItem = proPurchases.firstOrNull { it.isPending }
    if (pendingItem != null) {
        return ProAction.PENDING
    }

    return ProAction.NONE
}

fun isProActive(
    hasRealProPurchase: Boolean,
    debugForcePro: Boolean,
    isDebugBuild: Boolean
): Boolean {
    if (hasRealProPurchase) return true
    return isDebugBuild && debugForcePro
}

enum class BillingConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED
}

class BillingConnectionTracker(private val maxRetries: Int = 3) {
    var state: BillingConnectionState = BillingConnectionState.DISCONNECTED
        private set

    var retryCount: Int = 0
        private set

    private val waiters = mutableListOf<(Boolean) -> Unit>()

    val waiterCount: Int
        get() = waiters.size

    fun requestConnection(startConnectAction: () -> Boolean, onResult: (Boolean) -> Unit): Boolean {
        if (state == BillingConnectionState.CONNECTED) {
            onResult(true)
            return false
        }
        if (state == BillingConnectionState.CONNECTING) {
            waiters.add(onResult)
            return false
        }

        state = BillingConnectionState.CONNECTING
        waiters.add(onResult)
        val started = startConnectAction()
        if (!started) {
            state = BillingConnectionState.DISCONNECTED
            resolveWaiters(false)
        }
        return started
    }

    fun canRetry(): Boolean {
        return retryCount < maxRetries
    }

    fun recordRetryAttempt(): Boolean {
        if (canRetry()) {
            retryCount++
            return true
        }
        return false
    }

    fun resetRetries() {
        retryCount = 0
    }

    fun onSetupFinished(success: Boolean) {
        if (success) {
            state = BillingConnectionState.CONNECTED
            retryCount = 0
        } else {
            state = BillingConnectionState.DISCONNECTED
        }
        resolveWaiters(success)
    }

    fun onDisconnected() {
        state = BillingConnectionState.DISCONNECTED
        resolveWaiters(false)
    }

    private fun resolveWaiters(success: Boolean) {
        val currentWaiters = ArrayList(waiters)
        waiters.clear()
        currentWaiters.forEach { it(success) }
    }
}
