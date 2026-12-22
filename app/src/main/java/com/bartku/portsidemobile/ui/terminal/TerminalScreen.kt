package com.bartku.portsidemobile.ui.terminal

import android.Manifest
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.view.KeyEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bartku.portsidemobile.AppContainer
import com.bartku.portsidemobile.R
import com.bartku.portsidemobile.data.db.Snippet
import com.bartku.portsidemobile.data.model.Host
import com.bartku.portsidemobile.ssh.TerminalConnectionState
import com.bartku.portsidemobile.terminal.TerminalSessionUi
import com.bartku.portsidemobile.terminal.TerminalUiState
import com.bartku.portsidemobile.ui.components.CompactTopBar
import com.bartku.portsidemobile.ui.components.HostGroupHeader
import com.bartku.portsidemobile.ui.components.HostPickerStatus
import com.bartku.portsidemobile.ui.components.HostStatusDot
import com.bartku.portsidemobile.ui.components.PickerSearchField
import com.bartku.portsidemobile.ui.components.filterHostsForPicker
import com.bartku.portsidemobile.ui.components.groupHostsForPicker
import com.bartku.portsidemobile.ui.components.rememberCollapsedGroups
import com.bartku.portsidemobile.ui.components.rememberHostPickerStatuses
import com.bartku.portsidemobile.ui.theme.LocalPortsideStatusColors
import com.termux.terminal.KeyHandler
import com.termux.terminal.TerminalSession
import com.termux.view.TerminalView
import kotlinx.coroutines.launch

@Composable
fun TerminalRoute(
    container: AppContainer,
    hostId: Long,
    selectionOnly: Boolean = false,
    fontSizeSp: Int,
    onFontSizeChange: (Int) -> Unit,
    onOpenDrawer: () -> Unit,
    onAddHost: () -> Unit = {},
    onOpenSelectedSession: () -> Unit = {},
    onOpenFiles: (Long) -> Unit = {},
) {
    val viewModel: TerminalViewModel = viewModel(
        factory = TerminalViewModel.factory(
            hostRepository = container.hostRepository,
            manager = container.terminalSessionManager,
            snippetRepository = container.snippetRepository,
        ),
    )
    val hosts by viewModel.hosts.collectAsStateWithLifecycle()
    val hostPickerStatuses = rememberHostPickerStatuses(
        hosts = hosts,
        networkProbe = container.networkProbe,
        settingsRepository = container.settingsRepository,
    )
    val snippets by viewModel.snippets.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val screenRevision by viewModel.screenRevision.collectAsStateWithLifecycle()
    val activeSession = viewModel.activeSession
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    LaunchedEffect(hostId, selectionOnly) {
        if (!selectionOnly && hostId > 0L) viewModel.openHost(hostId)
    }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    TerminalScreen(
        hosts = hosts,
        uiState = uiState,
        currentSession = activeSession,
        screenRevision = screenRevision,
        fontSizeSp = fontSizeSp,
        snackbarHostState = snackbarHostState,
        onOpenDrawer = onOpenDrawer,
        selectionOnly = selectionOnly,
        hostStatuses = hostPickerStatuses.statuses,
        hostsRefreshing = hostPickerStatuses.isRefreshing,
        onRefreshHosts = hostPickerStatuses.refresh,
        onAddHost = onAddHost,
        onPickHost = { host ->
            if (viewModel.addSession(host)) {
                onOpenSelectedSession()
            }
        },
        onOpenFiles = onOpenFiles,
        onAddSession = { host -> viewModel.addSession(host) },
        onSelectSession = { sessionId ->
            viewModel.selectSession(sessionId)
            if (selectionOnly) onOpenSelectedSession()
        },
        onCloseSession = viewModel::closeSession,
        onRenameSession = viewModel::renameSession,
        onDisconnectAll = viewModel::disconnectAll,
        onReconnect = viewModel::reconnectActive,
        onFontSizeChange = onFontSizeChange,
        snippets = snippets,
        onAddSnippet = viewModel::addSnippet,
        onDeleteSnippet = viewModel::deleteSnippet,
        onShowMessage = { message ->
            scope.launch { snackbarHostState.showSnackbar(message) }
        },
    )
}

