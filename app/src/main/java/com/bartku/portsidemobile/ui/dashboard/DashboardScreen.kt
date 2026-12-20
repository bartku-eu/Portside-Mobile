package com.bartku.portsidemobile.ui.dashboard

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete

import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.bartku.portsidemobile.AppContainer
import com.bartku.portsidemobile.R
import com.bartku.portsidemobile.data.model.Host
import com.bartku.portsidemobile.data.model.HostValidator
import com.bartku.portsidemobile.ui.components.EmptyStateLogo
import com.bartku.portsidemobile.ui.components.HostGroupHeader
import com.bartku.portsidemobile.ui.components.rememberCollapsedGroups
import com.bartku.portsidemobile.ui.files.FilesSessionSummary
import com.bartku.portsidemobile.ssh.HostRoute
import com.bartku.portsidemobile.ssh.TerminalConnectionState
import com.bartku.portsidemobile.terminal.PowerAction
import com.bartku.portsidemobile.terminal.TerminalSessionUi
import com.bartku.portsidemobile.ui.theme.LocalPortsideStatusColors
import kotlinx.coroutines.delay

@Composable
fun DashboardRoute(
    container: AppContainer,
    onAddHost: () -> Unit,
    onEditHost: (Host) -> Unit,
    onOpenTerminal: (Host) -> Unit,
    onOpenFiles: (Host) -> Unit,
    onOpenActiveTerminal: () -> Unit,
    onOpenActiveFiles: () -> Unit = {},
    filtersVisible: Boolean = true,
    onFiltersVisibleChange: (Boolean) -> Unit = {},
    onOpenDrawer: () -> Unit,
) {
    val viewModel: DashboardViewModel = viewModel(
        factory = DashboardViewModel.factory(
            hostRepository = container.hostRepository,
            settingsRepository = container.settingsRepository,
            networkProbe = container.networkProbe,
            wakeOnLanGateway = container.wakeOnLanGateway,
            hostActionService = container.hostActionService,
        ),
    )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val terminalState by container.terminalSessionManager.uiState.collectAsStateWithLifecycle()
    val filesSessions by container.filesSessionManager.sessions.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            snackbarHostState.showSnackbar(event.message(context))
        }
    }
    LaunchedEffect(container.terminalSessionManager) {
        container.terminalSessionManager.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(uiState.refreshIntervalSeconds) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                viewModel.refresh()
                delay(uiState.refreshIntervalSeconds.coerceAtLeast(5) * 1_000L)
            }
        }
    }

    DashboardScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onRefresh = { viewModel.refresh(manual = true) },
        onQueryChange = viewModel::onQueryChange,
        onClearQuery = viewModel::clearQuery,
        onFilterChange = viewModel::setFilter,
        onAddHost = onAddHost,
        onEditHost = onEditHost,
        onDeleteHost = viewModel::deleteHost,
        onWakeHost = viewModel::wake,
        onTerminalHost = onOpenTerminal,
        onFilesHost = onOpenFiles,
        terminalSessions = terminalState.sessions,
        onOpenTerminalSession = { sessionId ->
            container.terminalSessionManager.selectSession(sessionId)
            onOpenActiveTerminal()
        },
        onNewTerminalSession = { host ->
            if (container.terminalSessionManager.addSession(host)) {
                onOpenActiveTerminal()
            }
        },
        onCloseTerminalSession = { sessionId ->
            container.terminalSessionManager.closeSession(sessionId)
        },
        filesSessions = filesSessions,
        onOpenFilesSession = { sessionId ->
            container.filesSessionManager.selectSession(sessionId)
            onOpenActiveFiles()
        },
        onNewFilesSession = { host ->
            container.filesSessionManager.openHost(host.id, reuseExisting = false)
            onOpenActiveFiles()
        },
        onCloseFilesSession = { sessionId ->
            container.filesSessionManager.closeSession(sessionId)
        },
        onPowerAction = viewModel::executePowerAction,
        filtersVisible = filtersVisible,
        onFiltersVisibleChange = onFiltersVisibleChange,
        onOpenDrawer = onOpenDrawer,
    )
}

