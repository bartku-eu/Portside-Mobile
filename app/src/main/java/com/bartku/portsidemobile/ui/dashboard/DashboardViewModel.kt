package com.bartku.portsidemobile.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.bartku.portsidemobile.data.model.Host
import com.bartku.portsidemobile.data.repository.HostRepository
import com.bartku.portsidemobile.data.settings.SettingsRepository
import com.bartku.portsidemobile.ssh.HostRoute
import com.bartku.portsidemobile.ssh.NetworkProbe
import com.bartku.portsidemobile.ssh.ProbeResult
import com.bartku.portsidemobile.ssh.ProbeTarget
import com.bartku.portsidemobile.ssh.WakeOnLanGateway
import com.bartku.portsidemobile.terminal.HostActionService
import com.bartku.portsidemobile.terminal.HostActionResult
import com.bartku.portsidemobile.terminal.PowerAction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class HostState {
    CHECKING,
    ONLINE,
    OFFLINE,
    WAKING,
}

enum class DashboardFilter {
    ALL,
    ONLINE,
    OFFLINE,
}

data class HostStatus(
    val state: HostState,
    val latencyMs: Long? = null,
    val route: HostRoute? = null,
)

data class HostCardUi(
    val host: Host,
    val status: HostStatus,
)

data class DashboardUiState(
    val isLoading: Boolean = true,
    val hosts: List<HostCardUi> = emptyList(),
    val totalHostCount: Int = 0,
    val onlineCount: Int = 0,
    val offlineCount: Int = 0,
    val wakingCount: Int = 0,
    val query: String = "",
    val filter: DashboardFilter = DashboardFilter.ALL,
    val isManualRefreshing: Boolean = false,
    val refreshIntervalSeconds: Int = 30,
)

sealed interface DashboardEvent {
    data class WakeSent(val hostName: String) : DashboardEvent
    data class WakeFailed(val hostName: String, val detail: String? = null) : DashboardEvent
    data class WakeTimeout(val hostName: String) : DashboardEvent
    data class WakeOnline(val hostName: String) : DashboardEvent
    data class HostDeleted(val hostName: String) : DashboardEvent
    data class HostDeleteFailed(val hostName: String) : DashboardEvent
    data class PowerFinished(
        val hostName: String,
        val action: PowerAction,
        val success: Boolean,
        val message: String?,
    ) : DashboardEvent
}

