package com.bartku.portsidemobile

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import com.bartku.portsidemobile.data.model.AuthType
import com.bartku.portsidemobile.data.model.Host
import com.bartku.portsidemobile.ssh.TerminalConnectionState
import com.bartku.portsidemobile.terminal.TerminalSessionUi
import com.bartku.portsidemobile.terminal.TerminalUiState
import com.bartku.portsidemobile.ui.terminal.TerminalScreen
import com.bartku.portsidemobile.ui.theme.PortsideTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "pl-rPL-w360dp-h800dp-xhdpi")
class TerminalScreenInteractionTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val hosts = listOf(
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

    private val multiSessionState = TerminalUiState(
        sessions = listOf(
            TerminalSessionUi(
                id = "session-debian",
                hostId = 1L,
                hostName = "Debian Mini PC",
                address = "192.168.1.20",
                status = TerminalConnectionState.CONNECTED,
                title = "bash",
            ),
            TerminalSessionUi(
                id = "session-rpi",
                hostId = 2L,
                hostName = "Homeport RPi 4",
                address = "192.168.1.40",
                status = TerminalConnectionState.CONNECTED,
            ),
        ),
        activeSessionId = "session-debian",
        activeHostName = "Debian Mini PC",
        status = TerminalConnectionState.CONNECTED,
    )

    private fun setContent(
        state: TerminalUiState = multiSessionState,
        fontSizeSp: Int = 12,
        onAddSession: (Host) -> Unit = {},
        onSelectSession: (String) -> Unit = {},
        onCloseSession: (String) -> Unit = {},
        onFontSizeChange: (Int) -> Unit = {},
    ) {
        composeRule.setContent {
            PortsideTheme(darkTheme = true) {
                TerminalScreen(
                    hosts = hosts,
                    uiState = state,
                    currentSession = null,
                    screenRevision = 0,
                    fontSizeSp = fontSizeSp,
                    onOpenDrawer = {},
                    onAddSession = onAddSession,
                    onSelectSession = onSelectSession,
                    onCloseSession = onCloseSession,
                    onDisconnectAll = {},
                    onReconnect = {},
                    onFontSizeChange = onFontSizeChange,
                    onBackToDashboard = {},
                    onShowMessage = {},
                )
            }
        }
    }

    @Test
    fun taskManagerListsSessionsAndSelectsAnotherOne() {
        var selected: String? = null
        setContent(onSelectSession = { selected = it })

        composeRule.onNodeWithContentDescription("Aktywne sesje").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Homeport RPi 4").performClick()

        assertEquals("session-rpi", selected)
    }

    @Test
    fun headerShowsActiveSessionName() {
        setContent()

        composeRule.onNodeWithText("Debian Mini PC").assertExists()
    }

    @Test
    fun headerFallsBackToSessionsWithoutActiveSession() {
        setContent(state = TerminalUiState())

        composeRule.onNodeWithText("Sesje").assertExists()
    }

    @Test
    fun addSessionSheetStartsSessionForChosenHost() {
        var added: Host? = null
        setContent(onAddSession = { added = it })

        composeRule.onNodeWithContentDescription("Nowa sesja").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Homeport RPi 4").performClick()

        assertEquals(2L, added?.id)
    }

    @Test
    fun extraKeysCanBeHiddenAndShownAgain() {
        setContent()

        composeRule.onNodeWithContentDescription("Ukryj dodatkowe klawisze").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("ESC").assertDoesNotExist()

        composeRule.onNodeWithContentDescription("Pokaż dodatkowe klawisze").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("ESC").assertExists()
    }

    @Test
    fun extraKeysCanBeHiddenAndShownWithSwipeGesture() {
        setContent()

        composeRule.onNodeWithContentDescription("Ukryj dodatkowe klawisze")
            .performTouchInput {
                swipe(
                    start = center,
                    end = Offset(center.x, center.y + 240f),
                    durationMillis = 200,
                )
            }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("ESC").assertDoesNotExist()

        composeRule.onNodeWithContentDescription("Pokaż dodatkowe klawisze")
            .performTouchInput {
                swipe(
                    start = center,
                    end = Offset(center.x, center.y - 240f),
                    durationMillis = 200,
                )
            }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("ESC").assertExists()
    }

    @Test
    fun fontSheetChangesTerminalFontSize() {
        var selectedSize: Int? = null
        setContent(onFontSizeChange = { selectedSize = it })

        composeRule.onNodeWithContentDescription("Rozmiar czcionki").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("16 sp").performClick()

        assertEquals(16, selectedSize)
    }
}