private fun DashboardEvent.message(context: Context): String = when (this) {
    is DashboardEvent.WakeSent -> context.getString(R.string.wake_sent, hostName)
    is DashboardEvent.WakeFailed -> if (detail.isNullOrBlank()) {
        context.getString(R.string.wake_failed, hostName)
    } else {
        context.getString(R.string.wake_failed_detail, hostName, detail)
    }
    is DashboardEvent.WakeTimeout -> context.getString(R.string.wake_timeout, hostName)
    is DashboardEvent.WakeOnline -> context.getString(R.string.wake_online, hostName)
    is DashboardEvent.HostDeleted -> context.getString(R.string.delete_host_ok, hostName)
    is DashboardEvent.HostDeleteFailed -> context.getString(R.string.delete_host_failed, hostName)
    is DashboardEvent.PowerFinished -> {
        val actionLabel = context.getString(action.labelRes())
        if (success) {
            context.getString(R.string.power_success, actionLabel, hostName)
        } else {
            context.getString(R.string.power_failed, actionLabel, hostName, message ?: "")
        }
    }
}

private fun PowerAction.labelRes(): Int = when (this) {
    PowerAction.SLEEP -> R.string.power_sleep
    PowerAction.REBOOT -> R.string.power_reboot
    PowerAction.POWEROFF -> R.string.power_poweroff
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    uiState: DashboardUiState,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onRefresh: () -> Unit = {},
    onQueryChange: (String) -> Unit = {},
    onClearQuery: () -> Unit = {},
    onFilterChange: (DashboardFilter) -> Unit = {},
    onAddHost: () -> Unit = {},
    onEditHost: (Host) -> Unit = {},
    onDeleteHost: (Host) -> Unit = {},
    onWakeHost: (Host) -> Unit = {},
    onTerminalHost: (Host) -> Unit = {},
    onFilesHost: (Host) -> Unit = {},
    terminalSessions: List<TerminalSessionUi> = emptyList(),
    onOpenTerminalSession: (String) -> Unit = {},
    onNewTerminalSession: (Host) -> Unit = {},
    onCloseTerminalSession: (String) -> Unit = {},
    filesSessions: List<FilesSessionSummary> = emptyList(),
    onOpenFilesSession: (String) -> Unit = {},
    onNewFilesSession: (Host) -> Unit = {},
    onCloseFilesSession: (String) -> Unit = {},
    onPowerAction: (Host, PowerAction) -> Unit = { _, _ -> },
    filtersVisible: Boolean = true,
    onFiltersVisibleChange: (Boolean) -> Unit = {},
    onOpenDrawer: () -> Unit = {},
) {
    var pendingDelete by remember { mutableStateOf<Host?>(null) }
    var pendingPower by remember { mutableStateOf<Pair<Host, PowerAction>?>(null) }
    var searchVisible by rememberSaveable { mutableStateOf(uiState.query.isNotBlank()) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                ),
                navigationIcon = {
                    IconButton(onClick = onOpenDrawer) {
                        Icon(
                            imageVector = Icons.Rounded.Menu,
                            contentDescription = stringResource(R.string.navigation_open_menu),
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = stringResource(R.string.dashboard_title),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    if (!uiState.isLoading && uiState.totalHostCount > 0) {
                        IconButton(
                            onClick = {
                                if (filtersVisible) {
                                    if (uiState.filter != DashboardFilter.ALL) {
                                        onFilterChange(DashboardFilter.ALL)
                                    }
                                    onFiltersVisibleChange(false)
                                } else {
                                    onFiltersVisibleChange(true)
                                }
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FilterAlt,
                                contentDescription = stringResource(R.string.dashboard_filter_toggle),
                                tint = if (filtersVisible) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onBackground
                                },
                            )
                        }
                        IconButton(
                            onClick = {
                                if (searchVisible) {
                                    searchVisible = false
                                    if (uiState.query.isNotEmpty()) onClearQuery()
                                } else {
                                    searchVisible = true
                                }
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = stringResource(R.string.dashboard_search_placeholder),
                                tint = if (searchVisible) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onBackground
                                },
                            )
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddHost,
                modifier = Modifier.navigationBarsPadding(),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.action_add_host),
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = uiState.isManualRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
            ) {
                if (!uiState.isLoading && uiState.totalHostCount > 0) {
                    AnimatedVisibility(
                        visible = searchVisible,
                        enter = expandVertically(tween(durationMillis = 200)) + fadeIn(tween(durationMillis = 160)),
                        exit = shrinkVertically(tween(durationMillis = 180)) + fadeOut(tween(durationMillis = 100)),
                    ) {
                        DashboardSearchField(
                            query = uiState.query,
                            onQueryChange = onQueryChange,
                            onClear = onClearQuery,
                        )
                    }
                    AnimatedVisibility(
                        visible = filtersVisible,
                        enter = expandVertically(tween(durationMillis = 200)) + fadeIn(tween(durationMillis = 160)),
                        exit = shrinkVertically(tween(durationMillis = 180)) + fadeOut(tween(durationMillis = 100)),
                    ) {
                        HostSummaryRow(
                            uiState = uiState,
                            onFilterChange = onFilterChange,
                        )
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    when {
                        uiState.isLoading -> LoadingState()
                        uiState.totalHostCount == 0 -> EmptyDashboard(onAddHost = onAddHost)
                        uiState.hosts.isEmpty() && uiState.query.isNotBlank() -> NoResultsState(
                            query = uiState.query,
                            onClearQuery = onClearQuery,
                        )
                        uiState.hosts.isEmpty() && uiState.filter == DashboardFilter.ONLINE -> FilteredEmptyState(
                            body = stringResource(R.string.dashboard_no_filtered_online),
                            onShowAll = { onFilterChange(DashboardFilter.ALL) },
                        )
                        uiState.hosts.isEmpty() && uiState.filter == DashboardFilter.OFFLINE -> FilteredEmptyState(
                            body = stringResource(R.string.dashboard_no_filtered_offline),
                            onShowAll = { onFilterChange(DashboardFilter.ALL) },
                        )
                        uiState.hosts.isEmpty() -> NoResultsState(
                            query = uiState.query,
                            onClearQuery = onClearQuery,
                        )
                        else -> HostList(
                            uiState = uiState,
                            onEditHost = onEditHost,
                            onDeleteRequest = { pendingDelete = it },
                            onWakeHost = onWakeHost,
                            onTerminalHost = onTerminalHost,
                            onFilesHost = onFilesHost,
                            terminalSessions = terminalSessions,
                            onOpenTerminalSession = onOpenTerminalSession,
                            onNewTerminalSession = onNewTerminalSession,
                            onCloseTerminalSession = onCloseTerminalSession,
                            filesSessions = filesSessions,
                            onOpenFilesSession = onOpenFilesSession,
                            onNewFilesSession = onNewFilesSession,
                            onCloseFilesSession = onCloseFilesSession,
                            onPowerRequest = { host, action -> pendingPower = host to action },
                        )
                    }
                }
            }
        }
    }

    pendingDelete?.let { host ->
        DeleteHostDialog(
            host = host,
            onDismiss = { pendingDelete = null },
            onConfirm = {
                pendingDelete = null
                onDeleteHost(host)
            },
        )
    }

    pendingPower?.let { (host, action) ->
        PowerActionDialog(
            host = host,
            action = action,
            onDismiss = { pendingPower = null },
            onConfirm = {
                pendingPower = null
                onPowerAction(host, action)
            },
        )
    }
}

