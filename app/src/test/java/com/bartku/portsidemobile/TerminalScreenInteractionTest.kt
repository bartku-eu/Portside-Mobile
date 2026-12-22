package com.bartku.portsidemobile

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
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
                displayName = "Sesja 1",
            ),
            TerminalSessionUi(
                id = "session-rpi",
                hostId = 2L,
                hostName = "Homeport RPi 4",
                address = "192.168.1.40",
                status = TerminalConnectionState.CONNECTED,
                displayName = "Sesja 2",
            ),
        ),
        activeSessionId = "session-debian",
        activeHostName = "Debian Mini PC",
        activeSessionDisplayName = "Sesja 1",
        status = TerminalConnectionState.CONNECTED,
    )

    private fun setContent(
        state: TerminalUiState = multiSessionState,
        fontSizeSp: Int = 12,
        selectionOnly: Boolean = false,
        onAddSession: (Host) -> Unit = {},
        onPickHost: (Host) -> Unit = {},
        onSelectSession: (String) -> Unit = {},
        onCloseSession: (String) -> Unit = {},
        onRenameSession: (String, String?) -> Unit = { _, _ -> },
        onFontSizeChange: (Int) -> Unit = {},
        onAddHost: () -> Unit = {},
        onOpenFiles: (Long) -> Unit = {},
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
                    onRenameSession = onRenameSession,
                    onDisconnectAll = {},
                    onReconnect = {},
                    onFontSizeChange = onFontSizeChange,
                    onShowMessage = {},
                    selectionOnly = selectionOnly,
                    onAddHost = onAddHost,
                    onPickHost = onPickHost,
                    onOpenFiles = onOpenFiles,
                )
            }
        }
    }

    @Test
    fun taskManagerListsSessionsAndSelectsAnotherOne() {
        var selected: String? = null
        setContent(onSelectSession = { selected = it })

        composeRule.onNodeWithContentDescription("Aktywne sesje: 2").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Sesja 2").performClick()

        assertEquals("session-rpi", selected)
    }

    @Test
    fun pickerGroupHeaderCollapsesAndExpandsHosts() {
        setContent(state = TerminalUiState())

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
    fun activeHeaderHasUnifiedOrderWithoutDuplicateAddButton() {
        setContent()

        composeRule.onNodeWithContentDescription("Rozmiar czcionki").assertExists()
        composeRule.onNodeWithContentDescription("Otwórz pliki tego hosta").assertExists()
        composeRule.onNodeWithContentDescription("Aktywne sesje: 2").assertExists()
        composeRule.onNodeWithContentDescription("Nowa sesja").assertDoesNotExist()
    }

    @Test
    fun headerShowsActiveSessionNameAndHostInTwoLines() {
        setContent()

        composeRule.onNodeWithText("Sesja 1").assertExists()
        composeRule.onNodeWithText("Debian Mini PC").assertExists()
        composeRule.onNodeWithText("Sesja 1 · Debian Mini PC").assertDoesNotExist()
    }

    @Test
    fun folderShortcutOpensFilesForActiveHost() {
        var openedHostId: Long? = null
        setContent(onOpenFiles = { openedHostId = it })

        composeRule.onNodeWithContentDescription("Otwórz pliki tego hosta").performClick()
        composeRule.waitForIdle()

        assertEquals(1L, openedHostId)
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

        composeRule.onNodeWithContentDescription("Aktywne sesje: 2").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Nowa sesja").performClick()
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
    fun extraKeysUseCompactNavigationClusterAndPaletteShortcuts() {
        setContent()

        composeRule.onNodeWithText("Ctrl+C").assertDoesNotExist()
        composeRule.onNodeWithText("Ctrl+D").assertDoesNotExist()
        composeRule.onNodeWithText("Wklej").assertExists()
        composeRule.onNodeWithText("Snippety").assertExists()
        composeRule.onNodeWithText("PGUP").assertExists()
        composeRule.onNodeWithText("PGDN").assertExists()
        composeRule.onNodeWithText("↑").assertExists()
        composeRule.onNodeWithText("←").assertExists()
        composeRule.onNodeWithText("↓").assertExists()
        composeRule.onNodeWithText("→").assertExists()

        composeRule.onNodeWithText("CTRL").performTouchInput { longClick() }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Ctrl+C").assertExists()
        composeRule.onNodeWithText("Ctrl+D").assertExists()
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
    fun selectionModeShowsHostPickerEvenWithActiveSessions() {
        setContent(state = multiSessionState, selectionOnly = true)

        composeRule.onNodeWithText("Wybierz host SSH").assertExists()
        composeRule.onNodeWithText("HOMELAB & LAN").assertExists()
        composeRule.onNodeWithText("Połącz").assertDoesNotExist()
        composeRule.onNodeWithText("Przejdź do Dashboardu").assertDoesNotExist()
        composeRule.onNodeWithText("Wybierz zapisany serwer, aby otworzyć sesję SSH.").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Aktywne sesje: 2").assertExists()
    }

    @Test
    fun selectionModeSearchFiltersHosts() {
        setContent(state = multiSessionState, selectionOnly = true)

        composeRule.onNodeWithContentDescription("Szukaj hostów").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasSetTextAction()).performTextInput("Homeport")
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Homeport RPi 4").assertExists()
        composeRule.onNodeWithText("Debian Mini PC").assertDoesNotExist()
    }

    @Test
    fun selectionModeHeaderPlusOpensAddHost() {
        var addHostCalls = 0
        setContent(
            state = TerminalUiState(),
            selectionOnly = true,
            onAddHost = { addHostCalls++ },
        )

        composeRule.onNodeWithContentDescription("Dodaj host").performClick()
        composeRule.waitForIdle()
        assertEquals(1, addHostCalls)
    }

    @Test
    fun selectionModeHostCardNavigatesInsteadOfAddingInPlace() {
        var picked: Host? = null
        var added: Host? = null
        setContent(
            state = TerminalUiState(),
            selectionOnly = true,
            onPickHost = { picked = it },
            onAddSession = { added = it },
        )

        composeRule.onNodeWithText("Homeport RPi 4").performClick()
        composeRule.waitForIdle()
        assertEquals(2L, picked?.id)
        assertEquals(null, added)
    }

    @Test
    fun addSessionSheetHeaderPlusOpensAddHost() {
        var addHostCalls = 0
        setContent(state = multiSessionState, onAddHost = { addHostCalls++ })

        composeRule.onNodeWithContentDescription("Aktywne sesje: 2").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Nowa sesja").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Dodaj host").performClick()
        composeRule.waitForIdle()
        assertEquals(1, addHostCalls)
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
