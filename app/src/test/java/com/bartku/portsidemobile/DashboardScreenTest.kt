package com.bartku.portsidemobile

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.bartku.portsidemobile.data.model.AuthType
import com.bartku.portsidemobile.data.model.Host
import com.bartku.portsidemobile.ui.PortsideDrawerContent
import com.bartku.portsidemobile.ui.dashboard.DashboardFilter
import com.bartku.portsidemobile.ui.dashboard.DashboardScreen
import com.bartku.portsidemobile.ui.dashboard.DashboardUiState
import com.bartku.portsidemobile.ui.dashboard.HostCardUi
import com.bartku.portsidemobile.ui.dashboard.HostState
import com.bartku.portsidemobile.ui.dashboard.HostStatus
import com.bartku.portsidemobile.ssh.HostRoute
import com.bartku.portsidemobile.ssh.TerminalConnectionState
import com.bartku.portsidemobile.terminal.TerminalSessionUi
import com.bartku.portsidemobile.ui.files.FilesSessionSummary
import com.bartku.portsidemobile.ui.theme.PortsideTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "pl-rPL-w360dp-h800dp-xhdpi")
class DashboardScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun emptyStateActionInvokesAddHost() {
        var addRequested = false
        composeRule.setContent {
            PortsideTheme(darkTheme = true) {
                DashboardScreen(
                    uiState = DashboardUiState(isLoading = false, totalHostCount = 0),
                    onAddHost = { addRequested = true },
                )
            }
        }

        composeRule.onNodeWithText("Dodaj pierwszy serwer").performClick()

