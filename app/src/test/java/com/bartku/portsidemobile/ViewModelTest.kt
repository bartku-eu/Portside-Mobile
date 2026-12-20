package com.bartku.portsidemobile

import com.bartku.portsidemobile.data.model.AuthType
import com.bartku.portsidemobile.data.model.Host
import com.bartku.portsidemobile.data.model.HostInput
import com.bartku.portsidemobile.data.model.HostValidator
import com.bartku.portsidemobile.data.repository.HostRepository
import com.bartku.portsidemobile.data.repository.HostSaveResult
import com.bartku.portsidemobile.data.settings.AppLanguage
import com.bartku.portsidemobile.data.settings.AppSettings
import com.bartku.portsidemobile.data.settings.SettingsRepository
import com.bartku.portsidemobile.data.settings.ThemeMode
import com.bartku.portsidemobile.ssh.HostRoute
import com.bartku.portsidemobile.ssh.NetworkProbe
import com.bartku.portsidemobile.ssh.ProbeResult
import com.bartku.portsidemobile.ssh.ProbeTarget
import com.bartku.portsidemobile.ssh.WakeOnLanGateway
import com.bartku.portsidemobile.ui.dashboard.DashboardEvent
import com.bartku.portsidemobile.ui.dashboard.DashboardFilter
import com.bartku.portsidemobile.ui.dashboard.DashboardViewModel
import com.bartku.portsidemobile.ui.dashboard.HostState
import com.bartku.portsidemobile.ui.hosts.HostFormEvent
import com.bartku.portsidemobile.ui.hosts.HostFormViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val settings = FakeSettingsRepository()

    private fun host(
        id: Long,
        name: String = "Debian Mini PC",
        address: String = "192.168.1.20",
        wol: Boolean = true,
        mac: String? = "AA:BB:CC:DD:EE:FF",
    ) = Host(
        id = id,
        name = name,
        groupName = HostValidator.DEFAULT_GROUP,
        address = address,
        port = 22,
        username = "bartku",
        authType = AuthType.PASSWORD,
        secretId = "secret-$id",
        wolEnabled = wol,
        macAddress = mac,
        broadcastAddress = "192.168.1.255",
        wolPort = 9,
    )

    @Test
    fun probesHostsConcurrentlyAndPublishesOnlineAndOfflineStates() = runTest(mainDispatcherRule.dispatcher) {
        val repository = FakeHostRepository()
        repository.setHosts(
            listOf(
                host(1, name = "Online host", address = "10.0.0.1"),
                host(2, name = "Offline host", address = "10.0.0.2"),
            ),
        )
        val probe = FakeNetworkProbe { target ->
            if (target.address == "10.0.0.1") ProbeResult(true, 12, target.address) else ProbeResult(false)
        }
        val viewModel = DashboardViewModel(
            hostRepository = repository,
            settingsRepository = settings,
            networkProbe = probe,
            wakeOnLanGateway = FakeWakeOnLanGateway(),
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect { } }

        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(2, state.totalHostCount)
        assertEquals(HostState.ONLINE, state.hosts.first { it.host.id == 1L }.status.state)
        assertEquals(12L, state.hosts.first { it.host.id == 1L }.status.latencyMs)
        assertEquals(HostState.OFFLINE, state.hosts.first { it.host.id == 2L }.status.state)
    }

    @Test
    fun probeStoresResolvedRouteOnHostStatus() = runTest(mainDispatcherRule.dispatcher) {
        val repository = FakeHostRepository()
        repository.setHosts(listOf(host(1)))
        val viewModel = DashboardViewModel(
            hostRepository = repository,
            settingsRepository = settings,
            networkProbe = FakeNetworkProbe {
                ProbeResult(true, 9, "100.64.0.10", HostRoute.FALLBACK)
            },
            wakeOnLanGateway = FakeWakeOnLanGateway(),
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect { } }
        advanceUntilIdle()

        val status = viewModel.uiState.value.hosts.single().status
        assertEquals(HostState.ONLINE, status.state)
        assertEquals(HostRoute.FALLBACK, status.route)
    }

    @Test
    fun searchFiltersByHostNameOrAddress() = runTest(mainDispatcherRule.dispatcher) {
        val repository = FakeHostRepository()
        repository.setHosts(
            listOf(
                host(1, name = "Debian Mini PC", address = "192.168.1.20"),
                host(2, name = "Homeport", address = "100.64.0.10"),
            ),
        )
        val viewModel = DashboardViewModel(
            hostRepository = repository,
            settingsRepository = settings,
            networkProbe = FakeNetworkProbe { ProbeResult(false) },
            wakeOnLanGateway = FakeWakeOnLanGateway(),
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect { } }
        advanceUntilIdle()

        viewModel.onQueryChange("homeport")
        advanceUntilIdle()

        assertEquals(listOf("Homeport"), viewModel.uiState.value.hosts.map { it.host.name })
        viewModel.clearQuery()
        advanceUntilIdle()
        assertEquals(2, viewModel.uiState.value.hosts.size)
    }

    @Test
    fun filterLimitsVisibleHostsAndTogglesBackToAll() = runTest(mainDispatcherRule.dispatcher) {
        val repository = FakeHostRepository()
        repository.setHosts(
            listOf(
                host(1, name = "Online host", address = "10.0.0.1"),
                host(2, name = "Offline host", address = "10.0.0.2"),
                host(3, name = "Another offline", address = "10.0.0.3"),
            ),
        )
        val viewModel = DashboardViewModel(
            hostRepository = repository,
            settingsRepository = settings,
            networkProbe = FakeNetworkProbe { target ->
                if (target.address == "10.0.0.1") ProbeResult(true, 4, target.address) else ProbeResult(false)
            },
            wakeOnLanGateway = FakeWakeOnLanGateway(),
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect { } }
        advanceUntilIdle()

        viewModel.setFilter(DashboardFilter.ONLINE)
        advanceUntilIdle()
        assertEquals(listOf("Online host"), viewModel.uiState.value.hosts.map { it.host.name })
        assertEquals(DashboardFilter.ONLINE, viewModel.uiState.value.filter)
        assertEquals(3, viewModel.uiState.value.totalHostCount)

        viewModel.setFilter(DashboardFilter.OFFLINE)
        advanceUntilIdle()
        assertEquals(listOf("Another offline", "Offline host"), viewModel.uiState.value.hosts.map { it.host.name }.sorted())

        viewModel.setFilter(DashboardFilter.OFFLINE)
        advanceUntilIdle()
        assertEquals(DashboardFilter.ALL, viewModel.uiState.value.filter)
        assertEquals(3, viewModel.uiState.value.hosts.size)

        viewModel.setFilter(DashboardFilter.ONLINE)
        viewModel.onQueryChange("10.0.0.2")
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.hosts.isEmpty())
    }

    @Test
    fun wakeMarksHostOnlineAfterPollingSucceeds() = runTest(mainDispatcherRule.dispatcher) {
        val repository = FakeHostRepository()
        val target = host(1)
        repository.setHosts(listOf(target))
        var woken = false
        val sentEvents = mutableListOf<DashboardEvent>()
        val viewModel = DashboardViewModel(
            hostRepository = repository,
            settingsRepository = settings,
            networkProbe = FakeNetworkProbe { probeTarget ->
                if (woken) ProbeResult(true, 8, probeTarget.address) else ProbeResult(false)
            },
            wakeOnLanGateway = FakeWakeOnLanGateway { _, _, _ -> woken = true },
        )
        val eventJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.events.collect { sentEvents += it }
        }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect { } }
        advanceUntilIdle()
        assertEquals(HostState.OFFLINE, viewModel.uiState.value.hosts.single().status.state)

        viewModel.wake(target)
        runCurrent()
        assertEquals(HostState.WAKING, viewModel.uiState.value.hosts.single().status.state)

        advanceTimeBy(2_100)
        runCurrent()
        assertEquals(HostState.ONLINE, viewModel.uiState.value.hosts.single().status.state)
        assertTrue(sentEvents.any { it is DashboardEvent.WakeSent })
        assertTrue(sentEvents.any { it is DashboardEvent.WakeOnline })
        eventJob.cancel()
    }

    @Test
    fun wakeReturnsHostToOfflineAfterTimeout() = runTest(mainDispatcherRule.dispatcher) {
        val repository = FakeHostRepository()
        val target = host(1)
        repository.setHosts(listOf(target))
        val events = mutableListOf<DashboardEvent>()
        val viewModel = DashboardViewModel(
            hostRepository = repository,
            settingsRepository = settings,
            networkProbe = FakeNetworkProbe { ProbeResult(false) },
            wakeOnLanGateway = FakeWakeOnLanGateway(),
            wakePollIntervalMs = 10,
            wakeTimeoutMs = 50,
        )
        val eventJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.events.collect { events += it }
        }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect { } }
        advanceUntilIdle()

        viewModel.wake(target)
        runCurrent()
        assertEquals(HostState.WAKING, viewModel.uiState.value.hosts.single().status.state)

        advanceTimeBy(80)
        runCurrent()
        assertEquals(HostState.OFFLINE, viewModel.uiState.value.hosts.single().status.state)
        assertTrue(events.any { it is DashboardEvent.WakeTimeout })
        eventJob.cancel()
    }

    @Test
    fun failedWakeSendRestoresOfflineStateAndReportsFailure() = runTest(mainDispatcherRule.dispatcher) {
        val repository = FakeHostRepository()
        val target = host(1)
        repository.setHosts(listOf(target))
        val events = mutableListOf<DashboardEvent>()
        val viewModel = DashboardViewModel(
            hostRepository = repository,
            settingsRepository = settings,
            networkProbe = FakeNetworkProbe { ProbeResult(false) },
            wakeOnLanGateway = FakeWakeOnLanGateway { _, _, _ -> error("network unavailable") },
        )
        val eventJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.events.collect { events += it }
        }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect { } }
        advanceUntilIdle()

        viewModel.wake(target)
        advanceUntilIdle()

        assertEquals(HostState.OFFLINE, viewModel.uiState.value.hosts.single().status.state)
        val failure = events.filterIsInstance<DashboardEvent.WakeFailed>().single()
        assertEquals("network unavailable", failure.detail)
        eventJob.cancel()
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class HostFormViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun saveWithMissingFieldsPublishesValidationErrors() = runTest(mainDispatcherRule.dispatcher) {
        val repository = FakeHostRepository()
        val viewModel = HostFormViewModel(repository, hostId = 0L)

        viewModel.save()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.fieldErrors.isNotEmpty())
        assertTrue(state.fieldErrors.containsKey(com.bartku.portsidemobile.data.model.HostField.NAME))
        assertTrue(repository.currentHosts().isEmpty())
    }

    @Test
    fun validNewHostIsSaved() = runTest(mainDispatcherRule.dispatcher) {
        val repository = FakeHostRepository()
        val viewModel = HostFormViewModel(repository, hostId = 0L)
        val events = mutableListOf<HostFormEvent>()
        val eventJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.events.collect { events += it }
        }

        viewModel.onNameChange("Debian Mini PC")
        viewModel.onAddressChange("192.168.1.20")
        viewModel.onUsernameChange("bartku")
        viewModel.onSecretChange("Secret123!")
        viewModel.onWolEnabledChange(true)
        viewModel.onMacChange("aa:bb:cc:dd:ee:ff")
        viewModel.onBroadcastChange("192.168.1.255")
        viewModel.save()
        advanceUntilIdle()

        assertEquals(1, repository.currentHosts().size)
        assertEquals("Debian Mini PC", repository.currentHosts().single().name)
        assertEquals("AA:BB:CC:DD:EE:FF", repository.currentHosts().single().macAddress)
        assertEquals(listOf(HostFormEvent.Saved), events)
        eventJob.cancel()
    }

    @Test
    fun editingLoadsHostWithoutReadingSecretBackIntoTheForm() = runTest(mainDispatcherRule.dispatcher) {
        val repository = FakeHostRepository()
        repository.setHosts(
            listOf(
                Host(
                    id = 7L,
                    name = "Homeport",
                    groupName = "HOMELAB & LAN",
                    address = "192.168.1.40",
                    port = 22,
                    username = "pi",
                    authType = AuthType.PASSWORD,
                    secretId = "secret-7",
                ),
            ),
        )
        val viewModel = HostFormViewModel(repository, hostId = 7L)

        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.isEditing)
        assertEquals("Homeport", state.name)
        assertEquals("", state.secret)
        assertEquals("secret-7", state.existingSecretId)
        assertEquals(AuthType.PASSWORD, state.existingAuthType)
    }
}

