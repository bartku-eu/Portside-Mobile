package com.bartku.portsidemobile.ssh

import java.security.MessageDigest
import java.security.PublicKey
import java.util.Base64
import kotlinx.coroutines.flow.Flow
import net.schmizz.sshj.SSHClient
import net.schmizz.sshj.common.Buffer
import net.schmizz.sshj.common.KeyType
import net.schmizz.sshj.transport.verification.HostKeyVerifier

data class KnownHostKey(
    val host: String,
    val port: Int,
    val algorithm: String,
    val fingerprint: String,
    val publicKey: String,
)

data class HostKeyChallenge(
    val host: String,
    val port: Int,
    val key: KnownHostKey,
    val existing: KnownHostKey?,
) {
    val isChanged: Boolean get() = existing != null
}

interface KnownHostsStore {
    fun find(host: String, port: Int): KnownHostKey?
    fun save(key: KnownHostKey)
    fun delete(host: String, port: Int)
    fun observeAll(): Flow<List<KnownHostKey>>
}

fun interface HostKeyPrompt {
    fun confirm(challenge: HostKeyChallenge): Boolean
}

fun interface SshHostKeyVerifier {
    fun verify(host: String, port: Int, key: PublicKey): Boolean
}

class HostKeyRejectedException(
    val host: String,
    val port: Int,
    val fingerprint: String,
    val changed: Boolean,
) : Exception(
    if (changed) {
        "Host key for $host:$port changed ($fingerprint). Connection rejected."
    } else {
        "Host key for $host:$port is not trusted ($fingerprint)."
    },
)

object KnownHostKeys {
    fun fingerprint(blob: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(blob)
        return "SHA256:" + Base64.getEncoder().withoutPadding().encodeToString(digest)
    }

    fun fromPublicKey(host: String, port: Int, key: PublicKey): KnownHostKey {
        val keyType = KeyType.fromKey(key)
        val buffer = Buffer.PlainBuffer()
        keyType.putPubKeyIntoBuffer(key, buffer)
        val blob = buffer.compactData
        return KnownHostKey(
            host = host,
            port = port,
            algorithm = keyType.toString(),
            fingerprint = fingerprint(blob),
            publicKey = Base64.getEncoder().encodeToString(blob),
        )
    }
}

class KnownHostsVerifier(
    private val store: KnownHostsStore,
    private val prompt: HostKeyPrompt,
) : SshHostKeyVerifier {
    override fun verify(host: String, port: Int, key: PublicKey): Boolean {
        val current = KnownHostKeys.fromPublicKey(host, port, key)
        val existing = store.find(host, port)
        if (existing != null && existing.publicKey == current.publicKey) {
            return true
        }
        val accepted = prompt.confirm(
            HostKeyChallenge(
                host = host,
                port = port,
                key = current,
                existing = existing,
            ),
        )
        if (!accepted) {
            throw HostKeyRejectedException(
                host = host,
                port = port,
                fingerprint = current.fingerprint,
                changed = existing != null,
            )
        }
        store.save(current)
        return true
    }
}

internal fun SSHClient.installHostKeyVerifier(verifier: SshHostKeyVerifier?) {
    val required = requireNotNull(verifier) { "Host key verifier is not configured" }
    addHostKeyVerifier(
        object : HostKeyVerifier {
            override fun verify(hostname: String, port: Int, key: PublicKey): Boolean =
                required.verify(hostname, port, key)

            override fun findExistingAlgorithms(hostname: String, port: Int): List<String> = emptyList()
        },
    )
}

internal fun Throwable.findHostKeyRejection(): HostKeyRejectedException? =
    generateSequence(this) { it.cause }
        .filterIsInstance<HostKeyRejectedException>()
        .firstOrNull()