@Composable
fun TerminalScreen(
    hosts: List<Host>,
    uiState: TerminalUiState,
    currentSession: TerminalSession?,
    screenRevision: Int,
    fontSizeSp: Int,
    onOpenDrawer: () -> Unit,
    onAddSession: (Host) -> Unit,
    onSelectSession: (String) -> Unit,
    onCloseSession: (String) -> Unit,
    onRenameSession: (String, String?) -> Unit = { _, _ -> },
    onDisconnectAll: () -> Unit,
    onReconnect: () -> Unit,
    onFontSizeChange: (Int) -> Unit,
    onShowMessage: (String) -> Unit,
    snippets: List<Snippet> = emptyList(),
    onAddSnippet: (String, String, Boolean) -> Unit = { _, _, _ -> },
    onDeleteSnippet: (Snippet) -> Unit = {},
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    selectionOnly: Boolean = false,
    hostStatuses: Map<Long, HostPickerStatus> = emptyMap(),
    hostsRefreshing: Boolean = false,
    onRefreshHosts: () -> Unit = {},
    onAddHost: () -> Unit = {},
    onPickHost: (Host) -> Unit = {},
    onOpenFiles: (Long) -> Unit = {},
) {
    val context = LocalContext.current
    val modifiers = remember { StickyModifiers() }
    var terminalView by remember { mutableStateOf<TerminalView?>(null) }
    var sessionsSheetOpen by remember { mutableStateOf(false) }
    var addSessionSheetOpen by remember { mutableStateOf(false) }
    var fontSizeSheetOpen by remember { mutableStateOf(false) }
    var ctrlPaletteOpen by remember { mutableStateOf(false) }
    var snippetsOpen by remember { mutableStateOf(false) }
    var renameSession by remember { mutableStateOf<TerminalSessionUi?>(null) }
    var pasteDialog by remember { mutableStateOf<String?>(null) }
    var hostSearchVisible by rememberSaveable { mutableStateOf(false) }
    var hostSearchQuery by rememberSaveable { mutableStateOf("") }
    val pasteEmpty = stringResource(R.string.terminal_paste_empty)
    val hasSessions = uiState.sessions.isNotEmpty()
    val hasActiveSession = uiState.activeSessionId != null
    val activeHostId = uiState.activeSession?.hostId
    val darkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val showPicker = selectionOnly || !hasActiveSession
    val handleHostSelected: (Host) -> Unit = if (selectionOnly) onPickHost else onAddSession
    val openAddAction: () -> Unit = if (showPicker) onAddHost else { { addSessionSheetOpen = true } }

    LaunchedEffect(hasSessions) {
        if (!hasSessions && sessionsSheetOpen) sessionsSheetOpen = false
    }

    val pasteFromClipboard: () -> Unit = {
        val raw = clipboardText(context)
        val sanitized = TerminalInput.sanitizePaste(raw.orEmpty())
        if (sanitized.isBlank()) {
            onShowMessage(pasteEmpty)
        } else {
            val emulator = currentSession?.emulator
            val bracketed = emulator?.isBracketedPasteMode == true
            if (TerminalInput.needsPasteReview(sanitized, bracketed)) {
                pasteDialog = sanitized
            } else {
                emulator?.paste(sanitized)
            }
        }
    }

    val activeHostName = uiState.activeHostName
    val activeDisplayName = uiState.activeSessionDisplayName
    val headerTitle: String
    val headerSubtitle: String?
    if (showPicker) {
        headerTitle = stringResource(R.string.nav_sessions)
        headerSubtitle = null
    } else if (activeDisplayName != null && activeHostName != null) {
        headerTitle = activeDisplayName
        headerSubtitle = activeHostName
    } else {
        headerTitle = activeDisplayName ?: activeHostName ?: stringResource(R.string.nav_sessions)
        headerSubtitle = null
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                TerminalTopBar(
                    title = headerTitle,
                    subtitle = headerSubtitle,
                    hasSessions = hasSessions,
                    activeSessionCount = uiState.activeConnectionCount,
                    pickerMode = showPicker,
                    onOpenDrawer = onOpenDrawer,
                    onOpenFontSize = { fontSizeSheetOpen = true },
                    onOpenSessions = { sessionsSheetOpen = true },
                    onAdd = openAddAction,
                    onOpenFiles = activeHostId?.let { hostId -> { onOpenFiles(hostId) } },
                    searchAvailable = hosts.isNotEmpty(),
                    searchVisible = hostSearchVisible,
                    onToggleSearch = {
                        if (hostSearchVisible) {
                            hostSearchVisible = false
                            hostSearchQuery = ""
                        } else {
                            hostSearchVisible = true
                        }
                    },
                )
                if (hasActiveSession && !showPicker) {
                    ConnectionBanner(uiState = uiState, onReconnect = onReconnect)
                }
            }
        },
        floatingActionButton = {
            if (showPicker) {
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
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding(),
        ) {
            if (!showPicker) {
                TerminalViewport(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    session = currentSession,
                    screenRevision = screenRevision,
                    modifiers = modifiers,
                    fontSizeSp = fontSizeSp,
                    darkTheme = darkTheme,
                    onViewReady = { terminalView = it },
                )
                ExtraKeysBar(
                    terminalView = terminalView,
                    session = currentSession,
                    modifiers = modifiers,
                    onCtrlLongPress = { ctrlPaletteOpen = true },
                    onPaste = pasteFromClipboard,
                    onSnippets = { snippetsOpen = true },
                )
            } else {
                HostPicker(
                    hosts = hosts,
                    error = uiState.error,
                    hostStatuses = hostStatuses,
                    hostsRefreshing = hostsRefreshing,
                    onRefreshHosts = onRefreshHosts,
                    searchVisible = hostSearchVisible,
                    searchQuery = hostSearchQuery,
                    onSearchQueryChange = { hostSearchQuery = it },
                    onSelectHost = handleHostSelected,
                )
            }
        }
    }

    if (sessionsSheetOpen) {
        SessionsTaskManagerSheet(
            sessions = uiState.sessions,
            activeSessionId = uiState.activeSessionId,
            onSelect = { sessionId ->
                onSelectSession(sessionId)
                sessionsSheetOpen = false
            },
            onClose = onCloseSession,
            onRename = { session ->
                sessionsSheetOpen = false
                renameSession = session
            },
            onDisconnectAll = {
                onDisconnectAll()
                sessionsSheetOpen = false
            },
            onAddSession = {
                sessionsSheetOpen = false
                addSessionSheetOpen = true
            },
            onDismiss = { sessionsSheetOpen = false },
        )
    }

    if (addSessionSheetOpen) {
        AddSessionSheet(
            hosts = hosts,
            hostStatuses = hostStatuses,
            onSelectHost = { host ->
                handleHostSelected(host)
                addSessionSheetOpen = false
            },
            onAddHost = {
                addSessionSheetOpen = false
                onAddHost()
            },
            onDismiss = { addSessionSheetOpen = false },
        )
    }

    if (fontSizeSheetOpen) {
        FontSizeSheet(
            currentFontSizeSp = fontSizeSp,
            onSelect = { size ->
                onFontSizeChange(size)
                fontSizeSheetOpen = false
            },
            onDismiss = { fontSizeSheetOpen = false },
        )
    }

    if (ctrlPaletteOpen) {
        CtrlPaletteSheet(
            onDismiss = { ctrlPaletteOpen = false },
            onSelect = { letter ->
                TerminalInput.controlSequence(letter)?.let { bytes ->
                    currentSession?.write(bytes, 0, bytes.size)
                }
                modifiers.clear()
                ctrlPaletteOpen = false
            },
        )
    }

    if (snippetsOpen) {
        SnippetsSheet(
            snippets = snippets,
            onDismiss = { snippetsOpen = false },
            onAddSnippet = onAddSnippet,
            onInsert = { snippet ->
                val text = if (snippet.requiresEnter) snippet.command + "\n" else snippet.command
                currentSession?.emulator?.paste(text)
                snippetsOpen = false
            },
            onDelete = onDeleteSnippet,
        )
    }

    renameSession?.let { session ->
        RenameSessionDialog(
            initialName = session.displayName,
            onDismiss = { renameSession = null },
            onConfirm = { newName ->
                renameSession = null
                onRenameSession(session.id, newName)
            },
        )
    }

    pasteDialog?.let { initialText ->
        PasteReviewDialog(
            initialText = initialText,
            onDismiss = { pasteDialog = null },
            onPaste = { text ->
                currentSession?.emulator?.paste(text)
                pasteDialog = null
            },
            onPasteAndRun = { text ->
                currentSession?.emulator?.paste(text + "\n")
                pasteDialog = null
            },
        )
    }
}

