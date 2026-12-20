package com.bartku.portsidemobile.ssh

import android.os.Handler
import android.os.Looper
import com.termux.terminal.TerminalSession
import com.termux.terminal.TerminalSessionClient
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class TerminalConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    ERROR,
}

/**
 * Bridges the Termux terminal emulator to an SSH shell.
 *
 * The emulator and its callbacks remain on the main thread. Network I/O uses a
 * dedicated IO scope, and user input is serialized through a channel so fast
 * typing cannot reorder bytes on the wire.
 */
class SshTerminalSession(
    private val options: SshSessionOptions,
    client: TerminalSessionClient,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val keepAliveSeconds: Int = 20,
    private val routeResolver: HostRouteResolver = HostRouteResolver(),
) : TerminalSession(client) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val sessionScope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val reading = AtomicBoolean(false)
    private val closing = AtomicBoolean(false)

    private var connectJob: Job? = null
    private var readerJob: Job? = null
    private var writerJob: Job? = null
    private var inputChannel: Channel<ByteArray>? = null

    @Volatile
    private var connection: SshConnection? = null

    @Volatile
    private var columns: Int = 80

    @Volatile
    private var rows: Int = 24

    private val _state = MutableStateFlow(TerminalConnectionState.DISCONNECTED)
    val state: StateFlow<TerminalConnectionState> = _state.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    init {
        setExternalRunning(true, 0)
    }

    override fun updateSize(columns: Int, rows: Int, cellWidthPixels: Int, cellHeightPixels: Int) {
        this.columns = columns.coerceAtLeast(2)
        this.rows = rows.coerceAtLeast(2)
        updateExternalEmulatorSize(this.columns, this.rows, cellWidthPixels, cellHeightPixels)
        val activeConnection = connection
        if (activeConnection != null && _state.value == TerminalConnectionState.CONNECTED) {
            sessionScope.launch {
                runCatching { activeConnection.resize(this@SshTerminalSession.columns, this@SshTerminalSession.rows) }
            }
        }
    }

    override fun write(data: ByteArray, offset: Int, count: Int) {
        if (count <= 0 || _state.value != TerminalConnectionState.CONNECTED) return
        val copy = data.copyOfRange(offset, offset + count)
        inputChannel?.trySend(copy)
    }

    override fun isRunning(): Boolean =
        _state.value == TerminalConnectionState.CONNECTING || _state.value == TerminalConnectionState.CONNECTED

    override fun finishIfRunning() {
        disconnect()
    }

    fun connect() {
        if (_state.value == TerminalConnectionState.CONNECTING || _state.value == TerminalConnectionState.CONNECTED) return
        if (closing.get()) return
        _error.value = null
        _state.value = TerminalConnectionState.CONNECTING
        setExternalRunning(true, 0)

        connectJob = sessionScope.launch {
            try {
                val preferredRoute = routeResolver.select(
                    primaryAddress = options.address,
                    primaryPort = options.port,
                    fallbackAddress = options.fallbackAddress,
                    fallbackPort = options.fallbackPort,
                )
                val resolvedOptions = options.copy(preferredRoute = preferredRoute)
                val connected = withContext(ioDispatcher) {
                    SshConnector.connect(
                        options = resolvedOptions,
                        columns = columns,
                        rows = rows,
                        keepAliveSeconds = keepAliveSeconds,
                    )
                }
                connection = connected
                if (!isActive) {
                    connected.close()
                    return@launch
                }
                val channel = Channel<ByteArray>(Channel.UNLIMITED)
                inputChannel = channel
                writerJob = launch(ioDispatcher) {
                    for (bytes in channel) {
                        try {
                            connected.write(bytes, 0, bytes.size)
                        } catch (error: CancellationException) {
                            throw error
                        } catch (error: Exception) {
                            onTransportFailure(error)
                            break
                        }
                    }
                }
                _state.value = TerminalConnectionState.CONNECTED
                readerJob = launch(ioDispatcher) { readLoop(connected) }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                onTransportFailure(error)
            }
        }
    }

    fun reconnect() {
        disconnectInternal(notifyFinished = false)
        closing.set(false)
        connect()
    }

    fun disconnect() {
        disconnectInternal(notifyFinished = true)
    }

    private fun disconnectInternal(notifyFinished: Boolean) {
        closing.set(true)
        connectJob?.cancel()
        readerJob?.cancel()
        writerJob?.cancel()
        connectJob = null
        readerJob = null
        writerJob = null
        inputChannel?.close()
        inputChannel = null
        connection?.let { runCatching { it.close() } }
        connection = null
        reading.set(false)
        _state.value = TerminalConnectionState.DISCONNECTED
        setExternalRunning(false, 0)
        if (notifyFinished) {
            mainHandler.post { runCatching { notifyExternalFinished() } }
        }
    }

    private suspend fun readLoop(activeConnection: SshConnection) {
        if (!reading.compareAndSet(false, true)) return
        val input = activeConnection.inputStream
        val buffer = ByteArray(16 * 1024)
        try {
            while (sessionScope.isActive) {
                val count = input.read(buffer)
                if (count < 0) break
                if (count > 0) {
                    val chunk = buffer.copyOf(count)
                    mainHandler.post { appendExternalOutput(chunk, chunk.size) }
                }
            }
            if (!closing.get() && _state.value == TerminalConnectionState.CONNECTED) {
                finishFromRemote(null)
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            if (!closing.get()) finishFromRemote(error)
        } finally {
            reading.set(false)
        }
    }

    private fun finishFromRemote(error: Exception?) {
        if (!closing.compareAndSet(false, true)) return
        connection?.let { runCatching { it.close() } }
        connection = null
        inputChannel?.close()
        inputChannel = null
        _state.value = if (error == null) TerminalConnectionState.DISCONNECTED else TerminalConnectionState.ERROR
        _error.value = error?.message
        setExternalRunning(false, if (error == null) 0 else -1)
        mainHandler.post { runCatching { notifyExternalFinished() } }
    }

    private fun onTransportFailure(error: Exception) {
        if (!closing.compareAndSet(false, true)) return
        _error.value = error.message ?: error.javaClass.simpleName
        _state.value = TerminalConnectionState.ERROR
        connection?.let { runCatching { it.close() } }
        connection = null
        inputChannel?.close()
        inputChannel = null
        setExternalRunning(false, -1)
        readerJob?.cancel()
        writerJob?.cancel()
    }
}
