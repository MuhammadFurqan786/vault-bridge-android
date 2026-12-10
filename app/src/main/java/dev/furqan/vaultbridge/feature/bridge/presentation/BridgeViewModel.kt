package dev.furqan.vaultbridge.feature.bridge.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.furqan.vaultbridge.core.Failure
import dev.furqan.vaultbridge.core.Result
import dev.furqan.vaultbridge.core.flatMap
import dev.furqan.vaultbridge.feature.bridge.domain.BridgeMethod
import dev.furqan.vaultbridge.feature.bridge.domain.BridgeRequest
import dev.furqan.vaultbridge.feature.bridge.domain.BridgeRequestParser
import dev.furqan.vaultbridge.feature.bridge.domain.BridgeResponse
import dev.furqan.vaultbridge.feature.bridge.domain.OriginPolicy
import dev.furqan.vaultbridge.feature.vault.domain.VaultRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PendingApproval(val request: BridgeRequest, val reply: (String) -> Unit)

data class BridgeUiState(
    val pending: PendingApproval? = null,
    val log: List<String> = emptyList(),
)

class BridgeViewModel(
    private val vault: VaultRepository,
    val policy: OriginPolicy,
    private val io: CoroutineDispatcher,
) : ViewModel() {

    private val _state = MutableStateFlow(BridgeUiState())
    val state: StateFlow<BridgeUiState> = _state.asStateFlow()

    /** Called on the main thread by the WebMessageListener for every message a page posts. */
    fun onMessage(raw: String, origin: String, reply: (String) -> Unit) {
        val parsed = policy.check(origin).flatMap { BridgeRequestParser.parse(raw, origin) }
        when (parsed) {
            is Result.Err -> {
                log("Refused from $origin: ${parsed.failure}")
                reply(BridgeResponse.error(idOrNull(raw), parsed.failure))
            }
            is Result.Ok -> {
                val current = _state.value.pending
                if (current != null) {
                    // One prompt at a time. A page cannot stack dialogs to trick a tap.
                    reply(BridgeResponse.error(parsed.value.id, Failure.InvalidRequest("another request is waiting")))
                    return
                }
                log("Asking user: ${parsed.value.method} from $origin")
                _state.update { it.copy(pending = PendingApproval(parsed.value, reply)) }
            }
        }
    }

    fun approve() {
        val pending = _state.value.pending ?: return
        _state.update { it.copy(pending = null) }
        viewModelScope.launch {
            val request = pending.request
            val response = withContext(io) {
                when (val method = request.method) {
                    is BridgeMethod.GetSecret -> when (val r = vault.reveal(method.label)) {
                        is Result.Ok -> BridgeResponse.secret(request.id, r.value)
                        is Result.Err -> BridgeResponse.error(request.id, r.failure)
                    }
                    BridgeMethod.ListLabels -> when (val r = vault.labels()) {
                        is Result.Ok -> BridgeResponse.labels(request.id, r.value)
                        is Result.Err -> BridgeResponse.error(request.id, r.failure)
                    }
                }
            }
            log("Approved ${request.method}")
            pending.reply(response)
        }
    }

    fun reject() {
        val pending = _state.value.pending ?: return
        _state.update { it.copy(pending = null) }
        log("Rejected ${pending.request.method}")
        pending.reply(BridgeResponse.error(pending.request.id, Failure.UserRejected))
    }

    private fun log(line: String) = _state.update { it.copy(log = (listOf(line) + it.log).take(20)) }

    private fun idOrNull(raw: String): String? = try {
        org.json.JSONObject(raw).optString("id").takeIf { it.isNotEmpty() && it.length <= 64 }
    } catch (e: Exception) {
        null
    }
}
