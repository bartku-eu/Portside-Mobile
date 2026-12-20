package com.bartku.portsidemobile.terminal

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.core.content.ContextCompat
import com.bartku.portsidemobile.R
import com.bartku.portsidemobile.data.model.AuthType
import com.bartku.portsidemobile.data.model.Host
import com.bartku.portsidemobile.data.repository.HostRepository
import com.bartku.portsidemobile.data.secrets.SecretStore
import com.bartku.portsidemobile.ssh.HostRouteResolver
import com.bartku.portsidemobile.ssh.SshAuth
import com.bartku.portsidemobile.ssh.SshHostKeyVerifier
import com.bartku.portsidemobile.ssh.SshSessionOptions
import com.bartku.portsidemobile.ssh.SshTerminalSession
import com.bartku.portsidemobile.ssh.TerminalConnectionState
import com.termux.terminal.TerminalSession
import com.termux.terminal.TerminalSessionClient
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TerminalSessionUi(
    val id: String,
    val hostId: Long,
    val hostName: String,
    val address: String,
    val status: TerminalConnectionState = TerminalConnectionState.CONNECTING,
    val error: String? = null,
    val title: String? = null,
    val displayName: String = hostName,
)

data class TerminalUiState(
    val sessions: List<TerminalSessionUi> = emptyList(),
    val activeSessionId: String? = null,
    val activeHostName: String? = null,
    val activeSessionDisplayName: String? = null,
    val status: TerminalConnectionState = TerminalConnectionState.DISCONNECTED,
    val error: String? = null,
    val title: String? = null,
) {
    val activeSession: TerminalSessionUi?
        get() = sessions.firstOrNull { it.id == activeSessionId }

    val activeConnectionCount: Int
        get() = sessions.count {
            it.status == TerminalConnectionState.CONNECTED || it.status == TerminalConnectionState.CONNECTING
        }
}

/**
 * Owns all terminal sessions in the application process. Sessions can keep
 * connecting and running in the background while another host is displayed.
 */
