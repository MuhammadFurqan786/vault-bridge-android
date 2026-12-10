package dev.furqan.vaultbridge.feature.vault.domain

import dev.furqan.vaultbridge.core.Failure
import dev.furqan.vaultbridge.core.Result

class VaultRepository(
    private val cipher: SecretCipher,
    private val store: SecretStore,
) {
    fun save(label: String, secret: String): Result<Unit> {
        val cleanLabel = label.trim()
        if (!LABEL.matches(cleanLabel)) {
            return Result.Err(Failure.InvalidInput("Label must be 1 to 40 letters, digits, dots, dashes or underscores"))
        }
        if (secret.isBlank()) return Result.Err(Failure.InvalidInput("Secret is empty"))
        return guard {
            store.put(cleanLabel, cipher.encrypt(secret.toByteArray(Charsets.UTF_8)))
            Result.Ok(Unit)
        }
    }

    fun reveal(label: String): Result<String> {
        val blob = try {
            store.get(label)
        } catch (e: Exception) {
            return Result.Err(Failure.Storage(e.javaClass.simpleName))
        } ?: return Result.Err(Failure.NotFound)

        return try {
            Result.Ok(cipher.decrypt(blob).toString(Charsets.UTF_8))
        } catch (e: Exception) {
            // AEADBadTagException, KeyPermanentlyInvalidatedException, truncated blob... all mean the
            // same thing to the user: this entry cannot be read any more.
            Result.Err(Failure.Corrupted)
        }
    }

    fun labels(): Result<List<String>> = guard { Result.Ok(store.labels().sorted()) }

    fun delete(label: String): Result<Unit> = guard {
        if (store.remove(label)) Result.Ok(Unit) else Result.Err(Failure.NotFound)
    }

    private inline fun <T> guard(block: () -> Result<T>): Result<T> = try {
        block()
    } catch (e: Exception) {
        Result.Err(Failure.Storage(e.javaClass.simpleName))
    }

    private companion object {
        val LABEL = Regex("^[A-Za-z0-9._-]{1,40}$")
    }
}
