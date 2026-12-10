package dev.furqan.vaultbridge

import android.app.Application
import dev.furqan.vaultbridge.feature.billing.data.FakeBillingRepository
import dev.furqan.vaultbridge.feature.billing.data.PlayBillingRepository
import dev.furqan.vaultbridge.feature.billing.domain.BillingRepository
import dev.furqan.vaultbridge.feature.bridge.domain.OriginPolicy
import dev.furqan.vaultbridge.feature.bridge.presentation.DEMO_PAGE_ORIGIN
import dev.furqan.vaultbridge.feature.tabs.data.CustomTabsLauncher
import dev.furqan.vaultbridge.feature.vault.data.KeystoreCipher
import dev.furqan.vaultbridge.feature.vault.data.PrefsSecretStore
import dev.furqan.vaultbridge.feature.vault.domain.VaultRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Manual dependency wiring. Small enough that Hilt would add more setup than it saves. */
class VaultBridgeApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

class AppContainer(app: Application) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val io = Dispatchers.IO
    val vault = VaultRepository(KeystoreCipher(), PrefsSecretStore(app))
    val originPolicy = OriginPolicy(setOf(DEMO_PAGE_ORIGIN))
    val tabsLauncher = CustomTabsLauncher(app)
    val usingFakeBilling = !BuildConfig.USE_PLAY_BILLING
    val billing: BillingRepository =
        if (usingFakeBilling) FakeBillingRepository() else PlayBillingRepository(app, appScope)
}
