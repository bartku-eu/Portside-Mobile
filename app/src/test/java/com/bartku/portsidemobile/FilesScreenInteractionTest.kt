package com.bartku.portsidemobile

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.remember
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.bartku.portsidemobile.data.model.AuthType
import com.bartku.portsidemobile.data.model.Host
import com.bartku.portsidemobile.data.repository.Favorite
import com.bartku.portsidemobile.ssh.RemoteFileEntry
import com.bartku.portsidemobile.ui.components.HostPickerStatus
import com.bartku.portsidemobile.ui.files.FilesBackAction
import com.bartku.portsidemobile.ui.files.FilesScreen
import com.bartku.portsidemobile.ui.files.FilesSessionSummary
import com.bartku.portsidemobile.ui.files.FilesUiState
import com.bartku.portsidemobile.ui.files.decideFilesBack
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
        sessionId = "session-1",
        hostId = 1L,
        hostName = "Debian Mini PC",
        path = "/home/bartku/projects/portside",
        homePath = "/home/bartku",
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
        favorites: List<Favorite> = emptyList(),
        favoritesVisible: Boolean = false,
        pickerVisible: Boolean = false,
        sessions: List<FilesSessionSummary> = emptyList(),
        onFavoritesVisibleChange: (Boolean) -> Unit = {},
        onAddFavorite: (RemoteFileEntry) -> Unit = {},
        onRemoveFavorite: (String) -> Unit = {},
        onOpenFavorite: (Favorite) -> Unit = {},
        onAddHost: () -> Unit = {},
        onSelectHost: (Host) -> Unit = {},
        onBack: () -> Unit = {},
        onHome: () -> Unit = {},
        onOpenTerminal: () -> Unit = {},
        onSelectSession: (String) -> Unit = {},
        onCloseSession: (String) -> Unit = {},
        onCloseAllSessions: () -> Unit = {},
        onNewSession: () -> Unit = {},
        onRefresh: () -> Unit = {},
        onSearch: (String) -> Unit = {},
        onNavigateToPath: (String) -> Unit = {},
        showHiddenFiles: Boolean = false,
        onShowHiddenFilesChange: (Boolean) -> Unit = {},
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
                    favorites = favorites,
                    favoritesVisible = favoritesVisible,
                    pickerVisible = pickerVisible,
                    sessions = sessions,
                    onFavoritesVisibleChange = onFavoritesVisibleChange,
                    onAddFavorite = onAddFavorite,
                    onRemoveFavorite = onRemoveFavorite,
                    onOpenFavorite = onOpenFavorite,
                    onOpenDrawer = {},
                    onAddHost = onAddHost,
                    onSelectHost = onSelectHost,
                    onBack = onBack,
                    onHome = onHome,
                    onOpenTerminal = onOpenTerminal,
                    onSelectSession = onSelectSession,
                    onCloseSession = onCloseSession,
                    onCloseAllSessions = onCloseAllSessions,
                    onNewSession = onNewSession,
                    onRefresh = onRefresh,
                    onSearch = onSearch,
                    onNavigateToPath = onNavigateToPath,
                    showHiddenFiles = showHiddenFiles,
                    onShowHiddenFilesChange = onShowHiddenFilesChange,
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
    fun filesFabTogglesHiddenFiles() {
        var requested: Boolean? = null
        setContent(onShowHiddenFilesChange = { requested = it })

        composeRule.onNodeWithContentDescription("Dodaj").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Pokaż ukryte pliki").performClick()
        composeRule.waitForIdle()

        assertEquals(true, requested)
    }

    @Test
    fun hiddenFilesFabOffersHideActionWhenVisible() {
        setContent(showHiddenFiles = true)

        composeRule.onNodeWithContentDescription("Dodaj").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Ukryj ukryte pliki").assertExists()
    }

    @Test
    fun fileRowDisplaysPermissions() {
        val entry = folderState.entries.first().copy(permissions = "rw-r--r--")
        setContent(state = folderState.copy(entries = listOf(entry)))

        composeRule.onNodeWithText("rw-r--r--", substring = true).assertExists()
    }

    @Test
    fun fileMenuCopiesPathToClipboard() {
        setContent()
        val context: Context = ApplicationProvider.getApplicationContext()
        val clipboard = context.getSystemService(ClipboardManager::class.java)

        composeRule.onAllNodesWithContentDescription("Akcje pliku")[0].performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Kopiuj ścieżkę").performClick()
        composeRule.waitForIdle()

        assertEquals(
            folderState.entries.first().path,
            clipboard.primaryClip?.getItemAt(0)?.text?.toString(),
        )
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
    fun parentIconLongPressOpensHome() {
        var backCalls = 0
        var homeCalls = 0
        setContent(onBack = { backCalls++ }, onHome = { homeCalls++ })

        composeRule.onNodeWithContentDescription("Katalog nadrzędny").performTouchInput { longClick() }
        composeRule.waitForIdle()
        assertEquals(0, backCalls)
        assertEquals(1, homeCalls)
    }

    @Test
    fun decideFilesBackUsesHomeAndPickerRules() {
        assertEquals(
            FilesBackAction.CloseFavorites,
            decideFilesBack(folderState, favoritesVisible = true, pickerVisible = false),
        )
        assertEquals(
            null,
            decideFilesBack(folderState, favoritesVisible = false, pickerVisible = true),
        )
        assertEquals(
            FilesBackAction.GoUp,
            decideFilesBack(folderState, favoritesVisible = false, pickerVisible = false),
        )
        assertEquals(
            FilesBackAction.ShowPicker,
            decideFilesBack(
                folderState.copy(path = "/home/bartku"),
                favoritesVisible = false,
                pickerVisible = false,
            ),
        )
        assertEquals(
            FilesBackAction.ShowPicker,
            decideFilesBack(
                folderState.copy(path = "/"),
                favoritesVisible = false,
                pickerVisible = false,
            ),
        )
        assertEquals(
            FilesBackAction.ShowPicker,
            decideFilesBack(
                folderState.copy(isLoading = true, path = ""),
                favoritesVisible = false,
                pickerVisible = false,
            ),
        )
        assertEquals(
            null,
            decideFilesBack(
                folderState.copy(sessionId = null, hostName = null),
                favoritesVisible = false,
                pickerVisible = false,
            ),
        )
    }

    @Test
    fun sessionsSheetListsSwitchesClosesAndAddsSessions() {
        val first = FilesSessionSummary(
            id = "session-1",
            hostId = 1L,
            hostName = "Debian Mini PC",
            address = "192.168.1.20",
            path = "/home/bartku/projects/portside",
        )
        val second = FilesSessionSummary(
            id = "session-2",
            hostId = 2L,
            hostName = "Raspberry Pi",
            address = "192.168.1.30",
            path = "/home/pi",
        )
        var selected: String? = null
        var closed: String? = null
        var newSession = 0
        setContent(
            sessions = listOf(first, second),
            onSelectSession = { selected = it },
            onCloseSession = { closed = it },
            onNewSession = { newSession++ },
        )

        composeRule.onNodeWithContentDescription("Sesje SFTP: 2").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Sesje SFTP").assertExists()
        composeRule.onNodeWithText("Raspberry Pi").assertExists()
        composeRule.onNodeWithText("/home/pi").assertExists()

        composeRule.onNodeWithText("Raspberry Pi").performClick()
        composeRule.waitForIdle()
        assertEquals("session-2", selected)

        composeRule.onNodeWithContentDescription("Sesje SFTP: 2").performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithContentDescription("Zamknij sesję")[0].performClick()
        composeRule.waitForIdle()
        assertEquals("session-1", closed)

        composeRule.onNodeWithText("Nowa sesja").performClick()
        composeRule.waitForIdle()
        assertEquals(1, newSession)
    }

    @Test
    fun sessionsSheetShowsRenameAction() {
        val session = FilesSessionSummary(
            id = "session-1",
            hostId = 1L,
            hostName = "Debian Mini PC",
            address = "192.168.1.20",
            path = "/home/bartku",
            displayName = "Sesja 1",
        )
        setContent(sessions = listOf(session))

        composeRule.onNodeWithContentDescription("Sesje SFTP: 1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Sesja 1").assertExists()
        composeRule.onNodeWithContentDescription("Zmień nazwę sesji SFTP").assertExists()
    }

    @Test
    fun pickerGroupHeaderCollapsesAndExpandsHosts() {
        setContent(
            state = FilesUiState(),
            hostStatuses = mapOf(1L to HostPickerStatus.ONLINE),
        )
        composeRule.waitForIdle()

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
    fun activeFilesHeaderShowsUnifiedActionsAndHostName() {
        setContent()

        composeRule.onNodeWithText("Pliki").assertExists()
        composeRule.onNodeWithText("Debian Mini PC").assertExists()
        composeRule.onNodeWithContentDescription("Katalog nadrzędny").assertExists()
        composeRule.onNodeWithContentDescription("Odśwież status").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Ulubione").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Otwórz terminal tego hosta").assertExists()
    }

    @Test
    fun fabSearchOpensFieldAndFavoritesMiniFabInvokesCallback() {
        var favoritesRequested = false
        var searched: String? = null
        setContent(
            onFavoritesVisibleChange = { if (it) favoritesRequested = true },
            onSearch = { searched = it },
        )

        composeRule.onNodeWithContentDescription("Dodaj").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Szukaj").assertExists()
        composeRule.onNodeWithContentDescription("Ulubione").assertExists()

        composeRule.onNodeWithContentDescription("Szukaj").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Szukaj plików i folderów").assertExists()
        composeRule.onNode(hasSetTextAction()).performTextInput("apk")
        composeRule.waitForIdle()
        assertEquals("apk", searched)

        composeRule.onNodeWithContentDescription("Dodaj").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Ulubione").performClick()
        composeRule.waitForIdle()
        assertEquals(true, favoritesRequested)
    }

    @Test
    fun favoritesHeaderSearchFiltersByNameAndPathAndHasNoResultsState() {
        val folderFavorite = Favorite(
            id = 1L,
            hostId = 1L,
            path = "/home/bartku/projects",
            name = "projects",
            isDirectory = true,
            addedAt = 1L,
        )
        val fileFavorite = Favorite(
            id = 2L,
            hostId = 1L,
            path = "/home/bartku/projects/portside/app-debug.apk",
            name = "app-debug.apk",
            isDirectory = false,
            addedAt = 2L,
        )
        setContent(
            favorites = listOf(folderFavorite, fileFavorite),
            favoritesVisible = true,
        )
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription("Wróć do plików").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Szukaj w ulubionych").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Szukaj w ulubionych").assertExists()
        composeRule.onNode(hasSetTextAction()).performTextInput("PORTSIDE")
        composeRule.waitForIdle()

        composeRule.onNodeWithText("app-debug.apk").assertExists()
        composeRule.onNodeWithText("projects").assertDoesNotExist()

        composeRule.onNode(hasSetTextAction()).performTextInput(" missing")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Brak pasujących ulubionych").assertExists()
        composeRule.onNodeWithText("app-debug.apk").assertDoesNotExist()

        composeRule.onNodeWithContentDescription("Zamknij wyszukiwanie").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Szukaj w ulubionych").assertDoesNotExist()
    }

    @Test
    fun breadcrumbSegmentOpensAncestorFolder() {
        var navigatedPath: String? = null
        setContent(onNavigateToPath = { navigatedPath = it })
        composeRule.waitForIdle()

        composeRule.onNodeWithText("projects").performClick()
        composeRule.waitForIdle()

        assertEquals("/home/bartku/projects", navigatedPath)
    }

    @Test
    fun filesPickerSearchFiltersHostsAndShowsNoResults() {
        setContent(
            state = FilesUiState(),
            hostStatuses = mapOf(1L to HostPickerStatus.ONLINE),
        )
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription("Szukaj hostów").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasSetTextAction()).performTextInput("zzz")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Brak hostów spełniających kryteria").assertExists()
        composeRule.onNodeWithText("Debian Mini PC").assertDoesNotExist()
    }

    @Test
    fun filesPickerHeaderHidesActiveHostSubtitle() {
        setContent(
            state = folderState.copy(hostName = "Ukryty host"),
            pickerVisible = true,
        )

        composeRule.onNodeWithText("Pliki").assertExists()
        composeRule.onNodeWithText("Ukryty host").assertDoesNotExist()
    }

    @Test
    fun terminalShortcutInvokesCallback() {
        var opened = 0
        setContent(onOpenTerminal = { opened++ })

        composeRule.onNodeWithContentDescription("Otwórz terminal tego hosta").performClick()
        composeRule.waitForIdle()
        assertEquals(1, opened)
    }

    @Test
    fun pickerShowsSessionsBadgeAndSelectingCreatesSession() {
        var selectedHost: Host? = null
        val session = FilesSessionSummary(
            id = "session-1",
            hostId = 1L,
            hostName = "Debian Mini PC",
            address = "192.168.1.20",
            path = "/home/bartku",
        )
        setContent(
            state = FilesUiState(),
            hostStatuses = mapOf(1L to HostPickerStatus.ONLINE),
            sessions = listOf(session),
            onSelectHost = { selectedHost = it },
        )
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription("Sesje SFTP: 1").assertExists()
        composeRule.onNodeWithText("Debian Mini PC").performClick()
        composeRule.waitForIdle()
        assertEquals(1L, selectedHost?.id)
    }

    @Test
    fun pickerVisibleHidesActiveFolderAndKeepsSessionsBadge() {
        val session = FilesSessionSummary(
            id = "session-1",
            hostId = 1L,
            hostName = "Debian Mini PC",
            address = "192.168.1.20",
            path = "/home/bartku/projects/portside",
        )
        setContent(pickerVisible = true, sessions = listOf(session))

        composeRule.onNodeWithText("Wybierz host SFTP").assertExists()
        composeRule.onNodeWithContentDescription("Sesje SFTP: 1").assertExists()
        composeRule.onNodeWithContentDescription("Otwórz terminal tego hosta").assertDoesNotExist()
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
    fun fileMenuAddsFavorite() {
        var added: RemoteFileEntry? = null
        setContent(onAddFavorite = { added = it })

        composeRule.onAllNodesWithContentDescription("Akcje pliku")[0].performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Dodaj do ulubionych").performClick()
        composeRule.waitForIdle()
        assertEquals("/home/bartku/projects/portside/app-debug.apk", added?.path)
    }

    @Test
    fun favoriteFileShowsStarAndRemoveOption() {
        var removed: String? = null
        setContent(
            favorites = listOf(
                Favorite(
                    id = 1L,
                    hostId = 1L,
                    path = "/home/bartku/projects/portside/app-debug.apk",
                    name = "app-debug.apk",
                    isDirectory = false,
                    addedAt = 1L,
                ),
            ),
            onRemoveFavorite = { removed = it },
        )

        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("W ulubionych").assertExists()
        composeRule.onAllNodesWithContentDescription("Akcje pliku")[0].performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Usuń z ulubionych").performClick()
        composeRule.waitForIdle()
        assertEquals("/home/bartku/projects/portside/app-debug.apk", removed)
    }

    @Test
    fun favoritesListOpensAndRemovesFavorites() {
        val folderFavorite = Favorite(
            id = 1L,
            hostId = 1L,
            path = "/home/bartku/projects",
            name = "projects",
            isDirectory = true,
            addedAt = 1L,
        )
        val fileFavorite = Favorite(
            id = 2L,
            hostId = 1L,
            path = "/home/bartku/projects/portside/app-debug.apk",
            name = "app-debug.apk",
            isDirectory = false,
            addedAt = 2L,
        )
        var openedFavorite: Favorite? = null
        var removedPath: String? = null
        setContent(
            favorites = listOf(folderFavorite, fileFavorite),
            favoritesVisible = true,
            onOpenFavorite = { openedFavorite = it },
            onRemoveFavorite = { removedPath = it },
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Ulubione").assertExists()
        composeRule.onNodeWithText("projects").assertExists()
        composeRule.onNodeWithText("app-debug.apk").performClick()
        composeRule.waitForIdle()
        assertEquals(fileFavorite.path, openedFavorite?.path)
        composeRule.onAllNodesWithContentDescription("Usuń z ulubionych")[0].performClick()
        composeRule.waitForIdle()
        assertEquals(folderFavorite.path, removedPath)
    }

    @Test
    fun emptyFavoritesViewShowsHint() {
        setContent(favoritesVisible = true)

        composeRule.onNodeWithText("Brak ulubionych").assertExists()
        composeRule.onNodeWithText("Dodaj pliki lub foldery do ulubionych, używając menu ⋮.").assertExists()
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
