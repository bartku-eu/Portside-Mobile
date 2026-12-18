package com.bartku.portsidemobile.ui.files

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.bartku.portsidemobile.data.model.AuthType
import com.bartku.portsidemobile.data.model.Host
import com.bartku.portsidemobile.data.repository.Favorite
import com.bartku.portsidemobile.data.repository.FavoriteRepository
import com.bartku.portsidemobile.data.repository.HostRepository
import com.bartku.portsidemobile.data.secrets.SecretStore
import com.bartku.portsidemobile.ssh.RemoteFileEntry
import com.bartku.portsidemobile.ssh.SftpSession
import com.bartku.portsidemobile.ssh.SshAuth
import com.bartku.portsidemobile.ssh.SshHostKeyVerifier
import com.bartku.portsidemobile.ssh.SshSessionOptions
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MAX_TEXT_FILE_BYTES = 1L * 1024L * 1024L

data class FilesUiState(
    val hostId: Long? = null,
    val hostName: String? = null,
    val path: String = "",
    val entries: List<RemoteFileEntry> = emptyList(),
    val isLoading: Boolean = false,
    val busy: Boolean = false,
    val error: String? = null,
    val message: String? = null,
)

class FilesViewModel(
    private val hostRepository: HostRepository,
    private val secretStore: SecretStore,
    private val hostKeyVerifier: SshHostKeyVerifier,
    private val favoriteRepository: FavoriteRepository,
) : ViewModel() {
    val hosts: StateFlow<List<Host>> = hostRepository.observeHosts().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    private val _uiState = MutableStateFlow(FilesUiState())
    val uiState: StateFlow<FilesUiState> = _uiState.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val favorites: StateFlow<List<Favorite>> = _uiState
        .map { it.hostId }
        .distinctUntilChanged()
        .flatMapLatest { hostId ->
            if (hostId == null) flowOf(emptyList()) else favoriteRepository.observeFavorites(hostId)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    private var currentHost: Host? = null
    private var session: SftpSession? = null
    @Volatile
    private var openGeneration = 0L

    fun openHost(hostId: Long) {
        if (hostId <= 0L) return
        if (_uiState.value.hostId == hostId && session != null) return
        val generation = ++openGeneration
        viewModelScope.launch {
            val host = hostRepository.getHost(hostId)
            if (generation != openGeneration) return@launch
            if (host == null) {
                _uiState.update { it.copy(error = "Nie znaleziono hosta.") }
                return@launch
            }
            _uiState.value = FilesUiState(hostId = host.id, hostName = host.name, isLoading = true)
            try {
                closeSession()
                val options = host.toOptions() ?: error("Brak zapisanego poświadczenia hosta.")
                val newSession = withContext(Dispatchers.IO) { SftpSession.connect(options) }
                if (generation != openGeneration) {
                    newSession.close()
                    return@launch
                }
                session = newSession
                currentHost = host
                val home = withContext(Dispatchers.IO) { newSession.canonicalHome() }
                if (generation != openGeneration) return@launch
                val entries = withContext(Dispatchers.IO) { newSession.list(home) }
                if (generation != openGeneration) return@launch
                _uiState.update {
                    it.copy(
                        path = home,
                        entries = entries,
                        isLoading = false,
                        error = null,
                    )
                }
            } catch (error: Exception) {
                if (generation != openGeneration) return@launch
                closeSession()
                _uiState.update {
                    it.copy(isLoading = false, error = error.message ?: "Nie udało się otworzyć SFTP.")
                }
            }
        }
    }

    fun closeHost() {
        openGeneration++
        closeSession()
        currentHost = null
        _uiState.value = FilesUiState()
    }

    fun refresh() {
        val activeSession = session ?: return
        val path = _uiState.value.path
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, error = null) }
            try {
                val entries = withContext(Dispatchers.IO) { activeSession.list(path) }
                _uiState.update { it.copy(entries = entries, busy = false) }
            } catch (error: Exception) {
                _uiState.update { it.copy(busy = false, error = error.message ?: "Błąd listowania katalogu.") }
            }
        }
    }

    fun addFavorite(entry: RemoteFileEntry) {
        val hostId = _uiState.value.hostId ?: return
        viewModelScope.launch {
            favoriteRepository.addFavorite(
                hostId = hostId,
                path = entry.path,
                name = entry.name,
                isDirectory = entry.isDirectory,
            )
        }
    }

    fun removeFavorite(path: String) {
        val hostId = _uiState.value.hostId ?: return
        viewModelScope.launch {
            favoriteRepository.removeFavorite(hostId, path)
        }
    }

    fun openFavoriteDirectory(path: String, onOpened: () -> Unit = {}) {
        val activeSession = session ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, error = null) }
            try {
                val entries = withContext(Dispatchers.IO) { activeSession.list(path) }
                _uiState.update { it.copy(path = path, entries = entries, busy = false, error = null) }
                onOpened()
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(busy = false, error = error.message ?: "Nie znaleziono wybranej ścieżki.")
                }
            }
        }
    }

    fun openFavoriteFile(path: String, onResolved: (RemoteFileEntry?) -> Unit) {
        val activeSession = session ?: return
        val parent = path.substringBeforeLast('/', missingDelimiterValue = "/").ifEmpty { "/" }
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, error = null) }
            try {
                val entries = withContext(Dispatchers.IO) { activeSession.list(parent) }
                val entry = entries.firstOrNull { it.path == path }
                if (entry == null) {
                    _uiState.update {
                        it.copy(busy = false, error = "Nie znaleziono wybranej ścieżki.")
                    }
                    onResolved(null)
                    return@launch
                }
                _uiState.update {
                    it.copy(path = parent, entries = entries, busy = false, error = null)
                }
                onResolved(entry)
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(busy = false, error = error.message ?: "Nie znaleziono wybranej ścieżki.")
                }
                onResolved(null)
            }
        }
    }

    fun openDirectory(entry: RemoteFileEntry) {
        val activeSession = session ?: return
        if (!entry.isDirectory) return
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, error = null) }
            try {
                val entries = withContext(Dispatchers.IO) { activeSession.list(entry.path) }
                _uiState.update { it.copy(path = entry.path, entries = entries, busy = false) }
            } catch (error: Exception) {
                _uiState.update { it.copy(busy = false, error = error.message ?: "Błąd listowania katalogu.") }
            }
        }
    }

    fun goUp() {
        val activeSession = session ?: return
        val path = _uiState.value.path
        if (path == "/" || path.isEmpty()) return
        val parent = path.substringBeforeLast('/', missingDelimiterValue = "/").ifEmpty { "/" }
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, error = null) }
            try {
                val entries = withContext(Dispatchers.IO) { activeSession.list(parent) }
                _uiState.update { it.copy(path = parent, entries = entries, busy = false) }
            } catch (error: Exception) {
                _uiState.update { it.copy(busy = false, error = error.message ?: "Błąd listowania katalogu.") }
            }
        }
    }

    fun upload(context: Context, uri: Uri, displayName: String) {
        val activeSession = session ?: return
        val directory = _uiState.value.path
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, error = null) }
            var temp: File? = null
            try {
                val result = withContext(Dispatchers.IO) {
                    val tempFile = File.createTempFile("portside-upload-", ".tmp", context.cacheDir)
                    temp = tempFile
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        tempFile.outputStream().use { output -> input.copyTo(output) }
                    } ?: error("Nie można odczytać wybranego pliku.")
                    val target = if (directory == "/") "/$displayName" else "$directory/$displayName"
                    activeSession.upload(tempFile, target)
                    activeSession.list(directory)
                }
                _uiState.update { it.copy(entries = result, busy = false, message = "Wysłano $displayName") }
            } catch (error: Exception) {
                _uiState.update { it.copy(busy = false, error = error.message ?: "Błąd wysyłania pliku.") }
            } finally {
                temp?.delete()
            }
        }
    }

    fun download(context: Context, entry: RemoteFileEntry, uri: Uri) {
        val activeSession = session ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, error = null) }
            var temp: File? = null
            try {
                withContext(Dispatchers.IO) {
                    val tempFile = File.createTempFile("portside-download-", ".tmp", context.cacheDir)
                    temp = tempFile
                    activeSession.download(entry.path, tempFile)
                    context.contentResolver.openOutputStream(uri)?.use { output ->
                        tempFile.inputStream().use { input -> input.copyTo(output) }
                    } ?: error("Nie można zapisać pliku docelowego.")
                }
                _uiState.update { it.copy(busy = false, message = "Pobrano ${entry.name}") }
            } catch (error: Exception) {
                _uiState.update { it.copy(busy = false, error = error.message ?: "Błąd pobierania pliku.") }
            } finally {
                temp?.delete()
            }
        }
    }

    fun createFolder(name: String) {
        val activeSession = session ?: return
        val directory = _uiState.value.path
        val clean = name.trim()
        validateNewEntryName(clean)?.let { message ->
            _uiState.update { it.copy(error = message) }
            return
        }
        if (_uiState.value.entries.any { it.name == clean }) {
            _uiState.update { it.copy(error = "Element o nazwie „$clean” już istnieje.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, error = null) }
            try {
                val target = if (directory == "/") "/$clean" else "$directory/$clean"
                val entries = withContext(Dispatchers.IO) {
                    activeSession.createDirectory(target)
                    activeSession.list(directory)
                }
                _uiState.update { it.copy(entries = entries, busy = false) }
            } catch (error: Exception) {
                _uiState.update { it.copy(busy = false, error = error.message ?: "Nie udało się utworzyć folderu.") }
            }
        }
    }

    fun createTextFile(name: String, onCreated: (RemoteFileEntry) -> Unit) {
        val activeSession = session ?: return
        val directory = _uiState.value.path
        val clean = name.trim()
        validateNewEntryName(clean)?.let { message ->
            _uiState.update { it.copy(error = message) }
            return
        }
        if (_uiState.value.entries.any { it.name == clean }) {
            _uiState.update { it.copy(error = "Element o nazwie „$clean” już istnieje.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, error = null) }
            var temp: File? = null
            try {
                val target = if (directory == "/") "/$clean" else "$directory/$clean"
                val entries = withContext(Dispatchers.IO) {
                    val tempFile = File.createTempFile("portside-new-", ".tmp")
                    temp = tempFile
                    tempFile.writeText("")
                    activeSession.upload(tempFile, target)
                    activeSession.list(directory)
                }
                _uiState.update { it.copy(entries = entries, busy = false) }
                val created = entries.firstOrNull { it.name == clean }
                    ?: RemoteFileEntry(
                        name = clean,
                        path = target,
                        isDirectory = false,
                        size = 0L,
                        modifiedEpochSeconds = System.currentTimeMillis() / 1_000L,
                    )
                onCreated(created)
            } catch (error: Exception) {
                _uiState.update { it.copy(busy = false, error = error.message ?: "Nie udało się utworzyć pliku.") }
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
        val activeSession = session ?: return
        val clean = newName.trim()
        if (clean.isEmpty() || clean == entry.name) return
        val directory = _uiState.value.path
        val newPath = if (directory == "/") "/$clean" else "$directory/$clean"
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, error = null) }
            try {
                val entries = withContext(Dispatchers.IO) {
                    activeSession.rename(entry.path, newPath)
                    activeSession.list(directory)
                }
                _uiState.value.hostId?.let { hostId ->
                    favoriteRepository.renameFavorite(hostId, entry.path, newPath, clean)
                }
                _uiState.update { it.copy(entries = entries, busy = false) }
            } catch (error: Exception) {
                _uiState.update { it.copy(busy = false, error = error.message ?: "Nie udało się zmienić nazwy.") }
            }
        }
    }

    fun delete(entry: RemoteFileEntry) {
        val activeSession = session ?: return
        val directory = _uiState.value.path
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, error = null) }
            try {
                val entries = withContext(Dispatchers.IO) {
                    activeSession.delete(entry.path, entry.isDirectory)
                    activeSession.list(directory)
                }
                _uiState.value.hostId?.let { hostId ->
                    favoriteRepository.removeFavoriteTree(hostId, entry.path)
                }
                _uiState.update { it.copy(entries = entries, busy = false) }
            } catch (error: Exception) {
                _uiState.update { it.copy(busy = false, error = error.message ?: "Nie udało się usunąć elementu.") }
            }
        }
    }

    fun readText(entry: RemoteFileEntry, onLoaded: (String) -> Unit) {
        val activeSession = session ?: return
        if (entry.size > MAX_TEXT_FILE_BYTES) {
            _uiState.update { it.copy(error = "Plik jest za duży do edycji (limit 1 MB).") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, error = null) }
            var temp: File? = null
            try {
                val text = withContext(Dispatchers.IO) {
                    val tempFile = File.createTempFile("portside-edit-", ".tmp")
                    temp = tempFile
                    activeSession.download(entry.path, tempFile)
                    tempFile.readText()
                }
                _uiState.update { it.copy(busy = false) }
                onLoaded(text)
            } catch (error: Exception) {
                _uiState.update { it.copy(busy = false, error = error.message ?: "Nie udało się odczytać pliku.") }
            } finally {
                temp?.delete()
            }
        }
    }

    fun writeText(entry: RemoteFileEntry, content: String, onSaved: () -> Unit) {
        val activeSession = session ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, error = null) }
            var temp: File? = null
            try {
                withContext(Dispatchers.IO) {
                    val tempFile = File.createTempFile("portside-save-", ".tmp")
                    temp = tempFile
                    tempFile.writeText(content)
                    activeSession.upload(tempFile, entry.path)
                }
                _uiState.update { it.copy(busy = false, message = "Zapisano ${entry.name}") }
                onSaved()
            } catch (error: Exception) {
                _uiState.update { it.copy(busy = false, error = error.message ?: "Nie udało się zapisać pliku.") }
            } finally {
                temp?.delete()
            }
        }
    }

    fun clearMessage() {
        _uiState.update { it.copy(message = null, error = null) }
    }

    override fun onCleared() {
        closeSession()
        super.onCleared()
    }

    private fun closeSession() {
        session?.let { runCatching { it.close() } }
        session = null
    }

    private fun Host.toOptions(): SshSessionOptions? {
        val secret = secretId?.let { secretStore.get(it) } ?: return null
        return SshSessionOptions(
            address = address,
            fallbackAddress = fallbackAddress,
            port = port,
            username = username,
            auth = when (authType) {
                AuthType.PASSWORD -> SshAuth.Password(secret)
                AuthType.PRIVATE_KEY -> SshAuth.PrivateKey(secret)
            },
            hostKeyVerifier = hostKeyVerifier,
        )
    }

    companion object {
        fun factory(
            hostRepository: HostRepository,
            secretStore: SecretStore,
            hostKeyVerifier: SshHostKeyVerifier,
            favoriteRepository: FavoriteRepository,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                FilesViewModel(hostRepository, secretStore, hostKeyVerifier, favoriteRepository)
            }
        }
    }
}
