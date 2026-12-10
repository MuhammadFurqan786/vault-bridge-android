package dev.furqan.vaultbridge.feature.vault.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun VaultScreen(viewModel: VaultViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var label by rememberSaveable { mutableStateOf("demo-key") }
    // Not saveable on purpose: a secret should not end up in the saved-instance Bundle.
    var secret by androidx.compose.runtime.remember { mutableStateOf("") }

    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Encrypted vault", style = MaterialTheme.typography.titleLarge)
        Text(
            "Values are encrypted with an AES-256-GCM key that lives in Android Keystore. Only ciphertext is stored.",
            style = MaterialTheme.typography.bodySmall,
        )
        OutlinedTextField(label, { label = it }, label = { Text("Label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            secret,
            { secret = it },
            label = { Text("Secret") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
        )
        Button(onClick = {
            viewModel.save(label, secret)
            secret = ""
        }) { Text("Encrypt and save") }

        state.message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
        state.revealed?.let { (l, v) ->
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("$l = $v", Modifier.weight(1f))
                    TextButton(onClick = viewModel::hide) { Text("Hide") }
                }
            }
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(state.labels, key = { it }) { item ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(item, Modifier.weight(1f))
                    TextButton(onClick = { viewModel.reveal(item) }) { Text("Reveal") }
                    TextButton(onClick = { viewModel.delete(item) }) { Text("Delete") }
                }
            }
        }
    }
}
