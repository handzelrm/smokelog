package com.smokelog.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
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
 * Google Play build: a tip jar of one-time, consumable in-app products. Play doesn't allow
 * links to outside payments for the developer, so tips go through Play Billing.
 * The products (tip_1, tip_3, tip_5, tip_10) are created in Play Console; see docs/STORE.md.
 */
private class TipJar(context: Context) : PurchasesUpdatedListener {
    var products by mutableStateOf<List<ProductDetails>>(emptyList())
    var status by mutableStateOf<String?>("Loading tips…")

    private val main = Handler(Looper.getMainLooper())
    private val client = BillingClient.newBuilder(context.applicationContext)
        .setListener(this)
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .enableAutoServiceReconnection()
        .build()

    fun start() = client.startConnection(object : BillingClientStateListener {
        override fun onBillingSetupFinished(result: BillingResult) {
            if (result.responseCode != BillingClient.BillingResponseCode.OK) {
                main.post { status = "Tips aren't available right now." }
                return
            }
            loadProducts()
            // Finish any tip that completed while the app was closed (Play refunds unfinished ones).
            client.queryPurchasesAsync(
                QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build(),
            ) { _, purchases -> purchases.forEach(::consume) }
        }

        override fun onBillingServiceDisconnected() {}
    })

    fun stop() = client.endConnection()

    private fun loadProducts() {
        val params = QueryProductDetailsParams.newBuilder().setProductList(
            IDS.map {
                QueryProductDetailsParams.Product.newBuilder().setProductId(it)
                    .setProductType(BillingClient.ProductType.INAPP).build()
            },
        ).build()
        client.queryProductDetailsAsync(params) { result, details ->
            val list = details.productDetailsList.sortedBy { it.oneTimePurchaseOfferDetails?.priceAmountMicros ?: 0 }
            main.post {
                products = list
                status = if (result.responseCode == BillingClient.BillingResponseCode.OK && list.isNotEmpty()) null
                else "Tips aren't available right now."
            }
        }
    }

    fun buy(activity: Activity, product: ProductDetails) {
        val params = BillingFlowParams.newBuilder().setProductDetailsParamsList(
            listOf(BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(product).build()),
        ).build()
        client.launchBillingFlow(activity, params)
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> purchases?.forEach(::consume)
            BillingClient.BillingResponseCode.USER_CANCELED -> {}
            else -> main.post { status = "The tip didn't go through. Nothing was charged." }
        }
    }

    /** Consuming a tip completes it and lets the same tip be given again. */
    private fun consume(purchase: Purchase) {
        when (purchase.purchaseState) {
            Purchase.PurchaseState.PURCHASED -> client.consumeAsync(
                ConsumeParams.newBuilder().setPurchaseToken(purchase.purchaseToken).build(),
            ) { r, _ ->
                if (r.responseCode == BillingClient.BillingResponseCode.OK) main.post { status = "Thank you for the tip! 🔥" }
            }
            Purchase.PurchaseState.PENDING -> main.post { status = "Your tip is pending. Thank you!" }
            else -> {}
        }
    }

    companion object { val IDS = listOf("tip_1", "tip_3", "tip_5", "tip_10") }
}

private tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SupportSection() {
    val context = LocalContext.current
    val jar = remember { TipJar(context) }
    DisposableEffect(jar) { jar.start(); onDispose { jar.stop() } }

    Section("Support SmokeLog") {
        Text(
            "SmokeLog is free, with no ads. If it helped your cook, you can leave a tip. " +
                "Tips are one-time and don't unlock anything.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (jar.products.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                jar.products.forEach { p ->
                    OutlinedButton(onClick = { context.activity()?.let { jar.buy(it, p) } }) {
                        Text("Tip ${p.oneTimePurchaseOfferDetails?.formattedPrice ?: p.name}")
                    }
                }
            }
        }
        jar.status?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
    }
}
