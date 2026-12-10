package dev.furqan.vaultbridge.bridge

import dev.furqan.vaultbridge.feature.bridge.domain.OriginPolicy
import dev.furqan.vaultbridge.feature.bridge.presentation.BridgeViewModel
import dev.furqan.vaultbridge.feature.vault.domain.VaultRepository
import dev.furqan.vaultbridge.testing.FakeCipher
import dev.furqan.vaultbridge.testing.InMemoryStore
import dev.furqan.vaultbridge.testing.MainDispatcherRule
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class BridgeViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private val origin = "https://appassets.androidplatform.net"
    private val vault = VaultRepository(FakeCipher(), InMemoryStore()).apply { save("demo-key", "hunter2") }
    private val vm = BridgeViewModel(vault, OriginPolicy(setOf(origin)), main.dispatcher)
    private val replies = mutableListOf<JSONObject>()
    private val reply: (String) -> Unit = { replies += JSONObject(it) }

    private fun ask(body: String, from: String = origin) = vm.onMessage(body, from, reply)

    @Test fun `valid request waits for the user and replies nothing yet`() {
        ask("""{"id":"r1","method":"getSecret","label":"demo-key"}""")
        assertNotNull(vm.state.value.pending)
        assertTrue(replies.isEmpty())
    }

    @Test fun `approve sends the secret back`() {
        ask("""{"id":"r1","method":"getSecret","label":"demo-key"}""")
        vm.approve()
        val r = replies.single()
        assertEquals("r1", r.getString("id"))
        assertTrue(r.getBoolean("ok"))
        assertEquals("hunter2", r.getString("secret"))
        assertNull(vm.state.value.pending)
    }

    @Test fun `reject sends user_rejected and never the secret`() {
        ask("""{"id":"r1","method":"getSecret","label":"demo-key"}""")
        vm.reject()
        val r = replies.single()
        assertFalse(r.getBoolean("ok"))
        assertEquals("user_rejected", r.getString("error"))
        assertFalse(r.has("secret"))
    }

    @Test fun `approved request for a missing label replies not_found`() {
        ask("""{"id":"r1","method":"getSecret","label":"missing"}""")
        vm.approve()
        assertEquals("not_found", replies.single().getString("error"))
    }

    @Test fun `disallowed origin is refused without prompting`() {
        ask("""{"id":"r1","method":"getSecret","label":"demo-key"}""", from = "https://evil.example")
        assertNull(vm.state.value.pending)
        assertEquals("origin_not_allowed", replies.single().getString("error"))
    }

    @Test fun `malformed request is refused without prompting, with no id echoed`() {
        ask("{nope")
        assertNull(vm.state.value.pending)
        val r = replies.single()
        assertEquals("invalid_request", r.getString("error"))
        assertTrue(r.isNull("id"))
    }

    @Test fun `a second request while one is pending is refused, the first stays`() {
        ask("""{"id":"r1","method":"getSecret","label":"demo-key"}""")
        ask("""{"id":"r2","method":"listLabels"}""")
        assertEquals("r1", vm.state.value.pending!!.request.id)
        assertEquals("r2", replies.single().getString("id"))
        assertEquals("invalid_request", replies.single().getString("error"))
    }

    @Test fun `approve or reject with nothing pending does nothing`() {
        vm.approve()
        vm.reject()
        assertTrue(replies.isEmpty())
    }

    @Test fun `listLabels returns labels only`() {
        ask("""{"id":"r9","method":"listLabels"}""")
        vm.approve()
        val r = replies.single()
        assertEquals("demo-key", r.getJSONArray("labels").getString(0))
        assertFalse(r.toString().contains("hunter2"))
    }
}
