package com.bartku.portsidemobile.ssh

import java.security.KeyPair
import java.security.KeyPairGenerator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class KnownHostsVerifierTest {
    private class MemoryStore : KnownHostsStore {
        val entries = linkedMapOf<String, KnownHostKey>()

        override fun find(host: String, port: Int): KnownHostKey? = entries["$host:$port"]

        override fun save(key: KnownHostKey) {
            entries["${key.host}:${key.port}"] = key
        }

        override fun delete(host: String, port: Int) {
            entries.remove("$host:$port")
        }

        override fun observeAll(): Flow<List<KnownHostKey>> = flowOf(entries.values.toList())
    }

    private fun rsaKeyPair(): KeyPair =
        KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()

    @Test
    fun unknownHostPromptsAndIsStoredAfterAcceptance() {
        val key = rsaKeyPair().public
        val store = MemoryStore()
        var prompts = 0
        val verifier = KnownHostsVerifier(store) { challenge ->
            prompts++
            assertEquals("example.com", challenge.host)
            assertEquals(22, challenge.port)
            assertTrue(!challenge.isChanged)
            true
        }

        assertTrue(verifier.verify("example.com", 22, key))
        assertEquals(1, prompts)
        val stored = store.find("example.com", 22)
        assertNotNull(stored)
        assertTrue(stored!!.fingerprint.startsWith("SHA256:"))
        assertEquals("ssh-rsa", stored.algorithm)

        assertTrue(verifier.verify("example.com", 22, key))
        assertEquals(1, prompts)
    }

    @Test
    fun rejectingUnknownHostThrowsAndDoesNotStoreIt() {
        val key = rsaKeyPair().public
        val store = MemoryStore()
        val verifier = KnownHostsVerifier(store) { false }

        try {
            verifier.verify("example.com", 22, key)
            fail("Expected HostKeyRejectedException")
        } catch (error: HostKeyRejectedException) {
            assertTrue(!error.changed)
        }
        assertEquals(null, store.find("example.com", 22))
    }

    @Test
    fun changedHostKeyIsReportedWithPreviousKey() {
        val oldKey = rsaKeyPair().public
        val newKey = rsaKeyPair().public
        val store = MemoryStore()
        val oldKnown = KnownHostKeys.fromPublicKey("example.com", 22, oldKey)
        store.save(oldKnown)

        var challenge: HostKeyChallenge? = null
        val verifier = KnownHostsVerifier(store) {
            challenge = it
            false
        }

        try {
            verifier.verify("example.com", 22, newKey)
            fail("Expected HostKeyRejectedException")
        } catch (error: HostKeyRejectedException) {
            assertTrue(error.changed)
        }
        val seen = challenge
        assertNotNull(seen)
        assertTrue(seen!!.isChanged)
        assertEquals(oldKnown.fingerprint, seen.existing?.fingerprint)
        assertTrue(seen.key.fingerprint != oldKnown.fingerprint)
        assertEquals(oldKnown.fingerprint, store.find("example.com", 22)?.fingerprint)
    }
}
