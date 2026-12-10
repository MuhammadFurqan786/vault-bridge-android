package dev.furqan.vaultbridge.feature.bridge.domain

import dev.furqan.vaultbridge.core.Failure
import dev.furqan.vaultbridge.core.code
import org.json.JSONArray
import org.json.JSONObject

object BridgeResponse {
    fun secret(id: String, value: String): String = JSONObject().put("id", id).put("ok", true).put("secret", value).toString()

    fun labels(id: String, labels: List<String>): String = JSONObject().put("id", id).put("ok", true).put("labels", JSONArray(labels)).toString()

    /** Errors carry a code only. Internal detail (exception names, origins we allow) stays in the app. */
    fun error(id: String?, failure: Failure): String = JSONObject()
        .put("id", id ?: JSONObject.NULL)
        .put("ok", false)
        .put("error", failure.code())
        .toString()
}
