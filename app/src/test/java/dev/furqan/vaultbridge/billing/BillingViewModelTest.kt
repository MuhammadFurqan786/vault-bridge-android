package dev.furqan.vaultbridge.billing

import dev.furqan.vaultbridge.feature.billing.data.FakeBillingRepository
import dev.furqan.vaultbridge.feature.billing.domain.Entitlement
import dev.furqan.vaultbridge.feature.billing.domain.PurchaseHost
import dev.furqan.vaultbridge.feature.billing.presentation.BillingViewModel
import dev.furqan.vaultbridge.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BillingViewModelTest {
    @get:Rule val main = MainDispatcherRule(StandardTestDispatcher())
    private val host = object : PurchaseHost {}

    @Test fun `loads plans`() = runTest(main.dispatcher) {
        val vm = BillingViewModel(FakeBillingRepository(), usingFake = true)
        advanceUntilIdle()
        assertFalse(vm.state.value.loading)
        assertEquals("pro_monthly", vm.state.value.plans.single().productId)
    }

    @Test fun `purchase goes pending first, then active`() = runTest(main.dispatcher) {
        val vm = BillingViewModel(FakeBillingRepository(pendingMillis = 1_000), usingFake = true)
        advanceUntilIdle()
        vm.buy(host, "pro_monthly")
        runCurrent()
        assertEquals(Entitlement.Pending("pro_monthly"), vm.state.value.entitlement)
        advanceTimeBy(1_001)
        runCurrent()
        assertEquals(Entitlement.Active("pro_monthly"), vm.state.value.entitlement)
    }

    @Test fun `failed purchase shows an error and unlocks nothing`() = runTest(main.dispatcher) {
        val vm = BillingViewModel(FakeBillingRepository(failPurchase = true), usingFake = true)
        advanceUntilIdle()
        vm.buy(host, "pro_monthly")
        advanceUntilIdle()
        assertNotNull(vm.state.value.error)
        assertEquals(Entitlement.None, vm.state.value.entitlement)
    }

    @Test fun `unknown product is refused`() = runTest(main.dispatcher) {
        val vm = BillingViewModel(FakeBillingRepository(), usingFake = true)
        advanceUntilIdle()
        vm.buy(host, "not_a_product")
        advanceUntilIdle()
        assertNotNull(vm.state.value.error)
        assertEquals(Entitlement.None, vm.state.value.entitlement)
    }
}
