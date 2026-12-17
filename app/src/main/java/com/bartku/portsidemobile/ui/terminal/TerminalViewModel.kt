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

    val currentSession: SshTerminalSession?
        get() = manager.currentSession

    fun openHost(hostId: Long) {
        manager.openHostById(hostId)
    }

    fun connect(host: Host) {
        manager.connect(host)
    }

    fun reconnect() {
        manager.reconnect()
    }

    fun disconnect() {
        manager.disconnect()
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
