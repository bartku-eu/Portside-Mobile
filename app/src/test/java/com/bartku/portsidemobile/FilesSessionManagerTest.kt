package com.bartku.portsidemobile

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.bartku.portsidemobile.data.model.AuthType
import com.bartku.portsidemobile.data.model.Host
import com.bartku.portsidemobile.data.model.HostInput
import com.bartku.portsidemobile.data.repository.Favorite
import com.bartku.portsidemobile.data.repository.FavoriteRepository
import com.bartku.portsidemobile.data.repository.HostRepository
import com.bartku.portsidemobile.data.repository.HostSaveResult
import com.bartku.portsidemobile.data.secrets.SecretStore
import com.bartku.portsidemobile.ssh.RemoteFileEntry
import com.bartku.portsidemobile.ssh.SshHostKeyVerifier
import com.bartku.portsidemobile.ssh.SshSessionOptions
import com.bartku.portsidemobile.ui.files.FilesSessionManager
import com.bartku.portsidemobile.ui.files.SftpOperations
import java.io.File
import java.util.Collections
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "pl-rPL")
class FilesSessionManagerTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(UnconfinedTestDispatcher())

    private val host = Host(
        id = 1L,
        name = "Debian Mini PC",
        groupName = "HOMELAB & LAN",
        address = "127.0.0.1",
        port = 22,
        username = "bartku",
        authType = AuthType.PASSWORD,
        secretId = "secret-1",
    )

    private val createdSessions = Collections.synchronizedList(mutableListOf<FakeSftpOperations>())

    private val repository = object : HostRepository {
        override fun observeHosts(): Flow<List<Host>> = flowOf(listOf(host))
        override suspend fun getHost(id: Long): Host? = host.takeIf { it.id == id }
        override suspend fun saveHost(input: HostInput): HostSaveResult = HostSaveResult.Invalid(emptyMap())
        override suspend fun deleteHost(host: Host) = Unit
    }

    private val secrets = object : SecretStore {
        override fun put(id: String, value: String) = Unit
        override fun get(id: String): String? = if (id == "secret-1") "secret" else null
        override fun delete(id: String) = Unit
    }

    private val favorites = object : FavoriteRepository {
        override fun observeFavorites(hostId: Long): Flow<List<Favorite>> = flowOf(emptyList())
        override suspend fun addFavorite(hostId: Long, path: String, name: String, isDirectory: Boolean) = Unit
        override suspend fun removeFavorite(hostId: Long, path: String) = Unit
        override suspend fun removeFavoriteTree(hostId: Long, path: String) = Unit
        override suspend fun renameFavorite(hostId: Long, oldPath: String, newPath: String, newName: String) = Unit
    }

    private fun manager(
        sessionFactory: (SshSessionOptions) -> SftpOperations = {
            FakeSftpOperations().also { createdSessions += it }
        },
    ): FilesSessionManager {
        val context: Context = ApplicationProvider.getApplicationContext()
        return FilesSessionManager(
            context = context,
            hostRepository = repository,
            secretStore = secrets,
            hostKeyVerifier = SshHostKeyVerifier { _, _, _ -> true },
            favoriteRepository = favorites,
            sessionFactory = sessionFactory,
            searchDebounceMs = 0L,
        )
    }

    @Test
    fun multipleSessionsForSameHostKeepIndependentFolders() {
        val manager = manager()
        try {
            manager.openHost(host.id, reuseExisting = false)
            await { manager.sessions.value.size == 1 && !manager.uiState.value.isLoading }
            val firstId = manager.uiState.value.sessionId!!
            assertEquals("/home/bartku", manager.uiState.value.path)

            val projects = manager.uiState.value.entries.first { it.name == "projects" }
            manager.openDirectory(projects)
            await { manager.uiState.value.path == "/home/bartku/projects" && !manager.uiState.value.busy }

            manager.openHost(host.id, reuseExisting = false)
            await { manager.sessions.value.size == 2 && !manager.uiState.value.isLoading }
            val secondId = manager.uiState.value.sessionId!!
            assertTrue(firstId != secondId)
            assertEquals(2, manager.sessions.value.count { it.hostId == host.id })
            assertEquals("/home/bartku", manager.uiState.value.path)

            manager.selectSession(firstId)
            assertEquals(firstId, manager.uiState.value.sessionId)
            assertEquals("/home/bartku/projects", manager.uiState.value.path)

            manager.openHost(host.id, reuseExisting = true)
            assertEquals(firstId, manager.uiState.value.sessionId)
            assertEquals("/home/bartku/projects", manager.uiState.value.path)

            manager.closeSession(firstId)
            assertEquals(listOf(secondId), manager.sessions.value.map { it.id })
            assertEquals(secondId, manager.uiState.value.sessionId)
            assertEquals("/home/bartku", manager.uiState.value.path)
            assertTrue(createdSessions.first().closed)

            manager.closeAllSessions()
            assertTrue(manager.sessions.value.isEmpty())
            assertEquals(null, manager.uiState.value.sessionId)
            assertTrue(createdSessions.all { it.closed })
        } finally {
            manager.closeAllSessions()
        }
    }

    @Test
    fun hidesHiddenEntriesUntilEnabledAndFiltersSearch() {
        val manager = manager()
        try {
            manager.openHost(host.id, reuseExisting = false)
            await { !manager.uiState.value.isLoading }
            assertTrue(manager.uiState.value.entries.none { it.name.startsWith(".") })

            manager.search(".env")
            await { !manager.uiState.value.isSearching }
            assertTrue(manager.uiState.value.searchResults.isEmpty())

            manager.setShowHiddenFiles(true)
            await { manager.uiState.value.entries.any { it.name == ".env" } }

            manager.search(".env")
            await {
                !manager.uiState.value.isSearching &&
                    manager.uiState.value.searchResults.any { it.entry.name == ".env" }
            }
        } finally {
            manager.closeAllSessions()
        }
    }

    @Test
    fun breadcrumbNavigationLoadsAncestorAndRejectsNonAncestor() {
        val manager = manager()
        try {
            manager.openHost(host.id, reuseExisting = false)
            await { !manager.uiState.value.isLoading }
            manager.openDirectory(manager.uiState.value.entries.first { it.name == "projects" })
            await { manager.uiState.value.path == "/home/bartku/projects" && !manager.uiState.value.busy }

            manager.openAncestorDirectory("/home/bartku")
            await { manager.uiState.value.path == "/home/bartku" && !manager.uiState.value.busy }
            assertEquals(listOf("projects"), manager.uiState.value.entries.map { it.name })

            manager.openAncestorDirectory("/")
            await { manager.uiState.value.path == "/" && !manager.uiState.value.busy }
            assertEquals(listOf("home"), manager.uiState.value.entries.map { it.name })

            manager.openAncestorDirectory("/var/log")
            assertEquals("/", manager.uiState.value.path)
        } finally {
            manager.closeAllSessions()
        }
    }

    @Test
    fun searchesCurrentFolderAndSubfoldersRecursively() {
        val manager = manager()
        try {
            manager.openHost(host.id, reuseExisting = false)
            await { !manager.uiState.value.isLoading }

            manager.search("file")
            await {
                !manager.uiState.value.isSearching &&
                    manager.uiState.value.searchResults.isNotEmpty()
            }

            val results = manager.uiState.value.searchResults
            assertEquals(1, results.size)
            assertEquals("projects/file.txt", results.first().relativePath)
            assertEquals("/home/bartku/projects/file.txt", results.first().entry.path)

            manager.search("projects")
            await {
                !manager.uiState.value.isSearching &&
                    manager.uiState.value.searchResults.any { it.entry.path == "/home/bartku/projects" }
            }

            manager.search("")
            assertEquals("", manager.uiState.value.searchQuery)
            assertTrue(manager.uiState.value.searchResults.isEmpty())
        } finally {
            manager.closeAllSessions()
        }
    }

    @Test
    fun sessionsGetDefaultAndCustomNamesPerHost() {
        val manager = manager()
        try {
            manager.openHost(host.id, reuseExisting = false)
            await { manager.sessions.value.size == 1 && !manager.uiState.value.isLoading }
            val first = manager.sessions.value.first()
            assertEquals("Sesja 1", first.displayName)

            manager.openHost(host.id, reuseExisting = false)
            await { manager.sessions.value.size == 2 && !manager.uiState.value.isLoading }
            val second = manager.sessions.value.last()
            assertEquals("Sesja 2", second.displayName)

            manager.renameSession(second.id, "  Produkcja  ")
            val renamed = manager.sessions.value.first { it.id == second.id }
            assertEquals("Produkcja", renamed.displayName)

            manager.renameSession(second.id, "   ")
            assertEquals("Sesja 2", manager.sessions.value.first { it.id == second.id }.displayName)

            manager.renameSession(second.id, "Produkcja")
            manager.closeSession(second.id)
            manager.openHost(host.id, reuseExisting = false)
            await { manager.sessions.value.size == 2 && !manager.uiState.value.isLoading }
            assertEquals(
                "Sesja 3",
                manager.sessions.value
                    .first { it.id != first.id }
                    .displayName,
            )
        } finally {
            manager.closeAllSessions()
        }
    }

    @Test
    fun goHomeAndGoUpOperateOnActiveSessionOnly() {
        val manager = manager()
        try {
            manager.openHost(host.id, reuseExisting = false)
            await { !manager.uiState.value.isLoading }
            val firstId = manager.uiState.value.sessionId!!
            val projects = manager.uiState.value.entries.first { it.name == "projects" }
            manager.openDirectory(projects)
            await { manager.uiState.value.path == "/home/bartku/projects" && !manager.uiState.value.busy }

            manager.goHome()
            await { manager.uiState.value.path == "/home/bartku" && !manager.uiState.value.busy }

            manager.goUp()
            await { manager.uiState.value.path == "/home" && !manager.uiState.value.busy }

            manager.openHost(host.id, reuseExisting = false)
            await { manager.sessions.value.size == 2 && !manager.uiState.value.isLoading }
            assertEquals("/home/bartku", manager.uiState.value.path)

            manager.selectSession(firstId)
            assertEquals("/home", manager.uiState.value.path)
            assertFalse(manager.uiState.value.isLoading)
        } finally {
            manager.closeAllSessions()
        }
    }

    @Test
    fun goUpReconnectsWhenBackgroundSftpSessionDied() {
        val manager = manager(
            sessionFactory = {
                FakeSftpOperations().also { fake ->
                    if (createdSessions.isEmpty()) {
                        fake.failNextListForPath = "/home"
                    }
                    createdSessions += fake
                }
            },
        )
        try {
            manager.openHost(host.id, reuseExisting = false)
            await { !manager.uiState.value.isLoading }
            assertEquals("/home/bartku", manager.uiState.value.path)

            manager.goUp()
            await { manager.uiState.value.path == "/home" && !manager.uiState.value.busy && manager.uiState.value.error == null }

            assertEquals(2, createdSessions.size)
            assertTrue(createdSessions.first().closed)
            assertTrue(createdSessions[1].listCalls.contains("/home"))
        } finally {
            manager.closeAllSessions()
        }
    }

    private fun await(timeoutMs: Long = 3_000L, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (!condition()) {
            check(System.currentTimeMillis() < deadline) { "Condition was not met in ${timeoutMs}ms" }
            Thread.sleep(5)
        }
    }
}