@Composable
private fun DashboardSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        placeholder = { Text(stringResource(R.string.dashboard_search_placeholder)) },
        leadingIcon = {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = onClear) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.dashboard_clear_search),
                    )
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
        ),
    )
}

@Composable
private fun HostSummaryRow(
    uiState: DashboardUiState,
    onFilterChange: (DashboardFilter) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SummaryTile(
            modifier = Modifier.weight(1f),
            count = uiState.onlineCount,
            label = stringResource(R.string.dashboard_summary_online),
            color = LocalPortsideStatusColors.current.online,
            selected = uiState.filter == DashboardFilter.ONLINE,
            onClick = { onFilterChange(DashboardFilter.ONLINE) },
        )
        SummaryTile(
            modifier = Modifier.weight(1f),
            count = uiState.offlineCount,
            label = stringResource(R.string.dashboard_summary_offline),
            color = LocalPortsideStatusColors.current.offline,
            selected = uiState.filter == DashboardFilter.OFFLINE,
            onClick = { onFilterChange(DashboardFilter.OFFLINE) },
        )
        SummaryTile(
            modifier = Modifier.weight(1f),
            count = uiState.totalHostCount,
            label = stringResource(R.string.dashboard_summary_all),
            color = MaterialTheme.colorScheme.primary,
            selected = uiState.filter == DashboardFilter.ALL,
            onClick = { onFilterChange(DashboardFilter.ALL) },
        )
    }
}

