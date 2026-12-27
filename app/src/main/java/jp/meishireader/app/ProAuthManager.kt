package jp.meishireader.app

import android.app.Activity
import android.content.Context
import android.util.Log
import android.widget.Toast
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

class ProAuthManager(private val context: Context) {

    private val storage = LocalStorage(context)
    private val TAG = "ProAuthManager"

    var formattedPrice: String? = null
        private set

    var onProStatusChanged: ((Boolean) -> Unit)? = null

    val connectionTracker = BillingConnectionTracker()

    private val billingClient: BillingClient = BillingClient.newBuilder(context)
        .setListener { billingResult, purchases ->
            when (billingResult.responseCode) {
                BillingClient.BillingResponseCode.OK -> {
                    if (purchases != null) {
                        processPurchases(purchases)
                    }
                }
                BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                    Log.d(TAG, "Item already owned. Querying purchases to restore Pro status.")
                    queryPurchases()
                }
                BillingClient.BillingResponseCode.USER_CANCELED -> {
                    Log.d(TAG, "Purchase flow canceled by user")
                }
                else -> {
                    Toast.makeText(
                        context,
                        context.getString(R.string.billing_purchase_unavailable),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
        .enablePendingPurchases()
        .build()

    init {
        startBillingConnection()
    }

    fun startBillingConnection(onConnected: ((Boolean) -> Unit)? = null) {
        if (billingClient.isReady) {
            connectionTracker.onSetupFinished(true)
            onConnected?.invoke(true)
            return
        }
        val started = connectionTracker.requestConnection(
            startConnectAction = {
                billingClient.startConnection(object : BillingClientStateListener {
                    override fun onBillingSetupFinished(billingResult: BillingResult) {
                        val success = billingResult.responseCode == BillingClient.BillingResponseCode.OK
                        if (success) {
                            Log.d(TAG, "Billing client connected successfully")
                            fetchProductDetails()
                            queryPurchases()
                        } else {
                            Log.w(TAG, "Billing setup failed: ${billingResult.debugMessage}")
                        }
                        connectionTracker.onSetupFinished(success)
                    }

                    override fun onBillingServiceDisconnected() {
                        connectionTracker.onDisconnected()
                        Log.w(TAG, "Billing service disconnected.")
                    }
                })
                true
            },
            onResult = { success ->
                onConnected?.invoke(success)
            }
        )
        if (!started) {
            Log.d(TAG, "Billing connection setup already in progress or connected.")
        }
    }

    fun endConnection() {
        if (billingClient.isReady) {
            billingClient.endConnection()
            connectionTracker.onDisconnected()
            Log.d(TAG, "Billing connection ended")
        }
    }

    private fun fetchProductDetails() {
        val productList = listOf(
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(PRO_PRODUCT_ID)
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
        )
        val params = QueryProductDetailsParams.newBuilder().setProductList(productList).build()
        billingClient.queryProductDetailsAsync(params) { billingResult, productDetailsList ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK && productDetailsList.isNotEmpty()) {
                val details = productDetailsList[0]
                formattedPrice = details.oneTimePurchaseOfferDetails?.formattedPrice
                Log.d(TAG, "Product details fetched. Price: $formattedPrice")
            } else {
                Log.w(TAG, "Failed to fetch product details: ${billingResult.debugMessage}")
            }
        }
    }

    fun queryPurchases() {
        if (!billingClient.isReady) {
            startBillingConnection { queryPurchases() }
            return
        }
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP)
            .build()

        billingClient.queryPurchasesAsync(params) { billingResult, purchases ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                processPurchases(purchases)
            } else {
                Log.w(TAG, "Query purchases failed: ${billingResult.debugMessage}")
            }
        }
    }

