package com.bartku.portsidemobile.ssh

import java.net.InetSocketAddress
import java.net.Socket
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ProbeTarget(
    val address: String,
    val fallbackAddress: String? = null,
    val port: Int = 22,
)

data class ProbeResult(
    val online: Boolean,
    val latencyMs: Long? = null,
    val resolvedAddress: String? = null,
)

interface NetworkProbe {
    suspend fun probe(target: ProbeTarget, timeoutMs: Int): ProbeResult
}

class TcpHostProbe(
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : NetworkProbe {
    override suspend fun probe(target: ProbeTarget, timeoutMs: Int): ProbeResult = withContext(ioDispatcher) {
        val candidates = buildList {
            add(target.address)
            target.fallbackAddress?.trim()?.takeIf { it.isNotEmpty() }?.let(::add)
        }.distinct()

        for (candidate in candidates) {
            val startedAt = System.nanoTime()
            try {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(candidate, target.port), timeoutMs)
                }
                val elapsedMs = ((System.nanoTime() - startedAt) / 1_000_000L).coerceAtLeast(0L)
                return@withContext ProbeResult(
                    online = true,
                    latencyMs = elapsedMs,
                    resolvedAddress = candidate,
                )
            } catch (_: Exception) {
                // A timeout, refused connection or DNS error means "try the next address".
            }
        }
        ProbeResult(online = false)
    }
}
