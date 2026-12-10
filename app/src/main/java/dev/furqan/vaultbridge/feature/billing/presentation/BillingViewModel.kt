package dev.furqan.vaultbridge.feature.billing.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.furqan.vaultbridge.core.Result
import dev.furqan.vaultbridge.core.message
import dev.furqan.vaultbridge.feature.billing.domain.BillingRepository
import dev.furqan.vaultbridge.feature.billing.domain.Entitlement
import dev.furqan.vaultbridge.feature.billing.domain.Plan
import dev.furqan.vaultbridge.feature.billing.domain.PurchaseHost
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BillingUiState(
    val loading: Boolean = true,
    val plans: List<Plan> = emptyList(),
    val error: String? = null,
    val entitlement: Entitlement = Entitlement.None,
    val usingFake: Boolean = true,
)

class BillingViewModel(private val repo: BillingRepository, usingFake: Boolean) : ViewModel() {
    private val _state = MutableStateFlow(BillingUiState(usingFake = usingFake))
    val state: StateFlow<BillingUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch { repo.entitlement.collect { e -> _state.update { it.copy(entitlement = e) } } }
        load()
    }

    fun load() {
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            repo.refresh()
            when (val r = repo.plans()) {
                is Result.Ok -> _state.update { it.copy(loading = false, plans = r.value) }
                is Result.Err -> _state.update { it.copy(loading = false, error = r.failure.message()) }
            }
        }
    }

    fun buy(host: PurchaseHost, productId: String) {
        viewModelScope.launch {
            val r = repo.purchase(host, productId)
            if (r is Result.Err) _state.update { it.copy(error = r.failure.message()) }
        }
    }
}
