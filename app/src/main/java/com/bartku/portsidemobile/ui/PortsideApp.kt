package com.bartku.portsidemobile.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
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
import com.bartku.portsidemobile.data.settings.AppSettings
import com.bartku.portsidemobile.ui.dashboard.DashboardRoute
import com.bartku.portsidemobile.ui.hosts.HostFormRoute
import com.bartku.portsidemobile.ui.placeholders.FilesPlaceholderScreen
import com.bartku.portsidemobile.ui.placeholders.SessionsPlaceholderScreen
import com.bartku.portsidemobile.ui.settings.SettingsScreen
import com.bartku.portsidemobile.ui.settings.SettingsViewModel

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
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = currentRoute?.startsWith("host/edit") != true

    PortsideScaffold(
        currentRoute = currentRoute,
        showBottomBar = showBottomBar,
        onSelect = { destination -> navController.navigateTopLevel(destination) },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "dashboard",
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
        ) {
            composable("dashboard") {
                DashboardRoute(
                    container = container,
                    onAddHost = { navController.navigate("host/edit") },
                    onEditHost = { host -> navController.navigate("host/edit?hostId=${host.id}") },
                )
            }
            composable("sessions") {
                SessionsPlaceholderScreen(
                    onOpenHosts = { navController.navigateTopLevel("dashboard") },
                )
            }
            composable("files") {
                FilesPlaceholderScreen(
                    onOpenHosts = { navController.navigateTopLevel("dashboard") },
                )
            }
            composable("settings") {
                SettingsScreen(
                    settings = settings,
                    onThemeChange = settingsViewModel::setTheme,
                    onLanguageChange = settingsViewModel::setLanguage,
                    onProbeTimeoutChange = settingsViewModel::setProbeTimeout,
                    onRefreshIntervalChange = settingsViewModel::setRefreshInterval,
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
}

@Composable
fun PortsideScaffold(
    currentRoute: String?,
    showBottomBar: Boolean,
    onSelect: (String) -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                PortsideBottomBar(
                    currentRoute = currentRoute,
                    onSelect = onSelect,
                )
            }
        },
        content = content,
    )
}

@Composable
private fun PortsideBottomBar(
    currentRoute: String?,
    onSelect: (String) -> Unit,
) {
    Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
        ) {
            topLevelDestinations.forEach { destination ->
                val selected = currentRoute == destination.route
                NavigationBarItem(
                    selected = selected,
                    onClick = { onSelect(destination.route) },
                    icon = {
                        Icon(
                            imageVector = destination.icon,
                            contentDescription = stringResource(destination.labelRes),
                        )
                    },
                    label = { Text(stringResource(destination.labelRes)) },
                    alwaysShowLabel = true,
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                )
            }
        }
    }
}

private fun NavHostController.navigateTopLevel(route: String) {
    if (currentDestination?.route == route) return
    navigate(route) {
        popUpTo(graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}
