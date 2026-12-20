package com.bartku.portsidemobile.ssh

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HostRouteResolverTest {
    @Test
    fun prefersPrimaryWhenBothAddressesAreReachable() = runBlocking {
        val probed = mutableListOf<String>()
        val resolver = HostRouteResolver(
            probe = HostRouteProbe { address, _, _ ->
                probed += address
                true
            },
        )

        val route = resolver.select("192.168.1.250", 22, "100.64.0.10", null)

        assertEquals(HostRoute.PRIMARY, route)
        assertTrue(probed.containsAll(listOf("192.168.1.250", "100.64.0.10")))
    }

    @Test
    fun selectsFallbackWhenPrimaryIsUnreachable() = runBlocking {
        val resolver = HostRouteResolver(
            probe = HostRouteProbe { address, _, _ -> address == "100.64.0.10" },
        )

        val route = resolver.select("192.168.1.250", 22, "100.64.0.10", 2222)

        assertEquals(HostRoute.FALLBACK, route)
    }

    @Test
    fun remembersRouteAndRechecksCachedEndpoint() = runBlocking {
        var now = 0L
        var primaryUp = true
        val probed = mutableListOf<String>()
        val resolver = HostRouteResolver(
            probe = HostRouteProbe { address, _, _ ->
                probed += address
                if (address == "192.168.1.250") primaryUp else true
            },
            nowMs = { now },
        )

        assertEquals(HostRoute.PRIMARY, resolver.select("192.168.1.250", 22, "100.64.0.10", null))
        probed.clear()

        now = 5_000L
        assertEquals(HostRoute.PRIMARY, resolver.select("192.168.1.250", 22, "100.64.0.10", null))
        assertEquals(listOf("192.168.1.250"), probed)

        probed.clear()
        primaryUp = false
        now = 6_000L
        assertEquals(HostRoute.FALLBACK, resolver.select("192.168.1.250", 22, "100.64.0.10", null))
        assertTrue(probed.contains("100.64.0.10"))
    }

    @Test
    fun doesNotProbeWhenOnlyPrimaryAddressExists() = runBlocking {
        var probes = 0
        val resolver = HostRouteResolver(
            probe = HostRouteProbe { _, _, _ ->
                probes++
                true
            },
        )

        assertEquals(HostRoute.PRIMARY, resolver.select("192.168.1.250", 22, null, null))
        assertEquals(0, probes)
    }

    @Test
    fun fallbackPortIsUsedForProbeAndOrderedEndpoints() {
        val options = SshSessionOptions(
            address = "192.168.1.250",
            fallbackAddress = "100.64.0.10",
            fallbackPort = 2222,
            preferredRoute = HostRoute.FALLBACK,
            port = 22,
            username = "bartku",
            auth = SshAuth.Password("secret"),
        )

        val endpoints = options.endpoints()

        assertEquals(
            listOf(SshEndpoint("100.64.0.10", 2222, HostRoute.FALLBACK), SshEndpoint("192.168.1.250", 22, HostRoute.PRIMARY)),
            endpoints,
        )
    }
}
