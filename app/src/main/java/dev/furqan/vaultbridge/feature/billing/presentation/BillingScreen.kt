package dev.furqan.vaultbridge.feature.billing.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.furqan.vaultbridge.feature.billing.domain.Entitlement

@Composable
fun BillingScreen(viewModel: BillingViewModel, onBuy: (String) -> Unit, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Subscription", style = MaterialTheme.typography.titleLarge)
        if (state.usingFake) {
            Text("Using the fake billing source. Set USE_PLAY_BILLING to use Google Play.", style = MaterialTheme.typography.bodySmall)
        }
        Text(
            when (val e = state.entitlement) {
                Entitlement.None -> "Status: free"
                is Entitlement.Pending -> "Status: payment pending for ${e.productId}. Nothing unlocked until it clears."
                is Entitlement.Active -> "Status: Pro active (${e.productId})"
            },
        )
        if (state.loading) CircularProgressIndicator()
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        state.plans.forEach { plan ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(plan.title, style = MaterialTheme.typography.titleMedium)
                    Text("${plan.price} ${plan.period}")
                    Button(onClick = { onBuy(plan.productId) }, enabled = state.entitlement !is Entitlement.Active) { Text("Subscribe") }
                }
            }
        }
        if (!state.loading && state.plans.isEmpty() && state.error == null) {
            Button(onClick = viewModel::load) { Text("Retry") }
        }
    }
}
