package dev.furqan.vaultbridge.feature.tabs.presentation

import androidx.lifecycle.ViewModel
import dev.furqan.vaultbridge.core.Result
import dev.furqan.vaultbridge.core.message
import dev.furqan.vaultbridge.feature.tabs.domain.CallbackParser
import dev.furqan.vaultbridge.feature.tabs.domain.TabSession
import dev.furqan.vaultbridge.feature.tabs.domain.TabSessions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class TabsUiState(
    val session: TabSession? = null,
    val status: String = "Nothing opened yet",
    val browserPackage: String? = null,
)

class TabsViewModel(browserPackage: String?) : ViewModel() {
    private val _state = MutableStateFlow(TabsUiState(browserPackage = browserPackage))
    val state: StateFlow<TabsUiState> = _state.asStateFlow()

    /** Starts a session and returns the URL to open, or null if it could not start. */
    fun startSession(baseUrl: String): String? = when (val r = TabSessions.start(baseUrl)) {
        is Result.Ok -> {
            _state.value = _state.value.copy(session = r.value, status = "Waiting for callback (state ${r.value.state.take(8)}...)")
            r.value.url
        }
        is Result.Err -> {
            _state.value = _state.value.copy(status = r.failure.message())
            null
        }
    }

    fun onLaunchFailed(reason: String) {
        _state.value = _state.value.copy(session = null, status = reason)
    }

    fun onCallback(query: Map<String, String>) {
        val session = _state.value.session
        _state.value = when (val r = CallbackParser.parse(query, session)) {
            // A session is single use: clear it whether the callback was good or not.
            is Result.Ok -> _state.value.copy(session = null, status = "Callback accepted: ${r.value}")
            is Result.Err -> _state.value.copy(session = null, status = "Callback refused: ${r.failure.message()}")
        }
    }
}
