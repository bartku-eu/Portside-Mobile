package com.bartku.portsidemobile

import com.bartku.portsidemobile.data.model.AuthType
import com.bartku.portsidemobile.data.model.Host
import com.bartku.portsidemobile.data.model.HostInput
import com.bartku.portsidemobile.data.model.HostValidator
import com.bartku.portsidemobile.data.repository.HostRepository
import com.bartku.portsidemobile.data.repository.HostSaveResult
import com.bartku.portsidemobile.data.secrets.SecretStore
import com.bartku.portsidemobile.ssh.HostRoute
import com.bartku.portsidemobile.ssh.HostRouteProbe
import com.bartku.portsidemobile.ssh.HostRouteResolver
import com.bartku.portsidemobile.ssh.RemoteCommandExecutor
import com.bartku.portsidemobile.ssh.SshCommandResult
import com.bartku.portsidemobile.ssh.SshHostKeyVerifier
import com.bartku.portsidemobile.ssh.SshSessionOptions
import com.bartku.portsidemobile.ssh.WakeOnLanGateway
import com.bartku.portsidemobile.terminal.HostActionService
import com.bartku.portsidemobile.terminal.HostActionResult
import com.bartku.portsidemobile.terminal.PowerAction
import com.bartku.portsidemobile.terminal.resolveRelayCommand
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class HostActionServiceTest {
    private val relayHost = Host(
        id = 2L,
        name = "Homeport",
        groupName = HostValidator.DEFAULT_GROUP,
        address = "192.168.1.40",
        port = 22,
        username = "pi",
        authType = AuthType.PASSWORD,
        secretId = "secret-relay",
    )

    private val debian = Host(
        id = 1L,
        name = "Debian Mini PC",
        groupName = HostValidator.DEFAULT_GROUP,
        address = "192.168.1.250",
        port = 22,
        username = "bartku",
        authType = AuthType.PASSWORD,
        secretId = "secret-debian",
        wolEnabled = true,
        macAddress = "18:60:24:24:2D:87",
        broadcastAddress = "192.168.1.255",
        wolPort = 9,
        relayHostId = relayHost.id,
        relayCommand = "wakeonlan -i {broadcast} -p {port} {mac}",
    )

    private fun service(
        hosts: List<Host>,
        executor: RecordingCommandExecutor = RecordingCommandExecutor(),
        gateway: RecordingWakeOnLanGateway = RecordingWakeOnLanGateway(),
        routeResolver: HostRouteResolver = HostRouteResolver(
            probe = HostRouteProbe { _, _, _ -> true },
        ),
    ) = HostActionService(
        hostRepository = RelayTestHostRepository(hosts),
        secretStore = RelayTestSecretStore(
            mapOf(
                "secret-relay" to "relay-password",
                "secret-debian" to "debian-password",
            ),
        ),
        directWakeOnLan = gateway,
        commandExecutor = executor,
        hostKeyVerifier = SshHostKeyVerifier { _, _, _ -> true },
        routeResolver = routeResolver,
    )

    @Test
    fun relayWakeExpandsMacBroadcastAndPortPlaceholders() = runTest {
        val executor = RecordingCommandExecutor()
        val result = service(
            hosts = listOf(debian.copy(wolPort = 7), relayHost),
            executor = executor,
        ).wake(debian.copy(wolPort = 7))

        assertEquals(HostActionResult.Success, result)
        assertEquals(
            "wakeonlan -i 192.168.1.255 -p 7 18:60:24:24:2D:87",
            executor.lastCommand,
        )
    }

    @Test
    fun relayWakeKeepsLegacyMacOnlyCommandWorking() = runTest {
        val executor = RecordingCommandExecutor()
        val legacyHost = debian.copy(relayCommand = "wakeonlan {mac}")
        val result = service(
            hosts = listOf(legacyHost, relayHost),
            executor = executor,
        ).wake(legacyHost)

        assertEquals(HostActionResult.Success, result)
        assertEquals("wakeonlan 18:60:24:24:2D:87", executor.lastCommand)
    }

    @Test
    fun blankRelayCommandUsesUniversalDefaultTemplate() = runTest {
        val executor = RecordingCommandExecutor()
        val blankCommandHost = debian.copy(relayCommand = " ")
        val result = service(
            hosts = listOf(blankCommandHost, relayHost),
            executor = executor,
        ).wake(blankCommandHost)

        assertEquals(HostActionResult.Success, result)
        assertEquals(
            "wakeonlan -i 192.168.1.255 -p 9 18:60:24:24:2D:87",
            executor.lastCommand,
        )
    }

    @Test
    fun relayCommandFallsBackToDefaultBroadcastAndPortWhenInvalid() {
        val resolved = resolveRelayCommand(
            template = "send {mac} {broadcast}:{port}",
            mac = "AA:BB:CC:DD:EE:FF",
            broadcastAddress = " ",
            wolPort = 0,
        )

        assertEquals("send AA:BB:CC:DD:EE:FF 255.255.255.255:9", resolved)
    }

    @Test
    fun directWakeDoesNotInvokeRelayWhenNoRelayHostSelected() = runTest {
        val executor = RecordingCommandExecutor()
        val gateway = RecordingWakeOnLanGateway()
        val directHost = debian.copy(relayHostId = null)
        val result = service(
            hosts = listOf(directHost, relayHost),
            executor = executor,
            gateway = gateway,
        ).wake(directHost)

        assertEquals(HostActionResult.Success, result)
        assertEquals(null, executor.lastCommand)
        assertEquals(
            listOf(Triple("18:60:24:24:2D:87", "192.168.1.255", 9)),
            gateway.calls,
        )
    }

    @Test
    fun relayCommandFailureReturnsRemoteError() = runTest {
        val executor = RecordingCommandExecutor(
            result = SshCommandResult(127, "", "wakeonlan: command not found"),
        )
        val result = service(
            hosts = listOf(debian, relayHost),
            executor = executor,
        ).wake(debian)

        assertEquals(
            HostActionResult.Failure("wakeonlan: command not found"),
            result,
        )
    }

    @Test
    fun powerActionUsesResolvedFallbackRouteAndFallbackPort() = runTest {
        val executor = RecordingCommandExecutor()
        val routedHost = debian.copy(
            fallbackAddress = "100.64.0.10",
            fallbackPort = 2222,
        )
        val resolver = HostRouteResolver(
            probe = HostRouteProbe { address, port, _ ->
                address == "100.64.0.10" && port == 2222
            },
        )
        val result = service(
            hosts = listOf(routedHost, relayHost),
            executor = executor,
            routeResolver = resolver,
        ).power(routedHost, PowerAction.POWEROFF)

        assertEquals(HostActionResult.Success, result)
        assertEquals(HostRoute.FALLBACK, executor.lastOptions?.preferredRoute)
        assertEquals(2222, executor.lastOptions?.fallbackPort)
    }
}

