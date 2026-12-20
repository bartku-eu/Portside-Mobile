package com.bartku.portsidemobile.ui.files

import android.content.Context
import android.net.Uri
import com.bartku.portsidemobile.R
import com.bartku.portsidemobile.data.model.AuthType
import com.bartku.portsidemobile.data.model.Host
import com.bartku.portsidemobile.data.repository.FavoriteRepository
import com.bartku.portsidemobile.data.repository.HostRepository
import com.bartku.portsidemobile.data.secrets.SecretStore
import com.bartku.portsidemobile.ssh.RemoteFileEntry
import com.bartku.portsidemobile.ssh.SftpSession
import com.bartku.portsidemobile.ssh.HostRoute
import com.bartku.portsidemobile.ssh.HostRouteResolver
import com.bartku.portsidemobile.ssh.SshAuth
import com.bartku.portsidemobile.ssh.SshHostKeyVerifier
import com.bartku.portsidemobile.ssh.SshSessionOptions
import java.io.Closeable
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MAX_TEXT_FILE_BYTES = 1L * 1024L * 1024L
private const val MAX_SESSION_NAME_LENGTH = 32
private const val SEARCH_DEBOUNCE_MS = 300L
private const val MAX_SEARCH_DEPTH = 8
private const val MAX_SEARCH_RESULTS = 200

interface SftpOperations : Closeable {
    fun canonicalHome(): String
    fun list(path: String): List<RemoteFileEntry>
    fun download(remotePath: String, localFile: File)
    fun upload(localFile: File, remotePath: String)
    fun createDirectory(remotePath: String)
    fun rename(oldPath: String, newPath: String)
    fun delete(remotePath: String, isDirectory: Boolean)
    override fun close()
}

class SftpOperationsAdapter(private val session: SftpSession) : SftpOperations {
    override fun canonicalHome(): String = session.canonicalHome()
    override fun list(path: String): List<RemoteFileEntry> = session.list(path)
    override fun download(remotePath: String, localFile: File) = session.download(remotePath, localFile)
    override fun upload(localFile: File, remotePath: String) = session.upload(localFile, remotePath)
    override fun createDirectory(remotePath: String) = session.createDirectory(remotePath)
    override fun rename(oldPath: String, newPath: String) = session.rename(oldPath, newPath)
    override fun delete(remotePath: String, isDirectory: Boolean) = session.delete(remotePath, isDirectory)
    override fun close() = session.close()
}

data class FilesSessionSummary(
    val id: String,
    val hostId: Long,
    val hostName: String,
    val address: String,
    val path: String = "",
    val isLoading: Boolean = false,
    val busy: Boolean = false,
    val hasError: Boolean = false,
    val displayName: String = hostName,
)

data class FilesSearchResult(
    val entry: RemoteFileEntry,
    val relativePath: String,
)

/**
 * Owns all SFTP file browser sessions in the application process. Sessions
 * keep their folder and connection alive while the user works in the terminal
 * or another screen, and multiple sessions can target the same host.
 */
