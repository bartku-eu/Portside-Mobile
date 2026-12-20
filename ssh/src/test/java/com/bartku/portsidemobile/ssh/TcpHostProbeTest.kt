package com.bartku.portsidemobile.ssh

import java.net.InetAddress
import java.net.ServerSocket
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TcpHostProbeTest {
    private val probe = TcpHostProbe()

    @Test
    fun reportsOnlineForOpenPort() = runBlocking {
        val server = ServerSocket(0, 10, InetAddress.getByName("127.0.0.1"))
        try {
            val result = probe.probe(
                ProbeTarget("127.0.0.1", null, server.localPort),
                timeoutMs = 1_500,
            )

            assertTrue(result.online)
            assertEquals("127.0.0.1", result.resolvedAddress)
            assertEquals(HostRoute.PRIMARY, result.resolvedRoute)
            assertTrue(result.latencyMs != null && result.latencyMs >= 0)
        } finally {
            server.close()
        }
    }

    @Test
    fun fallsBackToSecondAddressWhenPrimaryCannotResolve() = runBlocking {
        val server = ServerSocket(0, 10, InetAddress.getByName("127.0.0.1"))
        try {
            val result = probe.probe(
                ProbeTarget("invalid.invalid.invalid", "127.0.0.1", server.localPort),
                timeoutMs = 1_500,
            )

            assertTrue(result.online)
            assertEquals("127.0.0.1", result.resolvedAddress)
            assertEquals(HostRoute.FALLBACK, result.resolvedRoute)
        } finally {
            server.close()
        }
    }

    @Test
    fun usesFallbackPortForFallbackAddress() = runBlocking {
        val server = ServerSocket(0, 10, InetAddress.getByName("127.0.0.1"))
        val closedPort = unusedPort()
        try {
            val result = probe.probe(
                ProbeTarget(
                    address = "127.0.0.1",
                    fallbackAddress = "127.0.0.1",
                    port = closedPort,
                    fallbackPort = server.localPort,
                ),
                timeoutMs = 1_500,
            )

            assertTrue(result.online)
            assertEquals(HostRoute.FALLBACK, result.resolvedRoute)
            assertEquals(server.localPort, result.resolvedPort)
        } finally {
            server.close()
        }
    }

    @Test
    fun reportsOfflineWhenNoAddressAnswers() = runBlocking {
        val closedPort = unusedPort()
        val result = probe.probe(
            ProbeTarget("127.0.0.1", "127.0.0.1", closedPort),
            timeoutMs = 500,
        )

        assertFalse(result.online)
    }

    private fun unusedPort(): Int = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { it.localPort }
}
