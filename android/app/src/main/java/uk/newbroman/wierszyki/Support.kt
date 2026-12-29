package uk.newbroman.wierszyki

import android.app.Activity
import android.os.Handler
import android.os.Looper
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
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
import org.json.JSONArray
import org.json.JSONObject

/**
 * The supporter payments, as in Polski (Martin, 29 Dec 2026). One-off, unlocking nothing, and consumed at once so
 * that they can be made again. Only a copy installed from Google Play ever contacts Play. [show] is given the levels and
 * how the last payment went, as JSON for the page. Call everything here on the main thread.
 */
class Support(
    private val activity: Activity,
    private val fromPlay: Boolean,
    private val show: (String) -> Unit
) : PurchasesUpdatedListener {

    private val main = Handler(Looper.getMainLooper())
    private var products = emptyMap<String, ProductDetails>()
    private var said = ""
    private var connecting = false
    private var started = false
    private val client by lazy {
        started = true
        BillingClient.newBuilder(activity).setListener(this)
            .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
            .enableAutoServiceReconnection()
            .build()
    }

    /** Fetches the levels, and finishes any payment that went through while the app was closed. */
    fun refresh() {
        if (!fromPlay || connecting) return
        if (client.isReady) { query(); return }
        connecting = true
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                main.post { connecting = false; if (result.responseCode == BillingResponseCode.OK) query() }
            }
            override fun onBillingServiceDisconnected() { main.post { connecting = false } }
        })
    }

    fun buy(id: String) {
        val product = products[id] ?: return
        said = ""
        val item = BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(product).build()
        told(
            client.launchBillingFlow(
                activity, BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(item)).build()
            )
        )
        tell()
    }

    fun close() { if (started) client.endConnection() }

    private fun query() {
        val wanted = IDS.map {
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(it).setProductType(BillingClient.ProductType.INAPP).build()
        }
        client.queryProductDetailsAsync(
            QueryProductDetailsParams.newBuilder().setProductList(wanted).build()
        ) { result, found ->
            if (result.responseCode == BillingResponseCode.OK) main.post {
                products = found.productDetailsList.associateBy { it.productId }
                tell()
            }
        }
        client.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build()
        ) { result, bought ->
            if (result.responseCode == BillingResponseCode.OK) main.post { finish(bought) }
        }
    }

    override fun onPurchasesUpdated(result: BillingResult, bought: MutableList<Purchase>?) {
        main.post {
            if (result.responseCode == BillingResponseCode.OK) finish(bought.orEmpty()) else { told(result); tell() }
        }
    }

    private fun told(result: BillingResult) {
        when (result.responseCode) {
            BillingResponseCode.OK, BillingResponseCode.USER_CANCELED -> {}
            // an earlier payment was not finished off: do that now, and it can be made again
            BillingResponseCode.ITEM_ALREADY_OWNED -> query()
            else -> said = "failed"
        }
    }

    /** Consumes what has been paid for, which also tells Play it was received: without that, Play refunds it. */
    private fun finish(bought: List<Purchase>) {
        for (p in bought) when (p.purchaseState) {
            Purchase.PurchaseState.PURCHASED -> {
                said = "thanks"
                client.consumeAsync(ConsumeParams.newBuilder().setPurchaseToken(p.purchaseToken).build()) { _, _ -> }
            }
            Purchase.PurchaseState.PENDING -> if (said != "thanks") said = "pending"
            else -> {}
        }
        tell()
    }

    private fun tell() {
        val levels = JSONArray()
        for (id in IDS) {
            val product = products[id] ?: continue
            val price = product.oneTimePurchaseOfferDetails?.formattedPrice ?: continue
            levels.put(JSONObject().put("id", id).put("name", product.name).put("price", price))
        }
        show(JSONObject().put("levels", levels).put("said", said).toString())
    }

    companion object {
        val IDS = listOf("supporter_small", "supporter_medium", "supporter_large")
    }
}
