package dev.furqan.vaultbridge.feature.bridge.domain

import dev.furqan.vaultbridge.core.Failure
import dev.furqan.vaultbridge.core.Result
import org.json.JSONException
import org.json.JSONObject

/** What a web page may ask the app for. Anything else is rejected before the user sees it. */
sealed interface BridgeMethod {
    /** Ask for the secret stored under [label]. Always needs the user's approval. */
    data class GetSecret(val label: String) : BridgeMethod

    /** Ask which labels exist. No secret values. Still needs approval, since labels can leak intent. */
    data object ListLabels : BridgeMethod
}

data class BridgeRequest(
    val id: String,
    val origin: String,
    val method: BridgeMethod,
)

object BridgeRequestParser {
    private const val MAX_MESSAGE_CHARS = 2_000
    private val ID = Regex("^[A-Za-z0-9-]{1,64}$")
    private val LABEL = Regex("^[A-Za-z0-9._-]{1,40}$")

    /**
     * Parses a message posted by page JavaScript. [origin] comes from WebView itself (the
     * WebMessageListener sourceOrigin), never from the message body, so a page cannot claim
     * to be someone else.
     */
    fun parse(raw: String, origin: String): Result<BridgeRequest> {
        if (raw.length > MAX_MESSAGE_CHARS) return invalid("message too large")
        val json = try {
            JSONObject(raw)
        } catch (e: JSONException) {
            return invalid("not a JSON object")
        }
        val id = json.optString("id")
        if (!ID.matches(id)) return invalid("missing or bad id")

        val method = when (json.optString("method")) {
            "getSecret" -> {
                val label = json.optString("label")
                if (!LABEL.matches(label)) return invalid("missing or bad label")
                BridgeMethod.GetSecret(label)
            }
            "listLabels" -> BridgeMethod.ListLabels
            "" -> return invalid("missing method")
            else -> return invalid("unknown method")
        }
        return Result.Ok(BridgeRequest(id = id, origin = origin, method = method))
    }

    private fun invalid(reason: String) = Result.Err(Failure.InvalidRequest(reason))
}
