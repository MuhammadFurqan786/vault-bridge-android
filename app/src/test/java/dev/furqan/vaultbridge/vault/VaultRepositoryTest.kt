package dev.furqan.vaultbridge.vault

import dev.furqan.vaultbridge.core.Failure
import dev.furqan.vaultbridge.core.Result
import dev.furqan.vaultbridge.feature.vault.domain.VaultRepository
import dev.furqan.vaultbridge.testing.FakeCipher
import dev.furqan.vaultbridge.testing.InMemoryStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultRepositoryTest {
    private val cipher = FakeCipher()
    private val store = InMemoryStore()
    private val repo = VaultRepository(cipher, store)

    @Test fun `save then reveal returns the original secret`() {
        assertEquals(Result.Ok(Unit), repo.save("demo-key", "s3cret value"))
        assertEquals(Result.Ok("s3cret value"), repo.reveal("demo-key"))
    }

    @Test fun `store only ever holds ciphertext`() {
        repo.save("k", "plaintext")
        assertFalse(String(store.data.getValue("k")).contains("plaintext"))
    }

    @Test fun `label is trimmed before saving`() {
        repo.save("  spaced  ", "x")
        assertEquals(Result.Ok(listOf("spaced")), repo.labels())
    }

    @Test fun `reveal of a missing label is NotFound`() {
        assertEquals(Result.Err(Failure.NotFound), repo.reveal("nope"))
    }

    @Test fun `tampered ciphertext is Corrupted, not a crash`() {
        repo.save("k", "v")
        store.data["k"] = byteArrayOf(0x00, 0x01, 0x02)
        assertEquals(Result.Err(Failure.Corrupted), repo.reveal("k"))
    }

    @Test fun `empty blob is Corrupted`() {
        store.data["k"] = ByteArray(0)
        assertEquals(Result.Err(Failure.Corrupted), repo.reveal("k"))
    }

    @Test fun `bad labels are rejected before touching the cipher`() {
        listOf("", "   ", "has space", "a/b", "x".repeat(41), "quote\"").forEach { label ->
            val r = repo.save(label, "v")
            assertTrue("$label should be rejected", r is Result.Err && r.failure is Failure.InvalidInput)
        }
        assertTrue(store.data.isEmpty())
    }

    @Test fun `blank secret is rejected`() {
        val r = repo.save("k", "   ")
        assertTrue(r is Result.Err && r.failure is Failure.InvalidInput)
    }

    @Test fun `cipher failure on save becomes a Storage failure`() {
        cipher.failEncrypt = true
        val r = repo.save("k", "v")
        assertTrue(r is Result.Err && r.failure is Failure.Storage)
        assertTrue(store.data.isEmpty())
    }

    @Test fun `store read failure becomes a Storage failure`() {
        repo.save("k", "v")
        store.failReads = true
        val r = repo.reveal("k")
        assertTrue(r is Result.Err && r.failure is Failure.Storage)
    }

    @Test fun `delete removes the entry and a second delete is NotFound`() {
        repo.save("k", "v")
        assertEquals(Result.Ok(Unit), repo.delete("k"))
        assertEquals(Result.Err(Failure.NotFound), repo.delete("k"))
    }

    @Test fun `labels come back sorted`() {
        repo.save("b", "1")
        repo.save("a", "2")
        assertEquals(Result.Ok(listOf("a", "b")), repo.labels())
    }
}
