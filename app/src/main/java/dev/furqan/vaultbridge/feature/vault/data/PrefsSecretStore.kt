package dev.furqan.vaultbridge.feature.vault.data

import android.content.Context
import androidx.core.content.edit
import dev.furqan.vaultbridge.feature.vault.domain.SecretStore
import java.util.Base64

/** Ciphertext only, Base64 in a private SharedPreferences file that is excluded from backup. */
class PrefsSecretStore(context: Context) : SecretStore {
    private val prefs = context.getSharedPreferences("vault_store", Context.MODE_PRIVATE)

    override fun put(label: String, blob: ByteArray) {
        prefs.edit(commit = true) { putString(label, Base64.getEncoder().encodeToString(blob)) }
    }

    override fun get(label: String): ByteArray? = prefs.getString(label, null)?.let { Base64.getDecoder().decode(it) }

    override fun labels(): List<String> = prefs.all.keys.toList()

    override fun remove(label: String): Boolean {
        if (!prefs.contains(label)) return false
        prefs.edit(commit = true) { remove(label) }
        return true
    }
}