class DashboardViewModel(
    private val hostRepository: HostRepository,
    private val settingsRepository: SettingsRepository,
    private val networkProbe: NetworkProbe,
    private val wakeOnLanGateway: WakeOnLanGateway,
    private val hostActionService: HostActionService? = null,
    private val wakePollIntervalMs: Long = 2_000L,
    private val wakeTimeoutMs: Long = 60_000L,
) : ViewModel() {
    private val hostList = MutableStateFlow<List<Host>>(emptyList())
    private val statuses = MutableStateFlow<Map<Long, HostStatus>>(emptyMap())
    private val query = MutableStateFlow("")
    private val filter = MutableStateFlow(DashboardFilter.ALL)
    private val isLoading = MutableStateFlow(true)
    private val manualRefreshing = MutableStateFlow(false)

    private val _events = MutableSharedFlow<DashboardEvent>(extraBufferCapacity = 16)
    val events = _events.asSharedFlow()

    private var refreshJob: Job? = null
    private var pendingRefresh = false
    private val wakeJobs = mutableMapOf<Long, Job>()

    private val hostCards = combine(hostList, statuses) { hosts, currentStatuses ->
        hosts.map { host ->
            HostCardUi(host, currentStatuses[host.id] ?: HostStatus(HostState.CHECKING))
        }
    }

    private data class FilteredCardsState(
        val cards: List<HostCardUi>,
        val visible: List<HostCardUi>,
        val query: String,
        val filter: DashboardFilter,
        val loading: Boolean,
        val manualRefreshing: Boolean,
    )

    private val filteredCards = combine(
        hostCards,
        query,
        filter,
        isLoading,
        manualRefreshing,
    ) { cards, searchQuery, activeFilter, loading, manual ->
        val trimmedQuery = searchQuery.trim()
        val visible = cards.filter { card ->
            val matchesQuery = trimmedQuery.isEmpty() || card.host.matches(trimmedQuery)
            val matchesFilter = when (activeFilter) {
                DashboardFilter.ALL -> true
                DashboardFilter.ONLINE -> card.status.state == HostState.ONLINE
                DashboardFilter.OFFLINE -> card.status.state == HostState.OFFLINE
            }
            matchesQuery && matchesFilter
        }
        FilteredCardsState(
            cards = cards,
            visible = visible,
            query = searchQuery,
            filter = activeFilter,
            loading = loading,
            manualRefreshing = manual,
        )
    }

    val uiState: StateFlow<DashboardUiState> = combine(
        filteredCards,
        settingsRepository.settings,
    ) { state, settings ->
        DashboardUiState(
            isLoading = state.loading,
            hosts = state.visible,
            totalHostCount = state.cards.size,
            onlineCount = state.cards.count { it.status.state == HostState.ONLINE },
            offlineCount = state.cards.count { it.status.state == HostState.OFFLINE },
            wakingCount = state.cards.count { it.status.state == HostState.WAKING },
            query = state.query,
            filter = state.filter,
            isManualRefreshing = state.manualRefreshing,
            refreshIntervalSeconds = settings.refreshIntervalSeconds,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DashboardUiState(),
    )

    init {
        viewModelScope.launch {
            hostRepository.observeHosts().collect { hosts ->
                hostList.value = hosts
                val validIds = hosts.map { it.id }.toSet()
                statuses.update { current ->
                    val retained = current.filterKeys { it in validIds }
                    retained + hosts
                        .filter { it.id !in retained }
                        .associate { it.id to HostStatus(HostState.CHECKING) }
                }
                isLoading.value = false
                if (hosts.isNotEmpty()) refresh()
            }
        }
    }

    fun onQueryChange(value: String) {
        query.value = value
    }

    fun clearQuery() {
        query.value = ""
    }

    fun setFilter(newFilter: DashboardFilter) {
        filter.update { current ->
            if (newFilter != DashboardFilter.ALL && current == newFilter) {
                DashboardFilter.ALL
            } else {
                newFilter
            }
        }
    }

    fun refresh(manual: Boolean = false) {
        if (manual) manualRefreshing.value = true
        if (refreshJob?.isActive == true) {
            pendingRefresh = true
            return
        }
        refreshJob = viewModelScope.launch {
            try {
                do {
                    pendingRefresh = false
                    runRefresh()
                } while (pendingRefresh)
            } finally {
                manualRefreshing.value = false
            }
        }
    }

    private suspend fun runRefresh() {
        val timeoutMs = settingsRepository.settings.first().probeTimeoutMs
        val currentHosts = hostList.value
        if (currentHosts.isEmpty()) return
        val wakingIds = statuses.value.filterValues { it.state == HostState.WAKING }.keys
        val targets = currentHosts.filter { it.id !in wakingIds }
        if (targets.isEmpty()) return

        statuses.update { current ->
            current + targets.filter { it.id !in current }.associate { it.id to HostStatus(HostState.CHECKING) }
        }

        val results: List<Pair<Long, ProbeResult>> = coroutineScope {
            targets.map { host ->
                async { host.id to probe(host, timeoutMs) }
            }.awaitAll()
        }

        statuses.update { current ->
            current.toMutableMap().apply {
                results.forEach { (hostId, result) ->
                    if (this[hostId]?.state != HostState.WAKING) {
                        this[hostId] = HostStatus(
                            state = if (result.online) HostState.ONLINE else HostState.OFFLINE,
                            latencyMs = result.latencyMs,
                            route = result.resolvedRoute,
                        )
                    }
                }
            }
        }
    }

    fun wake(host: Host) {
        if (!host.wolEnabled) return
        if (statuses.value[host.id]?.state == HostState.WAKING) return
        if (wakeJobs[host.id]?.isActive == true) return

        setStatus(host.id, HostStatus(HostState.WAKING))
        wakeJobs[host.id] = viewModelScope.launch {
            try {
                val mac = host.macAddress
                if (mac.isNullOrBlank()) {
                    setStatus(host.id, HostStatus(HostState.OFFLINE))
                    _events.emit(DashboardEvent.WakeFailed(host.name))
                    return@launch
                }
                val wakeError = if (hostActionService != null) {
                    when (val result = hostActionService.wake(host)) {
                        HostActionResult.Success -> null
                        is HostActionResult.Failure -> result.message
                    }
                } else {
                    try {
                        wakeOnLanGateway.send(mac, host.broadcastAddress, host.wolPort)
                        null
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        error.message ?: "WoL failed"
                    }
                }
                if (wakeError != null) {
                    setStatus(host.id, HostStatus(HostState.OFFLINE))
                    _events.emit(DashboardEvent.WakeFailed(host.name, wakeError))
                    return@launch
                }

                _events.emit(DashboardEvent.WakeSent(host.name))
                val timeoutMs = settingsRepository.settings.first().probeTimeoutMs
                var waitedMs = 0L
                while (isActive && waitedMs < wakeTimeoutMs) {
                    delay(wakePollIntervalMs)
                    waitedMs += wakePollIntervalMs
                    val result = probe(host, timeoutMs)
                    if (result.online) {
                        setStatus(host.id, HostStatus(HostState.ONLINE, result.latencyMs, result.resolvedRoute))
                        _events.emit(DashboardEvent.WakeOnline(host.name))
                        return@launch
                    }
                }

                if (statuses.value[host.id]?.state == HostState.WAKING) {
                    setStatus(host.id, HostStatus(HostState.OFFLINE))
                    _events.emit(DashboardEvent.WakeTimeout(host.name))
                }
            } finally {
                wakeJobs.remove(host.id)
            }
        }
    }

    fun executePowerAction(host: Host, action: PowerAction) {
        val service = hostActionService
        if (service == null) {
            _events.tryEmit(
                DashboardEvent.PowerFinished(host.name, action, false, "Akcje zasilania są niedostępne."),
            )
            return
        }
        viewModelScope.launch {
            when (val result = service.power(host, action)) {
                HostActionResult.Success -> {
                    _events.emit(DashboardEvent.PowerFinished(host.name, action, true, null))
                    delay(1_500)
                    refresh()
                }
                is HostActionResult.Failure -> {
                    _events.emit(DashboardEvent.PowerFinished(host.name, action, false, result.message))
                }
            }
        }
    }

    fun deleteHost(host: Host) {
        wakeJobs.remove(host.id)?.cancel()
        viewModelScope.launch {
            try {
                hostRepository.deleteHost(host)
                _events.emit(DashboardEvent.HostDeleted(host.name))
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                _events.emit(DashboardEvent.HostDeleteFailed(host.name))
            }
        }
    }

    private suspend fun probe(host: Host, timeoutMs: Int): ProbeResult =
        networkProbe.probe(
            target = ProbeTarget(
                address = host.address,
                fallbackAddress = host.fallbackAddress,
                port = host.port,
                fallbackPort = host.fallbackPort,
            ),
            timeoutMs = timeoutMs,
        )

    private fun setStatus(hostId: Long, status: HostStatus) {
        statuses.update { it + (hostId to status) }
    }

    private fun Host.matches(query: String): Boolean =
        name.contains(query, ignoreCase = true) ||
            address.contains(query, ignoreCase = true) ||
            fallbackAddress?.contains(query, ignoreCase = true) == true ||
            groupName.contains(query, ignoreCase = true) ||
            username.contains(query, ignoreCase = true)

    companion object {
        fun factory(
            hostRepository: HostRepository,
            settingsRepository: SettingsRepository,
            networkProbe: NetworkProbe,
            wakeOnLanGateway: WakeOnLanGateway,
            hostActionService: HostActionService,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                DashboardViewModel(
                    hostRepository = hostRepository,
                    settingsRepository = settingsRepository,
                    networkProbe = networkProbe,
                    wakeOnLanGateway = wakeOnLanGateway,
                    hostActionService = hostActionService,
                )
            }
        }
    }
}
