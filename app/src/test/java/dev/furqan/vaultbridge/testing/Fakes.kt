package dev.furqan.vaultbridge.testing

import dev.furqan.vaultbridge.feature.vault.domain.SecretCipher
import dev.furqan.vaultbridge.feature.vault.domain.SecretStore
import javax.crypto.AEADBadTagException

/** Reversible, obviously-not-crypto cipher with a 1-byte "tag", so tests can simulate tampering. */
class FakeCipher : SecretCipher {
    var failEncrypt = false

    override fun encrypt(plain: ByteArray): ByteArray {
        if (failEncrypt) throw IllegalStateException("keystore unavailable")
        return byteArrayOf(TAG) + plain.map { (it.toInt() xor 0x5A).toByte() }
    }

    override fun decrypt(blob: ByteArray): ByteArray {
        if (blob.isEmpty() || blob[0] != TAG) throw AEADBadTagException("tag mismatch")
        return blob.drop(1).map { (it.toInt() xor 0x5A).toByte() }.toByteArray()
    }

    private companion object {
        const val TAG: Byte = 0x7F
    }
}

class InMemoryStore : SecretStore {
    val data = linkedMapOf<String, ByteArray>()
    var failReads = false

    override fun put(label: String, blob: ByteArray) {
        data[label] = blob
    }

    override fun get(label: String): ByteArray? {
        if (failReads) throw java.io.IOException("disk")
        return data[label]
    }

    override fun labels(): List<String> = data.keys.toList()

    override fun remove(label: String): Boolean = data.remove(label) != null
}
