package dev.furqan.vaultbridge.bridge

import dev.furqan.vaultbridge.core.Failure
import dev.furqan.vaultbridge.core.Result
import dev.furqan.vaultbridge.feature.bridge.domain.BridgeMethod
import dev.furqan.vaultbridge.feature.bridge.domain.BridgeRequest
import dev.furqan.vaultbridge.feature.bridge.domain.BridgeRequestParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BridgeRequestParserTest {
    private val origin = "https://appassets.androidplatform.net"

    private fun reason(r: Result<BridgeRequest>): String = ((r as Result.Err).failure as Failure.InvalidRequest).reason

    @Test fun `parses getSecret`() {
        val r = BridgeRequestParser.parse("""{"id":"req-1","method":"getSecret","label":"demo-key"}""", origin)
        assertEquals(Result.Ok(BridgeRequest("req-1", origin, BridgeMethod.GetSecret("demo-key"))), r)
    }

    @Test fun `parses listLabels`() {
        val r = BridgeRequestParser.parse("""{"id":"a1","method":"listLabels"}""", origin)
        assertEquals(BridgeMethod.ListLabels, (r as Result.Ok).value.method)
    }

    @Test fun `origin comes from WebView, not from the message body`() {
        val r = BridgeRequestParser.parse("""{"id":"a","method":"listLabels","origin":"https://bank.example"}""", origin)
        assertEquals(origin, (r as Result.Ok).value.origin)
    }

    @Test fun `malformed JSON is rejected`() {
        assertEquals("not a JSON object", reason(BridgeRequestParser.parse("{not json", origin)))
        assertEquals("not a JSON object", reason(BridgeRequestParser.parse("[1,2]", origin)))
    }

    @Test fun `unknown method is rejected`() {
        assertEquals("unknown method", reason(BridgeRequestParser.parse("""{"id":"a","method":"deleteEverything"}""", origin)))
    }

    @Test fun `missing method is rejected`() {
        assertEquals("missing method", reason(BridgeRequestParser.parse("""{"id":"a"}""", origin)))
    }

    @Test fun `missing or hostile id is rejected`() {
        assertEquals("missing or bad id", reason(BridgeRequestParser.parse("""{"method":"listLabels"}""", origin)))
        assertEquals("missing or bad id", reason(BridgeRequestParser.parse("""{"id":"<script>","method":"listLabels"}""", origin)))
    }

    @Test fun `getSecret without a valid label is rejected`() {
        assertEquals("missing or bad label", reason(BridgeRequestParser.parse("""{"id":"a","method":"getSecret"}""", origin)))
        assertEquals("missing or bad label", reason(BridgeRequestParser.parse("""{"id":"a","method":"getSecret","label":"../x"}""", origin)))
    }

    @Test fun `oversized message is rejected without parsing`() {
        val big = """{"id":"a","method":"listLabels","pad":"${"x".repeat(3_000)}"}"""
        assertTrue(reason(BridgeRequestParser.parse(big, origin)).contains("too large"))
    }
}
