package com.bartku.portsidemobile.ui

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Badge
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.bartku.portsidemobile.AppContainer
import com.bartku.portsidemobile.R
import com.bartku.portsidemobile.ShortcutDestination
import com.bartku.portsidemobile.data.settings.AppSettings
import com.bartku.portsidemobile.ui.components.HostKeyDialog
import com.bartku.portsidemobile.ui.components.PortsideLogo
import com.bartku.portsidemobile.ui.dashboard.DashboardRoute
import com.bartku.portsidemobile.ui.files.FilesRoute
import com.bartku.portsidemobile.ui.files.FilesViewModel
import com.bartku.portsidemobile.ui.hosts.HostFormRoute
import com.bartku.portsidemobile.ui.settings.SettingsScreen
import com.bartku.portsidemobile.ui.settings.SettingsViewModel
import com.bartku.portsidemobile.ui.terminal.TerminalRoute
import kotlinx.coroutines.launch

private data class TopLevelDestination(
    val route: String,
    val labelRes: Int,
    val icon: ImageVector,
)

private val topLevelDestinations = listOf(
    TopLevelDestination("dashboard", R.string.nav_dashboard, Icons.Rounded.Dashboard),
    TopLevelDestination("sessions", R.string.nav_sessions, Icons.Rounded.Terminal),
    TopLevelDestination("files", R.string.nav_files, Icons.Rounded.Folder),
    TopLevelDestination("settings", R.string.nav_settings, Icons.Rounded.Settings),
)

