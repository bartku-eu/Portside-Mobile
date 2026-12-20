package com.bartku.portsidemobile.ssh

import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

enum class HostRoute {
    PRIMARY,
    FALLBACK,
}

data class SshEndpoint(
    val address: String,
    val port: Int,
    val route: HostRoute,
)

fun SshSessionOptions.endpoints(): List<SshEndpoint> {
    val primary = SshEndpoint(address.trim(), port, HostRoute.PRIMARY)
    val fallbackAddress = fallbackAddress?.trim()?.takeIf { it.isNotEmpty() }
    val fallback = fallbackAddress?.let {
        SshEndpoint(it, fallbackPort ?: port, HostRoute.FALLBACK)
    }
    val ordered = if (preferredRoute == HostRoute.FALLBACK && fallback != null) {
        listOf(fallback, primary)
    } else {
        listOfNotNull(primary, fallback)
    }
    return ordered
        .filter { it.address.isNotEmpty() }
        .distinctBy { it.address to it.port }
}

fun interface HostRouteProbe {
    suspend fun isReachable(address: String, port: Int, timeoutMs: Int): Boolean
}

class TcpRouteProbe(
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : HostRouteProbe {
    override suspend fun isReachable(address: String, port: Int, timeoutMs: Int): Boolean =
        withContext(ioDispatcher) {
            try {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(address, port), timeoutMs)
                }
                true
            } catch (_: Exception) {
                false
            }
        }
}

class HostRouteResolver(
    private val probe: HostRouteProbe = TcpRouteProbe(),
    private val probeTimeoutMs: Int = 400,
    private val cacheTtlMs: Long = 60_000L,
    private val nowMs: () -> Long = { System.currentTimeMillis() },
) {
    private data class CacheEntry(
        val route: HostRoute,
        val timestamp: Long,
    )

    private val cache = ConcurrentHashMap<String, CacheEntry>()

    private fun signature(
        primaryAddress: String,
        primaryPort: Int,
        fallbackAddress: String?,
        fallbackPort: Int?,
    ): String = "${primaryAddress.trim()}:$primaryPort|${fallbackAddress?.trim()}:${fallbackPort ?: primaryPort}"

    suspend fun select(
        primaryAddress: String,
        primaryPort: Int,
        fallbackAddress: String?,
        fallbackPort: Int?,
    ): HostRoute {
        val fallback = fallbackAddress?.trim()?.takeIf { it.isNotEmpty() }
            ?: return HostRoute.PRIMARY
        val primary = primaryAddress.trim()
        if (primary.isEmpty()) return HostRoute.FALLBACK
        val fallbackEffectivePort = fallbackPort ?: primaryPort
        val key = signature(primary, primaryPort, fallback, fallbackPort)

        val cached = cache[key]
        if (cached != null && nowMs() - cached.timestamp <= cacheTtlMs) {
            val cachedAddress = if (cached.route == HostRoute.PRIMARY) primary else fallback
            val cachedPort = if (cached.route == HostRoute.PRIMARY) primaryPort else fallbackEffectivePort
            if (probe.isReachable(cachedAddress, cachedPort, probeTimeoutMs)) {
                return cached.route
            }
            cache.remove(key)
        }

        val (primaryUp, fallbackUp) = coroutineScope {
            val primaryProbe = async { probe.isReachable(primary, primaryPort, probeTimeoutMs) }
            val fallbackProbe = async { probe.isReachable(fallback, fallbackEffectivePort, probeTimeoutMs) }
            primaryProbe.await() to fallbackProbe.await()
        }
        val selected = when {
            primaryUp -> HostRoute.PRIMARY
            fallbackUp -> HostRoute.FALLBACK
            else -> return HostRoute.PRIMARY
        }
        cache[key] = CacheEntry(selected, nowMs())
        return selected
    }

    fun invalidate(
        primaryAddress: String,
        primaryPort: Int,
        fallbackAddress: String?,
        fallbackPort: Int?,
    ) {
        cache.remove(signature(primaryAddress, primaryPort, fallbackAddress, fallbackPort))
    }

    fun clear() {
        cache.clear()
    }
}
