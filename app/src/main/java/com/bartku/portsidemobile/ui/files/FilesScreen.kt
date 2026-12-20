package com.bartku.portsidemobile.ui.files

import android.content.ClipData
import android.content.ClipboardManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bartku.portsidemobile.AppContainer
import com.bartku.portsidemobile.R
import com.bartku.portsidemobile.data.model.Host
import com.bartku.portsidemobile.data.repository.Favorite
import com.bartku.portsidemobile.ssh.RemoteFileEntry
import com.bartku.portsidemobile.ui.components.CompactTopBar
import com.bartku.portsidemobile.ui.components.HostGroupHeader
import com.bartku.portsidemobile.ui.components.HostPickerStatus
import com.bartku.portsidemobile.ui.components.HostStatusDot
import com.bartku.portsidemobile.ui.components.PickerSearchField
import com.bartku.portsidemobile.ui.components.filterHostsForPicker
import com.bartku.portsidemobile.ui.components.groupHostsForPicker
import com.bartku.portsidemobile.ui.components.rememberCollapsedGroups
import com.bartku.portsidemobile.ui.components.rememberHostPickerStatuses
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch

internal enum class FilesBackAction {
    GoUp,
    ShowPicker,
    CloseFavorites,
}

internal fun decideFilesBack(
    state: FilesUiState,
    favoritesVisible: Boolean,
    pickerVisible: Boolean,
): FilesBackAction? = when {
    favoritesVisible -> FilesBackAction.CloseFavorites
    pickerVisible || state.sessionId == null -> null
    state.isLoading || state.path.isEmpty() || state.path == "/" || state.path == state.homePath ->
        FilesBackAction.ShowPicker
    else -> FilesBackAction.GoUp
}

