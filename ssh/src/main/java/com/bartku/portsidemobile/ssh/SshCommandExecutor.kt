package com.bartku.portsidemobile.ssh

import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.schmizz.sshj.SSHClient

data class SshCommandResult(
    val exitStatus: Int,
    val stdout: String,
    val stderr: String,
) {
    val isSuccess: Boolean get() = exitStatus == 0
}

interface RemoteCommandExecutor {
    suspend fun execute(
        options: SshSessionOptions,
        command: String,
        timeoutSeconds: Long = 20,
    ): SshCommandResult
}

class SshRemoteCommandExecutor(
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : RemoteCommandExecutor {
    override suspend fun execute(
        options: SshSessionOptions,
        command: String,
        timeoutSeconds: Long,
    ): SshCommandResult = withContext(ioDispatcher) {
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
            client.installHostKeyVerifier(options.hostKeyVerifier)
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
                val remoteCommand = session.exec(command)
                val stdout = StringBuilder()
                val stderr = StringBuilder()
                val outThread = Thread {
                    runCatching { stdout.append(remoteCommand.inputStream.bufferedReader().readText()) }
                }.apply { isDaemon = true }
                val errThread = Thread {
                    runCatching { stderr.append(remoteCommand.errorStream.bufferedReader().readText()) }
                }.apply { isDaemon = true }
                outThread.start()
                errThread.start()
                try {
                    remoteCommand.join(timeoutSeconds, TimeUnit.SECONDS)
                } catch (_: Exception) {
                    // Fall through and close the channel; the result will report failure.
                }
                outThread.join(1_000)
                errThread.join(1_000)
                val exitStatus = remoteCommand.exitStatus ?: -1
                val exitError = remoteCommand.exitErrorMessage
                runCatching { remoteCommand.close() }
                runCatching { session.close() }
                runCatching { client.close() }
                return@withContext SshCommandResult(
                    exitStatus = exitStatus,
                    stdout = stdout.toString(),
                    stderr = stderr.toString().ifBlank { exitError ?: "" },
                )
            } catch (error: Exception) {
                error.findHostKeyRejection()?.let { throw it }
                lastError = error
                runCatching { client.close() }
            }
        }
        throw lastError ?: IllegalStateException("SSH command failed")
    }
}
