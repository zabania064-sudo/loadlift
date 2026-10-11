package com.loadlift.billing

import android.app.Activity
import android.content.Context
import android.util.Log
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Play Billing plumbing (framework §8). Wraps BillingClient 8.x:
 * connect → query the Plus product → launch the purchase flow →
 * observe purchase updates. Entitlement state lives in [EntitlementManager];
 * this class only moves Play data in and out.
 *
 * Until the $25 Play Console fee is paid there is no product on file, so
 * every Play call degrades gracefully and the paywall runs in test mode
 * (see [EntitlementManager]).
 */
class BillingManager private constructor(context: Context) {

    private val appContext = context.applicationContext
    private var priceListener: ((String?) -> Unit)? = null
    private var entitlementListener: (() -> Unit)? = null

    private val purchasesListener = PurchasesUpdatedListener { result, purchases ->
        if (result.responseCode == BillingClient.BillingResponseCode.OK && purchases != null) {
            purchases.forEach { handlePurchase(it) }
        } else {
            Log.i(TAG, "purchase update: ${result.responseCode} ${result.debugMessage}")
        }
        entitlementListener?.invoke()
    }

    private val client: BillingClient = BillingClient.newBuilder(appContext)
        .setListener(purchasesListener)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder().enableOneTimeProducts().build()
        )
        .build()

    private var productDetails: ProductDetails? = null
    private var connected = false

    fun setOnPriceListener(l: (String?) -> Unit) { priceListener = l }
    fun setOnEntitlementChanged(l: () -> Unit) { entitlementListener = l }

    /** Connect + fetch the Plus product. Safe to call repeatedly. */
    fun connect() {
        if (connected) {
            queryProduct()
            return
        }
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                connected = result.responseCode == BillingClient.BillingResponseCode.OK
                Log.i(TAG, "billing setup: ${result.responseCode}")
                if (connected) {
                    queryProduct()
                    refreshEntitlement()
                } else {
                    priceListener?.invoke(null)
                }
            }

            override fun onBillingServiceDisconnected() {
                connected = false
                Log.i(TAG, "billing disconnected")
            }
        })
    }

    private fun queryProduct() {
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(PRODUCT_PLUS_MONTHLY)
                        .setProductType(BillingClient.ProductType.SUBS)
                        .build()
                )
            )
            .build()
        client.queryProductDetailsAsync(params) { result, details ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                productDetails = details.productDetailsList.firstOrNull()
                val price = productDetails
                    ?.subscriptionOfferDetails
                    ?.firstOrNull()
                    ?.pricingPhases
                    ?.pricingPhaseList
                    ?.firstOrNull()
                    ?.formattedPrice
                Log.i(TAG, "plus product: ${productDetails != null}, price=$price")
                priceListener?.invoke(price)
            } else {
                Log.i(TAG, "product query failed: ${result.responseCode}")
                priceListener?.invoke(null)
            }
        }
    }

    /** Launches the Play purchase sheet. Returns false when there is no
        product to buy (test mode / no console product yet). */
    fun launchPurchase(activity: Activity): Boolean {
        val details = productDetails ?: return false
        val offerToken = details.subscriptionOfferDetails?.firstOrNull()?.offerToken
            ?: return false
        val params = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(
                listOf(
                    BillingFlowParams.ProductDetailsParams.newBuilder()
                        .setProductDetails(details)
                        .setOfferToken(offerToken)
                        .build()
                )
            )
            .build()
        val result = client.launchBillingFlow(activity, params)
        Log.i(TAG, "launchBillingFlow: ${result.responseCode}")
        return result.responseCode == BillingClient.BillingResponseCode.OK
    }

    /** Re-checks Play for an active Plus subscription. */
    fun refreshEntitlement() {
        if (!connected) {
            EntitlementManager.refreshFromPlay(appContext, emptyList())
            return
        }
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.SUBS)
            .build()
        client.queryPurchasesAsync(params) { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                EntitlementManager.refreshFromPlay(appContext, purchases)
            } else {
                Log.i(TAG, "purchase query failed: ${result.responseCode}")
            }
            entitlementListener?.invoke()
        }
    }

    private fun handlePurchase(purchase: Purchase) {
        if (purchase.products.contains(PRODUCT_PLUS_MONTHLY) &&
            purchase.purchaseState == Purchase.PurchaseState.PURCHASED
        ) {
            // Server-side verification comes with the receipts backend
            // (framework §8). For now, Play's signed purchase is the source.
            EntitlementManager.refreshFromPlay(appContext, listOf(purchase))
        }
    }

    companion object {
        private const val TAG = "BillingManager"
        const val PRODUCT_PLUS_MONTHLY = "loadlift_plus_monthly"

        @Volatile
        private var instance: BillingManager? = null

        fun get(context: Context): BillingManager =
            instance ?: synchronized(this) {
                instance ?: BillingManager(context).also { instance = it }
            }
    }
}

/** Small helper to bridge a callback API in tests / one-shot reads. */
suspend fun awaitBillingReady(m: BillingManager): Unit =
    suspendCancellableCoroutine { cont ->
        m.setOnEntitlementChanged { if (cont.isActive) cont.resume(Unit) }
        m.connect()
    }
