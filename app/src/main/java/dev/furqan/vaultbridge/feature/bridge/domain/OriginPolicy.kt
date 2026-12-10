package dev.furqan.vaultbridge.feature.bridge.domain

import dev.furqan.vaultbridge.core.Failure
import dev.furqan.vaultbridge.core.Result

/**
 * Second line of defence after WebView's own allowedOriginRules: only exact https origins
 * the app trusts may talk to the bridge. "null" (file://, data:, sandboxed iframes) is never allowed.
 */
class OriginPolicy(allowed: Set<String>) {
    private val allowed: Set<String> = allowed.map { it.trimEnd('/').lowercase() }.toSet()

    init {
        require(this.allowed.all { it.startsWith("https://") }) { "Only https origins can be allowed" }
    }

    fun check(origin: String): Result<Unit> {
        val normalised = origin.trimEnd('/').lowercase()
        return if (normalised in allowed) Result.Ok(Unit) else Result.Err(Failure.OriginNotAllowed(origin))
    }

    /** Patterns in the form WebViewCompat.addWebMessageListener expects. */
    fun webViewRules(): Set<String> = allowed
}