@Composable
private fun TerminalTopBar(
    title: String,
    subtitle: String? = null,
    hasSessions: Boolean,
    activeSessionCount: Int,
    pickerMode: Boolean,
    onOpenDrawer: () -> Unit,
    onOpenFontSize: () -> Unit,
    onOpenSessions: () -> Unit,
    onAdd: () -> Unit,
    onOpenFiles: (() -> Unit)? = null,
    searchAvailable: Boolean = false,
    searchVisible: Boolean = false,
    onToggleSearch: () -> Unit = {},
) {
    CompactTopBar(
        title = title,
        subtitle = subtitle,
        onOpenDrawer = onOpenDrawer,
    ) {
        if (hasSessions) {
            if (!pickerMode) {
                IconButton(onClick = onOpenFontSize) {
                    Icon(
                        imageVector = Icons.Rounded.FormatSize,
                        contentDescription = stringResource(R.string.terminal_font_size),
                    )
                }
                if (onOpenFiles != null) {
                    IconButton(onClick = onOpenFiles) {
                        Icon(
                            imageVector = Icons.Rounded.Folder,
                            contentDescription = stringResource(R.string.terminal_open_files),
                        )
                    }
                }
            }
            SessionsBadgeButton(
                activeSessionCount = activeSessionCount,
                onClick = onOpenSessions,
            )
        }
        if (pickerMode && searchAvailable) {
            IconButton(onClick = onToggleSearch) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = stringResource(R.string.picker_search),
                    tint = if (searchVisible) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onBackground
                    },
                )
            }
        }
    }
}

