package com.bartku.portsidemobile

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.bartku.portsidemobile.data.model.AuthType
import com.bartku.portsidemobile.data.model.Host
import com.bartku.portsidemobile.ssh.TerminalConnectionState
import com.bartku.portsidemobile.terminal.TerminalSessionUi
import com.bartku.portsidemobile.terminal.TerminalUiState
import com.bartku.portsidemobile.ui.components.HostPickerStatus
import com.bartku.portsidemobile.ui.terminal.TerminalScreen
import com.bartku.portsidemobile.ui.theme.PortsideTheme
import com.github.takahirom.roborazzi.captureRoboImage
import com.termux.terminal.FakeTerminalSession
import com.termux.terminal.NoopTerminalSessionClient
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

    private fun sampleSession(): FakeTerminalSession =
        FakeTerminalSession(NoopTerminalSessionClient()).apply {
            feed(
                "Linux debian 6.12.0 #1 SMP PREEMPT_DYNAMIC\r\n" +
                    "Last login: Thu Dec 17 15:36:01 2026 from 192.168.1.240\r\n" +
                    "bartku@debian:~$ ls -la\r\n" +
                    "total 28\r\n" +
                    "drwxr-xr-x 4 bartku bartku 4096 Dec 17 15:20 .\r\n" +
                    "drwxr-xr-x 3 root   root   4096 Dec 10 09:12 ..\r\n" +
                    "-rw-r--r-- 1 bartku bartku  220 Dec 10 09:12 .bash_logout\r\n" +
                    "bartku@debian:~$ ",
            )
        }

    private fun singleSessionState(
        status: TerminalConnectionState,
        error: String? = null,
    ) = TerminalUiState(
        sessions = listOf(
            TerminalSessionUi(
                id = "session-debian",
                hostId = 1L,
                hostName = "Debian Mini PC",
                address = "192.168.1.20",
                status = status,
                error = error,
                displayName = "Sesja 1",
            ),
        ),
        activeSessionId = "session-debian",
        activeHostName = "Debian Mini PC",
        activeSessionDisplayName = "Sesja 1",
        status = status,
        error = error,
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

    @Composable
    private fun TerminalTestContent(
        uiState: TerminalUiState,
        session: FakeTerminalSession?,
        fontSizeSp: Int = 12,
        selectionOnly: Boolean = false,
    ) {
        TerminalScreen(
            hosts = sampleHosts(),
            uiState = uiState,
            currentSession = session,
            screenRevision = 0,
            fontSizeSp = fontSizeSp,
            onOpenDrawer = {},
            onAddSession = {},
            onSelectSession = {},
            onCloseSession = {},
            onDisconnectAll = {},
            onReconnect = {},
            onFontSizeChange = {},
            onShowMessage = {},
            selectionOnly = selectionOnly,
            hostStatuses = mapOf(
                1L to HostPickerStatus.ONLINE,
                2L to HostPickerStatus.OFFLINE,
            ),
        )
    }

    @Test
    fun terminalConnectedDark() {
        capture("terminal_connected_dark") {
            TerminalTestContent(
                uiState = singleSessionState(TerminalConnectionState.CONNECTED),
                session = sampleSession(),
            )
        }
    }

    @Test
    fun terminalConnectedLight() {
        capture("terminal_connected_light", darkTheme = false) {
            TerminalTestContent(
                uiState = singleSessionState(TerminalConnectionState.CONNECTED),
                session = sampleSession(),
            )
        }
    }

    @Test
    fun terminalConnectedWithCollapsedExtraKeysDark() {
        composeRule.setContent {
            PortsideTheme(darkTheme = true) {
                TerminalTestContent(
                    uiState = singleSessionState(TerminalConnectionState.CONNECTED),
                    session = sampleSession(),
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Ukryj dodatkowe klawisze").performClick()
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("screenshots/terminal_connected_collapsed_dark.png")
    }

    @Test
    fun terminalHostPickerDark() {
        capture("terminal_picker_dark") {
            TerminalTestContent(
                uiState = TerminalUiState(),
                session = null,
            )
        }
    }

    @Test
    fun terminalPickerWithActiveSessionsDark() {
        capture("terminal_picker_sessions_dark") {
            TerminalTestContent(
                uiState = singleSessionState(TerminalConnectionState.CONNECTED),
                session = null,
                selectionOnly = true,
            )
        }
    }

    @Test
    fun terminalErrorDark() {
        capture("terminal_error_dark") {
            TerminalTestContent(
                uiState = singleSessionState(TerminalConnectionState.ERROR, error = "Auth fail"),
                session = null,
            )
        }
    }
}
