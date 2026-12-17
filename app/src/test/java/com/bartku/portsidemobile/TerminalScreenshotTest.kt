package com.bartku.portsidemobile

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.bartku.portsidemobile.data.model.AuthType
import com.bartku.portsidemobile.data.model.Host
import com.bartku.portsidemobile.ssh.TerminalConnectionState
import com.bartku.portsidemobile.terminal.TerminalUiState
import com.bartku.portsidemobile.ui.terminal.TerminalScreen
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
class TerminalScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleHosts() = listOf(
        Host(
            id = 1L,
            name = "Debian Mini PC",
            groupName = "HOMELAB & LAN",
            address = "192.168.1.20",
            port = 22,
            username = "bartku",
            authType = AuthType.PASSWORD,
        ),
        Host(
            id = 2L,
            name = "Homeport RPi 4",
            groupName = "HOMELAB & LAN",
            address = "192.168.1.40",
            port = 22,
            username = "pi",
            authType = AuthType.PRIVATE_KEY,
        ),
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
    fun terminalConnectedDark() {
        capture("terminal_connected_dark") {
            TerminalScreen(
                hosts = sampleHosts(),
                uiState = TerminalUiState(
                    hostId = 1L,
                    hostName = "Debian Mini PC",
                    status = TerminalConnectionState.CONNECTED,
                ),
                currentSession = null,
                screenRevision = 0,
                onOpenDrawer = {},
                onConnectHost = {},
                onReconnect = {},
                onDisconnect = {},
                onBackToDashboard = {},
                onShowMessage = {},
            )
        }
    }

    @Test
    fun terminalHostPickerDark() {
        capture("terminal_picker_dark") {
            TerminalScreen(
                hosts = sampleHosts(),
                uiState = TerminalUiState(),
                currentSession = null,
                screenRevision = 0,
                onOpenDrawer = {},
                onConnectHost = {},
                onReconnect = {},
                onDisconnect = {},
                onBackToDashboard = {},
                onShowMessage = {},
            )
        }
    }

    @Test
    fun terminalErrorDark() {
        capture("terminal_error_dark") {
            TerminalScreen(
                hosts = sampleHosts(),
                uiState = TerminalUiState(
                    hostId = 1L,
                    hostName = "Debian Mini PC",
                    status = TerminalConnectionState.ERROR,
                    error = "Auth fail",
                ),
                currentSession = null,
                screenRevision = 0,
                onOpenDrawer = {},
                onConnectHost = {},
                onReconnect = {},
                onDisconnect = {},
                onBackToDashboard = {},
                onShowMessage = {},
            )
        }
    }
}