@Composable
fun FilesRoute(
    container: AppContainer,
    hostId: Long,
    viewModel: FilesViewModel,
    onOpenDrawer: () -> Unit,
    onAddHost: () -> Unit = {},
    onOpenTerminal: (Long) -> Unit = {},
    showHiddenFiles: Boolean = false,
    onShowHiddenFilesChange: (Boolean) -> Unit = {},
) {
    val hosts by viewModel.hosts.collectAsStateWithLifecycle()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val pickerRequested by viewModel.showPicker.collectAsStateWithLifecycle()
    val hostPicker = pickerRequested || state.sessionId == null
    val hostPickerStatuses = rememberHostPickerStatuses(
        hosts = hosts,
        networkProbe = container.networkProbe,
        settingsRepository = container.settingsRepository,
    )
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(hostId) {
        if (hostId > 0L) viewModel.openHost(hostId)
    }
    LaunchedEffect(showHiddenFiles) {
        viewModel.setShowHiddenFiles(showHiddenFiles)
    }
    LaunchedEffect(state.error, state.message) {
        val text = state.error ?: state.message
        if (text != null) {
            snackbar.showSnackbar(text)
            viewModel.clearMessage()
        }
    }

    var showNewFolder by remember { mutableStateOf(false) }
    var showNewFile by remember { mutableStateOf(false) }
    var renameEntry by remember { mutableStateOf<RemoteFileEntry?>(null) }
    var deleteEntry by remember { mutableStateOf<RemoteFileEntry?>(null) }
    var editingEntry by remember { mutableStateOf<RemoteFileEntry?>(null) }
    var editingText by remember { mutableStateOf("") }
    var pendingDownload by remember { mutableStateOf<RemoteFileEntry?>(null) }
    var favoritesVisible by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(state.sessionId) {
        favoritesVisible = false
    }
    LaunchedEffect(hostPicker) {
        if (hostPicker) favoritesVisible = false
    }

    val uploadLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val name = uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { "upload.bin" } ?: "upload.bin"
            viewModel.upload(uri, name)
        }
    }
    val downloadLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri: Uri? ->
        val entry = pendingDownload
        pendingDownload = null
        if (uri != null && entry != null) viewModel.download(entry, uri)
    }

    BackHandler(enabled = favoritesVisible) {
        favoritesVisible = false
    }
    BackHandler(enabled = !favoritesVisible && !hostPicker && state.sessionId != null) {
        when (decideFilesBack(state, favoritesVisible = false, pickerVisible = false)) {
            FilesBackAction.GoUp -> viewModel.goUp()
            FilesBackAction.ShowPicker -> viewModel.requestPicker()
            FilesBackAction.CloseFavorites, null -> Unit
        }
    }

    FilesScreen(
        hosts = hosts,
        state = state,
        snackbarHostState = snackbar,
        hostStatuses = hostPickerStatuses.statuses,
        hostsRefreshing = hostPickerStatuses.isRefreshing,
        onRefreshHosts = hostPickerStatuses.refresh,
        favorites = favorites,
        favoritesVisible = favoritesVisible,
        pickerVisible = hostPicker,
        sessions = sessions,
        onFavoritesVisibleChange = { favoritesVisible = it },
        onAddFavorite = viewModel::addFavorite,
        onRemoveFavorite = viewModel::removeFavorite,
        onOpenFavorite = { favorite ->
            if (favorite.isDirectory) {
                viewModel.openFavoriteDirectory(favorite.path) {
                    favoritesVisible = false
                }
            } else {
                viewModel.openFavoriteFile(favorite.path) { entry ->
                    if (entry != null) {
                        favoritesVisible = false
                        viewModel.readText(entry) { text ->
                            editingEntry = entry
                            editingText = text
                        }
                    }
                }
            }
        },
        onOpenDrawer = onOpenDrawer,
        onAddHost = onAddHost,
        onSelectHost = { viewModel.openHostFromPicker(it.id) },
        onBack = viewModel::goUp,
        onHome = viewModel::goHome,
        onOpenTerminal = { state.hostId?.let(onOpenTerminal) },
        onSelectSession = viewModel::selectSession,
        onRenameSession = viewModel::renameSession,
        onCloseSession = viewModel::closeSession,
        onCloseAllSessions = viewModel::closeAllSessions,
        onNewSession = viewModel::requestPicker,
        onRefresh = viewModel::refresh,
        onSearch = viewModel::search,
        onNavigateToPath = viewModel::openAncestorDirectory,
        onOpenDirectory = viewModel::openDirectory,
        onEdit = { entry ->
            viewModel.readText(entry) { text ->
                editingEntry = entry
                editingText = text
            }
        },
        onDownload = { entry ->
            pendingDownload = entry
            downloadLauncher.launch(entry.name)
        },
        onRename = { renameEntry = it },
        onDelete = { deleteEntry = it },
        onUpload = { uploadLauncher.launch(arrayOf("*/*")) },
        onNewFolder = { showNewFolder = true },
        onNewFile = { showNewFile = true },
        showHiddenFiles = showHiddenFiles,
        onShowHiddenFilesChange = onShowHiddenFilesChange,
    )

    if (showNewFolder) {
        TextInputDialog(
            title = stringResource(R.string.files_new_folder),
            label = stringResource(R.string.files_name),
            initial = "",
            confirmLabel = stringResource(R.string.action_save),
            onDismiss = { showNewFolder = false },
            onConfirm = { name ->
                showNewFolder = false
                viewModel.createFolder(name)
            },
        )
    }

    if (showNewFile) {
        TextInputDialog(
            title = stringResource(R.string.files_new_file),
            label = stringResource(R.string.files_name),
            initial = "",
            confirmLabel = stringResource(R.string.files_create),
            onDismiss = { showNewFile = false },
            onConfirm = { name ->
                showNewFile = false
                viewModel.createTextFile(name) { created ->
                    editingEntry = created
                    editingText = ""
                }
            },
        )
    }

    renameEntry?.let { entry ->
        TextInputDialog(
            title = stringResource(R.string.files_rename),
            label = stringResource(R.string.files_name),
            initial = entry.name,
            confirmLabel = stringResource(R.string.action_save),
            onDismiss = { renameEntry = null },
            onConfirm = { name ->
                renameEntry = null
                viewModel.rename(entry, name)
            },
        )
    }

    deleteEntry?.let { entry ->
        AlertDialog(
            onDismissRequest = { deleteEntry = null },
            title = { Text(stringResource(R.string.files_delete_title)) },
            text = { Text(stringResource(R.string.files_delete_body, entry.name)) },
            confirmButton = {
                TextButton(onClick = {
                    deleteEntry = null
                    viewModel.delete(entry)
                }) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteEntry = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    editingEntry?.let { entry ->
        AlertDialog(
            onDismissRequest = { editingEntry = null },
            title = { Text(entry.name) },
            text = {
                OutlinedTextField(
                    value = editingText,
                    onValueChange = { editingText = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 140.dp, max = 260.dp),
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val target = entry
                    editingEntry = null
                    viewModel.writeText(target, editingText) {}
                }) {
                    Text(stringResource(R.string.files_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { editingEntry = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FilesScreen(
    hosts: List<Host>,
    state: FilesUiState,
    snackbarHostState: SnackbarHostState,
    hostStatuses: Map<Long, HostPickerStatus> = emptyMap(),
    hostsRefreshing: Boolean = false,
    onRefreshHosts: () -> Unit = {},
    favorites: List<Favorite> = emptyList(),
    favoritesVisible: Boolean = false,
    pickerVisible: Boolean = false,
    sessions: List<FilesSessionSummary> = emptyList(),
    onFavoritesVisibleChange: (Boolean) -> Unit = {},
    onAddFavorite: (RemoteFileEntry) -> Unit = {},
    onRemoveFavorite: (String) -> Unit = {},
    onOpenFavorite: (Favorite) -> Unit = {},
    onOpenDrawer: () -> Unit,
    onAddHost: () -> Unit,
    onSelectHost: (Host) -> Unit,
    onBack: () -> Unit,
    onHome: () -> Unit = {},
    onOpenTerminal: () -> Unit = {},
    onSelectSession: (String) -> Unit = {},
    onRenameSession: (String, String?) -> Unit = { _, _ -> },
    onCloseSession: (String) -> Unit = {},
    onCloseAllSessions: () -> Unit = {},
    onNewSession: () -> Unit = {},
    onRefresh: () -> Unit,
    onSearch: (String) -> Unit = {},
    onNavigateToPath: (String) -> Unit = {},
    onOpenDirectory: (RemoteFileEntry) -> Unit,
    onEdit: (RemoteFileEntry) -> Unit,
    onDownload: (RemoteFileEntry) -> Unit,
    onRename: (RemoteFileEntry) -> Unit,
    onDelete: (RemoteFileEntry) -> Unit,
    onUpload: () -> Unit,
    onNewFolder: () -> Unit,
    onNewFile: () -> Unit,
    showHiddenFiles: Boolean = false,
    onShowHiddenFilesChange: (Boolean) -> Unit = {},
) {
    var fabExpanded by remember { mutableStateOf(false) }
    var sessionsSheetOpen by remember { mutableStateOf(false) }
    var renameSessionId by remember { mutableStateOf<String?>(null) }
    var searchVisible by rememberSaveable { mutableStateOf(false) }
    var searchInput by rememberSaveable { mutableStateOf("") }
    var hostSearchVisible by rememberSaveable { mutableStateOf(false) }
    var hostSearchQuery by rememberSaveable { mutableStateOf("") }
    var favoritesSearchVisible by rememberSaveable { mutableStateOf(false) }
    var favoritesSearchQuery by rememberSaveable { mutableStateOf("") }
    val canBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val hostPicker = pickerVisible || state.hostName == null
    val showFolderActions = !hostPicker && !state.isLoading && !favoritesVisible
    val scrimInteraction = remember { MutableInteractionSource() }
    val favoritePaths = remember(favorites) { favorites.map { it.path }.toSet() }
    val showingSearch = !hostPicker && !favoritesVisible && state.searchQuery.isNotBlank()
    val context = LocalContext.current
    val snackbarScope = rememberCoroutineScope()
    val copiedMessage = stringResource(R.string.files_path_copied)
    val hiddenShownMessage = stringResource(R.string.files_hidden_shown)
    val hiddenHiddenMessage = stringResource(R.string.files_hidden_hidden)
    val copyPath: (RemoteFileEntry) -> Unit = { entry ->
        context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(
            ClipData.newPlainText(entry.name, entry.path),
        )
        snackbarScope.launch { snackbarHostState.showSnackbar(copiedMessage) }
    }

    val closeSearch: () -> Unit = {
        searchVisible = false
        searchInput = ""
        if (state.searchQuery.isNotEmpty()) onSearch("")
    }
    val closeFavoritesSearch: () -> Unit = {
        favoritesSearchVisible = false
        favoritesSearchQuery = ""
    }

    val visibleFavorites = remember(favorites, favoritesSearchQuery) {
        val query = favoritesSearchQuery.trim()
        if (query.isEmpty()) {
            favorites
        } else {
            favorites.filter { favorite ->
                favorite.name.contains(query, ignoreCase = true) ||
                    favorite.path.contains(query, ignoreCase = true)
            }
        }
    }

    LaunchedEffect(state.path, state.sessionId, hostPicker) {
        fabExpanded = false
        searchVisible = false
        searchInput = ""
        if (state.searchQuery.isNotEmpty()) onSearch("")
    }
    LaunchedEffect(state.isLoading) {
        if (state.isLoading) fabExpanded = false
    }
    LaunchedEffect(favoritesVisible) {
        if (favoritesVisible) {
            fabExpanded = false
            searchVisible = false
            searchInput = ""
            if (state.searchQuery.isNotEmpty()) onSearch("")
        } else {
            favoritesSearchVisible = false
            favoritesSearchQuery = ""
        }
    }
    LaunchedEffect(hostPicker) {
        if (hostPicker) {
            fabExpanded = false
            hostSearchVisible = false
            hostSearchQuery = ""
        }
    }
    BackHandler(enabled = fabExpanded) {
        fabExpanded = false
    }
    BackHandler(enabled = favoritesVisible && favoritesSearchVisible) {
        closeFavoritesSearch()
    }
    BackHandler(enabled = searchVisible && !hostPicker && !favoritesVisible) {
        closeSearch()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (fabExpanded && canBlur) {
                        Modifier.blur(10.dp)
                    } else {
                        Modifier
                    },
                ),
        ) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                topBar = {
                    CompactTopBar(
                        title = stringResource(
                            if (favoritesVisible && !hostPicker) {
                                R.string.files_favorites
                            } else {
                                R.string.nav_files
                            },
                        ),
                        subtitle = if (!hostPicker) state.hostName else null,
                        onOpenDrawer = onOpenDrawer,
                    ) {
                        if (hostPicker) {
                            if (sessions.isNotEmpty()) {
                                FilesSessionsBadgeButton(
                                    count = sessions.size,
                                    onClick = { sessionsSheetOpen = true },
                                )
                            }
                            if (hosts.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        if (hostSearchVisible) {
                                            hostSearchVisible = false
                                            hostSearchQuery = ""
                                        } else {
                                            hostSearchVisible = true
                                        }
                                    },
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = stringResource(R.string.picker_search),
                                        tint = if (hostSearchVisible) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onBackground
                                        },
                                    )
                                }
                            }
                        } else if (favoritesVisible) {
                            IconButton(
                                onClick = {
                                    if (favoritesSearchVisible) {
                                        closeFavoritesSearch()
                                    } else {
                                        favoritesSearchVisible = true
                                    }
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = stringResource(R.string.files_favorites_search_toggle),
                                    tint = if (favoritesSearchVisible) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onBackground
                                    },
                                )
                            }
                        } else {
                            FilesUpButton(
                                canGoUp = state.path != "/" && state.path.isNotEmpty(),
                                onBack = onBack,
                                onHome = onHome,
                            )
                            IconButton(onClick = onOpenTerminal) {
                                Icon(
                                    imageVector = Icons.Rounded.Terminal,
                                    contentDescription = stringResource(R.string.files_open_terminal),
                                )
                            }
                            FilesSessionsBadgeButton(
                                count = sessions.size,
                                onClick = { sessionsSheetOpen = true },
                            )
                        }
                    }
                },
                floatingActionButton = {
                    if (hostPicker) {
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
                        .padding(padding),
                ) {
                    if (favoritesVisible && favoritesSearchVisible) {
                        FilesSearchField(
                            query = favoritesSearchQuery,
                            placeholder = stringResource(R.string.files_favorites_search_placeholder),
                            onQueryChange = { favoritesSearchQuery = it },
                            onClose = closeFavoritesSearch,
                        )
                    }
                    if (!hostPicker && !favoritesVisible && searchVisible) {
                        FilesSearchField(
                            query = searchInput,
                            placeholder = stringResource(R.string.files_search_placeholder),
                            onQueryChange = {
                                searchInput = it
                                onSearch(it)
                            },
                            onClose = closeSearch,
                        )
                    }
                    if (!hostPicker && !favoritesVisible && state.path.isNotEmpty()) {
                        FilesPathBreadcrumb(
                            path = state.path,
                            onNavigateToPath = onNavigateToPath,
                        )
                    }
                    if (state.busy && !hostPicker) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    if (hostPicker) {
                        HostListForFiles(
                            hosts = hosts,
                            hostStatuses = hostStatuses,
                            hostsRefreshing = hostsRefreshing,
                            onRefreshHosts = onRefreshHosts,
                            searchVisible = hostSearchVisible,
                            searchQuery = hostSearchQuery,
                            onSearchQueryChange = { hostSearchQuery = it },
                            onSelectHost = onSelectHost,
                        )
                    } else if (state.isLoading) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    } else if (favoritesVisible) {
                        FavoritesList(
                            favorites = visibleFavorites,
                            isSearchActive = favoritesSearchQuery.isNotBlank(),
                            onOpenFavorite = onOpenFavorite,
                            onRemoveFavorite = onRemoveFavorite,
                        )
                    } else if (showingSearch) {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (state.isSearching) {
                                item {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 4.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = stringResource(R.string.files_search_searching),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                            if (!state.isSearching && state.searchResults.isEmpty()) {
                                item {
                                    Text(
                                        text = stringResource(R.string.files_search_empty),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(16.dp),
                                    )
                                }
                            }
                            items(state.searchResults, key = { it.entry.path }) { result ->
                                val entry = result.entry
                                val isFavorite = entry.path in favoritePaths
                                FileRow(
                                    entry = entry,
                                    isFavorite = isFavorite,
                                    searchPath = result.relativePath,
                                    onClick = {
                                        if (entry.isDirectory) {
                                            closeSearch()
                                            onOpenDirectory(entry)
                                        }
                                    },
                                    onEdit = { onEdit(entry) },
                                    onDownload = { onDownload(entry) },
                                    onCopyPath = { copyPath(entry) },
                                    onToggleFavorite = {
                                        if (isFavorite) {
                                            onRemoveFavorite(entry.path)
                                        } else {
                                            onAddFavorite(entry)
                                        }
                                    },
                                    onRename = { onRename(entry) },
                                    onDelete = { onDelete(entry) },
                                )
                            }
                        }
                    } else {
                        PullToRefreshBox(
                            isRefreshing = state.refreshing,
                            onRefresh = onRefresh,
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (state.entries.isEmpty()) {
                                    item {
                                        Text(
                                            text = stringResource(R.string.files_empty),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(16.dp),
                                        )
                                    }
                                }
                                items(state.entries, key = { it.path }) { entry ->
                                    val isFavorite = entry.path in favoritePaths
                                    FileRow(
                                        entry = entry,
                                        isFavorite = isFavorite,
                                        onClick = {
                                            if (entry.isDirectory) {
                                                onOpenDirectory(entry)
                                            }
                                        },
                                        onEdit = { onEdit(entry) },
                                        onDownload = { onDownload(entry) },
                                        onCopyPath = { copyPath(entry) },
                                        onToggleFavorite = {
                                            if (isFavorite) {
                                                onRemoveFavorite(entry.path)
                                            } else {
                                                onAddFavorite(entry)
                                            }
                                        },
                                        onRename = { onRename(entry) },
                                        onDelete = { onDelete(entry) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (fabExpanded && !favoritesVisible && !hostPicker) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.28f))
                    .clickable(
                        interactionSource = scrimInteraction,
                        indication = null,
                    ) {
                        fabExpanded = false
                    },
            )
        }

        if (showFolderActions) {
            FilesFabMenu(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(16.dp),
                expanded = fabExpanded,
                actionsEnabled = !state.busy,
                onToggle = { fabExpanded = !fabExpanded },
                onUpload = {
                    fabExpanded = false
                    onUpload()
                },
                onNewFolder = {
                    fabExpanded = false
                    onNewFolder()
                },
                onNewFile = {
                    fabExpanded = false
                    onNewFile()
                },
                onSearch = {
                    fabExpanded = false
                    searchVisible = true
                    searchInput = ""
                    if (state.searchQuery.isNotEmpty()) onSearch("")
                },
                onFavorites = {
                    fabExpanded = false
                    onFavoritesVisibleChange(true)
                },
                showHiddenFiles = showHiddenFiles,
                onToggleHidden = {
                    fabExpanded = false
                    onShowHiddenFilesChange(!showHiddenFiles)
                    snackbarScope.launch {
                        snackbarHostState.showSnackbar(
                            if (showHiddenFiles) hiddenHiddenMessage else hiddenShownMessage,
                        )
                    }
                },
            )
        }
    }

    if (sessionsSheetOpen) {
        FilesSessionsSheet(
            sessions = sessions,
            activeSessionId = state.sessionId,
            onSelect = { sessionId ->
                sessionsSheetOpen = false
                onSelectSession(sessionId)
            },
            onRename = { sessionId ->
                sessionsSheetOpen = false
                renameSessionId = sessionId
            },
            onClose = onCloseSession,
            onCloseAll = {
                sessionsSheetOpen = false
                onCloseAllSessions()
            },
            onNewSession = {
                sessionsSheetOpen = false
                onNewSession()
            },
            onDismiss = { sessionsSheetOpen = false },
        )
    }

    val renameSession = renameSessionId?.let { id -> sessions.firstOrNull { it.id == id } }
    if (renameSession != null) {
        TextInputDialog(
            title = stringResource(R.string.files_rename_session),
            label = stringResource(R.string.files_name),
            initial = renameSession.displayName,
            confirmLabel = stringResource(R.string.action_save),
            onDismiss = { renameSessionId = null },
            onConfirm = { name ->
                renameSessionId = null
                onRenameSession(renameSession.id, name)
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FilesUpButton(
    canGoUp: Boolean,
    onBack: () -> Unit,
    onHome: () -> Unit,
) {
    val contentColor = LocalContentColor.current
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .combinedClickable(
                role = Role.Button,
                onClickLabel = stringResource(R.string.files_parent),
                onLongClickLabel = stringResource(R.string.files_home_action),
                onClick = { if (canGoUp) onBack() },
                onLongClick = onHome,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.ArrowUpward,
            contentDescription = stringResource(R.string.files_parent),
            tint = if (canGoUp) contentColor else contentColor.copy(alpha = 0.38f),
        )
    }
}

@Composable
private fun FilesSessionsBadgeButton(
    count: Int,
    onClick: () -> Unit,
) {
    val description = if (count > 0) {
        stringResource(R.string.files_sessions_count, count)
    } else {
        stringResource(R.string.files_sessions)
    }
    IconButton(onClick = onClick) {
        BadgedBox(
            badge = {
                if (count > 0) {
                    Badge {
                        Text(text = if (count > 99) "99+" else count.toString())
                    }
                }
            },
        ) {
            Icon(
                imageVector = Icons.Rounded.Layers,
                contentDescription = description,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilesSessionsSheet(
    sessions: List<FilesSessionSummary>,
    activeSessionId: String?,
    onSelect: (String) -> Unit,
    onRename: (String) -> Unit,
    onClose: (String) -> Unit,
    onCloseAll: () -> Unit,
    onNewSession: () -> Unit,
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
                    text = stringResource(R.string.files_sessions_title),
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
            if (sessions.isNotEmpty()) {
                TextButton(
                    onClick = onCloseAll,
                    modifier = Modifier.align(Alignment.End),
                ) {
                    Text(
                        text = stringResource(R.string.files_sessions_close_all),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            if (sessions.isEmpty()) {
                Text(
                    text = stringResource(R.string.files_sessions_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(sessions, key = { it.id }) { session ->
                        FilesSessionRow(
                            session = session,
                            selected = session.id == activeSessionId,
                            onSelect = { onSelect(session.id) },
                            onRename = { onRename(session.id) },
                            onClose = { onClose(session.id) },
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = onNewSession,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 12.dp),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.files_new_session))
            }
        }
    }
}

@Composable
private fun FilesSessionRow(
    session: FilesSessionSummary,
    selected: Boolean,
    onSelect: () -> Unit,
    onRename: () -> Unit,
    onClose: () -> Unit,
) {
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
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (session.isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                )
            } else {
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
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = session.displayName.ifBlank { session.hostName },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = when {
                        session.isLoading -> stringResource(R.string.files_session_loading)
                        session.path.isNotEmpty() -> session.path
                        else -> session.address
                    },
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = if (session.path.isNotEmpty() && !session.isLoading) {
                            FontFamily.Monospace
                        } else {
                            FontFamily.Default
                        },
                    ),
                    color = if (session.hasError) {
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
                    contentDescription = stringResource(R.string.files_rename_session),
                    modifier = Modifier.size(18.dp),
                )
            }
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.files_close_session),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun FileRow(
    entry: RemoteFileEntry,
    isFavorite: Boolean,
    searchPath: String? = null,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDownload: () -> Unit,
    onCopyPath: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuExpanded by remember(entry.path) { mutableStateOf(false) }
    val locale = LocalConfiguration.current.locales[0]
    val dateLabel = remember(entry.modifiedEpochSeconds, locale) {
        formatFileDate(entry.modifiedEpochSeconds, locale)
    }
    val metadataLabel = listOfNotNull(
        dateLabel.takeIf { it.isNotEmpty() },
        entry.permissions,
    ).joinToString(" · ")
    Surface(
        onClick = {
            if (entry.isDirectory) {
                onClick()
            } else {
                menuExpanded = true
            }
        },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 2.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (entry.isDirectory) Icons.Rounded.Folder else Icons.Rounded.InsertDriveFile,
                contentDescription = null,
                tint = if (entry.isDirectory) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (searchPath != null) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = searchPath,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (metadataLabel.isNotEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = metadataLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (!entry.isDirectory) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = formatSize(entry.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            if (isFavorite) {
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Rounded.Star,
                    contentDescription = stringResource(R.string.files_favorite_indicator),
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(18.dp),
                )
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.files_actions))
                }
                FileActionMenu(
                    expanded = menuExpanded,
                    entry = entry,
                    isFavorite = isFavorite,
                    onDismiss = { menuExpanded = false },
                    onEdit = {
                        menuExpanded = false
                        onEdit()
                    },
                    onDownload = {
                        menuExpanded = false
                        onDownload()
                    },
                    onCopyPath = {
                        menuExpanded = false
                        onCopyPath()
                    },
                    onToggleFavorite = {
                        menuExpanded = false
                        onToggleFavorite()
                    },
                    onRename = {
                        menuExpanded = false
                        onRename()
                    },
                    onDelete = {
                        menuExpanded = false
                        onDelete()
                    },
                )
            }
        }
    }
}

@Composable
private fun FileActionMenu(
    expanded: Boolean,
    entry: RemoteFileEntry,
    isFavorite: Boolean,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDownload: () -> Unit,
    onCopyPath: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(18.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 0.dp,
        shadowElevation = 8.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        if (!entry.isDirectory) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.files_edit)) },
                leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                onClick = onEdit,
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.files_download)) },
                leadingIcon = { Icon(Icons.Rounded.Download, contentDescription = null) },
                onClick = onDownload,
            )
        }
        DropdownMenuItem(
            text = { Text(stringResource(R.string.files_copy_path)) },
            leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
            onClick = onCopyPath,
        )
        DropdownMenuItem(
            text = {
                Text(
                    stringResource(
                        if (isFavorite) R.string.files_remove_favorite else R.string.files_add_favorite,
                    ),
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    contentDescription = null,
                )
            },
            onClick = onToggleFavorite,
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.files_rename)) },
            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
            onClick = onRename,
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) },
            leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            onClick = onDelete,
        )
    }
}