class FilesSessionManager(
    context: Context,
    private val hostRepository: HostRepository,
    private val secretStore: SecretStore,
    private val hostKeyVerifier: SshHostKeyVerifier,
    private val favoriteRepository: FavoriteRepository,
    private val sessionFactory: (SshSessionOptions) -> SftpOperations = {
        SftpOperationsAdapter(SftpSession.connect(it))
    },
    private val searchDebounceMs: Long = SEARCH_DEBOUNCE_MS,
    private val routeResolver: HostRouteResolver = HostRouteResolver(),
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _uiState = MutableStateFlow(FilesUiState())
    val uiState: StateFlow<FilesUiState> = _uiState.asStateFlow()

    private val _sessions = MutableStateFlow<List<FilesSessionSummary>>(emptyList())
    val sessions: StateFlow<List<FilesSessionSummary>> = _sessions.asStateFlow()

    private class SessionHolder(
        val id: String,
        val host: Host,
        val defaultName: String,
    ) {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        var operations: SftpOperations? = null
        var homePath: String? = null
        var customName: String? = null
        val displayName: String
            get() = customName?.takeIf { it.isNotBlank() } ?: defaultName
        var state: FilesUiState = FilesUiState(
            sessionId = id,
            hostId = host.id,
            hostName = host.name,
            isLoading = true,
        )
        var lastUsed: Long = 0L
        var closed: Boolean = false
        var searchJob: Job? = null
    }

    private var showHiddenFiles: Boolean = false

    private val holders = LinkedHashMap<String, SessionHolder>()
    private val sessionCounters = mutableMapOf<Long, Int>()
    private var activeId: String? = null
    private var activityCounter = 0L

    private fun activeHolder(): SessionHolder? = activeId?.let { holders[it] }

    private fun visibleEntries(entries: List<RemoteFileEntry>): List<RemoteFileEntry> =
        if (showHiddenFiles) entries else entries.filterNot { it.name.startsWith(".") }

    fun setShowHiddenFiles(showHidden: Boolean) {
        if (showHiddenFiles == showHidden) return
        showHiddenFiles = showHidden
        holders.values.forEach { holder ->
            if (holder.closed) return@forEach
            holder.scope.launch {
                val operations = holder.operations ?: return@launch
                try {
                    val entries = listPath(holder, operations, holder.state.path)
                    updateHolder(holder) { it.copy(entries = entries) }
                    rerunSearchIfActive(holder)
                } catch (_: Exception) {
                    // Keep the current listing when the refresh fails.
                }
            }
        }
    }

    private fun clearSearch(holder: SessionHolder) {
        holder.searchJob?.cancel()
        holder.searchJob = null
        if (
            holder.state.searchQuery.isNotEmpty() ||
            holder.state.searchResults.isNotEmpty() ||
            holder.state.isSearching
        ) {
            updateHolder(holder) {
                it.copy(searchQuery = "", searchResults = emptyList(), isSearching = false)
            }
        }
    }

    fun search(query: String) {
        val holder = activeHolder() ?: return
        startSearch(holder, query)
    }

    private fun startSearch(holder: SessionHolder, query: String) {
        holder.searchJob?.cancel()
        holder.searchJob = null
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            clearSearch(holder)
            return
        }
        val rootPath = holder.state.path
        updateHolder(holder) {
            it.copy(
                searchQuery = trimmed,
                searchResults = emptyList(),
                isSearching = true,
                error = null,
            )
        }
        holder.searchJob = holder.scope.launch {
            try {
                delay(searchDebounceMs)
                val operations = holder.operations ?: reconnectOperations(holder)
                    ?: error("Brak połączenia SFTP.")
                val results = withContext(Dispatchers.IO) {
                    searchRecursive(holder, operations, rootPath, trimmed)
                }
                if (holder.state.path == rootPath && holder.state.searchQuery == trimmed) {
                    updateHolder(holder) {
                        it.copy(searchResults = results, isSearching = false)
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (holder.state.path == rootPath && holder.state.searchQuery == trimmed) {
                    updateHolder(holder) {
                        it.copy(
                            isSearching = false,
                            error = error.message ?: "Błąd wyszukiwania plików.",
                        )
                    }
                }
            }
        }
    }

    private suspend fun searchRecursive(
        holder: SessionHolder,
        operations: SftpOperations,
        rootPath: String,
        query: String,
    ): List<FilesSearchResult> {
        val results = mutableListOf<FilesSearchResult>()
        val queue = ArrayDeque<Pair<String, Int>>()
        val visited = HashSet<String>()
        queue.add(rootPath to 0)
        visited.add(rootPath)
        while (queue.isNotEmpty() && results.size < MAX_SEARCH_RESULTS) {
            currentCoroutineContext().ensureActive()
            if (holder.closed) break
            val (directory, depth) = queue.removeFirst()
            val entries = try {
                operations.list(directory)
            } catch (error: Exception) {
                if (directory == rootPath) throw error else emptyList()
            }
            for (entry in entries) {
                currentCoroutineContext().ensureActive()
                if (!showHiddenFiles && entry.name.startsWith(".")) continue
                val relative = relativePath(rootPath, entry.path)
                if (entry.name.contains(query, ignoreCase = true)) {
                    results += FilesSearchResult(entry = entry, relativePath = relative)
                    if (results.size >= MAX_SEARCH_RESULTS) break
                }
                if (entry.isDirectory && depth < MAX_SEARCH_DEPTH) {
                    if (visited.add(entry.path)) {
                        queue.add(entry.path to depth + 1)
                    }
                }
            }
        }
        return results.sortedWith(
            compareBy<FilesSearchResult> { !it.entry.isDirectory }
                .thenBy { it.relativePath.lowercase() },
        )
    }

    private fun relativePath(rootPath: String, path: String): String {
        if (rootPath == "/") return path.removePrefix("/")
        val prefix = if (rootPath.endsWith("/")) rootPath else "$rootPath/"
        return path.removePrefix(prefix).ifEmpty { path }
    }

    private fun rerunSearchIfActive(holder: SessionHolder) {
        val query = holder.state.searchQuery
        if (query.isNotEmpty()) startSearch(holder, query)
    }

    private fun publishSummaries() {
        _sessions.value = holders.values.map { holder ->
            val state = holder.state
            FilesSessionSummary(
                id = holder.id,
                hostId = holder.host.id,
                hostName = holder.host.name,
                address = holder.host.address,
                path = state.path,
                isLoading = state.isLoading,
                busy = state.busy,
                hasError = state.error != null,
                displayName = holder.displayName,
            )
        }
    }

    private fun nextDefaultName(hostId: Long): String {
        val next = (sessionCounters[hostId] ?: 0) + 1
        sessionCounters[hostId] = next
        return appContext.getString(R.string.files_session_default_name, next)
    }

    private fun publishSession(holder: SessionHolder) {
        publishSummaries()
        if (activeId == holder.id) {
            _uiState.value = holder.state
        }
    }

    private fun publishAll() {
        publishSummaries()
        _uiState.value = activeHolder()?.state ?: FilesUiState()
    }

    private fun updateHolder(holder: SessionHolder, transform: (FilesUiState) -> FilesUiState) {
        if (holder.closed) return
        holder.state = transform(holder.state)
        publishSession(holder)
    }

    fun openHost(hostId: Long, reuseExisting: Boolean = true) {
        if (hostId <= 0L) return
        if (reuseExisting) {
            val existing = holders.values
                .filter { it.host.id == hostId }
                .maxByOrNull { it.lastUsed }
            if (existing != null) {
                selectSession(existing.id)
                return
            }
        }
        scope.launch {
            val host = hostRepository.getHost(hostId)
            if (host == null) {
                val active = activeHolder()
                if (active != null) {
                    updateHolder(active) { it.copy(message = "Nie znaleziono hosta.") }
                } else {
                    _uiState.value = _uiState.value.copy(message = "Nie znaleziono hosta.")
                }
                return@launch
            }
            if (reuseExisting) {
                val existing = holders.values
                    .filter { it.host.id == hostId }
                    .maxByOrNull { it.lastUsed }
                if (existing != null) {
                    selectSession(existing.id)
                    return@launch
                }
            }
            val holder = SessionHolder(
                id = "${host.id}-${UUID.randomUUID()}",
                host = host,
                defaultName = nextDefaultName(host.id),
            ).also { it.lastUsed = ++activityCounter }
            holders[holder.id] = holder
            activeId = holder.id
            publishAll()
            startConnection(holder, host)
        }
    }

    private fun startConnection(holder: SessionHolder, host: Host) {
        holder.scope.launch {
            try {
                val preferredRoute = routeResolver.select(
                    primaryAddress = host.address,
                    primaryPort = host.port,
                    fallbackAddress = host.fallbackAddress,
                    fallbackPort = host.fallbackPort,
                )
                val options = host.toOptions(preferredRoute) ?: error("Brak zapisanego poświadczenia hosta.")
                val operations = withContext(Dispatchers.IO) { sessionFactory(options) }
                if (holder.closed) {
                    withContext(Dispatchers.IO) { runCatching { operations.close() } }
                    return@launch
                }
                holder.operations = operations
                val home = withContext(Dispatchers.IO) { operations.canonicalHome() }
                if (holder.closed) return@launch
                val entries = visibleEntries(withContext(Dispatchers.IO) { operations.list(home) })
                if (holder.closed) return@launch
                holder.homePath = home
                updateHolder(holder) {
                    it.copy(
                        path = home,
                        homePath = home,
                        entries = entries,
                        isLoading = false,
                        error = null,
                    )
                }
            } catch (error: Exception) {
                if (holder.closed) return@launch
                holder.operations?.let { operations -> runCatching { operations.close() } }
                holder.operations = null
                updateHolder(holder) {
                    it.copy(
                        isLoading = false,
                        error = error.message ?: "Nie udało się otworzyć SFTP.",
                    )
                }
            }
        }
    }

    fun selectSession(sessionId: String) {
        val holder = holders[sessionId] ?: return
        activeHolder()?.let { clearSearch(it) }
        clearSearch(holder)
        activeId = sessionId
        holder.lastUsed = ++activityCounter
        publishAll()
    }

    fun renameSession(sessionId: String, newName: String?) {
        val holder = holders[sessionId] ?: return
        val trimmed = newName?.trim()?.take(MAX_SESSION_NAME_LENGTH)
        holder.customName = trimmed?.takeIf { it.isNotEmpty() }
        publishSummaries()
    }

    fun closeSession(sessionId: String) {
        val holder = holders.remove(sessionId) ?: return
        holder.closed = true
        holder.scope.cancel()
        holder.operations?.let { operations -> runCatching { operations.close() } }
        holder.operations = null
        if (activeId == sessionId) {
            activeId = holders.values.maxByOrNull { it.lastUsed }?.id
        }
        publishAll()
    }

    fun closeAllSessions() {
        val current = holders.values.toList()
        holders.clear()
        activeId = null
        current.forEach { holder ->
            holder.closed = true
            holder.scope.cancel()
            holder.operations?.let { operations -> runCatching { operations.close() } }
            holder.operations = null
        }
        publishAll()
    }

    fun refresh() {
        val holder = activeHolder() ?: return
        val path = holder.state.path
        holder.scope.launch {
            updateHolder(holder) { it.copy(busy = true, refreshing = true, error = null) }
            try {
                val operations = holder.operations ?: reconnectOperations(holder)
                    ?: error("Brak połączenia SFTP.")
                val entries = listPath(holder, operations, path)
                updateHolder(holder) { it.copy(entries = entries, busy = false, refreshing = false) }
            } catch (error: Exception) {
                updateHolder(holder) {
                    it.copy(
                        busy = false,
                        refreshing = false,
                        error = error.message ?: "Błąd listowania katalogu.",
                    )
                }
            }
        }
    }

    fun openFavoriteDirectory(path: String, onOpened: () -> Unit = {}) {
        val holder = activeHolder() ?: return
        navigateTo(holder, path, "Nie znaleziono wybranej ścieżki.", onOpened)
    }

    fun openFavoriteFile(path: String, onResolved: (RemoteFileEntry?) -> Unit) {
        val holder = activeHolder() ?: return
        val parent = path.substringBeforeLast('/', missingDelimiterValue = "/").ifEmpty { "/" }
        holder.scope.launch {
            updateHolder(holder) { it.copy(busy = true, error = null) }
            try {
                val operations = holder.operations ?: reconnectOperations(holder)
                    ?: error("Brak połączenia SFTP.")
                val entries = listPath(holder, operations, parent, applyHiddenFilter = false)
                val entry = entries.firstOrNull { it.path == path }
                if (entry == null) {
                    updateHolder(holder) {
                        it.copy(busy = false, error = "Nie znaleziono wybranej ścieżki.")
                    }
                    onResolved(null)
                    return@launch
                }
                updateHolder(holder) {
                    it.copy(path = parent, entries = visibleEntries(entries), busy = false, error = null)
                }
                onResolved(entry)
            } catch (error: Exception) {
                updateHolder(holder) {
                    it.copy(
                        busy = false,
                        error = error.message ?: "Nie znaleziono wybranej ścieżki.",
                    )
                }
                onResolved(null)
            }
        }
    }

    fun openDirectory(entry: RemoteFileEntry) {
        if (!entry.isDirectory) return
        val holder = activeHolder() ?: return
        navigateTo(holder, entry.path, "Błąd listowania katalogu.")
    }

    fun openAncestorDirectory(path: String) {
        val holder = activeHolder() ?: return
        val targetPath = normalizeRemotePath(path)
        val currentPath = normalizeRemotePath(holder.state.path)
        val isAncestor = targetPath != currentPath &&
            (targetPath == "/" && currentPath.startsWith("/") ||
                currentPath.startsWith("${targetPath.trimEnd('/')}/"))
        if (!isAncestor) return
        navigateTo(holder, targetPath, "Błąd listowania katalogu.")
    }

    private fun normalizeRemotePath(path: String): String {
        val absolute = path.trim().startsWith("/")
        val segments = path.trim().split('/').filter { it.isNotEmpty() && it != "." }
        val normalized = segments.joinToString("/")
        return when {
            normalized.isEmpty() -> "/"
            absolute -> "/$normalized"
            else -> normalized
        }
    }

    fun goUp() {
        val holder = activeHolder() ?: return
        val path = holder.state.path
        if (path == "/" || path.isEmpty()) return
        val parent = path.substringBeforeLast('/', missingDelimiterValue = "/").ifEmpty { "/" }
        navigateTo(holder, parent, "Błąd listowania katalogu.")
    }

    fun goHome() {
        val holder = activeHolder() ?: return
        val home = holder.homePath ?: holder.state.homePath ?: return
        if (home == holder.state.path) return
        navigateTo(holder, home, "Błąd listowania katalogu.")
    }

    private fun navigateTo(
        holder: SessionHolder,
        targetPath: String,
        errorMessage: String,
        onSuccess: () -> Unit = {},
    ) {
        clearSearch(holder)
        holder.scope.launch {
            updateHolder(holder) { it.copy(busy = true, error = null) }
            try {
                val operations = holder.operations ?: reconnectOperations(holder)
                    ?: error("Brak połączenia SFTP.")
                val entries = listPath(holder, operations, targetPath)
                updateHolder(holder) {
                    it.copy(path = targetPath, entries = entries, busy = false, error = null)
                }
                onSuccess()
            } catch (error: Exception) {
                updateHolder(holder) {
                    it.copy(busy = false, error = error.message ?: errorMessage)
                }
            }
        }
    }

    private suspend fun listPath(
        holder: SessionHolder,
        operations: SftpOperations,
        path: String,
        applyHiddenFilter: Boolean = true,
    ): List<RemoteFileEntry> {
        val entries = try {
            withContext(Dispatchers.IO) { operations.list(path) }
        } catch (error: Exception) {
            if (holder.closed) throw error
            val fresh = reconnectOperations(holder) ?: throw error
            withContext(Dispatchers.IO) { fresh.list(path) }
        }
        return if (applyHiddenFilter) visibleEntries(entries) else entries
    }

    private suspend fun reconnectOperations(holder: SessionHolder): SftpOperations? {
        val old = holder.operations
        holder.operations = null
        if (old != null) {
            withContext(Dispatchers.IO) { runCatching { old.close() } }
        }
        val preferredRoute = routeResolver.select(
            primaryAddress = holder.host.address,
            primaryPort = holder.host.port,
            fallbackAddress = holder.host.fallbackAddress,
            fallbackPort = holder.host.fallbackPort,
        )
        val options = holder.host.toOptions(preferredRoute) ?: return null
        val fresh = try {
            withContext(Dispatchers.IO) { sessionFactory(options) }
        } catch (_: Exception) {
            return null
        }
        if (holder.closed) {
            withContext(Dispatchers.IO) { runCatching { fresh.close() } }
            return null
        }
        holder.operations = fresh
        return fresh
    }

    fun upload(uri: Uri, displayName: String) {
        val holder = activeHolder() ?: return
        val operations = holder.operations ?: return
        val directory = holder.state.path
        holder.scope.launch {
            updateHolder(holder) { it.copy(busy = true, error = null) }
            var temp: File? = null
            try {
                val result = withContext(Dispatchers.IO) {
                    val tempFile = File.createTempFile("portside-upload-", ".tmp", appContext.cacheDir)
                    temp = tempFile
                    appContext.contentResolver.openInputStream(uri)?.use { input ->
                        tempFile.outputStream().use { output -> input.copyTo(output) }
                    } ?: error("Nie można odczytać wybranego pliku.")
                    val target = if (directory == "/") "/$displayName" else "$directory/$displayName"
                    operations.upload(tempFile, target)
                    operations.list(directory)
                }
                updateHolder(holder) {
                    it.copy(entries = visibleEntries(result), busy = false, message = "Wysłano $displayName")
                }
                rerunSearchIfActive(holder)
            } catch (error: Exception) {
                updateHolder(holder) {
                    it.copy(busy = false, error = error.message ?: "Błąd wysyłania pliku.")
                }
            } finally {
                temp?.delete()
            }
        }
    }

    fun download(entry: RemoteFileEntry, uri: Uri) {
        val holder = activeHolder() ?: return
        val operations = holder.operations ?: return
        holder.scope.launch {
            updateHolder(holder) { it.copy(busy = true, error = null) }
            var temp: File? = null
            try {
                withContext(Dispatchers.IO) {
                    val tempFile = File.createTempFile("portside-download-", ".tmp", appContext.cacheDir)
                    temp = tempFile
                    operations.download(entry.path, tempFile)
                    appContext.contentResolver.openOutputStream(uri)?.use { output ->
                        tempFile.inputStream().use { input -> input.copyTo(output) }
                    } ?: error("Nie można zapisać pliku docelowego.")
                }
                updateHolder(holder) {
                    it.copy(busy = false, message = "Pobrano ${entry.name}")
                }
            } catch (error: Exception) {
                updateHolder(holder) {
                    it.copy(busy = false, error = error.message ?: "Błąd pobierania pliku.")
                }
            } finally {
                temp?.delete()
            }
        }
    }

    fun createFolder(name: String) {
        val holder = activeHolder() ?: return
        val operations = holder.operations ?: return
        val directory = holder.state.path
        val clean = name.trim()
        validateNewEntryName(clean)?.let { message ->
            updateHolder(holder) { it.copy(error = message) }
            return
        }
        if (holder.state.entries.any { it.name == clean }) {
            updateHolder(holder) { it.copy(error = "Element o nazwie „$clean” już istnieje.") }
            return
        }
        holder.scope.launch {
            updateHolder(holder) { it.copy(busy = true, error = null) }
            try {
                val target = if (directory == "/") "/$clean" else "$directory/$clean"
                val entries = withContext(Dispatchers.IO) {
                    operations.createDirectory(target)
                    operations.list(directory)
                }
                updateHolder(holder) { it.copy(entries = visibleEntries(entries), busy = false) }
                rerunSearchIfActive(holder)
            } catch (error: Exception) {
                updateHolder(holder) {
                    it.copy(busy = false, error = error.message ?: "Nie udało się utworzyć folderu.")
                }
            }
        }
    }

    fun createTextFile(name: String, onCreated: (RemoteFileEntry) -> Unit) {
        val holder = activeHolder() ?: return
        val operations = holder.operations ?: return
        val directory = holder.state.path
        val clean = name.trim()
        validateNewEntryName(clean)?.let { message ->
            updateHolder(holder) { it.copy(error = message) }
            return
        }
        if (holder.state.entries.any { it.name == clean }) {
            updateHolder(holder) { it.copy(error = "Element o nazwie „$clean” już istnieje.") }
            return
        }
        holder.scope.launch {
            updateHolder(holder) { it.copy(busy = true, error = null) }
            var temp: File? = null
            try {
                val target = if (directory == "/") "/$clean" else "$directory/$clean"
                val entries = withContext(Dispatchers.IO) {
                    val tempFile = File.createTempFile("portside-new-", ".tmp", appContext.cacheDir)
                    temp = tempFile
                    tempFile.writeText("")
                    operations.upload(tempFile, target)
                    operations.list(directory)
                }
                val visible = visibleEntries(entries)
                updateHolder(holder) { it.copy(entries = visible, busy = false) }
                rerunSearchIfActive(holder)
                val created = visible.firstOrNull { it.name == clean }
                    ?: RemoteFileEntry(
                        name = clean,
                        path = target,
                        isDirectory = false,
                        size = 0L,
                        modifiedEpochSeconds = System.currentTimeMillis() / 1_000L,
                    )
                onCreated(created)
            } catch (error: Exception) {
                updateHolder(holder) {
                    it.copy(busy = false, error = error.message ?: "Nie udało się utworzyć pliku.")
                }
            } finally {
                temp?.delete()
            }
        }
    }

    private fun validateNewEntryName(name: String): String? = when {
        name.isBlank() -> "Nazwa nie może być pusta."
        name == "." || name == ".." -> "Nieprawidłowa nazwa."
        name.contains('/') || name.contains('\\') -> "Nazwa nie może zawierać ukośników."
        else -> null
    }

    fun rename(entry: RemoteFileEntry, newName: String) {
        val holder = activeHolder() ?: return
        val operations = holder.operations ?: return
        val clean = newName.trim()
        if (clean.isEmpty() || clean == entry.name) return
        val directory = holder.state.path
        val newPath = if (directory == "/") "/$clean" else "$directory/$clean"
        val hostId = holder.host.id
        holder.scope.launch {
            updateHolder(holder) { it.copy(busy = true, error = null) }
            try {
                val entries = withContext(Dispatchers.IO) {
                    operations.rename(entry.path, newPath)
                    operations.list(directory)
                }
                favoriteRepository.renameFavorite(hostId, entry.path, newPath, clean)
                updateHolder(holder) { it.copy(entries = visibleEntries(entries), busy = false) }
                rerunSearchIfActive(holder)
            } catch (error: Exception) {
                updateHolder(holder) {
                    it.copy(busy = false, error = error.message ?: "Nie udało się zmienić nazwy.")
                }
            }
        }
    }

    fun delete(entry: RemoteFileEntry) {
        val holder = activeHolder() ?: return
        val operations = holder.operations ?: return
        val directory = holder.state.path
        val hostId = holder.host.id
        holder.scope.launch {
            updateHolder(holder) { it.copy(busy = true, error = null) }
            try {
                val entries = withContext(Dispatchers.IO) {
                    operations.delete(entry.path, entry.isDirectory)
                    operations.list(directory)
                }
                favoriteRepository.removeFavoriteTree(hostId, entry.path)
                updateHolder(holder) { it.copy(entries = visibleEntries(entries), busy = false) }
                rerunSearchIfActive(holder)
            } catch (error: Exception) {
                updateHolder(holder) {
                    it.copy(busy = false, error = error.message ?: "Nie udało się usunąć elementu.")
                }
            }
        }
    }

    fun readText(entry: RemoteFileEntry, onLoaded: (String) -> Unit) {
        val holder = activeHolder() ?: return
        val operations = holder.operations ?: return
        if (entry.size > MAX_TEXT_FILE_BYTES) {
            updateHolder(holder) { it.copy(error = "Plik jest za duży do edycji (limit 1 MB).") }
            return
        }
        holder.scope.launch {
            updateHolder(holder) { it.copy(busy = true, error = null) }
            var temp: File? = null
            try {
                val text = withContext(Dispatchers.IO) {
                    val tempFile = File.createTempFile("portside-edit-", ".tmp", appContext.cacheDir)
                    temp = tempFile
                    operations.download(entry.path, tempFile)
                    tempFile.readText()
                }
                updateHolder(holder) { it.copy(busy = false) }
                onLoaded(text)
            } catch (error: Exception) {
                updateHolder(holder) {
                    it.copy(busy = false, error = error.message ?: "Nie udało się odczytać pliku.")
                }
            } finally {
                temp?.delete()
            }
        }
    }

    fun writeText(entry: RemoteFileEntry, content: String, onSaved: () -> Unit) {
        val holder = activeHolder() ?: return
        val operations = holder.operations ?: return
        holder.scope.launch {
            updateHolder(holder) { it.copy(busy = true, error = null) }
            var temp: File? = null
            try {
                withContext(Dispatchers.IO) {
                    val tempFile = File.createTempFile("portside-save-", ".tmp", appContext.cacheDir)
                    temp = tempFile
                    tempFile.writeText(content)
                    operations.upload(tempFile, entry.path)
                }
                updateHolder(holder) {
                    it.copy(busy = false, message = "Zapisano ${entry.name}")
                }
                onSaved()
            } catch (error: Exception) {
                updateHolder(holder) {
                    it.copy(busy = false, error = error.message ?: "Nie udało się zapisać pliku.")
                }
            } finally {
                temp?.delete()
            }
        }
    }

    fun clearMessage() {
        val holder = activeHolder()
        if (holder != null) {
            updateHolder(holder) { it.copy(message = null, error = null) }
        } else {
            _uiState.value = _uiState.value.copy(message = null, error = null)
        }
    }

    private fun Host.toOptions(preferredRoute: HostRoute): SshSessionOptions? {
        val secret = secretId?.let { secretStore.get(it) } ?: return null
        return SshSessionOptions(
            address = address,
            fallbackAddress = fallbackAddress,
            fallbackPort = fallbackPort,
            preferredRoute = preferredRoute,
            port = port,
            username = username,
            auth = when (authType) {
                AuthType.PASSWORD -> SshAuth.Password(secret)
                AuthType.PRIVATE_KEY -> SshAuth.PrivateKey(secret)
            },
            hostKeyVerifier = hostKeyVerifier,
        )
    }
}