private class FakeHostRepository : HostRepository {
    private val state = MutableStateFlow<List<Host>>(emptyList())

    fun setHosts(hosts: List<Host>) {
        state.value = hosts
    }

    fun currentHosts(): List<Host> = state.value

    override fun observeHosts(): Flow<List<Host>> = state

    override suspend fun getHost(id: Long): Host? = state.value.firstOrNull { it.id == id }

    override suspend fun saveHost(input: HostInput): HostSaveResult {
        val validation = HostValidator.validate(input)
        val host = validation.host ?: return HostSaveResult.Invalid(validation.errors)
        val saved = if (host.id == 0L) {
            host.copy(id = (state.value.maxOfOrNull { it.id } ?: 0L) + 1L)
        } else {
            host
        }
        state.update { hosts -> hosts.filterNot { it.id == saved.id } + saved }
        return HostSaveResult.Saved(saved)
    }

    override suspend fun deleteHost(host: Host) {
        state.update { hosts -> hosts.filterNot { it.id == host.id } }
    }
}

private class FakeSettingsRepository : SettingsRepository {
    private val state = MutableStateFlow(AppSettings())
    override val settings: Flow<AppSettings> = state

    override suspend fun setTheme(theme: ThemeMode) {
        state.update { it.copy(theme = theme) }
    }

