package com.bartku.portsidemobile

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.remember
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.bartku.portsidemobile.data.model.AuthType
import com.bartku.portsidemobile.data.model.Host
import com.bartku.portsidemobile.ssh.RemoteFileEntry
import com.bartku.portsidemobile.ui.components.HostPickerStatus
import com.bartku.portsidemobile.ui.files.FilesScreen
import com.bartku.portsidemobile.ui.files.FilesUiState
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
class FilesScreenInteractionTest {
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
    )

    private val folderState = FilesUiState(
        hostId = 1L,
        hostName = "Debian Mini PC",
        path = "/home/bartku/projects/portside",
        entries = listOf(
            RemoteFileEntry(
                name = "app-debug.apk",
                path = "/home/bartku/projects/portside/app-debug.apk",
                isDirectory = false,
                size = 25_400_000L,
                modifiedEpochSeconds = 1_766_000_000L,
            ),
        ),
    )

    private fun setContent(
        state: FilesUiState = folderState,
        hostStatuses: Map<Long, HostPickerStatus> = emptyMap(),
        onAddHost: () -> Unit = {},
        onBack: () -> Unit = {},
        onUpload: () -> Unit = {},
        onNewFolder: () -> Unit = {},
        onNewFile: () -> Unit = {},
        onDownload: () -> Unit = {},
    ) {
        composeRule.setContent {
            PortsideTheme(darkTheme = true) {
                FilesScreen(
                    hosts = hosts,
                    state = state,
                    snackbarHostState = remember { SnackbarHostState() },
                    hostStatuses = hostStatuses,
                    onOpenDrawer = {},
                    onAddHost = onAddHost,
                    onSelectHost = {},
                    onBack = onBack,
                    onRefresh = {},
                    onOpenDirectory = {},
                    onEdit = {},
                    onDownload = { onDownload() },
                    onRename = {},
                    onDelete = {},
                    onUpload = onUpload,
                    onNewFolder = onNewFolder,
                    onNewFile = onNewFile,
                )
            }
        }
    }

    @Test
    fun fabExpandsIntoThreeActionsAndInvokesNewFile() {
        var newFile = 0
        setContent(onNewFile = { newFile++ })

        composeRule.onNodeWithContentDescription("Dodaj").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Wyślij plik").assertExists()
        composeRule.onNodeWithText("Nowy folder").assertExists()
        composeRule.onNodeWithText("Nowy plik").assertExists()

        composeRule.onNodeWithContentDescription("Nowy plik").performClick()
        composeRule.waitForIdle()
        assertEquals(1, newFile)
        composeRule.onNodeWithText("Wyślij plik").assertDoesNotExist()
    }

    @Test
    fun activeFabClosesOnSecondTap() {
        setContent()

        composeRule.onNodeWithContentDescription("Dodaj").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Zamknij menu").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Wyślij plik").assertDoesNotExist()
    }

    @Test
    fun parentIconInvokesBack() {
        var backCalls = 0
        setContent(onBack = { backCalls++ })

        composeRule.onNodeWithContentDescription("Katalog nadrzędny").performClick()
        composeRule.waitForIdle()
        assertEquals(1, backCalls)
    }

    @Test
    fun fileMenuActionsInvokeDownload() {
        var downloads = 0
        setContent(onDownload = { downloads++ })

        composeRule.onAllNodesWithContentDescription("Akcje pliku")[0].performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Pobierz").performClick()
        composeRule.waitForIdle()
        assertEquals(1, downloads)
    }

    @Test
    fun hostPickerHidesFolderFabAndHeaderPlusAddsHost() {
        var addHost = 0
        setContent(
            state = FilesUiState(),
            hostStatuses = mapOf(1L to HostPickerStatus.ONLINE),
            onAddHost = { addHost++ },
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Wybierz host SFTP").assertExists()
        composeRule.onNodeWithText("HOMELAB & LAN").assertExists()
        composeRule.onNodeWithText("Połącz").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Host jest online").assertExists()
        composeRule.onNodeWithContentDescription("Dodaj host").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Wyślij plik").assertDoesNotExist()
        assertEquals(1, addHost)
    }
}