private class FakeSftpOperations : SftpOperations {
    @Volatile
    var closed: Boolean = false
        private set

    @Volatile
    var failNextListForPath: String? = null

    val listCalls = Collections.synchronizedList(mutableListOf<String>())

    override fun canonicalHome(): String = "/home/bartku"

    override fun list(path: String): List<RemoteFileEntry> {
        listCalls += path
        if (path == failNextListForPath) {
            failNextListForPath = null
            throw java.io.IOException("Software caused connection abort")
        }
        return entriesFor(path)
    }

    private fun entriesFor(path: String): List<RemoteFileEntry> = when (path) {
        "/" -> listOf(entry("home", "/home", isDirectory = true))
        "/home" -> listOf(entry("bartku", "/home/bartku", isDirectory = true))
        "/home/bartku" -> listOf(
            entry("projects", "/home/bartku/projects", isDirectory = true),
            entry(".config", "/home/bartku/.config", isDirectory = true),
            entry(".env", "/home/bartku/.env", isDirectory = false),
        )
        "/home/bartku/projects" -> listOf(
            entry("file.txt", "/home/bartku/projects/file.txt", isDirectory = false),
            entry(".secret", "/home/bartku/projects/.secret", isDirectory = false),
        )
        else -> emptyList()
    }

    override fun download(remotePath: String, localFile: File) = Unit
    override fun upload(localFile: File, remotePath: String) = Unit
    override fun createDirectory(remotePath: String) = Unit
    override fun rename(oldPath: String, newPath: String) = Unit
    override fun delete(remotePath: String, isDirectory: Boolean) = Unit
    override fun close() {
        closed = true
    }

    private fun entry(name: String, path: String, isDirectory: Boolean) = RemoteFileEntry(
        name = name,
        path = path,
        isDirectory = isDirectory,
        size = 0L,
        modifiedEpochSeconds = 0L,
    )
}
