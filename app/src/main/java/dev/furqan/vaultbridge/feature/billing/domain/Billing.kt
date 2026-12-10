package dev.furqan.vaultbridge.feature.billing.domain

import dev.furqan.vaultbridge.core.Result
import kotlinx.coroutines.flow.StateFlow

data class Plan(val productId: String, val title: String, val price: String, val period: String)

sealed interface Entitlement {
    data object None : Entitlement

    /** Paid with a slow method (cash, some local wallets). Must NOT unlock anything yet. */
    data class Pending(val productId: String) : Entitlement

    data class Active(val productId: String) : Entitlement
}

/** Marker for whatever can host the purchase sheet. The Play implementation needs an Activity. */
interface PurchaseHost

interface BillingRepository {
    val entitlement: StateFlow<Entitlement>

    suspend fun plans(): Result<List<Plan>>

    suspend fun purchase(host: PurchaseHost, productId: String): Result<Unit>

    /** Re-reads owned purchases, e.g. on app start, so a purchase made on another device shows up. */
    suspend fun refresh(): Result<Unit>
}

/** Store-independent view of one purchase, so entitlement rules can be unit tested without Play classes. */
data class PurchaseSnapshot(
    val productIds: List<String>,
    val state: State,
    val acknowledged: Boolean,
) {
    enum class State { PURCHASED, PENDING, UNSPECIFIED }
}

object EntitlementRules {
    /**
     * Highest entitlement wins: any completed purchase beats a pending one. A pending purchase never
     * grants access, and neither does an unknown state.
     */
    fun from(purchases: List<PurchaseSnapshot>, knownProducts: Set<String>): Entitlement {
        val relevant = purchases.filter { p -> p.productIds.any { it in knownProducts } }
        relevant.firstOrNull { it.state == PurchaseSnapshot.State.PURCHASED }?.let { p ->
            return Entitlement.Active(p.productIds.first { it in knownProducts })
        }
        relevant.firstOrNull { it.state == PurchaseSnapshot.State.PENDING }?.let { p ->
            return Entitlement.Pending(p.productIds.first { it in knownProducts })
        }
        return Entitlement.None
    }

    /** Completed purchases that still need acknowledging. Play refunds them after 3 days otherwise. */
    fun needingAck(purchases: List<PurchaseSnapshot>): List<PurchaseSnapshot> =
        purchases.filter { it.state == PurchaseSnapshot.State.PURCHASED && !it.acknowledged }
}