    override suspend fun setLanguage(language: AppLanguage) {
        state.update { it.copy(language = language) }
    }

    override suspend fun setProbeTimeout(ms: Int) {
        state.update { it.copy(probeTimeoutMs = ms) }
    }

    override suspend fun setRefreshInterval(seconds: Int) {
        state.update { it.copy(refreshIntervalSeconds = seconds) }
    }

    override suspend fun setTerminalFontSize(sp: Int) {
        state.update { it.copy(terminalFontSizeSp = sp) }
    }

    override suspend fun setBiometricLockEnabled(enabled: Boolean) {
        state.update { it.copy(biometricLockEnabled = enabled) }
    }

    override suspend fun setDashboardFiltersVisible(visible: Boolean) {
        state.update { it.copy(dashboardFiltersVisible = visible) }
    }

    override suspend fun setFilesShowHidden(showHidden: Boolean) {
        state.update { it.copy(filesShowHidden = showHidden) }
    }
}

private class FakeNetworkProbe(
    private val handler: suspend (ProbeTarget) -> ProbeResult,
) : NetworkProbe {
    var calls: Int = 0
        private set

    override suspend fun probe(target: ProbeTarget, timeoutMs: Int): ProbeResult {
        calls++
        return handler(target)
    }
}

private class FakeWakeOnLanGateway(
    private val onSend: suspend (String, String, Int) -> Unit = { _, _, _ -> },
) : WakeOnLanGateway {
    override suspend fun send(macAddress: String, broadcastAddress: String, port: Int) {
        onSend(macAddress, broadcastAddress, port)
    }
}
