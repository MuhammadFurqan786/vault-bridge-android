package dev.furqan.vaultbridge.feature.billing.data

import dev.furqan.vaultbridge.core.Failure
import dev.furqan.vaultbridge.core.Result
import dev.furqan.vaultbridge.feature.billing.domain.BillingRepository
import dev.furqan.vaultbridge.feature.billing.domain.Entitlement
import dev.furqan.vaultbridge.feature.billing.domain.Plan
import dev.furqan.vaultbridge.feature.billing.domain.PurchaseHost
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Stand-in used by default, so the app runs with no Play Console product and no signed upload.
 * It walks the same states the real flow does: None, then Pending, then Active.
 */
class FakeBillingRepository(
    private val pendingMillis: Long = 1_500,
    private val failPurchase: Boolean = false,
) : BillingRepository {
    private val _entitlement = MutableStateFlow<Entitlement>(Entitlement.None)
    override val entitlement: StateFlow<Entitlement> = _entitlement.asStateFlow()

    override suspend fun plans(): Result<List<Plan>> = Result.Ok(listOf(Plan(PRODUCT_ID, "Pro (fake)", "USD 4.99", "per month")))

    override suspend fun purchase(host: PurchaseHost, productId: String): Result<Unit> {
        if (productId != PRODUCT_ID) return Result.Err(Failure.Billing(4, "item unavailable"))
        if (failPurchase) return Result.Err(Failure.Billing(6, "fake error"))
        _entitlement.value = Entitlement.Pending(productId)
        delay(pendingMillis)
        _entitlement.value = Entitlement.Active(productId)
        return Result.Ok(Unit)
    }

    override suspend fun refresh(): Result<Unit> = Result.Ok(Unit)

    companion object {
        const val PRODUCT_ID = "pro_monthly"
    }
}
