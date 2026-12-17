package com.bartku.portsidemobile.ssh

import java.io.Closeable
import java.io.InputStream
import net.schmizz.sshj.SSHClient
import net.schmizz.sshj.connection.channel.direct.Session
import net.schmizz.sshj.transport.verification.PromiscuousVerifier

sealed interface SshAuth {
    data class Password(val password: String) : SshAuth
    data class PrivateKey(val privateKey: String) : SshAuth
}

data class SshSessionOptions(
    val address: String,
    val port: Int,
    val username: String,
    val auth: SshAuth,
    val fallbackAddress: String? = null,
)

/**
 * Thin blocking wrapper around an authenticated SSHJ shell channel.
 * All methods except [inputStream] and [close] are intended to be called from an IO thread.
 */
class SshConnection(
    private val client: SSHClient,
    private val session: Session,
    private val shell: Session.Shell,
) : Closeable {
    val inputStream: InputStream get() = shell.inputStream
    val errorStream: InputStream get() = shell.errorStream

    fun write(data: ByteArray, offset: Int, count: Int) {
        val output = shell.outputStream
        output.write(data, offset, count)
        output.flush()
    }

    fun resize(columns: Int, rows: Int) {
        shell.changeWindowDimensions(columns, rows, 0, 0)
    }

    override fun close() {
        runCatching { shell.close() }
        runCatching { session.close() }
        runCatching { client.close() }
    }
}

object SshConnector {
    /**
     * Host-key verification is intentionally permissive in the Alpha terminal stage.
     * Known-hosts verification and first-use confirmation arrive in the RC security stage.
     */
    fun connect(
        options: SshSessionOptions,
        columns: Int,
        rows: Int,
        keepAliveSeconds: Int = 20,
    ): SshConnection {
        SshCrypto.initialize()
        check(SshCrypto.isReady()) {
            "SSH cryptography provider unavailable: ${SshCrypto.lastError ?: "unknown error"}"
        }
        val candidates = listOfNotNull(options.address, options.fallbackAddress?.takeIf { it.isNotBlank() })
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        require(candidates.isNotEmpty()) { "No SSH address configured" }

        var lastError: Exception? = null
        for (address in candidates) {
            val client = SSHClient()
            client.connectTimeout = 10_000
            client.addHostKeyVerifier(PromiscuousVerifier())
            try {
                client.connect(address, options.port)
                when (val auth = options.auth) {
                    is SshAuth.Password -> client.authPassword(options.username, auth.password)
                    is SshAuth.PrivateKey -> {
                        val key = client.loadKeys(auth.privateKey, null, null)
                        client.authPublickey(options.username, key)
                    }
                }
                val session = client.startSession()
                session.allocatePTY("xterm-256color", columns, rows, 0, 0, emptyMap())
                val shell = session.startShell()
                runCatching {
                    client.connection.keepAlive.keepAliveInterval = keepAliveSeconds * 1_000
                }
                return SshConnection(client, session, shell)
            } catch (error: Exception) {
                lastError = error
                runCatching { client.close() }
            }
        }
        throw lastError ?: IllegalStateException("Unable to connect")
    }
}
