package com.bartku.portsidemobile

import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.bartku.portsidemobile.data.model.AuthType
import com.bartku.portsidemobile.data.model.Host
import com.bartku.portsidemobile.data.repository.Favorite
import com.bartku.portsidemobile.data.settings.AppSettings
import com.bartku.portsidemobile.ssh.HostRoute
import com.bartku.portsidemobile.ssh.RemoteFileEntry
import java.time.ZoneId
import java.time.ZonedDateTime
import com.bartku.portsidemobile.ui.PortsideDrawerContent
import com.bartku.portsidemobile.ui.components.HostPickerStatus
import com.bartku.portsidemobile.ui.dashboard.DashboardScreen
import com.bartku.portsidemobile.ui.dashboard.DashboardUiState
import com.bartku.portsidemobile.ui.dashboard.HostCardUi
import com.bartku.portsidemobile.ui.dashboard.HostState
import com.bartku.portsidemobile.ui.dashboard.HostStatus
import com.bartku.portsidemobile.ui.hosts.HostFormActions
import com.bartku.portsidemobile.ui.hosts.HostFormError
import com.bartku.portsidemobile.ui.hosts.HostFormScreen
import com.bartku.portsidemobile.ui.hosts.HostFormUiState
import com.bartku.portsidemobile.ssh.TerminalConnectionState
import com.bartku.portsidemobile.terminal.TerminalSessionUi
import com.bartku.portsidemobile.ui.files.FilesScreen
import com.bartku.portsidemobile.ui.files.FilesSessionSummary
import com.bartku.portsidemobile.ui.files.FilesUiState
import com.bartku.portsidemobile.ui.settings.SettingsScreen
import com.bartku.portsidemobile.ui.theme.PortsideTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "pl-rPL-w360dp-h800dp-xhdpi")
class ScreenScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun host(
        id: Long,
        name: String,
        group: String,
        address: String,
        port: Int = 22,
        wolEnabled: Boolean = false,
        mac: String? = null,
    ) = Host(
        id = id,
        name = name,
        groupName = group,
        address = address,
        port = port,
        username = "bartku",
        authType = AuthType.PASSWORD,
        secretId = "secret-$id",
        wolEnabled = wolEnabled,
        macAddress = mac,
        broadcastAddress = "192.168.1.255",
        wolPort = 9,
    )

    private fun populatedState() = DashboardUiState(
        isLoading = false,
        hosts = listOf(
            HostCardUi(
                host = host(1, "Debian Mini PC", "HOMELAB & LAN", "192.168.1.20"),
                status = HostStatus(HostState.ONLINE, 12, HostRoute.PRIMARY),
            ),
            HostCardUi(
                host = host(2, "Homeport RPi 4", "HOMELAB & LAN", "192.168.1.40", wolEnabled = true, mac = "AA:BB:CC:DD:EE:FF"),
                status = HostStatus(HostState.WAKING),
            ),
            HostCardUi(
                host = host(3, "NAS Backup", "HOMELAB & LAN", "192.168.1.50", wolEnabled = true, mac = "AA:BB:CC:DD:EE:01"),
                status = HostStatus(HostState.OFFLINE),
            ),
            HostCardUi(
                host = host(4, "Proxmox Lab", "TAILSCALE", "100.64.0.12", port = 2222, wolEnabled = true, mac = "AA:BB:CC:DD:EE:02"),
                status = HostStatus(HostState.OFFLINE),
            ),
            HostCardUi(
                host = host(5, "Raspberry Pi Zero", "TAILSCALE", "100.64.0.18", port = 2200),
                status = HostStatus(HostState.CHECKING),
            ),
        ),
        totalHostCount = 5,
        onlineCount = 1,
        offlineCount = 2,
        wakingCount = 1,
        refreshIntervalSeconds = 30,
    )

    private fun capture(name: String, darkTheme: Boolean = true, content: @Composable () -> Unit) {
        composeRule.setContent {
            PortsideTheme(darkTheme = darkTheme) {
                content()
            }
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("screenshots/$name.png")
    }

    @Test
    fun dashboardDark() {
        capture("dashboard_dark") { DashboardScreen(uiState = populatedState()) }
    }

    @Test
    fun dashboardRoutesDark() {
        capture("dashboard_routes_dark") {
            DashboardScreen(
                uiState = DashboardUiState(
                    isLoading = false,
                    totalHostCount = 2,
                    onlineCount = 2,
                    hosts = listOf(
                        HostCardUi(
                            host = host(1, "Debian Mini PC", "HOMELAB & LAN", "192.168.1.250"),
                            status = HostStatus(HostState.ONLINE, 12, HostRoute.PRIMARY),
                        ),
                        HostCardUi(
                            host = host(2, "Homeport RPi 4", "HOMELAB & LAN", "192.168.1.40"),
                            status = HostStatus(HostState.ONLINE, 28, HostRoute.FALLBACK),
                        ),
                    ),
                ),
            )
        }
    }

    @Test
    fun dashboardWithDrawerOpenDark() {
        capture("drawer_open_dark") {
            val drawerState = rememberDrawerState(initialValue = DrawerValue.Open)
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    PortsideDrawerContent(
                        currentRoute = "dashboard",
                        onSelect = {},
                    )
                },
            ) {
                DashboardScreen(uiState = populatedState())
            }
        }
    }

    @Test
    fun dashboardWithDrawerAndActiveFilesDark() {
        capture("drawer_files_active_dark") {
            val drawerState = rememberDrawerState(initialValue = DrawerValue.Open)
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    PortsideDrawerContent(
                        currentRoute = "dashboard",
                        onSelect = {},
                        filesSessionCount = 2,
                        terminalSessionCount = 1,
                    )
                },
            ) {
                DashboardScreen(uiState = populatedState())
            }
        }
    }

    @Test
    fun dashboardLight() {
        capture("dashboard_light", darkTheme = false) { DashboardScreen(uiState = populatedState()) }
    }

    @Test
    fun dashboardSessionsMenuDark() {
        composeRule.setContent {
            PortsideTheme(darkTheme = true) {
                DashboardScreen(
                    uiState = populatedState().copy(
                        hosts = populatedState().hosts.take(1),
                        totalHostCount = 1,
                        onlineCount = 1,
                        offlineCount = 0,
                    ),
                    terminalSessions = listOf(
                        TerminalSessionUi(
                            id = "session-1",
                            hostId = 1L,
                            hostName = "Debian Mini PC",
                            address = "192.168.1.20",
                            status = TerminalConnectionState.CONNECTED,
                            title = "bash",
                            displayName = "Sesja 1",
                        ),
                        TerminalSessionUi(
                            id = "session-2",
                            hostId = 1L,
                            hostName = "Debian Mini PC",
                            address = "192.168.1.20",
                            status = TerminalConnectionState.CONNECTING,
                            displayName = "Sesja 2",
                        ),
                    ),
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Terminal").performClick()
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("screenshots/dashboard_sessions_menu_dark.png")
    }

    @Test
    fun dashboardFilesMenuDark() {
        composeRule.setContent {
            PortsideTheme(darkTheme = true) {
                DashboardScreen(
                    uiState = populatedState().copy(
                        hosts = populatedState().hosts.take(1),
                        totalHostCount = 1,
                        onlineCount = 1,
                        offlineCount = 0,
                    ),
                    filesSessions = listOf(
                        FilesSessionSummary(
                            id = "files-1",
                            hostId = 1L,
                            hostName = "Debian Mini PC",
                            address = "192.168.1.20",
                            path = "/home/bartku/projects/portside",
                            displayName = "Produkcja",
                        ),
                        FilesSessionSummary(
                            id = "files-2",
                            hostId = 1L,
                            hostName = "Debian Mini PC",
                            address = "192.168.1.20",
                            path = "/var/log",
                            displayName = "Testy",
                        ),
                    ),
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Pliki (SFTP)").performClick()
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("screenshots/dashboard_files_menu_dark.png")
    }

    @Test
    fun dashboardEmptyDark() {
        capture("dashboard_empty_dark") {
            DashboardScreen(
                uiState = DashboardUiState(
                    isLoading = false,
                    totalHostCount = 0,
                    onlineCount = 0,
                    offlineCount = 0,
                    wakingCount = 0,
                ),
            )
        }
    }

    @Test
    fun dashboardNoResultsDark() {
        capture("dashboard_no_results_dark") {
            DashboardScreen(
                uiState = DashboardUiState(
                    isLoading = false,
                    totalHostCount = 5,
                    onlineCount = 1,
                    offlineCount = 2,
                    wakingCount = 1,
                    query = "serwer",
                ),
            )
        }
    }

    @Test
    fun dashboardLoadingDark() {
        capture("dashboard_loading_dark") {
            DashboardScreen(uiState = DashboardUiState(isLoading = true))
        }
    }

    @Test
    fun hostFormNewDark() {
        capture("host_form_new_dark") {
            HostFormScreen(
                state = HostFormUiState(),
                actions = HostFormActions(),
            )
        }
    }

    @Test
    fun hostFormWolAndValidationDark() {
        capture("host_form_validation_dark") {
            HostFormScreen(
                state = HostFormUiState(
                    name = "",
                    groupName = "HOMELAB & LAN",
                    address = "zly adres",
                    port = "0",
                    username = "bar tku",
                    authType = AuthType.PASSWORD,
                    secret = "",
                    wolEnabled = true,
                    macAddress = "AA:BB",
                    broadcastAddress = "999.1.1.1",
                    wolPort = "0",
                    fieldErrors = mapOf(
                        com.bartku.portsidemobile.data.model.HostField.NAME to com.bartku.portsidemobile.data.model.HostFieldError.REQUIRED,
                        com.bartku.portsidemobile.data.model.HostField.ADDRESS to com.bartku.portsidemobile.data.model.HostFieldError.INVALID_ADDRESS,
                        com.bartku.portsidemobile.data.model.HostField.PORT to com.bartku.portsidemobile.data.model.HostFieldError.INVALID_PORT,
                        com.bartku.portsidemobile.data.model.HostField.USERNAME to com.bartku.portsidemobile.data.model.HostFieldError.INVALID_USERNAME,
                        com.bartku.portsidemobile.data.model.HostField.SECRET to com.bartku.portsidemobile.data.model.HostFieldError.SECRET_REQUIRED,
                        com.bartku.portsidemobile.data.model.HostField.MAC_ADDRESS to com.bartku.portsidemobile.data.model.HostFieldError.INVALID_MAC,
                        com.bartku.portsidemobile.data.model.HostField.BROADCAST_ADDRESS to com.bartku.portsidemobile.data.model.HostFieldError.INVALID_BROADCAST,
                        com.bartku.portsidemobile.data.model.HostField.WOL_PORT to com.bartku.portsidemobile.data.model.HostFieldError.INVALID_PORT,
                    ),
                ),
                actions = HostFormActions(),
            )
        }
    }

    @Test
    fun hostFormEditLight() {
        capture("host_form_edit_light", darkTheme = false) {
            HostFormScreen(
                state = HostFormUiState(
                    isEditing = true,
                    hostId = 1L,
                    name = "Debian Mini PC",
                    groupName = "HOMELAB & LAN",
                    address = "192.168.1.20",
                    fallbackAddress = "100.64.0.20",
                    fallbackPort = "2222",
                    port = "22",
                    username = "bartku",
                    existingSecretId = "secret-1",
                    existingAuthType = AuthType.PASSWORD,
                    wolEnabled = true,
                    macAddress = "AA:BB:CC:DD:EE:FF",
                    broadcastAddress = "192.168.1.255",
                    wolPort = "9",
                ),
                actions = HostFormActions(),
            )
        }
    }

    @Test
    fun hostFormKeyImportDark() {
        composeRule.setContent {
            PortsideTheme(darkTheme = true) {
                HostFormScreen(
                    state = HostFormUiState(
                        isEditing = true,
                        hostId = 1L,
                        name = "Debian Mini PC",
                        groupName = "HOMELAB & LAN",
                        address = "192.168.1.250",
                        port = "22",
                        username = "bartku",
                        authType = AuthType.PRIVATE_KEY,
                        existingSecretId = "secret-1",
                        existingAuthType = AuthType.PRIVATE_KEY,
                        wolEnabled = true,
                        macAddress = "18:60:24:24:2D:87",
                        broadcastAddress = "192.168.1.255",
                        wolPort = "9",
                    ),
                    actions = HostFormActions(),
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Wczytaj klucz z pliku"))
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Wczytaj klucz z pliku").assertExists()
        composeRule.onRoot().captureRoboImage("screenshots/host_form_key_import_dark.png")
    }

    @Test
    fun settingsDark() {
        capture("settings_dark") {
            SettingsScreen(
                settings = AppSettings(),
                onThemeChange = {},
                onLanguageChange = {},
                onProbeTimeoutChange = {},
                onRefreshIntervalChange = {},
                buildDisplay = "Build 261217001 · Pre-Alpha",
            )
        }
    }

    @Test
    fun settingsLight() {
        capture("settings_light", darkTheme = false) {
            SettingsScreen(
                settings = AppSettings(),
                onThemeChange = {},
                onLanguageChange = {},
                onProbeTimeoutChange = {},
                onRefreshIntervalChange = {},
                buildDisplay = "Build 261217001 · Pre-Alpha",
            )
        }
    }

    private fun folderState(): FilesUiState {
        val timestamp = ZonedDateTime.of(2026, 12, 17, 21, 8, 0, 0, ZoneId.systemDefault()).toEpochSecond()
        return FilesUiState(
            hostId = 1L,
            hostName = "Debian Mini PC",
            path = "/home/bartku/projects/portside",
            entries = listOf(
                RemoteFileEntry(
                    name = "app-debug.apk",
                    path = "/home/bartku/projects/portside/app-debug.apk",
                    isDirectory = false,
                    size = 25_400_000L,
                    modifiedEpochSeconds = timestamp,
                    permissions = "rw-r--r--",
                ),
                RemoteFileEntry(
                    name = "output-metadata.json",
                    path = "/home/bartku/projects/portside/output-metadata.json",
                    isDirectory = false,
                    size = 419L,
                    modifiedEpochSeconds = timestamp,
                    permissions = "rw-r--r--",
                ),
                RemoteFileEntry(
                    name = "docker-compose",
                    path = "/home/bartku/projects/portside/docker-compose",
                    isDirectory = true,
                    size = 0L,
                    modifiedEpochSeconds = timestamp,
                    permissions = "rwxr-xr-x",
                ),
            ),
        )
    }

    private fun sampleFavorites(): List<Favorite> = listOf(
        Favorite(
            id = 1L,
            hostId = 1L,
            path = "/home/bartku/projects/portside/app-debug.apk",
            name = "app-debug.apk",
            isDirectory = false,
            addedAt = 1L,
        ),
        Favorite(
            id = 2L,
            hostId = 1L,
            path = "/home/bartku/projects/portside/docker-compose",
            name = "docker-compose",
            isDirectory = true,
            addedAt = 2L,
        ),
    )

    private fun sampleSessions(): List<FilesSessionSummary> = listOf(
        FilesSessionSummary(
            id = "session-1",
            hostId = 1L,
            hostName = "Debian Mini PC",
            address = "192.168.1.20",
            path = "/home/bartku/projects/portside",
            displayName = "Produkcja",
        ),
        FilesSessionSummary(
            id = "session-2",
            hostId = 2L,
            hostName = "Homeport RPi 4",
            address = "192.168.1.40",
            path = "/home/pi/docker",
            displayName = "Testy",
        ),
    )

    @Composable
    private fun FilesTestContent(
        state: FilesUiState = FilesUiState(),
        favorites: List<Favorite> = emptyList(),
        favoritesVisible: Boolean = false,
        sessions: List<FilesSessionSummary> = emptyList(),
        showHiddenFiles: Boolean = false,
    ) {
        val hosts = populatedState().hosts.map { it.host }
        FilesScreen(
            hosts = hosts,
            state = state,
            snackbarHostState = remember { SnackbarHostState() },
            hostStatuses = mapOf(
                1L to HostPickerStatus.ONLINE,
                2L to HostPickerStatus.OFFLINE,
                3L to HostPickerStatus.CHECKING,
                4L to HostPickerStatus.ONLINE,
                5L to HostPickerStatus.OFFLINE,
            ),
            favorites = favorites,
            favoritesVisible = favoritesVisible,
            sessions = sessions,
            showHiddenFiles = showHiddenFiles,
            onOpenDrawer = {},
            onAddHost = {},
            onSelectHost = {},
            onBack = {},
            onRefresh = {},
            onOpenDirectory = {},
            onEdit = {},
            onDownload = {},
            onRename = {},
            onDelete = {},
            onUpload = {},
            onNewFolder = {},
            onNewFile = {},
        )
    }

    @Test
    fun settingsExpandedDark() {
        composeRule.setContent {
            PortsideTheme(darkTheme = true) {
                SettingsScreen(
                    settings = AppSettings(),
                    onThemeChange = {},
                    onLanguageChange = {},
                    onProbeTimeoutChange = {},
                    onRefreshIntervalChange = {},
                    buildDisplay = "Build 261217001 · Pre-Alpha",
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Język").performClick()
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("screenshots/settings_expanded_dark.png")
    }

    @Test
    fun filesPickerDark() {
        capture("files_picker_dark") {
            FilesTestContent()
        }
    }

    @Test
    fun filesFolderDark() {
        capture("files_folder_dark") {
            FilesTestContent(
                state = folderState(),
                favorites = sampleFavorites(),
                sessions = sampleSessions(),
            )
        }
    }

    @Test
    fun filesBreadcrumbLongPathDark() {
        capture("files_breadcrumb_long_path_dark") {
            FilesTestContent(
                state = folderState().copy(
                    path = "/home/bartku/open_code/Projects/Agents Workflow",
                ),
                favorites = sampleFavorites(),
                sessions = sampleSessions(),
            )
        }
    }

    @Test
    fun filesFavoritesDark() {
        capture("files_favorites_dark") {
            FilesTestContent(
                state = folderState(),
                favorites = sampleFavorites(),
                favoritesVisible = true,
                sessions = sampleSessions(),
            )
        }
    }

    @Test
    fun filesFavoritesSearchDark() {
        composeRule.setContent {
            PortsideTheme(darkTheme = true) {
                FilesTestContent(
                    state = folderState(),
                    favorites = sampleFavorites(),
                    favoritesVisible = true,
                    sessions = sampleSessions(),
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Szukaj w ulubionych").performClick()
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("screenshots/files_favorites_search_dark.png")
    }

    @Test
    fun filesHiddenFilesDark() {
        val hiddenTimestamp = ZonedDateTime.of(2026, 12, 17, 21, 8, 0, 0, ZoneId.systemDefault()).toEpochSecond()
        val hiddenEntry = RemoteFileEntry(
            name = ".env",
            path = "/home/bartku/projects/portside/.env",
            isDirectory = false,
            size = 128L,
            modifiedEpochSeconds = hiddenTimestamp,
            permissions = "rw-------",
        )
        capture("files_hidden_files_dark") {
            FilesTestContent(
                state = folderState().copy(entries = listOf(hiddenEntry) + folderState().entries),
                favorites = sampleFavorites(),
                sessions = sampleSessions(),
                showHiddenFiles = true,
            )
        }
    }

    @Test
    fun filesSessionsDark() {
        composeRule.setContent {
            PortsideTheme(darkTheme = true) {
                FilesTestContent(
                    state = folderState(),
                    favorites = sampleFavorites(),
                    sessions = sampleSessions(),
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Sesje SFTP: 2").performClick()
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("screenshots/files_sessions_dark.png")
    }

    @Test
    fun filesFolderExpandedDark() {
        composeRule.setContent {
            PortsideTheme(darkTheme = true) {
                FilesTestContent(
                    state = folderState(),
                    favorites = sampleFavorites(),
                    sessions = sampleSessions(),
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Dodaj").performClick()
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("screenshots/files_folder_expanded_dark.png")
    }

    @Test
    fun filesFolderExpandedLight() {
        composeRule.setContent {
            PortsideTheme(darkTheme = false) {
                FilesTestContent(
                    state = folderState(),
                    favorites = sampleFavorites(),
                    sessions = sampleSessions(),
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Dodaj").performClick()
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("screenshots/files_folder_expanded_light.png")
    }

    @Test
    fun filesActionMenuDark() {
        composeRule.setContent {
            PortsideTheme(darkTheme = true) {
                FilesTestContent(state = folderState())
            }
        }
        composeRule.waitForIdle()
        composeRule.onAllNodesWithContentDescription("Akcje pliku")[0].performClick()
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("screenshots/files_action_menu_dark.png")
    }

}
