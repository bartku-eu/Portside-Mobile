package com.bartku.portsidemobile.terminal

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.core.content.ContextCompat
import com.bartku.portsidemobile.data.model.AuthType
import com.bartku.portsidemobile.data.model.Host
import com.bartku.portsidemobile.data.repository.HostRepository
import com.bartku.portsidemobile.data.secrets.SecretStore
import com.bartku.portsidemobile.ssh.SshAuth
import com.bartku.portsidemobile.ssh.SshSessionOptions
import com.bartku.portsidemobile.ssh.SshTerminalSession
import com.bartku.portsidemobile.ssh.TerminalConnectionState
import com.termux.terminal.TerminalSession
import com.termux.terminal.TerminalSessionClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TerminalUiState(
    val hostId: Long? = null,
    val hostName: String? = null,
    val status: TerminalConnectionState = TerminalConnectionState.DISCONNECTED,
    val error: String? = null,
    val title: String? = null,
)

/**
 * Owns the single Alpha terminal session. Keeping the session here lets the UI
 * leave and return while the SSH shell stays alive in the application process.
 */
class TerminalSessionManager(
    context: Context,
    private val hostRepository: HostRepository,
    private val secretStore: SecretStore,
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _uiState = MutableStateFlow(TerminalUiState())
    val uiState: StateFlow<TerminalUiState> = _uiState.asStateFlow()

    private val _screenRevision = MutableStateFlow(0)
    val screenRevision: StateFlow<Int> = _screenRevision.asStateFlow()

    @Volatile
    var currentSession: SshTerminalSession? = null
        private set

    private var stateJob: Job? = null
    private var connectSequence = 0L

    fun openHost(host: Host) {
        val existingHostId = _uiState.value.hostId
        val status = _uiState.value.status
        if (existingHostId == host.id &&
            (status == TerminalConnectionState.CONNECTING || status == TerminalConnectionState.CONNECTED)
        ) {
            return
        }
        connect(host)
    }

    fun openHostById(hostId: Long) {
        if (hostId <= 0L) return
        val status = _uiState.value.status
        if (_uiState.value.hostId == hostId && currentSession != null &&
            (status == TerminalConnectionState.CONNECTING || status == TerminalConnectionState.CONNECTED)
        ) {
            return
        }
        scope.launch {
            val host = hostRepository.getHost(hostId)
            if (host != null) connect(host)
            else _uiState.value = TerminalUiState(error = "Nie znaleziono hosta.")
        }
    }

    fun connect(host: Host) {
        val secret = host.secretId?.let { secretStore.get(it) }
        if (secret.isNullOrBlank()) {
            _uiState.value = TerminalUiState(
                hostId = host.id,
                hostName = host.name,
                status = TerminalConnectionState.ERROR,
                error = "Brak zapisanego poświadczenia dla tego hosta.",
            )
            return
        }

        disconnectInternal(notifyService = false)
        val sequence = ++connectSequence
        val client = ManagerSessionClient()
        val session = SshTerminalSession(
            options = SshSessionOptions(
                address = host.address,
                fallbackAddress = host.fallbackAddress,
                port = host.port,
                username = host.username,
                auth = when (host.authType) {
                    AuthType.PASSWORD -> SshAuth.Password(secret)
                    AuthType.PRIVATE_KEY -> SshAuth.PrivateKey(secret)
                },
            ),
            client = client,
        )
        currentSession = session
        _uiState.value = TerminalUiState(
            hostId = host.id,
            hostName = host.name,
            status = TerminalConnectionState.CONNECTING,
        )
        startService()
        session.connect()
        stateJob = scope.launch {
            session.state.collect { state ->
                if (sequence != connectSequence) return@collect
                if (currentSession !== session) return@collect
                _uiState.update { current ->
                    current.copy(
                        status = state,
                        error = session.error.value,
                        title = session.title,
                    )
                }
                if (state == TerminalConnectionState.CONNECTED) {
                    startService()
                } else if (state == TerminalConnectionState.DISCONNECTED || state == TerminalConnectionState.ERROR) {
                    stopService()
                }
            }
        }
    }

    fun reconnect() {
        val session = currentSession ?: return
        _uiState.update { it.copy(status = TerminalConnectionState.CONNECTING, error = null) }
        startService()
        session.reconnect()
    }

    fun disconnect() {
        disconnectInternal(notifyService = true)
    }

    private fun disconnectInternal(notifyService: Boolean) {
        connectSequence++
        stateJob?.cancel()
        stateJob = null
        currentSession?.let { session ->
            runCatching { session.disconnect() }
        }
        currentSession = null
        _uiState.value = TerminalUiState()
        if (notifyService) stopService()
    }

    private fun startService() {
        runCatching {
            ContextCompat.startForegroundService(
                appContext,
                TerminalSessionService.startIntent(appContext),
            )
        }
    }

    private fun stopService() {
        runCatching {
            appContext.stopService(TerminalSessionService.stopIntent(appContext))
        }
    }

    private fun clipboardText(): String? {
        val manager = appContext.getSystemService(ClipboardManager::class.java) ?: return null
        if (!manager.hasPrimaryClip()) return null
        val clip = manager.primaryClip ?: return null
        if (clip.itemCount == 0) return null
        return clip.getItemAt(0).coerceToText(appContext)?.toString()
    }

    private fun copyToClipboard(text: String) {
        val manager = appContext.getSystemService(ClipboardManager::class.java) ?: return
        manager.setPrimaryClip(ClipData.newPlainText("Portside", text))
    }

    private inner class ManagerSessionClient : TerminalSessionClient {
        override fun onTextChanged(changedSession: TerminalSession) {
            _screenRevision.update { it + 1 }
        }

        override fun onTitleChanged(changedSession: TerminalSession) {
            if (changedSession === currentSession) {
                _uiState.update { it.copy(title = changedSession.title) }
            }
        }

        override fun onSessionFinished(finishedSession: TerminalSession) {
            if (finishedSession === currentSession) {
                _screenRevision.update { it + 1 }
            }
        }

        override fun onCopyTextToClipboard(session: TerminalSession, text: String) {
            copyToClipboard(text)
        }

        override fun onPasteTextFromClipboard(session: TerminalSession?) {
            val text = clipboardText() ?: return
            (session as? SshTerminalSession)?.emulator?.paste(text)
        }

        override fun onBell(session: TerminalSession) = Unit

        override fun onColorsChanged(session: TerminalSession) = Unit

        override fun onTerminalCursorStateChange(state: Boolean) = Unit

        override fun setTerminalShellPid(session: TerminalSession, pid: Int) = Unit

        override fun getTerminalCursorStyle(): Int? = null

        override fun logError(tag: String, message: String) = Unit
        override fun logWarn(tag: String, message: String) = Unit
        override fun logInfo(tag: String, message: String) = Unit
        override fun logDebug(tag: String, message: String) = Unit
        override fun logVerbose(tag: String, message: String) = Unit
        override fun logStackTraceWithMessage(tag: String, message: String, e: Exception) = Unit
        override fun logStackTrace(tag: String, e: Exception) = Unit
        override fun hasLogLevelDebug(): Boolean = false
        override fun hasLogLevelVerbose(): Boolean = false
    }
}
