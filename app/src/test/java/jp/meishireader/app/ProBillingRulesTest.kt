package jp.meishireader.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProBillingRulesTest {

    @Test
    fun testPurchasedAndAcknowledgedReturnsGrantPro() {
        val purchases = listOf(
            SimplePurchaseInfo(
                productId = PRO_PRODUCT_ID,
                isPurchased = true,
                isAcknowledged = true
            )
        )
        assertEquals(ProAction.GRANT_PRO, decideProAction(PRO_PRODUCT_ID, purchases))
    }

    @Test
    fun testPurchasedAndUnacknowledgedReturnsGrantProAndAcknowledge() {
        val purchases = listOf(
            SimplePurchaseInfo(
                productId = PRO_PRODUCT_ID,
                isPurchased = true,
                isAcknowledged = false
            )
        )
        assertEquals(ProAction.GRANT_PRO_AND_ACKNOWLEDGE, decideProAction(PRO_PRODUCT_ID, purchases))
    }

    @Test
    fun testPendingPurchaseReturnsPending() {
        val purchases = listOf(
            SimplePurchaseInfo(
                productId = PRO_PRODUCT_ID,
                isPurchased = false,
                isAcknowledged = false,
                isPending = true
            )
        )
        assertEquals(ProAction.PENDING, decideProAction(PRO_PRODUCT_ID, purchases))
    }

    @Test
    fun testNoPurchaseReturnsNone() {
        val purchases = emptyList<SimplePurchaseInfo>()
        assertEquals(ProAction.NONE, decideProAction(PRO_PRODUCT_ID, purchases))
    }

    @Test
    fun testWrongProductIdReturnsNone() {
        val purchases = listOf(
            SimplePurchaseInfo(
                productId = "some_other_product",
                isPurchased = true,
                isAcknowledged = true
            )
        )
        assertEquals(ProAction.NONE, decideProAction(PRO_PRODUCT_ID, purchases))
    }

    @Test
    fun testRealPurchaseReturnsProInBothDebugAndRelease() {
        assertTrue(isProActive(hasRealProPurchase = true, debugForcePro = false, isDebugBuild = true))
        assertTrue(isProActive(hasRealProPurchase = true, debugForcePro = false, isDebugBuild = false))
    }

    @Test
    fun testDebugOverrideActiveInDebugBuildReturnsPro() {
        assertTrue(isProActive(hasRealProPurchase = false, debugForcePro = true, isDebugBuild = true))
    }

    @Test
    fun testDebugOverrideIgnoredInReleaseBuildReturnsNotPro() {
        assertFalse(isProActive(hasRealProPurchase = false, debugForcePro = true, isDebugBuild = false))
    }

    @Test
    fun testNoPurchaseAndNoOverrideReturnsNotPro() {
        assertFalse(isProActive(hasRealProPurchase = false, debugForcePro = false, isDebugBuild = true))
    }

    @Test
    fun testWaitersResolvedOnSuccess() {
        val tracker = BillingConnectionTracker()
        var result1: Boolean? = null
        var result2: Boolean? = null

        tracker.requestConnection(startConnectAction = { true }, onResult = { result1 = it })
        tracker.requestConnection(startConnectAction = { true }, onResult = { result2 = it })

        assertEquals(2, tracker.waiterCount)
        tracker.onSetupFinished(true)

        assertEquals(0, tracker.waiterCount)
        assertEquals(true, result1)
        assertEquals(true, result2)
        assertEquals(BillingConnectionState.CONNECTED, tracker.state)
    }

    @Test
    fun testWaitersResolvedOnFailure() {
        val tracker = BillingConnectionTracker()
        var result1: Boolean? = null
        var result2: Boolean? = null

        tracker.requestConnection(startConnectAction = { true }, onResult = { result1 = it })
        tracker.requestConnection(startConnectAction = { true }, onResult = { result2 = it })

        assertEquals(2, tracker.waiterCount)
        tracker.onSetupFinished(false)

        assertEquals(0, tracker.waiterCount)
        assertEquals(false, result1)
        assertEquals(false, result2)
        assertEquals(BillingConnectionState.DISCONNECTED, tracker.state)
    }

    @Test
    fun testWaitersResolvedOnDisconnected() {
        val tracker = BillingConnectionTracker()
        var result1: Boolean? = null
        var result2: Boolean? = null

        tracker.requestConnection(startConnectAction = { true }, onResult = { result1 = it })
        tracker.requestConnection(startConnectAction = { true }, onResult = { result2 = it })

        assertEquals(2, tracker.waiterCount)
        tracker.onDisconnected()

        assertEquals(0, tracker.waiterCount)
        assertEquals(false, result1)
        assertEquals(false, result2)
        assertEquals(BillingConnectionState.DISCONNECTED, tracker.state)
    }

    @Test
    fun testMapRestoreResultToMessageKeyMapping() {
        assertEquals(R.string.billing_purchase_restored, mapRestoreResultToMessageKey(RestoreResult.RESTORED))
        assertEquals(R.string.billing_no_active_purchase, mapRestoreResultToMessageKey(RestoreResult.NO_PURCHASE))
        assertEquals(R.string.billing_network_failure, mapRestoreResultToMessageKey(RestoreResult.CONNECTION_FAILED))
        assertEquals(R.string.billing_purchase_unavailable, mapRestoreResultToMessageKey(RestoreResult.QUERY_FAILED))
    }

    @Test
    fun testConnectionRetryLimitAtMost3Times() {
        val tracker = BillingConnectionTracker(maxRetries = 3)
        assertEquals(0, tracker.retryCount)
        assertTrue(tracker.canRetry())

        assertTrue("1st retry attempt allowed", tracker.recordRetryAttempt())
        assertEquals(1, tracker.retryCount)

        assertTrue("2nd retry attempt allowed", tracker.recordRetryAttempt())
        assertEquals(2, tracker.retryCount)

        assertTrue("3rd retry attempt allowed", tracker.recordRetryAttempt())
        assertEquals(3, tracker.retryCount)

        assertFalse("4th retry attempt must be stopped (exceeds max 3)", tracker.canRetry())
        assertFalse("4th retry attempt record returns false", tracker.recordRetryAttempt())
        assertEquals(3, tracker.retryCount)

        tracker.onSetupFinished(true)
        assertEquals(0, tracker.retryCount)
    }
}
