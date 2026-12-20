package com.bartku.portsidemobile.ssh

import java.io.Closeable
import java.io.File
import net.schmizz.sshj.SSHClient
import net.schmizz.sshj.sftp.SFTPClient

data class RemoteFileEntry(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val size: Long,
    val modifiedEpochSeconds: Long,
    val permissions: String? = null,
)

object UnixPermissions {
    fun format(mode: Int): String {
        val bits = mode and 0x1FF
        val chars = charArrayOf('r', 'w', 'x', 'r', 'w', 'x', 'r', 'w', 'x')
        val masks = intArrayOf(0x100, 0x80, 0x40, 0x20, 0x10, 0x08, 0x04, 0x02, 0x01)
        return buildString(9) {
            masks.forEachIndexed { index, mask ->
                append(if (bits and mask != 0) chars[index] else '-')
            }
        }
    }
}

/**
 * Minimal SFTP session used by the Beta file manager. Each instance owns one
 * authenticated SSH connection and must be closed when the files tab is left.
 */
class SftpSession private constructor(
    private val client: SSHClient,
    private val sftp: SFTPClient,
) : Closeable {
    fun canonicalHome(): String = sftp.canonicalize(".")

    fun list(path: String): List<RemoteFileEntry> =
        sftp.ls(path).map { info ->
            val fullPath = if (path == "/") "/${info.name}" else "$path/${info.name}"
            val attrs = info.attributes
            RemoteFileEntry(
                name = info.name,
                path = fullPath,
                isDirectory = info.isDirectory,
                size = attrs.size,
                modifiedEpochSeconds = attrs.mtime,
                permissions = UnixPermissions.format(attrs.mode.mask),
            )
        }.filter { it.name != "." && it.name != ".." }
            .sortedWith(compareBy<RemoteFileEntry> { !it.isDirectory }.thenBy { it.name.lowercase() })

    fun download(remotePath: String, localFile: File) {
        sftp.get(remotePath, localFile.absolutePath)
    }

    fun upload(localFile: File, remotePath: String) {
        sftp.put(localFile.absolutePath, remotePath)
    }

    fun createDirectory(remotePath: String) {
        sftp.mkdir(remotePath)
    }

    fun rename(oldPath: String, newPath: String) {
        sftp.rename(oldPath, newPath)
    }

    fun delete(remotePath: String, isDirectory: Boolean) {
        if (isDirectory) sftp.rmdir(remotePath) else sftp.rm(remotePath)
    }

    override fun close() {
        runCatching { sftp.close() }
        runCatching { client.close() }
    }

    companion object {
        fun connect(options: SshSessionOptions): SftpSession {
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
                    return SftpSession(client, client.newSFTPClient())
                } catch (error: Exception) {
                    error.findHostKeyRejection()?.let { throw it }
                    lastError = error
                    runCatching { client.close() }
                }
            }
            throw lastError ?: IllegalStateException("Unable to open SFTP session")
        }
    }
}