@Composable
private fun SummaryTile(
    count: Int,
    label: String,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.semantics {
            role = Role.Button
            this.selected = selected
        },
        shape = RoundedCornerShape(12.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.surfaceVariant
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
            )
            Spacer(Modifier.width(5.dp))
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(color),
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun HostList(
    uiState: DashboardUiState,
    onEditHost: (Host) -> Unit,
    onDeleteRequest: (Host) -> Unit,
    onWakeHost: (Host) -> Unit,
    onTerminalHost: (Host) -> Unit,
    onFilesHost: (Host) -> Unit,
    terminalSessions: List<TerminalSessionUi>,
    onOpenTerminalSession: (String) -> Unit,
    onNewTerminalSession: (Host) -> Unit,
    onCloseTerminalSession: (String) -> Unit,
    filesSessions: List<FilesSessionSummary>,
    onOpenFilesSession: (String) -> Unit,
    onNewFilesSession: (Host) -> Unit,
    onCloseFilesSession: (String) -> Unit,
    onPowerRequest: (Host, PowerAction) -> Unit,
) {
    val grouped = remember(uiState.hosts) {
        uiState.hosts
            .groupBy { it.host.groupName }
            .toList()
            .sortedWith(
                compareBy<Pair<String, List<HostCardUi>>> { groupOrder(it.first) }
                    .thenBy { it.first.lowercase() },
            )
    }
    val collapsedGroups = rememberCollapsedGroups()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        grouped.forEach { (groupName, cards) ->
            val expanded = groupName !in collapsedGroups
            item(key = "header-$groupName") {
                HostGroupHeader(
                    name = groupName,
                    expanded = expanded,
                    onToggle = {
                        if (expanded) collapsedGroups.add(groupName)
                        else collapsedGroups.remove(groupName)
                    },
                )
            }
            if (expanded) {
                items(items = cards, key = { it.host.id }) { card ->
                    HostCard(
                        card = card,
                        onEdit = { onEditHost(card.host) },
                        onDeleteRequest = { onDeleteRequest(card.host) },
                        onWake = { onWakeHost(card.host) },
                        onTerminal = { onTerminalHost(card.host) },
                        onFiles = { onFilesHost(card.host) },
                        terminalSessions = terminalSessions.filter { it.hostId == card.host.id },
                        onOpenTerminalSession = onOpenTerminalSession,
                        onNewTerminalSession = { onNewTerminalSession(card.host) },
                        onCloseTerminalSession = onCloseTerminalSession,
                        filesSessions = filesSessions.filter { it.hostId == card.host.id },
                        onOpenFilesSession = onOpenFilesSession,
                        onNewFilesSession = { onNewFilesSession(card.host) },
                        onCloseFilesSession = onCloseFilesSession,
                        onPowerRequest = { action -> onPowerRequest(card.host, action) },
                    )
                }
            }
        }
    }
}

