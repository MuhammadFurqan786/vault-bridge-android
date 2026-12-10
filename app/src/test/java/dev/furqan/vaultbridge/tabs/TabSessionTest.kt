package dev.furqan.vaultbridge.tabs

import dev.furqan.vaultbridge.core.Failure
import dev.furqan.vaultbridge.core.Result
import dev.furqan.vaultbridge.feature.tabs.domain.CallbackParser
import dev.furqan.vaultbridge.feature.tabs.domain.TabSession
import dev.furqan.vaultbridge.feature.tabs.domain.TabSessions
import dev.furqan.vaultbridge.feature.tabs.presentation.TabsViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TabSessionTest {
    private val session = TabSession(state = "abc123", url = "https://x.test/?state=abc123")

    @Test fun `start adds state and return url, using the right separator`() {
        val a = (TabSessions.start("https://x.test/page") { "s1" } as Result.Ok).value
        assertEquals("https://x.test/page?state=s1&return=vaultbridge://callback", a.url)
        val b = (TabSessions.start("https://x.test/page?lang=en") { "s2" } as Result.Ok).value
        assertEquals("https://x.test/page?lang=en&state=s2&return=vaultbridge://callback", b.url)
    }

    @Test fun `random states differ and are 32 hex chars`() {
        val s1 = (TabSessions.start("https://x.test") as Result.Ok).value.state
        val s2 = (TabSessions.start("https://x.test") as Result.Ok).value.state
        assertNotEquals(s1, s2)
        assertTrue(Regex("^[0-9a-f]{32}$").matches(s1))
    }

    @Test fun `non https pages are refused`() {
        val r = TabSessions.start("http://x.test")
        assertTrue(r is Result.Err && r.failure is Failure.InvalidInput)
    }

    @Test fun `matching state returns the result`() {
        assertEquals(Result.Ok("ok"), CallbackParser.parse(mapOf("state" to "abc123", "result" to "ok"), session))
    }

    @Test fun `wrong, missing or unexpected state is StateMismatch`() {
        assertEquals(Result.Err(Failure.StateMismatch), CallbackParser.parse(mapOf("state" to "zzz", "result" to "ok"), session))
        assertEquals(Result.Err(Failure.StateMismatch), CallbackParser.parse(mapOf("result" to "ok"), session))
        assertEquals(Result.Err(Failure.StateMismatch), CallbackParser.parse(mapOf("state" to "abc123", "result" to "ok"), null))
    }

    @Test fun `missing or hostile result is rejected`() {
        assertTrue(CallbackParser.parse(mapOf("state" to "abc123"), session) is Result.Err)
        assertTrue(CallbackParser.parse(mapOf("state" to "abc123", "result" to "<img onerror=x>"), session) is Result.Err)
    }

    @Test fun `a session is single use, even after a bad callback`() {
        val vm = TabsViewModel(browserPackage = null)
        vm.startSession("https://x.test")
        val state = vm.state.value.session!!.state
        vm.onCallback(mapOf("state" to "forged", "result" to "ok"))
        assertNull(vm.state.value.session)
        vm.onCallback(mapOf("state" to state, "result" to "ok"))
        assertTrue(vm.state.value.status.startsWith("Callback refused"))
    }
}
