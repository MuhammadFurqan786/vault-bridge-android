package dev.furqan.vaultbridge.feature.tabs.data

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsClient
import androidx.browser.customtabs.CustomTabsIntent
import dev.furqan.vaultbridge.core.Failure
import dev.furqan.vaultbridge.core.Result

class CustomTabsLauncher(private val context: Context) {

    /** Package of a browser that supports Custom Tabs, preferring Chrome. Null if none is installed. */
    fun customTabsPackage(): String? = CustomTabsClient.getPackageName(context, listOf("com.android.chrome"), false)

    /**
     * Opens [url] in a Custom Tab. Falls back to a plain browser intent when no browser supports
     * Custom Tabs (some de-Googled devices), and to a Failure when there is no browser at all.
     */
    fun open(activityContext: Context, url: String): Result<Unit> {
        val uri = url.toUri()
        val pkg = customTabsPackage()
        return try {
            if (pkg != null) {
                val intent = CustomTabsIntent.Builder()
                    .setShowTitle(true)
                    .setShareState(CustomTabsIntent.SHARE_STATE_OFF)
                    .setDefaultColorSchemeParams(CustomTabColorSchemeParams.Builder().setToolbarColor(0xFF1F3A5F.toInt()).build())
                    .build()
                intent.intent.setPackage(pkg)
                intent.launchUrl(activityContext, uri)
            } else {
                activityContext.startActivity(Intent(Intent.ACTION_VIEW, uri))
            }
            Result.Ok(Unit)
        } catch (e: ActivityNotFoundException) {
            Result.Err(Failure.NoBrowser)
        }
    }
}
