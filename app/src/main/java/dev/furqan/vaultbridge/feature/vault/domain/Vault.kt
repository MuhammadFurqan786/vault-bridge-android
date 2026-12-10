package dev.furqan.vaultbridge.feature.vault.domain

/** Encrypts and decrypts raw bytes. Implementations may throw; the repository converts that to a Failure. */
interface SecretCipher {
    fun encrypt(plain: ByteArray): ByteArray

    fun decrypt(blob: ByteArray): ByteArray
}

/** Stores opaque ciphertext by label. Never sees plaintext. */
interface SecretStore {
    fun put(label: String, blob: ByteArray)

    fun get(label: String): ByteArray?

    fun labels(): List<String>

    fun remove(label: String): Boolean
}
