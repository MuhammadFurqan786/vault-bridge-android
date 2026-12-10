package dev.furqan.vaultbridge.feature.tabs.domain

import dev.furqan.vaultbridge.core.Failure
import dev.furqan.vaultbridge.core.Result
import java.security.SecureRandom

/**
 * A round trip out to a page in a Custom Tab and back into the app through
 * vaultbridge://callback. The random state ties the callback to the session we started,
 * the same way an OAuth redirect is checked, so another app cannot inject a fake result.
 */
data class TabSession(val state: String, val url: String)

object TabSessions {
    private val random = SecureRandom()

    fun start(baseUrl: String, newState: () -> String = ::randomState): Result<TabSession> {
        if (!baseUrl.startsWith("https://")) return Result.Err(Failure.InvalidInput("Only https pages can be opened"))
        val state = newState()
        val separator = if ('?' in baseUrl) '&' else '?'
        return Result.Ok(TabSession(state = state, url = "$baseUrl${separator}state=$state&return=vaultbridge://callback"))
    }

    private fun randomState(): String {
        val bytes = ByteArray(16).also(random::nextBytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }
}

object CallbackParser {
    private val RESULT = Regex("^[A-Za-z0-9 ._-]{1,200}$")

    /** [query] is the callback URI's query parameters. [expected] is the session we started, if any. */
    fun parse(query: Map<String, String>, expected: TabSession?): Result<String> {
        if (expected == null) return Result.Err(Failure.StateMismatch)
        val state = query["state"] ?: return Result.Err(Failure.StateMismatch)
        // Constant-time compare: no reason to leak how many characters matched.
        if (!java.security.MessageDigest.isEqual(state.toByteArray(), expected.state.toByteArray())) {
            return Result.Err(Failure.StateMismatch)
        }
        val result = query["result"] ?: return Result.Err(Failure.InvalidRequest("missing result"))
        if (!RESULT.matches(result)) return Result.Err(Failure.InvalidRequest("bad result"))
        return Result.Ok(result)
    }
}