private class RelayTestHostRepository(private val hosts: List<Host>) : HostRepository {
    override fun observeHosts(): Flow<List<Host>> = flowOf(hosts)

    override suspend fun getHost(id: Long): Host? = hosts.firstOrNull { it.id == id }

    override suspend fun saveHost(input: HostInput): HostSaveResult =
        HostSaveResult.Invalid(emptyMap())

    override suspend fun deleteHost(host: Host) = Unit
}

private class RelayTestSecretStore(private val values: Map<String, String>) : SecretStore {
    override fun put(id: String, value: String) = Unit

    override fun get(id: String): String? = values[id]

    override fun delete(id: String) = Unit
}

private class RecordingCommandExecutor(
    private val result: SshCommandResult = SshCommandResult(0, "", ""),
) : RemoteCommandExecutor {
    var lastCommand: String? = null
        private set
    var lastOptions: SshSessionOptions? = null
        private set

    override suspend fun execute(
        options: SshSessionOptions,
        command: String,
        timeoutSeconds: Long,
    ): SshCommandResult {
        lastCommand = command
        lastOptions = options
        return result
    }
}

private class RecordingWakeOnLanGateway : WakeOnLanGateway {
    val calls = mutableListOf<Triple<String, String, Int>>()

    override suspend fun send(macAddress: String, broadcastAddress: String, port: Int) {
        calls += Triple(macAddress, broadcastAddress, port)
    }
}
