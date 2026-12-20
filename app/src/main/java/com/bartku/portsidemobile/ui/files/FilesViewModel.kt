package com.bartku.portsidemobile.ui.files

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.bartku.portsidemobile.data.model.Host
import com.bartku.portsidemobile.data.repository.Favorite
import com.bartku.portsidemobile.data.repository.FavoriteRepository
import com.bartku.portsidemobile.data.repository.HostRepository
import com.bartku.portsidemobile.ssh.RemoteFileEntry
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
import kotlinx.coroutines.launch

data class FilesUiState(
    val sessionId: String? = null,
    val hostId: Long? = null,
    val hostName: String? = null,
    val path: String = "",
    val homePath: String? = null,
    val entries: List<RemoteFileEntry> = emptyList(),
    val isLoading: Boolean = false,
    val busy: Boolean = false,
    val refreshing: Boolean = false,
    val error: String? = null,
    val message: String? = null,
    val searchQuery: String = "",
    val searchResults: List<FilesSearchResult> = emptyList(),
    val isSearching: Boolean = false,
)

class FilesViewModel(
    private val hostRepository: HostRepository,
    private val favoriteRepository: FavoriteRepository,
    private val manager: FilesSessionManager,
) : ViewModel() {
    val hosts: StateFlow<List<Host>> = hostRepository.observeHosts().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val uiState: StateFlow<FilesUiState> = manager.uiState
    val sessions: StateFlow<List<FilesSessionSummary>> = manager.sessions

    private val _showPicker = MutableStateFlow(false)
    val showPicker: StateFlow<Boolean> = _showPicker.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val favorites: StateFlow<List<Favorite>> = uiState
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

    fun openHost(hostId: Long) {
        _showPicker.value = false
        manager.openHost(hostId, reuseExisting = true)
    }

    fun openHostFromPicker(hostId: Long) {
        _showPicker.value = false
        manager.openHost(hostId, reuseExisting = false)
    }

    fun requestPicker() {
        _showPicker.value = true
    }

    fun dismissPicker() {
        _showPicker.value = false
    }

    fun selectSession(sessionId: String) {
        manager.selectSession(sessionId)
        _showPicker.value = false
    }

    fun renameSession(sessionId: String, newName: String?) = manager.renameSession(sessionId, newName)

    fun closeSession(sessionId: String) {
        manager.closeSession(sessionId)
        if (manager.sessions.value.isEmpty()) {
            _showPicker.value = false
        }
    }

    fun closeAllSessions() {
        manager.closeAllSessions()
        _showPicker.value = false
    }

    fun refresh() = manager.refresh()

    fun setShowHiddenFiles(showHidden: Boolean) = manager.setShowHiddenFiles(showHidden)

    fun search(query: String) = manager.search(query)

    fun addFavorite(entry: RemoteFileEntry) {
        val hostId = uiState.value.hostId ?: return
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
        val hostId = uiState.value.hostId ?: return
        viewModelScope.launch {
            favoriteRepository.removeFavorite(hostId, path)
        }
    }

    fun openFavoriteDirectory(path: String, onOpened: () -> Unit = {}) =
        manager.openFavoriteDirectory(path, onOpened)

    fun openFavoriteFile(path: String, onResolved: (RemoteFileEntry?) -> Unit) =
        manager.openFavoriteFile(path, onResolved)

    fun openDirectory(entry: RemoteFileEntry) = manager.openDirectory(entry)

    fun openAncestorDirectory(path: String) = manager.openAncestorDirectory(path)

    fun goUp() = manager.goUp()

    fun goHome() = manager.goHome()

    fun upload(uri: Uri, displayName: String) = manager.upload(uri, displayName)

    fun download(entry: RemoteFileEntry, uri: Uri) = manager.download(entry, uri)

    fun createFolder(name: String) = manager.createFolder(name)

    fun createTextFile(name: String, onCreated: (RemoteFileEntry) -> Unit) =
        manager.createTextFile(name, onCreated)

    fun rename(entry: RemoteFileEntry, newName: String) = manager.rename(entry, newName)

    fun delete(entry: RemoteFileEntry) = manager.delete(entry)

    fun readText(entry: RemoteFileEntry, onLoaded: (String) -> Unit) =
        manager.readText(entry, onLoaded)

    fun writeText(entry: RemoteFileEntry, content: String, onSaved: () -> Unit) =
        manager.writeText(entry, content, onSaved)

    fun clearMessage() = manager.clearMessage()

    companion object {
        fun factory(
            hostRepository: HostRepository,
            favoriteRepository: FavoriteRepository,
            manager: FilesSessionManager,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                FilesViewModel(hostRepository, favoriteRepository, manager)
            }
        }
    }
}
