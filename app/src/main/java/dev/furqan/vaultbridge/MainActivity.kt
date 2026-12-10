package dev.furqan.vaultbridge

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.furqan.vaultbridge.core.Result
import dev.furqan.vaultbridge.core.message
import dev.furqan.vaultbridge.feature.billing.data.ActivityPurchaseHost
import dev.furqan.vaultbridge.feature.billing.presentation.BillingScreen
import dev.furqan.vaultbridge.feature.billing.presentation.BillingViewModel
import dev.furqan.vaultbridge.feature.bridge.presentation.BridgeScreen
import dev.furqan.vaultbridge.feature.bridge.presentation.BridgeViewModel
import dev.furqan.vaultbridge.feature.tabs.presentation.TabsScreen
import dev.furqan.vaultbridge.feature.tabs.presentation.TabsViewModel
import dev.furqan.vaultbridge.feature.vault.presentation.VaultScreen
import dev.furqan.vaultbridge.feature.vault.presentation.VaultViewModel

class MainActivity : ComponentActivity() {

    private val container by lazy { (application as VaultBridgeApp).container }

    private val factory by lazy {
        viewModelFactory {
            initializer { VaultViewModel(container.vault, container.io) }
            initializer { BridgeViewModel(container.vault, container.originPolicy, container.io) }
            initializer { TabsViewModel(container.tabsLauncher.customTabsPackage()) }
            initializer { BillingViewModel(container.billing, container.usingFakeBilling) }
        }
    }

    private val vaultVm by lazy { ViewModelProvider(this, factory)[VaultViewModel::class.java] }
    private val bridgeVm by lazy { ViewModelProvider(this, factory)[BridgeViewModel::class.java] }
    private val tabsVm by lazy { ViewModelProvider(this, factory)[TabsViewModel::class.java] }
    private val billingVm by lazy { ViewModelProvider(this, factory)[BillingViewModel::class.java] }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleCallback(intent)

        setContent {
            MaterialTheme {
                var tab by rememberSaveable { mutableIntStateOf(0) }
                Scaffold(
                    bottomBar = {
                        NavigationBar {
                            TABS.forEachIndexed { i, title ->
                                NavigationBarItem(
                                    selected = tab == i,
                                    onClick = { tab = i },
                                    icon = { Text(title.first().toString(), style = MaterialTheme.typography.titleMedium) },
                                    label = { Text(title) },
                                )
                            }
                        }
                    },
                ) { padding ->
                    val m = Modifier.padding(padding)
                    when (tab) {
                        0 -> VaultScreen(vaultVm, m)
                        1 -> BridgeScreen(bridgeVm, m)
                        2 -> TabsScreen(tabsVm, onOpen = ::openTab, modifier = m)
                        else -> BillingScreen(billingVm, onBuy = { billingVm.buy(ActivityPurchaseHost(this), it) }, modifier = m)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleCallback(intent)
    }

    override fun onResume() {
        super.onResume()
        vaultVm.refresh()
    }

    private fun openTab(url: String) {
        val r = container.tabsLauncher.open(this, url)
        if (r is Result.Err) tabsVm.onLaunchFailed(r.failure.message())
    }

    private fun handleCallback(intent: Intent?) {
        val uri: Uri = intent?.data ?: return
        if (uri.scheme != "vaultbridge" || uri.host != "callback") return
        val query = uri.queryParameterNames.associateWith { uri.getQueryParameter(it).orEmpty() }
        tabsVm.onCallback(query)
        // Consume it so a rotation does not replay the callback.
        intent.data = null
    }

    private companion object {
        val TABS = listOf("Vault", "Web bridge", "Custom Tab", "Plan")
    }
}
