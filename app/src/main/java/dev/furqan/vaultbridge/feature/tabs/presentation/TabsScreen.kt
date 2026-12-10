package dev.furqan.vaultbridge.feature.tabs.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

const val TAB_DEMO_URL = "https://developer.chrome.com/docs/android/custom-tabs"

@Composable
fun TabsScreen(viewModel: TabsViewModel, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Custom Tabs round trip", style = MaterialTheme.typography.titleLarge)
        Text(
            "Opens a page in a Custom Tab with a random state value, then accepts vaultbridge://callback only if the state matches.",
            style = MaterialTheme.typography.bodySmall,
        )
        Text("Custom Tabs browser: ${state.browserPackage ?: "none found, will fall back to a normal browser"}")
        Button(onClick = { viewModel.startSession(TAB_DEMO_URL)?.let(onOpen) }) { Text("Open in Custom Tab") }
        Text(state.status, color = MaterialTheme.colorScheme.primary)
        state.session?.let {
            Text(
                "Simulate the page sending you back:\nadb shell am start -d \"vaultbridge://callback?state=${it.state}&result=ok\"",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
