package com.bartku.portsidemobile.ui.terminal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.bartku.portsidemobile.data.db.Snippet
import com.bartku.portsidemobile.data.model.Host
import com.bartku.portsidemobile.data.repository.HostRepository
import com.bartku.portsidemobile.data.repository.SnippetRepository
import com.bartku.portsidemobile.ssh.SshTerminalSession
import com.bartku.portsidemobile.terminal.TerminalSessionManager
import com.bartku.portsidemobile.terminal.TerminalUiState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TerminalViewModel(
    hostRepository: HostRepository,
    private val manager: TerminalSessionManager,
    private val snippetRepository: SnippetRepository,
) : ViewModel() {
    val hosts: StateFlow<List<Host>> = hostRepository.observeHosts().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )
    val snippets: StateFlow<List<Snippet>> = snippetRepository.observeSnippets().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )
    val uiState: StateFlow<TerminalUiState> = manager.uiState
    val screenRevision: StateFlow<Int> = manager.screenRevision
    val messages = manager.messages

    val activeSession: SshTerminalSession?
        get() = manager.activeSession

    fun openHost(hostId: Long) {
        manager.openHostById(hostId, reuseExisting = true)
    }

    fun addSession(host: Host): Boolean = manager.addSession(host)

    fun selectSession(sessionId: String) {
        manager.selectSession(sessionId)
    }

    fun renameSession(sessionId: String, newName: String?) {
        manager.renameSession(sessionId, newName)
    }

    fun closeSession(sessionId: String) {
        manager.closeSession(sessionId)
    }

    fun reconnectActive() {
        manager.reconnectActive()
    }

    fun disconnectAll() {
        manager.disconnectAll()
    }

    fun addSnippet(name: String, command: String, requiresEnter: Boolean) {
        if (name.isBlank() || command.isBlank()) return
        viewModelScope.launch {
            snippetRepository.addSnippet(name, command, requiresEnter)
        }
    }

    fun deleteSnippet(snippet: Snippet) {
        viewModelScope.launch { snippetRepository.deleteSnippet(snippet) }
    }

    companion object {
        fun factory(
            hostRepository: HostRepository,
            manager: TerminalSessionManager,
            snippetRepository: SnippetRepository,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { TerminalViewModel(hostRepository, manager, snippetRepository) }
        }
    }
}