class TerminalSessionManager(
    context: Context,
    private val hostRepository: HostRepository,
    private val secretStore: SecretStore,
    private val hostKeyVerifier: SshHostKeyVerifier,
    private val routeResolver: HostRouteResolver = HostRouteResolver(),
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _uiState = MutableStateFlow(TerminalUiState())
    val uiState: StateFlow<TerminalUiState> = _uiState.asStateFlow()

    private val _screenRevision = MutableStateFlow(0)
    val screenRevision: StateFlow<Int> = _screenRevision.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    private val holders = LinkedHashMap<String, SessionHolder>()
    private var activeId: String? = null
    private val sessionCounters = mutableMapOf<Long, Int>()

    val activeSession: SshTerminalSession?
        get() = activeId?.let { holders[it]?.session }

    fun openHostById(hostId: Long, reuseExisting: Boolean = true) {
        if (hostId <= 0L) return
        if (reuseExisting) {
            val active = activeId?.let { holders[it] }
            if (active != null && active.host.id == hostId) return
            val existing = holders.values.firstOrNull { it.host.id == hostId }
            if (existing != null) {
                selectSession(existing.id)
                return
            }
        }
        scope.launch {
            val host = hostRepository.getHost(hostId)
            if (host != null) addSession(host)
            else _messages.tryEmit("Nie znaleziono hosta.")
        }
    }

    fun addSession(host: Host): Boolean {
        val secret = host.secretId?.let { secretStore.get(it) }
        if (secret.isNullOrBlank()) {
            _messages.tryEmit("Brak zapisanego poświadczenia dla tego hosta.")
            return false
        }
        val sessionId = "${host.id}-${UUID.randomUUID()}"
        val client = ManagerSessionClient()
        val session = SshTerminalSession(
            options = SshSessionOptions(
                address = host.address,
                fallbackAddress = host.fallbackAddress,
                fallbackPort = host.fallbackPort,
                port = host.port,
                username = host.username,
                auth = when (host.authType) {
                    AuthType.PASSWORD -> SshAuth.Password(secret)
                    AuthType.PRIVATE_KEY -> SshAuth.PrivateKey(secret)
                },
                hostKeyVerifier = hostKeyVerifier,
            ),
            client = client,
            routeResolver = routeResolver,
        )
        val holder = SessionHolder(
            id = sessionId,
            host = host,
            session = session,
            defaultName = nextDefaultName(host.id),
        )
        holders[sessionId] = holder
        activeId = sessionId
        publish()
        startService()
        session.connect()
        holder.stateJob = scope.launch {
            session.state.collect { state ->
                if (holders[sessionId] !== holder) return@collect
                holder.status = state
                holder.error = session.error.value
                holder.title = session.title
                publish()
                if (activeConnectionCount() == 0) stopService()
            }
        }
        return true
    }

    fun selectSession(sessionId: String) {
        if (!holders.containsKey(sessionId)) return
        if (activeId == sessionId) return
        activeId = sessionId
        publish()
        _screenRevision.update { it + 1 }
    }

    fun renameSession(sessionId: String, newName: String?) {
        val holder = holders[sessionId] ?: return
        val trimmed = newName?.trim()?.take(MAX_SESSION_NAME_LENGTH)
        holder.customName = trimmed?.takeIf { it.isNotEmpty() }
        publish()
    }

    fun reconnectActive() {
        val holder = activeId?.let { holders[it] } ?: return
        holder.status = TerminalConnectionState.CONNECTING
        holder.error = null
        publish()
        startService()
        holder.session.reconnect()
    }

    fun closeSession(sessionId: String) {
        val holder = holders.remove(sessionId) ?: return
        holder.stateJob?.cancel()
        holder.stateJob = null
        runCatching { holder.session.disconnect() }
        if (activeId == sessionId) {
            activeId = holders.keys.lastOrNull()
        }
        publish()
        if (holders.isEmpty() || activeConnectionCount() == 0) {
            stopService()
        }
        _screenRevision.update { it + 1 }
    }

    fun disconnectAll() {
        val current = holders.values.toList()
        holders.clear()
        activeId = null
        current.forEach { holder ->
            holder.stateJob?.cancel()
            holder.stateJob = null
            runCatching { holder.session.disconnect() }
        }
        publish()
        stopService()
        _screenRevision.update { it + 1 }
    }

    private fun activeConnectionCount(): Int =
        holders.values.count {
            it.status == TerminalConnectionState.CONNECTED || it.status == TerminalConnectionState.CONNECTING
        }

    private fun nextDefaultName(hostId: Long): String {
        val next = (sessionCounters[hostId] ?: 0) + 1
        sessionCounters[hostId] = next
        return appContext.getString(R.string.terminal_session_default_name, next)
    }

    private fun publish() {
        val list = holders.values.map { holder ->
            TerminalSessionUi(
                id = holder.id,
                hostId = holder.host.id,
                hostName = holder.host.name,
                address = holder.host.address,
                status = holder.status,
                error = holder.error,
                title = holder.title,
                displayName = holder.displayName,
            )
        }
        val active = activeId?.let { holders[it] }
        _uiState.value = TerminalUiState(
            sessions = list,
            activeSessionId = activeId,
            activeHostName = active?.host?.name,
            activeSessionDisplayName = active?.displayName,
            status = active?.status ?: TerminalConnectionState.DISCONNECTED,
            error = active?.error,
            title = active?.title,
        )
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

    private fun holderFor(session: TerminalSession): SessionHolder? =
        holders.values.firstOrNull { it.session === session }

    private inner class ManagerSessionClient : TerminalSessionClient {
        override fun onTextChanged(changedSession: TerminalSession) {
            if (changedSession === activeSession) {
                _screenRevision.update { it + 1 }
            }
        }

        override fun onTitleChanged(changedSession: TerminalSession) {
            val holder = holderFor(changedSession) ?: return
            holder.title = changedSession.title
            if (holder.id == activeId) publish()
        }

        override fun onSessionFinished(finishedSession: TerminalSession) {
            if (finishedSession === activeSession) {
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

    private class SessionHolder(
        val id: String,
        val host: Host,
        val session: SshTerminalSession,
        val defaultName: String,
        var customName: String? = null,
        var status: TerminalConnectionState = TerminalConnectionState.CONNECTING,
        var error: String? = null,
        var title: String? = null,
        var stateJob: Job? = null,
    ) {
        val displayName: String
            get() = customName?.takeIf { it.isNotBlank() } ?: defaultName
    }

    private companion object {
        const val MAX_SESSION_NAME_LENGTH = 32
    }
}