    private fun processPurchases(purchases: List<Purchase>) {
        val simpleInfos = purchases.map { purchase ->
            SimplePurchaseInfo(
                productId = purchase.products.firstOrNull { it == PRO_PRODUCT_ID } ?: purchase.products.firstOrNull() ?: "",
                isPurchased = purchase.purchaseState == Purchase.PurchaseState.PURCHASED,
                isAcknowledged = purchase.isAcknowledged,
                isPending = purchase.purchaseState == Purchase.PurchaseState.PENDING
            )
        }

        when (decideProAction(PRO_PRODUCT_ID, simpleInfos)) {
            ProAction.GRANT_PRO -> {
                updateProStatus(true)
            }
            ProAction.GRANT_PRO_AND_ACKNOWLEDGE -> {
                updateProStatus(true)
                val proPurchase = purchases.firstOrNull {
                    it.products.contains(PRO_PRODUCT_ID) && it.purchaseState == Purchase.PurchaseState.PURCHASED
                }
                if (proPurchase != null && !proPurchase.isAcknowledged) {
                    acknowledgePurchase(proPurchase)
                }
            }
            ProAction.PENDING -> {
                Toast.makeText(
                    context,
                    context.getString(R.string.billing_purchase_pending),
                    Toast.LENGTH_LONG
                ).show()
                updateProStatus(false)
            }
            ProAction.NONE -> {
                updateProStatus(false)
            }
        }
    }

    private fun acknowledgePurchase(purchase: Purchase) {
        val params = AcknowledgePurchaseParams.newBuilder()
            .setPurchaseToken(purchase.purchaseToken)
            .build()
        billingClient.acknowledgePurchase(params) { billingResult ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                Log.d(TAG, "Purchase acknowledged successfully")
                updateProStatus(true)
            } else {
                Log.e(TAG, "Failed to acknowledge purchase: ${billingResult.debugMessage}")
            }
        }
    }

    private fun updateProStatus(unlocked: Boolean) {
        if (storage.isProUnlocked != unlocked) {
            storage.isProUnlocked = unlocked
            onProStatusChanged?.invoke(unlocked)
        }
    }

    suspend fun ensureBillingConnected(): Boolean = withContext(Dispatchers.IO) {
        if (billingClient.isReady) {
            connectionTracker.onSetupFinished(true)
            return@withContext true
        }

        val result = kotlinx.coroutines.withTimeoutOrNull(10000L) {
            suspendCancellableCoroutine<Boolean> { continuation ->
                startBillingConnection { success ->
                    if (continuation.isActive) {
                        continuation.resume(success)
                    }
                }
            }
        }
        result ?: false
    }

    suspend fun restorePurchases(): RestoreResult = withContext(Dispatchers.IO) {
        try {
            val connected = ensureBillingConnected()
            if (!connected) {
                return@withContext RestoreResult.CONNECTION_FAILED
            }

            suspendCancellableCoroutine { continuation ->
                val params = QueryPurchasesParams.newBuilder()
                    .setProductType(BillingClient.ProductType.INAPP)
                    .build()

                billingClient.queryPurchasesAsync(params) { billingResult, purchases ->
                    if (!continuation.isActive) return@queryPurchasesAsync
                    if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                        processPurchases(purchases)
                        if (storage.isProUnlocked) {
                            continuation.resume(RestoreResult.RESTORED)
                        } else {
                            continuation.resume(RestoreResult.NO_PURCHASE)
                        }
                    } else {
                        continuation.resume(RestoreResult.QUERY_FAILED)
                    }
                }
            }
        } catch (_: Exception) {
            RestoreResult.QUERY_FAILED
        }
    }

    fun launchPurchaseFlow(activity: Activity) {
        if (!billingClient.isReady) {
            Toast.makeText(context, context.getString(R.string.billing_purchase_unavailable), Toast.LENGTH_SHORT).show()
            startBillingConnection()
            return
        }
        val productList = listOf(
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(PRO_PRODUCT_ID)
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
        )
        val params = QueryProductDetailsParams.newBuilder().setProductList(productList).build()
        billingClient.queryProductDetailsAsync(params) { billingResult, productDetailsList ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK && productDetailsList.isNotEmpty()) {
                val productDetails = productDetailsList[0]
                val productDetailsParamsList = listOf(
                    BillingFlowParams.ProductDetailsParams.newBuilder()
                        .setProductDetails(productDetails)
                        .build()
                )
                val billingFlowParams = BillingFlowParams.newBuilder()
                    .setProductDetailsParamsList(productDetailsParamsList)
                    .build()
                val flowResult = billingClient.launchBillingFlow(activity, billingFlowParams)
                if (flowResult.responseCode == BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED) {
                    Log.d(TAG, "Launch flow returned ITEM_ALREADY_OWNED. Querying purchases.")
                    queryPurchases()
                }
            } else {
                Toast.makeText(context, context.getString(R.string.billing_purchase_unavailable), Toast.LENGTH_SHORT).show()
                Log.w(TAG, "Billing product details unavailable: ${billingResult.debugMessage}")
            }
        }
    }
}
