package app.ujournal

import android.app.Activity
import android.os.Handler
import android.os.Looper
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams

/**
 * Tips through Google Play Billing.
 *
 * The products are consumable one-time products (tip2, tip5, tip10, tip25, tip50). A tip unlocks
 * nothing, so a completed purchase is consumed straight away - consuming also acknowledges it, so
 * Play does not refund it after three days - and the same amount can be tipped again.
 *
 * Results are reported on the main thread as one of:
 *   "purchased", "cancelled", "pending", "not-found", "unavailable", "error"
 */
class TipBilling(private val activity: Activity) {

    private val main = Handler(Looper.getMainLooper())
    private var client: BillingClient? = null
    private var connected = false
    private var connecting = false
    private var queued: (() -> Unit)? = null
    private var callback: ((String) -> Unit)? = null
    private var reported = false

    private val purchasesUpdated = PurchasesUpdatedListener { result, purchases ->
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                val list = purchases ?: emptyList()
                if (list.isEmpty()) {
                    finish("error")
                    return@PurchasesUpdatedListener
                }
                var bought = false
                for (p in list) {
                    when (p.purchaseState) {
                        Purchase.PurchaseState.PURCHASED -> {
                            bought = true
                            consume(p.purchaseToken) { ok -> finish(if (ok) "purchased" else "error") }
                        }
                        Purchase.PurchaseState.PENDING -> finish("pending")
                        else -> { }
                    }
                }
                if (!bought) finish("error")
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> finish("cancelled")
            else -> finish("error")
        }
    }

    /** Buy the tip for [dollars] and report what happened through [done]. */
    fun buy(dollars: Int, done: (String) -> Unit) {
        val sku = Support.PRODUCTS[dollars]
        if (sku == null) {
            done("not-found")
            return
        }
        callback = done
        reported = false
        main.post { ensureConnected { launch(sku) } }
    }

    /** Drop the connection when the screen that owns it is gone. */
    fun destroy() {
        connected = false
        connecting = false
        queued = null
        callback = null
        runCatching { client?.endConnection() }
        client = null
    }

    private fun ensureConnected(then: () -> Unit) {
        val c = client ?: BillingClient.newBuilder(activity)
            .setListener(purchasesUpdated)
            .enablePendingPurchases(
                PendingPurchasesParams.newBuilder().enableOneTimeProducts().build()
            )
            .enableAutoServiceReconnection()
            .build()
            .also { client = it }

        if (connected) {
            then()
            return
        }
        if (connecting) {
            queued = then
            return
        }
        connecting = true
        queued = then
        c.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                connecting = false
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    connected = true
                    drainPending()
                    val next = queued
                    queued = null
                    if (next != null) next() else finish("error")
                } else {
                    queued = null
                    finish("unavailable")
                }
            }

            override fun onBillingServiceDisconnected() {
                connected = false
            }
        })
    }

    private fun launch(sku: String) {
        val c = client
        if (c == null) {
            finish("unavailable")
            return
        }
        val product = QueryProductDetailsParams.Product.newBuilder()
            .setProductId(sku)
            .setProductType(BillingClient.ProductType.INAPP)
            .build()
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(listOf(product))
            .build()
        c.queryProductDetailsAsync(params) { result, detailsResult ->
            if (result.responseCode != BillingClient.BillingResponseCode.OK) {
                finish(
                    if (result.responseCode == BillingClient.BillingResponseCode.BILLING_UNAVAILABLE)
                        "unavailable" else "error"
                )
                return@queryProductDetailsAsync
            }
            val details: ProductDetails? = detailsResult.productDetailsList.firstOrNull()
            if (details == null) {
                finish("not-found")
                return@queryProductDetailsAsync
            }
            val builder = BillingFlowParams.ProductDetailsParams.newBuilder()
                .setProductDetails(details)
            val offer = details.oneTimePurchaseOfferDetailsList?.firstOrNull()
                ?: details.oneTimePurchaseOfferDetails
            val token = offer?.offerToken
            if (!token.isNullOrEmpty()) builder.setOfferToken(token)

            val flow = BillingFlowParams.newBuilder()
                .setProductDetailsParamsList(listOf(builder.build()))
                .build()
            val started = c.launchBillingFlow(activity, flow)
            if (started.responseCode != BillingClient.BillingResponseCode.OK) {
                finish(
                    if (started.responseCode == BillingClient.BillingResponseCode.BILLING_UNAVAILABLE)
                        "unavailable" else "error"
                )
            }
        }
    }

    /** Consume anything a previous run or a pending purchase left owned, so it can be bought again. */
    private fun drainPending() {
        val c = client ?: return
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP)
            .build()
        c.queryPurchasesAsync(params) { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                for (p in purchases) {
                    if (p.purchaseState == Purchase.PurchaseState.PURCHASED) consume(p.purchaseToken) { }
                }
            }
        }
    }

    private fun consume(token: String, done: (Boolean) -> Unit) {
        val c = client
        if (c == null) {
            done(false)
            return
        }
        c.consumeAsync(ConsumeParams.newBuilder().setPurchaseToken(token).build()) { result, _ ->
            done(result.responseCode == BillingClient.BillingResponseCode.OK)
        }
    }

    private fun finish(result: String) {
        if (reported) return
        reported = true
        val cb = callback
        callback = null
        main.post { cb?.invoke(result) }
    }
}
