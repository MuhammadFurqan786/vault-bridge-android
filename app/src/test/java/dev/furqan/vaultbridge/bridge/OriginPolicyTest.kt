package dev.furqan.vaultbridge.bridge

import dev.furqan.vaultbridge.core.Failure
import dev.furqan.vaultbridge.core.Result
import dev.furqan.vaultbridge.feature.bridge.domain.OriginPolicy
import org.junit.Assert.assertEquals
import org.junit.Test

class OriginPolicyTest {
    private val policy = OriginPolicy(setOf("https://appassets.androidplatform.net"))

    @Test fun `exact allowed origin passes, ignoring case and trailing slash`() {
        assertEquals(Result.Ok(Unit), policy.check("https://appassets.androidplatform.net"))
        assertEquals(Result.Ok(Unit), policy.check("HTTPS://AppAssets.androidplatform.net/"))
    }

    @Test fun `look-alike and downgraded origins fail`() {
        listOf(
            "http://appassets.androidplatform.net",
            "https://appassets.androidplatform.net.evil.com",
            "https://evil.appassets.androidplatform.net",
            "null",
            "",
        ).forEach { assertEquals(Result.Err(Failure.OriginNotAllowed(it)), policy.check(it)) }
    }

    @Test(expected = IllegalArgumentException::class)
    fun `cannot be configured with a non-https origin`() {
        OriginPolicy(setOf("http://localhost"))
    }
}
