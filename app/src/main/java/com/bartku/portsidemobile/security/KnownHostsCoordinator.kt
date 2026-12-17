package com.bartku.portsidemobile.security

import com.bartku.portsidemobile.data.db.KnownHostDao
import com.bartku.portsidemobile.data.db.KnownHostEntity
import com.bartku.portsidemobile.ssh.HostKeyChallenge
import com.bartku.portsidemobile.ssh.HostKeyPrompt
import com.bartku.portsidemobile.ssh.KnownHostKey
import com.bartku.portsidemobile.ssh.KnownHostsStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

class RoomKnownHostsStore(
    private val dao: KnownHostDao,
) : KnownHostsStore {
    override fun find(host: String, port: Int): KnownHostKey? = runBlocking {
        dao.get(host, port)?.toKey()
    }

    override fun save(key: KnownHostKey) {
        runBlocking {
            dao.upsert(
                KnownHostEntity(
                    host = key.host,
                    port = key.port,
                    algorithm = key.algorithm,
                    fingerprint = key.fingerprint,
                    publicKey = key.publicKey,
                    addedAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    override fun delete(host: String, port: Int) {
        runBlocking { dao.delete(host, port) }
    }

    override fun observeAll(): Flow<List<KnownHostKey>> =
        dao.observeAll().map { entries -> entries.map { it.toKey() } }

    private fun KnownHostEntity.toKey() = KnownHostKey(
        host = host,
        port = port,
        algorithm = algorithm,
        fingerprint = fingerprint,
        publicKey = publicKey,
    )
}

/**
 * Surfaces host-key confirmation requests to Compose and blocks the SSH
 * handshake thread until the user trusts or rejects the key.
 */
class HostKeyPromptCoordinator : HostKeyPrompt {
    private val mutex = Mutex()
    private val _pending = MutableStateFlow<HostKeyChallenge?>(null)
    val pending: StateFlow<HostKeyChallenge?> = _pending.asStateFlow()

    @Volatile
    private var deferred: CompletableDeferred<Boolean>? = null

    override fun confirm(challenge: HostKeyChallenge): Boolean = runBlocking {
        mutex.withLock {
            val decision = CompletableDeferred<Boolean>()
            synchronized(this@HostKeyPromptCoordinator) {
                deferred = decision
                _pending.value = challenge
            }
            try {
                withTimeoutOrNull(PROMPT_TIMEOUT_MS) { decision.await() } ?: false
            } finally {
                synchronized(this@HostKeyPromptCoordinator) {
                    if (deferred === decision) deferred = null
                    if (_pending.value == challenge) _pending.value = null
                }
            }
        }
    }

    fun respond(trust: Boolean) {
        synchronized(this) {
            val decision = deferred
            deferred = null
            _pending.value = null
            decision?.complete(trust)
        }
    }

    private companion object {
        const val PROMPT_TIMEOUT_MS = 120_000L
    }
}
