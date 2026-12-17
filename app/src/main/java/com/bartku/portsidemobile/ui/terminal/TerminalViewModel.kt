package com.bartku.portsidemobile.ui.terminal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.bartku.portsidemobile.data.model.Host
import com.bartku.portsidemobile.data.repository.HostRepository
import com.bartku.portsidemobile.ssh.SshTerminalSession
import com.bartku.portsidemobile.terminal.TerminalSessionManager
import com.bartku.portsidemobile.terminal.TerminalUiState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class TerminalViewModel(
    hostRepository: HostRepository,
    private val manager: TerminalSessionManager,
) : ViewModel() {
    val hosts: StateFlow<List<Host>> = hostRepository.observeHosts().stateIn(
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

    fun addSession(host: Host) {
        manager.addSession(host)
    }

    fun selectSession(sessionId: String) {
        manager.selectSession(sessionId)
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

    companion object {
        fun factory(
            hostRepository: HostRepository,
            manager: TerminalSessionManager,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { TerminalViewModel(hostRepository, manager) }
        }
    }
}