@Composable
private fun FilesFabMenu(
    expanded: Boolean,
    actionsEnabled: Boolean,
    onToggle: () -> Unit,
    onUpload: () -> Unit,
    onNewFolder: () -> Unit,
    onNewFile: () -> Unit,
    onSearch: () -> Unit,
    onFavorites: () -> Unit,
    showHiddenFiles: Boolean,
    onToggleHidden: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 45f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "fabIconRotation",
    )
    val menuLabel = stringResource(R.string.files_menu_title)
    val labelStyle = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val labelWidth = with(density) {
        textMeasurer.measure(text = menuLabel, style = labelStyle).size.width.toDp()
    }
    val labelSlot by animateDpAsState(
        targetValue = if (expanded) labelWidth + 8.dp else 0.dp,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "fabLabelSlot",
    )
    val fabWidth = 56.dp + labelSlot
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
    ) {
        StaggeredMiniFab(
            visible = expanded,
            delayMillis = 250,
            label = stringResource(R.string.files_new_file),
            icon = Icons.Rounded.NoteAdd,
            enabled = actionsEnabled,
            onClick = onNewFile,
        )
        StaggeredMiniFab(
            visible = expanded,
            delayMillis = 200,
            label = stringResource(R.string.files_new_folder),
            icon = Icons.Rounded.CreateNewFolder,
            enabled = actionsEnabled,
            onClick = onNewFolder,
        )
        StaggeredMiniFab(
            visible = expanded,
            delayMillis = 150,
            label = stringResource(R.string.files_upload),
            icon = Icons.Rounded.FileUpload,
            enabled = actionsEnabled,
            onClick = onUpload,
        )
        StaggeredMiniFab(
            visible = expanded,
            delayMillis = 100,
            label = stringResource(R.string.files_search),
            icon = Icons.Rounded.Search,
            enabled = true,
            onClick = onSearch,
        )
        StaggeredMiniFab(
            visible = expanded,
            delayMillis = 50,
            label = stringResource(R.string.files_favorites),
            icon = Icons.Rounded.StarBorder,
            enabled = true,
            onClick = onFavorites,
        )
        StaggeredMiniFab(
            visible = expanded,
            delayMillis = 0,
            label = stringResource(R.string.files_hidden_files),
            icon = if (showHiddenFiles) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
            contentDescription = stringResource(
                if (showHiddenFiles) R.string.files_hide_hidden else R.string.files_show_hidden,
            ),
            enabled = true,
            onClick = onToggleHidden,
        )
        Surface(
            onClick = onToggle,
            modifier = Modifier
                .width(fabWidth)
                .height(56.dp)
                .semantics { role = Role.Button },
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shadowElevation = 6.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(
                        if (expanded) R.string.files_menu_collapse else R.string.files_menu_expand,
                    ),
                    modifier = Modifier
                        .size(24.dp)
                        .graphicsLayer { rotationZ = rotation },
                )
                Box(
                    modifier = Modifier
                        .width(labelSlot)
                        .clipToBounds(),
                ) {
                    Text(
                        text = menuLabel,
                        style = labelStyle,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun StaggeredMiniFab(
    visible: Boolean,
    delayMillis: Int,
    label: String,
    icon: ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
    contentDescription: String = label,
) {
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(
            animationSpec = tween(
                durationMillis = 320,
                delayMillis = delayMillis,
                easing = FastOutSlowInEasing,
            ),
            initialOffsetY = { fullHeight -> fullHeight + 16 },
        ) +
            fadeIn(tween(durationMillis = 160, delayMillis = delayMillis)),
        exit = slideOutVertically(
            animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
            targetOffsetY = { fullHeight -> fullHeight + 8 },
        ) +
            fadeOut(tween(durationMillis = 120)),
    ) {
        Row(
            modifier = Modifier.padding(bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            ) {
                Text(
                    text = label,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Surface(
                onClick = onClick,
                enabled = enabled,
                modifier = Modifier
                    .size(48.dp)
                    .semantics { role = Role.Button },
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                shadowElevation = 4.dp,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = contentDescription,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun TextInputDialog(
    title: String,
    label: String,
    initial: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var value by remember(initial) { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                label = { Text(label) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(value) }, enabled = value.isNotBlank()) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

internal data class FilesBreadcrumbSegment(
    val label: String,
    val path: String,
)

internal fun filesBreadcrumbSegments(path: String): List<FilesBreadcrumbSegment> {
    val normalizedPath = path.trim().replace(Regex("/+$"), "").ifEmpty { "/" }
    val segments = normalizedPath.split('/').filter { it.isNotEmpty() && it != "." }
    val breadcrumbs = mutableListOf(FilesBreadcrumbSegment(label = "/", path = "/"))
    var currentPath = ""
    segments.forEach { segment ->
        currentPath = if (currentPath.isEmpty()) "/$segment" else "$currentPath/$segment"
        breadcrumbs += FilesBreadcrumbSegment(label = segment, path = currentPath)
    }
    return breadcrumbs
}

@Composable
private fun FilesPathBreadcrumb(
    path: String,
    onNavigateToPath: (String) -> Unit,
) {
    val breadcrumbs = remember(path) { filesBreadcrumbSegments(path) }
    val scrollState = rememberScrollState()
    LaunchedEffect(path) {
        scrollState.scrollTo(scrollState.maxValue)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .horizontalScroll(scrollState)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        breadcrumbs.forEachIndexed { index, segment ->
            if (index > 1) {
                Text(
                    text = "/",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.padding(horizontal = 3.dp),
                )
            }
            val canNavigate = segment.path != path && index < breadcrumbs.lastIndex
            val segmentDescription = when {
                segment.path == "/" -> stringResource(R.string.files_breadcrumb_root)
                else -> stringResource(R.string.files_breadcrumb_navigate, segment.label)
            }
            Box(
                modifier = Modifier
                    .height(48.dp)
                    .then(
                        if (canNavigate) {
                            Modifier.clickable(role = Role.Button) {
                                onNavigateToPath(segment.path)
                            }
                        } else {
                            Modifier
                        },
                    )
                    .padding(horizontal = 3.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = segment.label,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = if (canNavigate) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    modifier = if (canNavigate) {
                        Modifier.semantics {
                            contentDescription = segmentDescription
                        }
                    } else {
                        Modifier
                    },
                )
            }
        }
    }
}

@Composable
private fun FilesSearchField(
    query: String,
    placeholder: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        placeholder = { Text(placeholder) },
        leadingIcon = {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
            )
        },
        trailingIcon = {
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.files_search_close),
                )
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HostListForFiles(
    hosts: List<Host>,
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
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.terminal_no_hosts),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.terminal_no_hosts_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                    Text(
                        text = stringResource(R.string.files_choose_host),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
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
                    item(key = "files-group-$groupName") {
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
                            Surface(
                                onClick = { onSelectHost(host) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(host.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            text = "${host.address}:${host.port}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontFamily = FontFamily.Monospace,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    HostStatusDot(status = hostStatuses[host.id] ?: HostPickerStatus.CHECKING)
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
private fun FavoritesList(
    favorites: List<Favorite>,
    isSearchActive: Boolean,
    onOpenFavorite: (Favorite) -> Unit,
    onRemoveFavorite: (String) -> Unit,
) {
    if (favorites.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (isSearchActive) {
                Text(
                    text = stringResource(R.string.files_favorites_search_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Rounded.StarBorder,
                        contentDescription = null,
                        modifier = Modifier.size(56.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.files_favorites_empty_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.files_favorites_empty_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(favorites, key = { it.path }) { favorite ->
            Surface(
                onClick = { onOpenFavorite(favorite) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = 2.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (favorite.isDirectory) Icons.Rounded.Folder else Icons.Rounded.InsertDriveFile,
                        contentDescription = null,
                        tint = if (favorite.isDirectory) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = favorite.name,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = favorite.path,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = { onRemoveFavorite(favorite.path) }) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = stringResource(R.string.files_remove_favorite),
                            tint = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                }
            }
        }
    }
}

private fun formatSize(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
    else -> "$bytes B"
}

private fun formatFileDate(epochSeconds: Long, locale: Locale): String {
    if (epochSeconds <= 0L) return ""
    val zone = ZoneId.systemDefault()
    val dateTime = ZonedDateTime.ofInstant(Instant.ofEpochSecond(epochSeconds), zone)
    val now = ZonedDateTime.now(zone)
    val isPolish = locale.language == "pl"
    val pattern = when {
        dateTime.year == now.year && isPolish -> "d MMM HH:mm"
        dateTime.year == now.year -> "MMM d, HH:mm"
        isPolish -> "d MMM yyyy, HH:mm"
        else -> "MMM d, yyyy, HH:mm"
    }
    return DateTimeFormatter.ofPattern(pattern, locale).format(dateTime)
}
