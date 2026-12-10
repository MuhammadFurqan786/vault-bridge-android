package dev.furqan.vaultbridge.feature.billing.data

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import dev.furqan.vaultbridge.core.Failure
import dev.furqan.vaultbridge.core.Result
import dev.furqan.vaultbridge.feature.billing.domain.BillingRepository
import dev.furqan.vaultbridge.feature.billing.domain.Entitlement
import dev.furqan.vaultbridge.feature.billing.domain.EntitlementRules
import dev.furqan.vaultbridge.feature.billing.domain.Plan
import dev.furqan.vaultbridge.feature.billing.domain.PurchaseHost
import dev.furqan.vaultbridge.feature.billing.domain.PurchaseSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class ActivityPurchaseHost(val activity: Activity) : PurchaseHost

/**
 * Google Play Billing 9 for one subscription. Not used by default (see BuildConfig.USE_PLAY_BILLING):
 * it needs the app uploaded to a Play testing track with a "pro_monthly" subscription configured.
 *
 * Not production-complete on purpose: a real app sends each purchase token to its backend and
 * verifies it with the Play Developer API before granting anything. Here the client trusts Play.
 */
class PlayBillingRepository(
    context: Context,
    private val scope: CoroutineScope,
    private val productIds: Set<String> = setOf(FakeBillingRepository.PRODUCT_ID),
) : BillingRepository {

    private val _entitlement = MutableStateFlow<Entitlement>(Entitlement.None)
    override val entitlement: StateFlow<Entitlement> = _entitlement.asStateFlow()

    private val details = mutableMapOf<String, ProductDetails>()

    private val client: BillingClient = BillingClient.newBuilder(context.applicationContext)
        .setListener { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK && purchases != null) {
                scope.launch { handle(purchases) }
            }
        }
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .enableAutoServiceReconnection()
        .build()

    override suspend fun plans(): Result<List<Plan>> {
        connect()?.let { return Result.Err(it) }
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                productIds.map {
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(it)
                        .setProductType(BillingClient.ProductType.SUBS)
                        .build()
                },
            )
            .build()
        val (result, list) = suspendCancellableCoroutine { cont ->
            client.queryProductDetailsAsync(params) { r, q -> cont.resume(r to q.productDetailsList) }
        }
        if (result.responseCode != BillingClient.BillingResponseCode.OK) return Result.Err(result.toFailure())
        list.forEach { details[it.productId] = it }
        return Result.Ok(
            list.mapNotNull { pd ->
                val phase = pd.subscriptionOfferDetails?.firstOrNull()?.pricingPhases?.pricingPhaseList?.lastOrNull()
                    ?: return@mapNotNull null
                Plan(pd.productId, pd.name, phase.formattedPrice, phase.billingPeriod)
            },
        )
    }

    override suspend fun purchase(host: PurchaseHost, productId: String): Result<Unit> {
        val activity = (host as? ActivityPurchaseHost)?.activity ?: return Result.Err(Failure.Billing(-1, "needs an Activity"))
        connect()?.let { return Result.Err(it) }
        val pd = details[productId] ?: return Result.Err(Failure.Billing(4, "load plans first"))
        val offerToken = pd.subscriptionOfferDetails?.firstOrNull()?.offerToken
            ?: return Result.Err(Failure.Billing(4, "no offer"))
        val params = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(
                listOf(
                    BillingFlowParams.ProductDetailsParams.newBuilder()
                        .setProductDetails(pd)
                        .setOfferToken(offerToken)
                        .build(),
                ),
            )
            .build()
        // The outcome arrives later in the PurchasesUpdatedListener; this only says whether the sheet opened.
        val result = client.launchBillingFlow(activity, params)
        return if (result.responseCode == BillingClient.BillingResponseCode.OK) Result.Ok(Unit) else Result.Err(result.toFailure())
    }

    override suspend fun refresh(): Result<Unit> {
        connect()?.let { return Result.Err(it) }
        val params = QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build()
        val (result, purchases) = suspendCancellableCoroutine { cont ->
            client.queryPurchasesAsync(params) { r, p -> cont.resume(r to p) }
        }
        if (result.responseCode != BillingClient.BillingResponseCode.OK) return Result.Err(result.toFailure())
        handle(purchases)
        return Result.Ok(Unit)
    }

    private suspend fun handle(purchases: List<Purchase>) {
        val snapshots = purchases.map { it.toSnapshot() }
        _entitlement.value = EntitlementRules.from(snapshots, productIds)
        purchases.filter { it.purchaseState == Purchase.PurchaseState.PURCHASED && !it.isAcknowledged }.forEach { p ->
            val params = AcknowledgePurchaseParams.newBuilder().setPurchaseToken(p.purchaseToken).build()
            suspendCancellableCoroutine { cont -> client.acknowledgePurchase(params) { cont.resume(Unit) } }
        }
    }

    /** Returns null when connected, or the failure. */
    private suspend fun connect(): Failure? {
        if (client.isReady) return null
        val result = suspendCancellableCoroutine { cont ->
            client.startConnection(
                object : BillingClientStateListener {
                    override fun onBillingSetupFinished(result: BillingResult) {
                        if (cont.isActive) cont.resume(result)
                    }

                    override fun onBillingServiceDisconnected() = Unit
                },
            )
        }
        return if (result.responseCode == BillingClient.BillingResponseCode.OK) null else result.toFailure()
    }

    private fun BillingResult.toFailure() = Failure.Billing(responseCode, debugMessage.ifBlank { "no detail" })

    private fun Purchase.toSnapshot() = PurchaseSnapshot(
        productIds = productsList.map { it.productId },
        state = when (purchaseState) {
            Purchase.PurchaseState.PURCHASED -> PurchaseSnapshot.State.PURCHASED
            Purchase.PurchaseState.PENDING -> PurchaseSnapshot.State.PENDING
            else -> PurchaseSnapshot.State.UNSPECIFIED
        },
        acknowledged = isAcknowledged,
    )
}
