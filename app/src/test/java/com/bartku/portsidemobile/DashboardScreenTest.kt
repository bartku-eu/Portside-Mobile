package com.bartku.portsidemobile

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.bartku.portsidemobile.data.model.AuthType
import com.bartku.portsidemobile.data.model.Host
import com.bartku.portsidemobile.ui.PortsideDrawerContent
import com.bartku.portsidemobile.ui.dashboard.DashboardFilter
import com.bartku.portsidemobile.ui.dashboard.DashboardScreen
import com.bartku.portsidemobile.ui.dashboard.DashboardUiState
import com.bartku.portsidemobile.ui.dashboard.HostCardUi
import com.bartku.portsidemobile.ui.dashboard.HostState
import com.bartku.portsidemobile.ui.dashboard.HostStatus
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