@Composable
fun PortsideApp(
    container: AppContainer,
    settings: AppSettings,
    settingsViewModel: SettingsViewModel,
    shortcutDestination: ShortcutDestination? = null,
    onShortcutHandled: () -> Unit = {},
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val currentBaseRoute = currentRoute?.substringBefore('?')
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val filesViewModel: FilesViewModel = viewModel(
        factory = FilesViewModel.factory(
            hostRepository = container.hostRepository,
            favoriteRepository = container.favoriteRepository,
            manager = container.filesSessionManager,
        ),
    )
    val filesSessions by filesViewModel.sessions.collectAsStateWithLifecycle()
    val terminalState by container.terminalSessionManager.uiState.collectAsStateWithLifecycle()
    val generatedPublicKey by settingsViewModel.generatedPublicKey.collectAsStateWithLifecycle()
    val knownHosts by settingsViewModel.knownHosts.collectAsStateWithLifecycle()
    val pendingHostKey by container.hostKeyPromptCoordinator.pending.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val isTopLevelDestination = currentBaseRoute == null || topLevelDestinations.any { it.route == currentBaseRoute }
    val openDrawer: () -> Unit = { scope.launch { drawerState.open() } }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = isTopLevelDestination,
        drawerContent = {
            PortsideDrawerContent(
                currentRoute = currentBaseRoute,
                filesSessionCount = filesSessions.size,
                terminalSessionCount = terminalState.sessions.size,
                onSelect = { route ->
                    scope.launch { drawerState.close() }
                    if (route == "files") filesViewModel.dismissPicker()
                    navController.navigateTopLevel(route)
                },
                onLongSelectFiles = {
                    scope.launch { drawerState.close() }
                    filesViewModel.requestPicker()
                    navController.navigateTopLevel("files")
                },
            )
        },
    ) {
        NavHost(
            navController = navController,
            startDestination = "dashboard",
            modifier = Modifier.fillMaxSize(),
            enterTransition = { fadeIn(animationSpec = tween(durationMillis = 160)) },
            exitTransition = { fadeOut(animationSpec = tween(durationMillis = 120)) },
            popEnterTransition = { fadeIn(animationSpec = tween(durationMillis = 160)) },
            popExitTransition = { fadeOut(animationSpec = tween(durationMillis = 120)) },
        ) {
            composable("dashboard") {
                DashboardRoute(
                    container = container,
                    onAddHost = { navController.navigate("host/edit") },
                    onEditHost = { host -> navController.navigate("host/edit?hostId=${host.id}") },
                    onOpenTerminal = { host -> navController.navigate("terminal?hostId=${host.id}") },
                    onOpenFiles = { host -> navController.navigate("files?hostId=${host.id}") },
                    onOpenActiveTerminal = { navController.navigate("terminal?hostId=0") },
                    onOpenActiveFiles = {
                        filesViewModel.dismissPicker()
                        navController.navigate("files")
                    },
                    filtersVisible = settings.dashboardFiltersVisible,
                    onFiltersVisibleChange = settingsViewModel::setDashboardFiltersVisible,
                    onOpenDrawer = openDrawer,
                )
            }
            composable("sessions") {
                TerminalRoute(
                    container = container,
                    hostId = 0L,
                    selectionOnly = true,
                    fontSizeSp = settings.terminalFontSizeSp,
                    onFontSizeChange = settingsViewModel::setTerminalFontSize,
                    onOpenDrawer = openDrawer,
                    onAddHost = { navController.navigate("host/edit") },
                    onOpenSelectedSession = { navController.navigate("terminal?hostId=0") },
                    onOpenFiles = { hostId -> navController.navigate("files?hostId=$hostId") },
                )
            }
            composable(
                route = "terminal?hostId={hostId}",
                arguments = listOf(
                    navArgument("hostId") {
                        type = NavType.LongType
                        defaultValue = 0L
                    },
                ),
            ) { entry ->
                TerminalRoute(
                    container = container,
                    hostId = entry.arguments?.getLong("hostId") ?: 0L,
                    selectionOnly = false,
                    fontSizeSp = settings.terminalFontSizeSp,
                    onFontSizeChange = settingsViewModel::setTerminalFontSize,
                    onOpenDrawer = openDrawer,
                    onAddHost = { navController.navigate("host/edit") },
                    onOpenFiles = { hostId -> navController.navigate("files?hostId=$hostId") },
                )
            }
            composable(
                route = "files?hostId={hostId}",
                arguments = listOf(
                    navArgument("hostId") {
                        type = NavType.LongType
                        defaultValue = 0L
                    },
                ),
            ) { entry ->
                FilesRoute(
                    container = container,
                    hostId = entry.arguments?.getLong("hostId") ?: 0L,
                    viewModel = filesViewModel,
                    onOpenDrawer = openDrawer,
                    onAddHost = { navController.navigate("host/edit") },
                    onOpenTerminal = { hostId -> navController.navigate("terminal?hostId=$hostId") },
                    showHiddenFiles = settings.filesShowHidden,
                    onShowHiddenFilesChange = settingsViewModel::setFilesShowHidden,
                )
            }
            composable("settings") {
                SettingsScreen(
                    settings = settings,
                    onThemeChange = settingsViewModel::setTheme,
                    onLanguageChange = settingsViewModel::setLanguage,
                    onProbeTimeoutChange = settingsViewModel::setProbeTimeout,
                    onRefreshIntervalChange = settingsViewModel::setRefreshInterval,
                    onTerminalFontSizeChange = settingsViewModel::setTerminalFontSize,
                    onOpenDrawer = openDrawer,
                    onBiometricLockChange = settingsViewModel::setBiometricLockEnabled,
                    generatedPublicKey = generatedPublicKey,
                    onGenerateKey = settingsViewModel::generateEd25519Key,
                    onCopyPublicKey = settingsViewModel::currentPublicKey,
                    onCopyPrivateKey = settingsViewModel::currentPrivateKey,
                    knownHosts = knownHosts,
                    onRemoveKnownHost = settingsViewModel::removeKnownHost,
                    backupManager = container.backupManager,
                )
            }
            composable(
                route = "host/edit?hostId={hostId}",
                arguments = listOf(
                    navArgument("hostId") {
                        type = NavType.LongType
                        defaultValue = 0L
                    },
                ),
            ) { entry ->
                val hostId = entry.arguments?.getLong("hostId") ?: 0L
                HostFormRoute(
                    container = container,
                    hostId = hostId,
                    onBack = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() },
                )
            }
        }
    }

    LaunchedEffect(shortcutDestination) {
        val destination = shortcutDestination ?: return@LaunchedEffect
        when (destination) {
            ShortcutDestination.SSH -> navController.navigateTopLevel("sessions")
            ShortcutDestination.SFTP -> {
                filesViewModel.requestPicker()
                navController.navigateTopLevel("files")
            }
            ShortcutDestination.ACTIVE_SSH -> {
                if (container.terminalSessionManager.uiState.value.activeSession != null) {
                    if (navController.currentDestination?.route?.substringBefore('?') != "terminal") {
                        navController.navigate("terminal?hostId=0")
                    }
                } else {
                    navController.navigateTopLevel("sessions")
                }
            }
            ShortcutDestination.ACTIVE_SFTP -> {
                val filesState = container.filesSessionManager.uiState.value
                if (filesState.sessionId != null) {
                    filesViewModel.dismissPicker()
                } else {
                    filesViewModel.requestPicker()
                }
                navController.navigateTopLevel("files")
            }
        }
        onShortcutHandled()
    }

    pendingHostKey?.let { challenge ->
        HostKeyDialog(
            challenge = challenge,
            onDecision = { trust -> container.hostKeyPromptCoordinator.respond(trust) },
        )
    }
}