@Composable
private fun SessionsBadgeButton(
    activeSessionCount: Int,
    onClick: () -> Unit,
) {
    val sessionsDescription = if (activeSessionCount > 0) {
        stringResource(R.string.terminal_open_sessions_count, activeSessionCount)
    } else {
        stringResource(R.string.terminal_open_sessions)
    }
    IconButton(onClick = onClick) {
        BadgedBox(
            badge = {
                if (activeSessionCount > 0) {
                    Badge {
                        Text(
                            text = if (activeSessionCount > 99) {
                                "99+"
                            } else {
                                activeSessionCount.toString()
                            },
                        )
                    }
                }
            },
        ) {
            Icon(
                imageVector = Icons.Rounded.Layers,
                contentDescription = sessionsDescription,
            )
        }
    }
}

@Composable
private fun ConnectionBanner(
    uiState: TerminalUiState,
    onReconnect: () -> Unit,
) {
    when (uiState.status) {
        TerminalConnectionState.CONNECTED -> Unit
        TerminalConnectionState.CONNECTING -> {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceVariant,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = stringResource(
                            R.string.terminal_connecting,
                            uiState.activeHostName.orEmpty(),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
        TerminalConnectionState.ERROR, TerminalConnectionState.DISCONNECTED -> {
            val isError = uiState.status == TerminalConnectionState.ERROR
            val container = if (isError) {
                MaterialTheme.colorScheme.errorContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            }
            val content = if (isError) {
                MaterialTheme.colorScheme.onErrorContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = container,
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (isError) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = content,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        text = if (isError) {
                            stringResource(
                                R.string.terminal_error_detail,
                                uiState.error ?: stringResource(R.string.terminal_error),
                            )
                        } else {
                            stringResource(R.string.terminal_disconnected)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = content,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onReconnect) {
                        Text(
                            text = stringResource(R.string.terminal_reconnect),
                            color = if (isError) content else MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TerminalViewport(
    session: TerminalSession?,
    screenRevision: Int,
    modifiers: StickyModifiers,
    fontSizeSp: Int,
    darkTheme: Boolean,
    onViewReady: (TerminalView?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val fontPx = with(density) { fontSizeSp.sp.toPx() }.toInt().coerceAtLeast(8)
    var view by remember { mutableStateOf<TerminalView?>(null) }
    val client = remember {
        PortsideTerminalViewClient(
            terminalView = { view },
            modifiers = modifiers,
            initialFontSizePx = fontPx,
        )
    }

    val terminalBackground = MaterialTheme.colorScheme.background
    Box(modifier = modifier.background(terminalBackground)) {
        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            factory = { context ->
                TerminalView(context, null).apply {
                    applyTerminalTheme(!darkTheme)
                    setTextSize(fontPx)
                    setTerminalViewClient(client)
                    isFocusable = true
                    isFocusableInTouchMode = true
                    view = this
                    onViewReady(this)
                }
            },
            update = { terminalView ->
                if (client.baseFontSize != fontPx) {
                    client.applyBaseFontSize(terminalView, fontPx)
                }
                terminalView.applyTerminalTheme(!darkTheme)
                val target = session
                if (target != null) {
                    if (terminalView.currentSession !== target) {
                        terminalView.attachSession(target)
                        showTerminalKeyboard(terminalView)
                    }
                    terminalView.onScreenUpdated()
                }
            },
        )
    }

    LaunchedEffect(screenRevision) {
        view?.onScreenUpdated()
    }

    DisposableEffect(Unit) {
        onDispose {
            view = null
            onViewReady(null)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SessionsTaskManagerSheet(
    sessions: List<TerminalSessionUi>,
    activeSessionId: String?,
    onSelect: (String) -> Unit,
    onClose: (String) -> Unit,
    onRename: (TerminalSessionUi) -> Unit,
    onDisconnectAll: () -> Unit,
    onAddSession: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.terminal_sessions_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = sessions.size.toString(),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (sessions.size > 1) {
                TextButton(
                    onClick = onDisconnectAll,
                    modifier = Modifier.align(Alignment.End),
                ) {
                    Text(
                        text = stringResource(R.string.terminal_notification_disconnect_all),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            LazyColumn(
                modifier = Modifier.heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(sessions, key = { it.id }) { session ->
                    SessionManagerRow(
                        session = session,
                        selected = session.id == activeSessionId,
                        onSelect = { onSelect(session.id) },
                        onRename = { onRename(session) },
                        onClose = { onClose(session.id) },
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = onAddSession,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 12.dp),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.terminal_new_session))
            }
        }
    }
}

@Composable
private fun SessionManagerRow(
    session: TerminalSessionUi,
    selected: Boolean,
    onSelect: () -> Unit,
    onRename: () -> Unit,
    onClose: () -> Unit,
) {
    val colors = LocalPortsideStatusColors.current
    val statusColor = statusColor(session.status, colors)
    Surface(
        onClick = onSelect,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.surfaceVariant
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(statusColor),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = session.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = sessionSecondaryText(session),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (session.status == TerminalConnectionState.ERROR) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onRename) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = stringResource(R.string.terminal_session_rename),
                    modifier = Modifier.size(18.dp),
                )
            }
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.terminal_close),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun sessionSecondaryText(session: TerminalSessionUi): String {
    val status = statusLabel(session.status)
    val detail = session.error ?: session.title?.takeIf {
        it.isNotBlank() && it != session.hostName && it != session.displayName
    } ?: session.address
    return "${session.hostName} · $status · $detail"
}

@Composable
private fun statusLabel(status: TerminalConnectionState): String = when (status) {
    TerminalConnectionState.CONNECTED -> stringResource(R.string.terminal_session_connected)
    TerminalConnectionState.CONNECTING -> stringResource(R.string.terminal_session_connecting)
    TerminalConnectionState.ERROR -> stringResource(R.string.terminal_session_error)
    TerminalConnectionState.DISCONNECTED -> stringResource(R.string.terminal_session_disconnected)
}

private fun statusColor(
    status: TerminalConnectionState,
    colors: com.bartku.portsidemobile.ui.theme.PortsideStatusColors,
): Color = when (status) {
    TerminalConnectionState.CONNECTED -> colors.online
    TerminalConnectionState.CONNECTING -> colors.waking
    TerminalConnectionState.ERROR -> colors.offline
    TerminalConnectionState.DISCONNECTED -> colors.checking
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddSessionSheet(
    hosts: List<Host>,
    hostStatuses: Map<Long, HostPickerStatus>,
    onSelectHost: (Host) -> Unit,
    onAddHost: () -> Unit,
    onDismiss: () -> Unit,
) {
    val collapsedGroups = rememberCollapsedGroups()
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.terminal_new_session),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onAddHost) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.action_add_host),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            if (hosts.isEmpty()) {
                Text(
                    text = stringResource(R.string.terminal_no_hosts),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.terminal_no_hosts_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                val groupedHosts = remember(hosts) { groupHostsForPicker(hosts) }
                LazyColumn(
                    modifier = Modifier.heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    groupedHosts.forEach { (groupName, groupHosts) ->
                        val expanded = groupName !in collapsedGroups
                        item(key = "sheet-group-$groupName") {
                            HostGroupHeader(
                                name = groupName,
                                expanded = expanded,
                                onToggle = {
                                    if (expanded) collapsedGroups.add(groupName)
                                    else collapsedGroups.remove(groupName)
                                },
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                        }
                        if (expanded) {
                            items(groupHosts, key = { it.id }) { host ->
                                HostPickerCard(
                                    host = host,
                                    status = hostStatuses[host.id] ?: HostPickerStatus.CHECKING,
                                    onClick = { onSelectHost(host) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FontSizeSheet(
    currentFontSizeSp: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Text(
                text = stringResource(R.string.terminal_font_size_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(14.dp))
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                maxItemsInEachRow = 4,
            ) {
                listOf(10, 12, 14, 16, 18, 20, 24).forEach { size ->
                    FilterChip(
                        selected = currentFontSizeSp == size,
                        onClick = { onSelect(size) },
                        label = { Text("$size sp") },
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = Color.Black,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Text(
                    text = "user@debian:~$ echo \"Portside\"",
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    color = Color(0xFFE2E8F0),
                    fontFamily = FontFamily.Monospace,
                    fontSize = currentFontSizeSp.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CtrlPaletteSheet(
    onDismiss: () -> Unit,
    onSelect: (Char) -> Unit,
) {
    val letters = listOf('C', 'D', 'Z', 'L', 'R', 'A', 'E', 'K', 'U', 'W', 'O', 'X')
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Text(
                text = stringResource(R.string.terminal_ctrl_palette_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.terminal_ctrl_palette_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                maxItemsInEachRow = 4,
            ) {
                letters.forEach { letter ->
                    FilterChip(
                        selected = false,
                        onClick = { onSelect(letter) },
                        label = { Text("Ctrl+$letter", fontFamily = FontFamily.Monospace) },
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "${stringResource(R.string.terminal_control_o_hint)} · ${stringResource(R.string.terminal_control_x_hint)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SnippetsSheet(
    snippets: List<Snippet>,
    onDismiss: () -> Unit,
    onAddSnippet: (String, String, Boolean) -> Unit,
    onInsert: (Snippet) -> Unit,
    onDelete: (Snippet) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var command by remember { mutableStateOf("") }
    var requiresEnter by remember { mutableStateOf(true) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = stringResource(R.string.terminal_snippets),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.snippet_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = command,
                onValueChange = { command = it },
                label = { Text(stringResource(R.string.snippet_command)) },
                modifier = Modifier.fillMaxWidth(),
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.snippet_run_after_insert),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = requiresEnter,
                    onCheckedChange = { requiresEnter = it },
                )
            }
            Button(
                onClick = {
                    onAddSnippet(name, command, requiresEnter)
                    name = ""
                    command = ""
                },
                enabled = name.isNotBlank() && command.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.snippet_add))
            }
            Spacer(Modifier.height(10.dp))
            if (snippets.isEmpty()) {
                Text(
                    text = stringResource(R.string.terminal_snippets_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 240.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(snippets, key = { it.id }) { snippet ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = snippet.name,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = snippet.command,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                TextButton(onClick = { onInsert(snippet) }) {
                                    Text(stringResource(R.string.snippet_insert))
                                }
                                TextButton(onClick = { onDelete(snippet) }) {
                                    Text(
                                        text = stringResource(R.string.action_delete),
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RenameSessionDialog(
    initialName: String,
    onDismiss: () -> Unit,
    onConfirm: (String?) -> Unit,
) {
    var value by remember(initialName) { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.terminal_session_rename_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    label = { Text(stringResource(R.string.terminal_session_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.terminal_session_name_reset_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(value.trim().takeIf { it.isNotEmpty() }) }) {
                Text(stringResource(R.string.action_save))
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
private fun PasteReviewDialog(
    initialText: String,
    onDismiss: () -> Unit,
    onPaste: (String) -> Unit,
    onPasteAndRun: (String) -> Unit,
) {
    var text by remember(initialText) { mutableStateOf(initialText) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.terminal_paste_dialog_title)) },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.terminal_paste_dialog_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 220.dp),
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                )
            }
        },
        confirmButton = {
            Row {
                TextButton(onClick = { onPaste(text) }) {
                    Text(stringResource(R.string.terminal_paste_action))
                }
                TextButton(onClick = { onPasteAndRun(text) }) {
                    Text(stringResource(R.string.terminal_paste_and_run))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HostPicker(
    hosts: List<Host>,
    error: String?,
    hostStatuses: Map<Long, HostPickerStatus>,
    hostsRefreshing: Boolean = false,
    onRefreshHosts: () -> Unit = {},
    searchVisible: Boolean = false,
    searchQuery: String = "",
    onSearchQueryChange: (String) -> Unit = {},
    onSelectHost: (Host) -> Unit,
) {
    val collapsedGroups = rememberCollapsedGroups()
    if (hosts.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Rounded.Terminal,
                    contentDescription = null,
                    modifier = Modifier.size(64.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(18.dp))
                Text(
                    text = stringResource(R.string.terminal_no_hosts),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = error ?: stringResource(R.string.terminal_no_hosts_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
        return
    }

    val filteredHosts = remember(hosts, searchQuery) { filterHostsForPicker(hosts, searchQuery) }
    val groupedHosts = remember(filteredHosts) { groupHostsForPicker(filteredHosts) }
    Column(modifier = Modifier.fillMaxSize()) {
        if (searchVisible) {
            PickerSearchField(
                query = searchQuery,
                onQueryChange = onSearchQueryChange,
                onClear = { onSearchQueryChange("") },
            )
        }
        PullToRefreshBox(
            isRefreshing = hostsRefreshing,
            onRefresh = onRefreshHosts,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    Column(Modifier.padding(horizontal = 4.dp)) {
                        Text(
                            text = stringResource(R.string.terminal_choose_host),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (error != null) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = error,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
                if (filteredHosts.isEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.picker_no_results),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 12.dp),
                        )
                    }
                }
                groupedHosts.forEach { (groupName, groupHosts) ->
                    val expanded = groupName !in collapsedGroups
                    item(key = "group-$groupName") {
                        HostGroupHeader(
                            name = groupName,
                            expanded = expanded,
                            onToggle = {
                                if (expanded) collapsedGroups.add(groupName)
                                else collapsedGroups.remove(groupName)
                            },
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                    if (expanded) {
                        items(groupHosts, key = { it.id }) { host ->
                            HostPickerCard(
                                host = host,
                                status = hostStatuses[host.id] ?: HostPickerStatus.CHECKING,
                                onClick = { onSelectHost(host) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HostPickerCard(
    host: Host,
    status: HostPickerStatus,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Terminal,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = host.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${host.address}:${host.port}",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            HostStatusDot(status = status)
        }
    }
}

@Composable
private fun ExtraKeysBar(
    terminalView: TerminalView?,
    session: TerminalSession?,
    modifiers: StickyModifiers,
    onCtrlLongPress: () -> Unit,
    onPaste: () -> Unit,
    onSnippets: () -> Unit,
) {
    val sendKeyCode: (Int) -> Unit = { keyCode ->
        val keyMod = (if (modifiers.ctrl) KeyHandler.KEYMOD_CTRL else 0) or
            (if (modifiers.alt) KeyHandler.KEYMOD_ALT else 0)
        terminalView?.handleKeyCode(keyCode, keyMod)
        modifiers.clear()
    }
    val writeText: (String) -> Unit = { text ->
        session?.write(text)
        modifiers.clear()
    }

    var expanded by rememberSaveable { mutableStateOf(true) }
    val toggleDescription = stringResource(
        if (expanded) R.string.terminal_extra_keys_hide else R.string.terminal_extra_keys_show,
    )
    val dragThresholdPx = with(LocalDensity.current) { 24.dp.toPx() }
    val collapse = {
        if (expanded) modifiers.clear()
        expanded = false
    }
    val expand = {
        expanded = true
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .navigationBarsPadding(),
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(20.dp)
                .clickable {
                    if (expanded) collapse() else expand()
                }
                .pointerInput(expanded) {
                    var verticalDragTotal = 0f
                    detectVerticalDragGestures(
                        onDragStart = { verticalDragTotal = 0f },
                        onDragCancel = { verticalDragTotal = 0f },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            verticalDragTotal += dragAmount
                        },
                        onDragEnd = {
                            if (expanded && verticalDragTotal > dragThresholdPx) {
                                collapse()
                            } else if (!expanded && verticalDragTotal < -dragThresholdPx) {
                                expand()
                            }
                            verticalDragTotal = 0f
                        },
                    )
                }
                .semantics {
                    contentDescription = toggleDescription
                    role = Role.Button
                },
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .width(26.dp)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.outline),
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = if (expanded) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.KeyboardArrowUp,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        AnimatedVisibility(visible = expanded) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 4.dp, bottom = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ExtraKey(
                            label = "ESC",
                            onClick = { sendKeyCode(KeyEvent.KEYCODE_ESCAPE) },
                            modifier = Modifier.weight(1f),
                        )
                        ExtraKey(
                            label = "TAB",
                            onClick = { sendKeyCode(KeyEvent.KEYCODE_TAB) },
                            modifier = Modifier.weight(1f),
                        )
                        ExtraKey(
                            label = "CTRL",
                            modifier = Modifier.weight(1f),
                            active = modifiers.ctrl,
                            onClick = { modifiers.toggleCtrl() },
                            onLongClick = onCtrlLongPress,
                        )
                        ExtraKey(
                            label = "ALT",
                            modifier = Modifier.weight(1f),
                            active = modifiers.alt,
                            onClick = { modifiers.toggleAlt() },
                        )
                        ExtraKey(
                            label = "HOME",
                            onClick = { sendKeyCode(KeyEvent.KEYCODE_MOVE_HOME) },
                            modifier = Modifier.weight(1f),
                        )
                        ExtraKey(
                            label = "END",
                            onClick = { sendKeyCode(KeyEvent.KEYCODE_MOVE_END) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ExtraKey(label = "/", onClick = { writeText("/") }, modifier = Modifier.weight(0.8f))
                        ExtraKey(label = "-", onClick = { writeText("-") }, modifier = Modifier.weight(0.8f))
                        ExtraKey(label = "|", onClick = { writeText("|") }, modifier = Modifier.weight(0.8f))
                        ExtraKey(label = "~", onClick = { writeText("~") }, modifier = Modifier.weight(0.8f))
                        ExtraKey(label = ":", onClick = { writeText(":") }, modifier = Modifier.weight(0.8f))
                        ExtraKey(
                            label = stringResource(R.string.terminal_paste),
                            onClick = onPaste,
                            modifier = Modifier.weight(1.9f),
                        )
                        ExtraKey(
                            label = stringResource(R.string.terminal_snippets),
                            onClick = onSnippets,
                            modifier = Modifier.weight(2.6f),
                        )
                    }
                }
                Spacer(Modifier.width(4.dp))
                Column(
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    horizontalAlignment = Alignment.End,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ExtraKey(
                            label = "PGUP",
                            onClick = { sendKeyCode(KeyEvent.KEYCODE_PAGE_UP) },
                            modifier = Modifier.width(36.dp),
                            compactHorizontalPadding = true,
                        )
                        ExtraKey(
                            label = "↑",
                            onClick = { sendKeyCode(KeyEvent.KEYCODE_DPAD_UP) },
                            modifier = Modifier.width(36.dp),
                            compactHorizontalPadding = true,
                        )
                        ExtraKey(
                            label = "PGDN",
                            onClick = { sendKeyCode(KeyEvent.KEYCODE_PAGE_DOWN) },
                            modifier = Modifier.width(36.dp),
                            compactHorizontalPadding = true,
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ExtraKey(
                            label = "←",
                            onClick = { sendKeyCode(KeyEvent.KEYCODE_DPAD_LEFT) },
                            modifier = Modifier.width(36.dp),
                            compactHorizontalPadding = true,
                        )
                        ExtraKey(
                            label = "↓",
                            onClick = { sendKeyCode(KeyEvent.KEYCODE_DPAD_DOWN) },
                            modifier = Modifier.width(36.dp),
                            compactHorizontalPadding = true,
                        )
                        ExtraKey(
                            label = "→",
                            onClick = { sendKeyCode(KeyEvent.KEYCODE_DPAD_RIGHT) },
                            modifier = Modifier.width(36.dp),
                            compactHorizontalPadding = true,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ExtraKey(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    compactHorizontalPadding: Boolean = false,
) {
    val shape = RoundedCornerShape(6.dp)
    val background = if (active) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val foreground = if (active) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Surface(
        modifier = Modifier
            .then(modifier)
            .height(27.dp)
            .clip(shape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            ),
        shape = shape,
        color = background,
        contentColor = foreground,
        border = BorderStroke(
            width = 1.dp,
            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = if (compactHorizontalPadding) 2.dp else 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

private fun clipboardText(context: Context): String? {
    val manager = context.getSystemService(ClipboardManager::class.java) ?: return null
    if (!manager.hasPrimaryClip()) return null
    val clip = manager.primaryClip ?: return null
    if (clip.itemCount == 0) return null
    return clip.getItemAt(0).coerceToText(context)?.toString()
}
