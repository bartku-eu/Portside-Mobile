package com.bartku.portsidemobile.ssh

import java.net.InetSocketAddress
import java.net.Socket
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

data class ProbeTarget(
    val address: String,
    val fallbackAddress: String? = null,
    val port: Int = 22,
    val fallbackPort: Int? = null,
)

data class ProbeResult(
    val online: Boolean,
    val latencyMs: Long? = null,
    val resolvedAddress: String? = null,
    val resolvedRoute: HostRoute? = null,
    val resolvedPort: Int? = null,
)

interface NetworkProbe {
    suspend fun probe(target: ProbeTarget, timeoutMs: Int): ProbeResult
}

class TcpHostProbe(
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : NetworkProbe {
    override suspend fun probe(target: ProbeTarget, timeoutMs: Int): ProbeResult = withContext(ioDispatcher) {
        val endpoints = buildList {
            target.address.trim().takeIf { it.isNotEmpty() }?.let {
                add(SshEndpoint(it, target.port, HostRoute.PRIMARY))
            }
            target.fallbackAddress?.trim()?.takeIf { it.isNotEmpty() }?.let {
                add(SshEndpoint(it, target.fallbackPort ?: target.port, HostRoute.FALLBACK))
            }
        }.distinctBy { it.address to it.port }
        if (endpoints.isEmpty()) return@withContext ProbeResult(false)

        val results = coroutineScope {
            endpoints.map { endpoint ->
                async { probeEndpoint(endpoint, timeoutMs) }
            }.awaitAll()
        }
        results.firstOrNull { it?.resolvedRoute == HostRoute.PRIMARY }
            ?: results.firstOrNull { it != null }
            ?: ProbeResult(false)
    }

    private suspend fun probeEndpoint(endpoint: SshEndpoint, timeoutMs: Int): ProbeResult? =
        withContext(ioDispatcher) {
            val startedAt = System.nanoTime()
            try {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(endpoint.address, endpoint.port), timeoutMs)
                }
                val elapsedMs = ((System.nanoTime() - startedAt) / 1_000_000L).coerceAtLeast(0L)
                ProbeResult(
                    online = true,
                    latencyMs = elapsedMs,
                    resolvedAddress = endpoint.address,
                    resolvedRoute = endpoint.route,
                    resolvedPort = endpoint.port,
                )
            } catch (_: Exception) {
                null
            }
        }
}