@Composable
fun PortsideDrawerContent(
    currentRoute: String?,
    onSelect: (String) -> Unit,
    filesSessionCount: Int = 0,
    terminalSessionCount: Int = 0,
    onLongSelectFiles: (() -> Unit)? = null,
) {
    ModalDrawerSheet(
        modifier = Modifier
            .fillMaxHeight()
            .width(300.dp),
        drawerContainerColor = MaterialTheme.colorScheme.surface,
        drawerContentColor = MaterialTheme.colorScheme.onSurface,
        drawerTonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PortsideLogo(
                    modifier = Modifier.size(42.dp),
                    contentDescription = null,
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.settings_about_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(8.dp))

            val primaryDestinations = topLevelDestinations.filterNot { it.route == "settings" }
            val settingsDestination = topLevelDestinations.firstOrNull { it.route == "settings" }
            primaryDestinations.forEach { destination ->
                val badgeCount = when (destination.route) {
                    "sessions" -> terminalSessionCount
                    "files" -> filesSessionCount
                    else -> 0
                }
                val badgeDescription = when (destination.route) {
                    "sessions" -> stringResource(R.string.terminal_open_sessions_count, badgeCount)
                    "files" -> stringResource(R.string.files_sessions_count, badgeCount)
                    else -> ""
                }
                DrawerDestinationItem(
                    destination = destination,
                    selected = isDrawerDestinationSelected(currentRoute, destination.route),
                    onSelect = onSelect,
                    countBadge = badgeCount,
                    countDescription = badgeDescription,
                    onLongSelect = if (destination.route == "files") onLongSelectFiles else null,
                )
                Spacer(Modifier.height(2.dp))
            }

            Spacer(Modifier.weight(1f))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            settingsDestination?.let { destination ->
                Spacer(Modifier.height(8.dp))
                DrawerDestinationItem(
                    destination = destination,
                    selected = isDrawerDestinationSelected(currentRoute, destination.route),
                    onSelect = onSelect,
                )
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

private fun isDrawerDestinationSelected(currentRoute: String?, destinationRoute: String): Boolean =
    currentRoute == destinationRoute || (destinationRoute == "sessions" && currentRoute == "terminal")

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DrawerDestinationItem(
    destination: TopLevelDestination,
    selected: Boolean,
    onSelect: (String) -> Unit,
    countBadge: Int = 0,
    countDescription: String = "",
    onLongSelect: (() -> Unit)? = null,
) {
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        Color.Transparent
    }
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val longPressLabel = stringResource(R.string.files_drawer_long_press)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(containerColor)
            .combinedClickable(
                role = Role.Button,
                onLongClickLabel = if (onLongSelect != null) longPressLabel else null,
                onLongClick = onLongSelect,
                onClick = { onSelect(destination.route) },
            )
            .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = destination.icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.width(16.dp))
        Text(
            text = stringResource(destination.labelRes),
            style = MaterialTheme.typography.bodyLarge,
            color = contentColor,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.weight(1f),
        )
        if (countBadge > 0) {
            Badge(
                modifier = Modifier.semantics { contentDescription = countDescription },
            ) {
                Text(text = if (countBadge > 99) "99+" else countBadge.toString())
            }
        }
    }
}

internal fun NavHostController.navigateTopLevel(route: String) {
    if (currentDestination?.route?.substringBefore('?') == route) return
    if (route == "dashboard" && popBackStack("dashboard", inclusive = false)) {
        return
    }
    navigate(route) {
        popUpTo(graph.findStartDestination().id) {
            inclusive = false
        }
        launchSingleTop = true
    }
}