private fun groupOrder(name: String): Int = when {
    name.equals(HostValidator.DEFAULT_GROUP, ignoreCase = true) -> 0
    name.equals(HostValidator.TAILSCALE_GROUP, ignoreCase = true) -> 1
    else -> 2
}

@Composable
private fun HostCard(
    card: HostCardUi,
    onEdit: () -> Unit,
    onDeleteRequest: () -> Unit,
    onWake: () -> Unit,
    onTerminal: () -> Unit,
    onFiles: () -> Unit,
    terminalSessions: List<TerminalSessionUi>,
    onOpenTerminalSession: (String) -> Unit,
    onNewTerminalSession: () -> Unit,
    onCloseTerminalSession: (String) -> Unit,
    filesSessions: List<FilesSessionSummary> = emptyList(),
    onOpenFilesSession: (String) -> Unit = {},
    onNewFilesSession: () -> Unit = {},
    onCloseFilesSession: (String) -> Unit = {},
    onPowerRequest: (PowerAction) -> Unit,
) {
    val statusColors = LocalPortsideStatusColors.current
    val status = card.status
    val statusColor = when (status.state) {
        HostState.ONLINE -> statusColors.online
        HostState.OFFLINE -> statusColors.offline
        HostState.WAKING -> statusColors.waking
        HostState.CHECKING -> statusColors.checking
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(statusColor),
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = card.host.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "${card.host.address}:${card.host.port}",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (status.state == HostState.ONLINE && (status.latencyMs != null || status.route != null)) {
                        Spacer(Modifier.height(2.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (status.latencyMs != null) {
                                Text(
                                    text = stringResource(R.string.dashboard_latency, status.latencyMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            status.route?.let { route ->
                                if (status.latencyMs != null) Spacer(Modifier.width(8.dp))
                                RouteBadge(route = route)
                            }
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                StatusBadge(status = status)
                HostMenu(
                    host = card.host,
                    onEdit = onEdit,
                    onDeleteRequest = onDeleteRequest,
                    modifier = Modifier.offset(x = 12.dp, y = (-11).dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            HostActions(
                host = card.host,
                status = status,
                onWake = onWake,
                onTerminal = onTerminal,
                onFiles = onFiles,
                terminalSessions = terminalSessions,
                onOpenTerminalSession = onOpenTerminalSession,
                onNewTerminalSession = onNewTerminalSession,
                onCloseTerminalSession = onCloseTerminalSession,
                filesSessions = filesSessions,
                onOpenFilesSession = onOpenFilesSession,
                onNewFilesSession = onNewFilesSession,
                onCloseFilesSession = onCloseFilesSession,
                onPowerRequest = onPowerRequest,
            )
        }
    }
}

@Composable
private fun RouteBadge(route: HostRoute) {
    val label = when (route) {
        HostRoute.PRIMARY -> stringResource(R.string.route_lan)
        HostRoute.FALLBACK -> stringResource(R.string.route_tailscale)
    }
    val description = when (route) {
        HostRoute.PRIMARY -> stringResource(R.string.route_lan_description)
        HostRoute.FALLBACK -> stringResource(R.string.route_tailscale_description)
    }
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.semantics { contentDescription = description },
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            maxLines = 1,
        )
    }
}

@Composable
private fun StatusBadge(status: HostStatus) {
    val colors = LocalPortsideStatusColors.current
    val state = status.state
    val text = when (state) {
        HostState.ONLINE -> stringResource(R.string.dashboard_status_online)
        HostState.OFFLINE -> stringResource(R.string.dashboard_status_offline)
        HostState.CHECKING -> stringResource(R.string.dashboard_status_checking)
        HostState.WAKING -> stringResource(R.string.dashboard_status_waking)
    }
    val contentColor = when (state) {
        HostState.ONLINE -> colors.online
        HostState.OFFLINE -> colors.offline
        HostState.CHECKING -> colors.checking
        HostState.WAKING -> colors.waking
    }
    val containerColor = when (state) {
        HostState.ONLINE -> colors.onlineContainer
        HostState.OFFLINE -> colors.offlineContainer
        HostState.CHECKING -> colors.checkingContainer
        HostState.WAKING -> colors.wakingContainer
    }
    val description = when (state) {
        HostState.ONLINE -> stringResource(R.string.dashboard_status_online_description)
        HostState.OFFLINE -> stringResource(R.string.dashboard_status_offline_description)
        HostState.CHECKING -> stringResource(R.string.dashboard_status_checking_description)
        HostState.WAKING -> stringResource(R.string.dashboard_status_waking_description)
    }

    Surface(
        modifier = Modifier.semantics { contentDescription = description },
        shape = RoundedCornerShape(8.dp),
        color = containerColor,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (state == HostState.CHECKING || state == HostState.WAKING) {
                CircularProgressIndicator(
                    modifier = Modifier.size(13.dp),
                    strokeWidth = 2.dp,
                    color = contentColor,
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun HostMenu(
    host: Host,
    onEdit: () -> Unit,
    onDeleteRequest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        IconButton(onClick = { expanded = true }) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = stringResource(R.string.dashboard_host_actions),
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_edit)) },
                leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                onClick = {
                    expanded = false
                    onEdit()
                },
            )
            DropdownMenuItem(
                text = {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = MaterialTheme.colorScheme.error,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                    )
                },
                onClick = {
                    expanded = false
                    onDeleteRequest()
                },
            )
        }
    }
}

@Composable
private fun HostActions(
    host: Host,
    status: HostStatus,
    onWake: () -> Unit,
    onTerminal: () -> Unit,
    onFiles: () -> Unit,
    terminalSessions: List<TerminalSessionUi>,
    onOpenTerminalSession: (String) -> Unit,
    onNewTerminalSession: () -> Unit,
    onCloseTerminalSession: (String) -> Unit,
    filesSessions: List<FilesSessionSummary> = emptyList(),
    onOpenFilesSession: (String) -> Unit = {},
    onNewFilesSession: () -> Unit = {},
    onCloseFilesSession: (String) -> Unit = {},
    onPowerRequest: (PowerAction) -> Unit,
) {
    val statusColors = LocalPortsideStatusColors.current
    var powerMenuExpanded by remember { mutableStateOf(false) }
    var terminalMenuExpanded by remember { mutableStateOf(false) }
    var filesMenuExpanded by remember { mutableStateOf(false) }
    LaunchedEffect(terminalSessions.isEmpty()) {
        if (terminalSessions.isEmpty()) {
            terminalMenuExpanded = false
        }
    }
    LaunchedEffect(filesSessions.isEmpty()) {
        if (filesSessions.isEmpty()) {
            filesMenuExpanded = false
        }
    }
    when (status.state) {
        HostState.ONLINE -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.weight(0.9f)) {
                    HostActionButton(
                        onClick = {
                            if (terminalSessions.isEmpty()) {
                                onTerminal()
                            } else {
                                terminalMenuExpanded = true
                            }
                        },
                        icon = Icons.Rounded.Terminal,
                        label = stringResource(R.string.dashboard_terminal),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (terminalSessions.isNotEmpty()) {
                        SessionCountBadge(
                            count = terminalSessions.size,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 4.dp, y = (-4).dp),
                        )
                    }
                    DropdownMenu(
                        expanded = terminalMenuExpanded,
                        onDismissRequest = { terminalMenuExpanded = false },
                        shape = RoundedCornerShape(18.dp),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        tonalElevation = 0.dp,
                        shadowElevation = 8.dp,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        terminalSessions.forEach { session ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(
                                            text = session.displayName,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "${session.hostName} · ${terminalSessionStatusLabel(session.status)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(terminalSessionStatusColor(session.status, statusColors)),
                                    )
                                },
                                trailingIcon = {
                                    IconButton(
                                        onClick = { onCloseTerminalSession(session.id) },
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.terminal_close),
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                },
                                onClick = {
                                    terminalMenuExpanded = false
                                    onOpenTerminalSession(session.id)
                                },
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.dashboard_terminal_new_session)) },
                            leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                            onClick = {
                                terminalMenuExpanded = false
                                onNewTerminalSession()
                            },
                        )
                    }
                }
                Box(modifier = Modifier.weight(1.1f)) {
                    HostActionButton(
                        onClick = {
                            if (filesSessions.isEmpty()) {
                                onFiles()
                            } else {
                                filesMenuExpanded = true
                            }
                        },
                        icon = Icons.Rounded.Folder,
                        label = stringResource(R.string.dashboard_files),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (filesSessions.isNotEmpty()) {
                        SessionCountBadge(
                            count = filesSessions.size,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 4.dp, y = (-4).dp),
                        )
                    }
                    DropdownMenu(
                        expanded = filesMenuExpanded,
                        onDismissRequest = { filesMenuExpanded = false },
                        shape = RoundedCornerShape(18.dp),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        tonalElevation = 0.dp,
                        shadowElevation = 8.dp,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        filesSessions.forEach { session ->
                            val detail = session.path.ifBlank {
                                when {
                                    session.isLoading -> stringResource(R.string.files_session_loading)
                                    session.hasError -> stringResource(R.string.terminal_session_error)
                                    else -> session.hostName
                                }
                            }
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(
                                            text = session.displayName.ifBlank { session.hostName },
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = detail,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontFamily = FontFamily.Monospace,
                                            ),
                                            color = if (session.hasError) {
                                                MaterialTheme.colorScheme.error
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Folder,
                                        contentDescription = null,
                                        tint = if (session.hasError) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        },
                                        modifier = Modifier.size(20.dp),
                                    )
                                },
                                trailingIcon = {
                                    IconButton(
                                        onClick = { onCloseFilesSession(session.id) },
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.files_close_session),
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                },
                                onClick = {
                                    filesMenuExpanded = false
                                    onOpenFilesSession(session.id)
                                },
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.dashboard_files_new_session)) },
                            leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                            onClick = {
                                filesMenuExpanded = false
                                onNewFilesSession()
                            },
                        )
                    }
                }
                Box {
                    HostActionButton(
                        onClick = { powerMenuExpanded = true },
                        icon = Icons.Rounded.PowerSettingsNew,
                        contentDescription = stringResource(R.string.power_actions),
                    )
                    DropdownMenu(
                        expanded = powerMenuExpanded,
                        onDismissRequest = { powerMenuExpanded = false },
                    ) {
                        PowerMenuItem(
                            label = stringResource(R.string.power_sleep),
                            icon = Icons.Rounded.Bedtime,
                            onClick = {
                                powerMenuExpanded = false
                                onPowerRequest(PowerAction.SLEEP)
                            },
                        )
                        PowerMenuItem(
                            label = stringResource(R.string.power_reboot),
                            icon = Icons.Rounded.RestartAlt,
                            onClick = {
                                powerMenuExpanded = false
                                onPowerRequest(PowerAction.REBOOT)
                            },
                        )
                        PowerMenuItem(
                            label = stringResource(R.string.power_poweroff),
                            icon = Icons.Rounded.PowerSettingsNew,
                            tint = MaterialTheme.colorScheme.error,
                            onClick = {
                                powerMenuExpanded = false
                                onPowerRequest(PowerAction.POWEROFF)
                            },
                        )
                    }
                }
            }
        }
        HostState.WAKING -> {
            Button(
                onClick = {},
                enabled = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                colors = ButtonDefaults.buttonColors(
                    disabledContainerColor = statusColors.wakingContainer,
                    disabledContentColor = statusColors.waking,
                ),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = statusColors.waking,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.dashboard_waking),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
        HostState.OFFLINE -> {
            if (host.wolEnabled) {
                Button(
                    onClick = onWake,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = statusColors.waking,
                        contentColor = MaterialTheme.colorScheme.onTertiary,
                    ),
                ) {
                    Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.dashboard_wake),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            } else {
                Text(
                    text = stringResource(R.string.dashboard_wol_disabled_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        HostState.CHECKING -> {
            // The status badge communicates that the first probe is still running.
        }
    }
}

@Composable
private fun SessionCountBadge(
    count: Int,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(18.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.error),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (count > 99) "99+" else count.toString(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                lineHeight = 10.sp,
            ),
            color = MaterialTheme.colorScheme.onError,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
private fun HostActionButton(
    onClick: () -> Unit,
    icon: ImageVector,
    label: String? = null,
    contentDescription: String? = null,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(44.dp),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(18.dp),
        )
        if (label != null) {
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun terminalSessionStatusLabel(status: TerminalConnectionState): String = when (status) {
    TerminalConnectionState.CONNECTED -> stringResource(R.string.terminal_session_connected)
    TerminalConnectionState.CONNECTING -> stringResource(R.string.terminal_session_connecting)
    TerminalConnectionState.ERROR -> stringResource(R.string.terminal_session_error)
    TerminalConnectionState.DISCONNECTED -> stringResource(R.string.terminal_session_disconnected)
}

private fun terminalSessionStatusColor(
    status: TerminalConnectionState,
    colors: com.bartku.portsidemobile.ui.theme.PortsideStatusColors,
): Color = when (status) {
    TerminalConnectionState.CONNECTED -> colors.online
    TerminalConnectionState.CONNECTING -> colors.waking
    TerminalConnectionState.ERROR -> colors.offline
    TerminalConnectionState.DISCONNECTED -> colors.checking
}

@Composable
private fun PowerMenuItem(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    tint: Color = MaterialTheme.colorScheme.onSurface,
) {
    DropdownMenuItem(
        text = { Text(label) },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
            )
        },
        onClick = onClick,
    )
}

@Composable
private fun PowerActionDialog(
    host: Host,
    action: PowerAction,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val title = when (action) {
        PowerAction.SLEEP -> stringResource(R.string.power_dialog_title_sleep)
        PowerAction.REBOOT -> stringResource(R.string.power_dialog_title_reboot)
        PowerAction.POWEROFF -> stringResource(R.string.power_dialog_title_poweroff)
    }
    val command = when (action) {
        PowerAction.SLEEP -> host.powerSleepCommand
        PowerAction.REBOOT -> host.powerRebootCommand
        PowerAction.POWEROFF -> host.powerPoweroffCommand
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Text(
                text = stringResource(R.string.power_dialog_body, host.name, command),
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = if (action == PowerAction.POWEROFF) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                ),
            ) {
                Text(stringResource(R.string.power_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun DeleteHostDialog(
    host: Host,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.delete_host_title)) },
        text = { Text(stringResource(R.string.delete_host_body, host.name)) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) {
                Text(stringResource(R.string.delete_host_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun LoadingState() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator()
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.dashboard_loading),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun EmptyDashboard(onAddHost: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            EmptyStateLogo()
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.dashboard_empty_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.dashboard_empty_body),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(24.dp))
            Button(
                onClick = onAddHost,
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.dashboard_empty_action))
            }
        }
    }
}

@Composable
private fun FilteredEmptyState(
    body: String,
    onShowAll: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Rounded.FilterAlt,
                contentDescription = null,
                modifier = Modifier.size(56.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.dashboard_no_filtered_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            TextButton(onClick = onShowAll) {
                Text(stringResource(R.string.dashboard_show_all))
            }
        }
    }
}

@Composable
private fun NoResultsState(
    query: String,
    onClearQuery: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                modifier = Modifier.size(56.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.dashboard_no_results_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.dashboard_no_results_body, query),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            TextButton(onClick = onClearQuery) {
                Text(stringResource(R.string.dashboard_no_results_action))
            }
        }
    }
}
