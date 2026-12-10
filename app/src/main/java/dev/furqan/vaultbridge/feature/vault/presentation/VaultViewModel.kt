package dev.furqan.vaultbridge.feature.vault.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.furqan.vaultbridge.core.Result
import dev.furqan.vaultbridge.core.message
import dev.furqan.vaultbridge.feature.vault.domain.VaultRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class VaultUiState(
    val labels: List<String> = emptyList(),
    val revealed: Pair<String, String>? = null,
    val message: String? = null,
)

class VaultViewModel(
    private val repo: VaultRepository,
    private val io: CoroutineDispatcher,
) : ViewModel() {
    private val _state = MutableStateFlow(VaultUiState())
    val state: StateFlow<VaultUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun save(label: String, secret: String) = launchIo {
        when (val r = repo.save(label, secret)) {
            is Result.Ok -> {
                refreshNow()
                _state.update { it.copy(message = "Saved \"${label.trim()}\"") }
            }
            is Result.Err -> _state.update { it.copy(message = r.failure.message()) }
        }
    }

    fun reveal(label: String) = launchIo {
        when (val r = repo.reveal(label)) {
            is Result.Ok -> _state.update { it.copy(revealed = label to r.value, message = null) }
            is Result.Err -> _state.update { it.copy(revealed = null, message = r.failure.message()) }
        }
    }

    fun hide() = _state.update { it.copy(revealed = null) }

    fun delete(label: String) = launchIo {
        when (val r = repo.delete(label)) {
            is Result.Ok -> {
                refreshNow()
                _state.update { it.copy(revealed = null, message = "Deleted \"$label\"") }
            }
            is Result.Err -> _state.update { it.copy(message = r.failure.message()) }
        }
    }

    fun refresh() = launchIo { refreshNow() }

    private fun refreshNow() {
        when (val r = repo.labels()) {
            is Result.Ok -> _state.update { it.copy(labels = r.value) }
            is Result.Err -> _state.update { it.copy(message = r.failure.message()) }
        }
    }

    private fun launchIo(block: () -> Unit) {
        viewModelScope.launch { withContext(io) { block() } }
    }
}
