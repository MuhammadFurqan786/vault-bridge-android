package dev.furqan.vaultbridge.feature.bridge.presentation

import android.annotation.SuppressLint
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.webkit.WebViewAssetLoader
import androidx.webkit.WebViewClientCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import dev.furqan.vaultbridge.feature.bridge.domain.BridgeMethod

/** Page bundled in assets/, served over https by WebViewAssetLoader so it has a real origin. */
const val DEMO_PAGE_URL = "https://appassets.androidplatform.net/assets/web/index.html"
const val DEMO_PAGE_ORIGIN = "https://appassets.androidplatform.net"

@Composable
fun BridgeScreen(viewModel: BridgeViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Column(modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxWidth().weight(1f),
            factory = { context -> createBridgeWebView(context, viewModel) },
        )
        Column(Modifier.fillMaxWidth().height(140.dp).padding(12.dp)) {
            Text("Bridge log", style = MaterialTheme.typography.labelLarge)
            state.log.take(5).forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
    }

    state.pending?.let { pending ->
        val what = when (val m = pending.request.method) {
            is BridgeMethod.GetSecret -> "read the secret \"${m.label}\""
            BridgeMethod.ListLabels -> "see the labels of your secrets"
        }
        AlertDialog(
            onDismissRequest = viewModel::reject,
            title = { Text("Allow this site?") },
            text = { Text("${pending.request.origin} wants to $what.") },
            confirmButton = { TextButton(onClick = viewModel::approve) { Text("Allow once") } },
            dismissButton = { TextButton(onClick = viewModel::reject) { Text("Deny") } },
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun createBridgeWebView(context: android.content.Context, viewModel: BridgeViewModel): WebView {
    val assetLoader = WebViewAssetLoader.Builder()
        .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(context))
        .build()

    return WebView(context).apply {
        settings.javaScriptEnabled = true
        // No file:// access at all. The page is served over https by the asset loader instead.
        settings.allowFileAccess = false
        settings.allowContentAccess = false
        webViewClient = object : WebViewClientCompat() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                assetLoader.shouldInterceptRequest(request.url)
        }

        if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
            // Unlike addJavascriptInterface, this tells us the real origin of each message and
            // only injects the object into frames that match the allowed rules.
            WebViewCompat.addWebMessageListener(
                this,
                "VaultBridge",
                viewModel.policy.webViewRules(),
            ) { _, message, sourceOrigin, _, replyProxy ->
                val raw = message.data ?: return@addWebMessageListener
                viewModel.onMessage(raw, sourceOrigin.toString()) { reply -> replyProxy.postMessage(reply) }
            }
        }
        loadUrl(DEMO_PAGE_URL)
    }
}
