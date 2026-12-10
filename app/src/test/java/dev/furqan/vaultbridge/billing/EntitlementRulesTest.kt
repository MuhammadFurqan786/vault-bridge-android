package dev.furqan.vaultbridge.billing

import dev.furqan.vaultbridge.feature.billing.domain.Entitlement
import dev.furqan.vaultbridge.feature.billing.domain.EntitlementRules
import dev.furqan.vaultbridge.feature.billing.domain.PurchaseSnapshot
import dev.furqan.vaultbridge.feature.billing.domain.PurchaseSnapshot.State
import org.junit.Assert.assertEquals
import org.junit.Test

class EntitlementRulesTest {
    private val known = setOf("pro_monthly")
    private fun p(state: State, acked: Boolean = false, id: String = "pro_monthly") = PurchaseSnapshot(listOf(id), state, acked)

    @Test fun `no purchases is None`() = assertEquals(Entitlement.None, EntitlementRules.from(emptyList(), known))

    @Test fun `pending payment does not unlock`() =
        assertEquals(Entitlement.Pending("pro_monthly"), EntitlementRules.from(listOf(p(State.PENDING)), known))

    @Test fun `purchased unlocks even before acknowledgement`() =
        assertEquals(Entitlement.Active("pro_monthly"), EntitlementRules.from(listOf(p(State.PURCHASED)), known))

    @Test fun `purchased wins over pending`() =
        assertEquals(Entitlement.Active("pro_monthly"), EntitlementRules.from(listOf(p(State.PENDING), p(State.PURCHASED)), known))

    @Test fun `unknown state never unlocks`() = assertEquals(Entitlement.None, EntitlementRules.from(listOf(p(State.UNSPECIFIED)), known))

    @Test fun `purchases of products this app does not sell are ignored`() =
        assertEquals(Entitlement.None, EntitlementRules.from(listOf(p(State.PURCHASED, id = "other_app_sku")), known))

    @Test fun `only purchased and unacknowledged need ack`() {
        val list = listOf(p(State.PURCHASED, acked = false), p(State.PURCHASED, acked = true), p(State.PENDING))
        assertEquals(listOf(list[0]), EntitlementRules.needingAck(list))
    }
}
