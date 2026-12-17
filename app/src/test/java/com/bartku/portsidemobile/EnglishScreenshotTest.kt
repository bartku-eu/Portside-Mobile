package com.bartku.portsidemobile

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.bartku.portsidemobile.data.model.AuthType
import com.bartku.portsidemobile.data.model.Host
import com.bartku.portsidemobile.ui.dashboard.DashboardScreen
import com.bartku.portsidemobile.ui.dashboard.DashboardUiState
import com.bartku.portsidemobile.ui.dashboard.HostCardUi
import com.bartku.portsidemobile.ui.dashboard.HostState
import com.bartku.portsidemobile.ui.dashboard.HostStatus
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
@Config(sdk = [36], qualifiers = "en-rUS-w360dp-h800dp-xhdpi")
class EnglishScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun dashboardEnglishDark() {
        composeRule.setContent {
            PortsideTheme(darkTheme = true) {
                DashboardScreen(
                    uiState = DashboardUiState(
                        isLoading = false,
                        hosts = listOf(
                            HostCardUi(
                                host = Host(
                                    id = 1L,
                                    name = "Debian Mini PC",
                                    groupName = "HOMELAB & LAN",
                                    address = "192.168.1.20",
                                    port = 22,
                                    username = "bartku",
                                    authType = AuthType.PASSWORD,
                                ),
                                status = HostStatus(HostState.ONLINE, 12),
                            ),
                        ),
                        totalHostCount = 1,
                        onlineCount = 1,
                    ),
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("screenshots/dashboard_en_dark.png")
    }
}