        assertTrue(addRequested)
    }

    @Test
    fun drawerItemSelectsTopLevelDestination() {
        var selected: String? = null
        composeRule.setContent {
            PortsideTheme(darkTheme = true) {
                PortsideDrawerContent(
                    currentRoute = "dashboard",
                    onSelect = { selected = it },
                )
            }
        }

        composeRule.onNodeWithText("Ustawienia").performClick()

        assertEquals("settings", selected)
    }

    @Test
    fun drawerShowsSessionCountsAndLongPressRequestsPicker() {
        var selected: String? = null
        var longPresses = 0
        composeRule.setContent {
            PortsideTheme(darkTheme = true) {
                PortsideDrawerContent(
                    currentRoute = "dashboard",
                    filesSessionCount = 2,
                    terminalSessionCount = 1,
                    onSelect = { selected = it },
                    onLongSelectFiles = { longPresses++ },
                )
            }
        }

        composeRule.onNodeWithContentDescription("Aktywne sesje: 1").assertExists()
        composeRule.onNodeWithContentDescription("Sesje SFTP: 2").assertExists()
        composeRule.onNodeWithText("Pliki").performTouchInput { longClick() }
        composeRule.waitForIdle()

        assertEquals(1, longPresses)
        assertEquals(null, selected)
    }

    @Test
    fun drawerHidesSessionCountsWithoutOpenSessions() {
        composeRule.setContent {
            PortsideTheme(darkTheme = true) {
                PortsideDrawerContent(
                    currentRoute = "dashboard",
                    filesSessionCount = 0,
                    terminalSessionCount = 0,
                    onSelect = {},
                )
            }
        }

        composeRule.onNodeWithContentDescription("Sesje SFTP", substring = true).assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Aktywne sesje", substring = true).assertDoesNotExist()
    }

    @Test
    fun fabAddsHostWhenServersExist() {
        var addRequested = false
        composeRule.setContent {
            PortsideTheme(darkTheme = true) {
                DashboardScreen(
                    uiState = DashboardUiState(
                        isLoading = false,
                        totalHostCount = 1,
                        offlineCount = 1,
                    ),
                    onAddHost = { addRequested = true },
                )
            }
        }

        composeRule.onNodeWithContentDescription("Dodaj host").performClick()

        assertTrue(addRequested)
    }

    @Test
    fun searchIconTogglesSearchFieldAndClearsQueryOnHide() {
        val host = Host(
            id = 1L,
            name = "Debian Mini PC",
            groupName = "HOMELAB & LAN",
            address = "192.168.1.20",
            port = 22,
            username = "bartku",
            authType = AuthType.PASSWORD,
        )
        var cleared = 0
        composeRule.setContent {
            PortsideTheme(darkTheme = true) {
                DashboardScreen(
                    uiState = DashboardUiState(
                        isLoading = false,
                        hosts = listOf(HostCardUi(host, HostStatus(HostState.ONLINE))),
                        totalHostCount = 1,
                        onlineCount = 1,
                        query = "zzz",
                    ),
                    onClearQuery = { cleared++ },
                )
            }
        }

        composeRule.onNodeWithText("zzz", substring = true).assertExists()
        composeRule.onNodeWithContentDescription("Szukaj hostów").performClick()
        composeRule.waitForIdle()
        assertEquals(1, cleared)
        composeRule.onNodeWithText("zzz", substring = true).assertDoesNotExist()

        composeRule.onNodeWithContentDescription("Szukaj hostów").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("zzz", substring = true).assertExists()
    }

    @Test
    fun dashboardGroupHeaderCollapsesAndExpandsHosts() {
        val host = Host(
            id = 1L,
            name = "Debian Mini PC",
            groupName = "HOMELAB & LAN",
            address = "192.168.1.20",
            port = 22,
            username = "bartku",
            authType = AuthType.PASSWORD,
        )
        composeRule.setContent {
            PortsideTheme(darkTheme = true) {
                DashboardScreen(
                    uiState = DashboardUiState(
                        isLoading = false,
                        hosts = listOf(HostCardUi(host, HostStatus(HostState.ONLINE))),
                        totalHostCount = 1,
                        onlineCount = 1,
                    ),
                )
            }
        }

        composeRule.onNodeWithText("Debian Mini PC").assertExists()
        composeRule.onNodeWithText("HOMELAB & LAN").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Debian Mini PC").assertDoesNotExist()
        composeRule.onNodeWithText("HOMELAB & LAN").assertExists()

        composeRule.onNodeWithText("HOMELAB & LAN").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Debian Mini PC").assertExists()
    }

    @Test
    fun topBarHasNoRefreshButton() {
        composeRule.setContent {
            PortsideTheme(darkTheme = true) {
                DashboardScreen(
                    uiState = DashboardUiState(
                        isLoading = false,
                        totalHostCount = 1,
                        onlineCount = 1,
                    ),
                )
            }
        }

        composeRule.onNodeWithContentDescription("Odśwież status").assertDoesNotExist()
    }

    @Test
    fun filterIconTogglesTilesAndResetsActiveFilter() {
        val filtersVisible = mutableStateOf(true)
        var selectedFilter: DashboardFilter? = null
        composeRule.setContent {
            PortsideTheme(darkTheme = true) {
                DashboardScreen(
                    uiState = DashboardUiState(
                        isLoading = false,
                        totalHostCount = 2,
                        onlineCount = 1,
                        offlineCount = 1,
                        filter = DashboardFilter.OFFLINE,
                    ),
                    onFilterChange = { selectedFilter = it },
                    filtersVisible = filtersVisible.value,
                    onFiltersVisibleChange = { filtersVisible.value = it },
                )
            }
        }

        composeRule.onNodeWithText("Wszystkie").assertExists()
        composeRule.onNodeWithContentDescription("Pokaż lub ukryj filtry").performClick()
        composeRule.waitForIdle()

        assertEquals(false, filtersVisible.value)
        assertEquals(DashboardFilter.ALL, selectedFilter)
        composeRule.onNodeWithText("Wszystkie").assertDoesNotExist()

        composeRule.onNodeWithContentDescription("Pokaż lub ukryj filtry").performClick()
        composeRule.waitForIdle()

        assertEquals(true, filtersVisible.value)
    }

    @Test
    fun filterIconIsLeftOfSearchIconInHeader() {
        composeRule.setContent {
            PortsideTheme(darkTheme = true) {
                DashboardScreen(
                    uiState = DashboardUiState(
                        isLoading = false,
                        totalHostCount = 2,
                        onlineCount = 1,
                        offlineCount = 1,
                    ),
                )
            }
        }
        composeRule.waitForIdle()

        val filterBounds = composeRule.onNodeWithContentDescription("Pokaż lub ukryj filtry")
            .fetchSemanticsNode().boundsInRoot
        val searchBounds = composeRule.onNodeWithContentDescription("Szukaj hostów")
            .fetchSemanticsNode().boundsInRoot
        assertTrue(filterBounds.left < searchBounds.left)
    }

    @Test
    fun onlineHostCardShowsResolvedRouteBadge() {
        composeRule.setContent {
            PortsideTheme(darkTheme = true) {
                DashboardScreen(
                    uiState = DashboardUiState(
                        isLoading = false,
                        totalHostCount = 1,
                        onlineCount = 1,
                        hosts = listOf(
                            HostCardUi(
                                host = Host(
                                    id = 1L,
                                    name = "Debian Mini PC",
                                    groupName = "HOMELAB & LAN",
                                    address = "192.168.1.250",
                                    fallbackAddress = "100.64.0.10",
                                    port = 22,
                                    username = "bartku",
                                    authType = AuthType.PASSWORD,
                                ),
                                status = HostStatus(HostState.ONLINE, 12, HostRoute.FALLBACK),
                            ),
                        ),
                    ),
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription("Połączenie przez Tailscale").assertExists()
        composeRule.onNodeWithText("Tailscale").assertExists()
    }

    @Test
    fun summaryTilesInvokeFilterChanges() {
        var selectedFilter: DashboardFilter? = null
        composeRule.setContent {
            PortsideTheme(darkTheme = true) {
                DashboardScreen(
                    uiState = DashboardUiState(
                        isLoading = false,
                        totalHostCount = 2,
                        onlineCount = 1,
                        offlineCount = 1,
                    ),
                    onFilterChange = { selectedFilter = it },
                )
            }
        }

        composeRule.onNodeWithText("Online").performClick()
        assertEquals(DashboardFilter.ONLINE, selectedFilter)
        composeRule.onNodeWithText("Offline").performClick()
        assertEquals(DashboardFilter.OFFLINE, selectedFilter)
        composeRule.onNodeWithText("Wszystkie").performClick()
        assertEquals(DashboardFilter.ALL, selectedFilter)
    }

    @Test
    fun terminalWithOpenSessionsShowsDropdownAndNewSessionOption() {
        val host = Host(
            id = 1L,
            name = "Debian Mini PC",
            groupName = "HOMELAB & LAN",
            address = "192.168.1.20",
            port = 22,
            username = "bartku",
            authType = AuthType.PASSWORD,
        )
        val sessions = listOf(
            TerminalSessionUi(
                id = "session-1",
                hostId = 1L,
                hostName = "Debian Mini PC",
                address = "192.168.1.20",
                status = TerminalConnectionState.CONNECTED,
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
        )
        var selectedSession: String? = null
        var closedSession: String? = null
        var newSessionHost: Host? = null
        var openedFilesHost: Host? = null
        composeRule.setContent {
            PortsideTheme(darkTheme = true) {
                DashboardScreen(
                    uiState = DashboardUiState(
                        isLoading = false,
                        hosts = listOf(HostCardUi(host, HostStatus(HostState.ONLINE))),
                        totalHostCount = 1,
                        onlineCount = 1,
                    ),
                    terminalSessions = sessions,
                    onOpenTerminalSession = { selectedSession = it },
                    onNewTerminalSession = { newSessionHost = it },
                    onCloseTerminalSession = { closedSession = it },
                    onFilesHost = { openedFilesHost = it },
                )
            }
        }

        composeRule.onNodeWithText("Terminal").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Sesja 1").assertExists()
        composeRule.onNodeWithText("Sesja 2").assertExists()
        composeRule.onNodeWithText("Otwórz nową sesję").assertExists()
        composeRule.onNodeWithText("Sesja 2").performClick()
        assertEquals("session-2", selectedSession)

        composeRule.onNodeWithText("Terminal").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Otwórz nową sesję").performClick()
        assertEquals(1L, newSessionHost?.id)

        selectedSession = null
        composeRule.onNodeWithText("Terminal").performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithContentDescription("Zamknij sesję")[1].performClick()
        composeRule.waitForIdle()
        assertEquals("session-2", closedSession)
        assertEquals(null, selectedSession)

        composeRule.onNodeWithText("Pliki (SFTP)").performClick()
        composeRule.waitForIdle()
        assertEquals(1L, openedFilesHost?.id)
    }

    @Test
    fun filesWithOpenSessionsShowsDropdownSwitchCloseAndNewSession() {
        val host = Host(
            id = 1L,
            name = "Debian Mini PC",
            groupName = "HOMELAB & LAN",
            address = "192.168.1.20",
            port = 22,
            username = "bartku",
            authType = AuthType.PASSWORD,
        )
        val sessions = listOf(
            FilesSessionSummary(
                id = "files-1",
                hostId = 1L,
                hostName = "Debian Mini PC",
                address = "192.168.1.20",
                path = "/home/bartku/projects",
                displayName = "Produkcja",
            ),
            FilesSessionSummary(
                id = "files-2",
                hostId = 1L,
                hostName = "Debian Mini PC",
                address = "192.168.1.20",
                path = "/etc",
                isLoading = true,
                displayName = "Testy",
            ),
        )
        var selectedSession: String? = null
        var closedSession: String? = null
        var newSessionHost: Host? = null
        var openedFilesHost: Host? = null
        composeRule.setContent {
            PortsideTheme(darkTheme = true) {
                DashboardScreen(
                    uiState = DashboardUiState(
                        isLoading = false,
                        hosts = listOf(HostCardUi(host, HostStatus(HostState.ONLINE))),
                        totalHostCount = 1,
                        onlineCount = 1,
                    ),
                    filesSessions = sessions,
                    onOpenFilesSession = { selectedSession = it },
                    onNewFilesSession = { newSessionHost = it },
                    onCloseFilesSession = { closedSession = it },
                    onFilesHost = { openedFilesHost = it },
                )
            }
        }

        composeRule.onNodeWithText("Pliki (SFTP)").performClick()
        composeRule.waitForIdle()
        assertEquals(null, openedFilesHost)
        composeRule.onNodeWithText("Produkcja").assertExists()
        composeRule.onNodeWithText("Testy").assertExists()
        composeRule.onNodeWithText("/home/bartku/projects").assertExists()
        composeRule.onNodeWithText("/etc").assertExists()
        composeRule.onNodeWithText("Otwórz nową sesję SFTP").assertExists()

        composeRule.onNodeWithText("Testy").performClick()
        assertEquals("files-2", selectedSession)

        composeRule.onNodeWithText("Pliki (SFTP)").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Otwórz nową sesję SFTP").performClick()
        assertEquals(1L, newSessionHost?.id)

        selectedSession = null
        composeRule.onNodeWithText("Pliki (SFTP)").performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithContentDescription("Zamknij sesję")[1].performClick()
        composeRule.waitForIdle()
        assertEquals("files-2", closedSession)
        assertEquals(null, selectedSession)
    }

    @Test
    fun offlineWolButtonInvokesWakeForThatHost() {
        var wokenHost: Host? = null
        val host = Host(
            id = 3L,
            name = "NAS Backup",
            groupName = "HOMELAB & LAN",
            address = "192.168.1.50",
            port = 22,
            username = "bartku",
            authType = AuthType.PASSWORD,
            wolEnabled = true,
            macAddress = "AA:BB:CC:DD:EE:01",
        )
        composeRule.setContent {
            PortsideTheme(darkTheme = true) {
                DashboardScreen(
                    uiState = DashboardUiState(
                        isLoading = false,
                        hosts = listOf(HostCardUi(host, HostStatus(HostState.OFFLINE))),
                        totalHostCount = 1,
                        offlineCount = 1,
                    ),
                    onWakeHost = { wokenHost = it },
                )
            }
        }

        composeRule.onNodeWithText("Obudź (WoL)").performClick()

        assertTrue(wokenHost?.id == 3L)
    }
}
