package com.bartku.portsidemobile.ui.hosts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.bartku.portsidemobile.data.model.AuthType
import com.bartku.portsidemobile.data.model.HostField
import com.bartku.portsidemobile.data.model.HostFieldError
import com.bartku.portsidemobile.data.model.HostInput
import com.bartku.portsidemobile.data.model.HostValidator
import com.bartku.portsidemobile.data.repository.HostRepository
import com.bartku.portsidemobile.data.model.Host
import com.bartku.portsidemobile.data.repository.HostSaveResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class HostFormError {
    SAVE_FAILED,
    HOST_NOT_FOUND,
}

sealed interface HostFormEvent {
    data object Saved : HostFormEvent
}

data class HostFormUiState(
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val isEditing: Boolean = false,
    val hostId: Long = 0L,
    val name: String = "",
    val groupName: String = HostValidator.DEFAULT_GROUP,
    val address: String = "",
    val fallbackAddress: String = "",
    val fallbackPort: String = "",
    val port: String = "22",
    val username: String = "",
    val authType: AuthType = AuthType.PASSWORD,
    val secret: String = "",
    val secretVisible: Boolean = false,
    val existingSecretId: String? = null,
    val existingAuthType: AuthType? = null,
    val wolEnabled: Boolean = false,
    val macAddress: String = "",
    val broadcastAddress: String = HostValidator.DEFAULT_BROADCAST,
    val wolPort: String = "9",
    val relayHostId: Long? = null,
    val relayCommand: String = HostValidator.DEFAULT_RELAY_COMMAND,
    val powerSleepCommand: String = "sudo systemctl suspend",
    val powerRebootCommand: String = "sudo systemctl reboot",
    val powerPoweroffCommand: String = "sudo poweroff",
    val fieldErrors: Map<HostField, HostFieldError> = emptyMap(),
    val submitError: HostFormError? = null,
)

class HostFormViewModel(
    private val hostRepository: HostRepository,
    private val hostId: Long,
) : ViewModel() {
    private val _uiState = MutableStateFlow(HostFormUiState(isLoading = hostId != 0L))
    val uiState: StateFlow<HostFormUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<HostFormEvent>(extraBufferCapacity = 4)
    val events = _events.asSharedFlow()

    val relayHosts: StateFlow<List<Host>> = hostRepository.observeHosts().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    init {
        if (hostId != 0L) loadHost()
    }

    private fun loadHost() {
        viewModelScope.launch {
            val host = try {
                hostRepository.getHost(hostId)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                null
            }
            if (host == null) {
                _uiState.update {
                    it.copy(isLoading = false, submitError = HostFormError.HOST_NOT_FOUND)
                }
            } else {
                _uiState.value = HostFormUiState(
                    isLoading = false,
                    isEditing = true,
                    hostId = host.id,
                    name = host.name,
                    groupName = host.groupName,
                    address = host.address,
                    fallbackAddress = host.fallbackAddress.orEmpty(),
                    fallbackPort = host.fallbackPort?.toString().orEmpty(),
                    port = host.port.toString(),
                    username = host.username,
                    authType = host.authType,
                    existingSecretId = host.secretId,
                    existingAuthType = host.authType,
                    wolEnabled = host.wolEnabled,
                    macAddress = host.macAddress.orEmpty(),
                    broadcastAddress = host.broadcastAddress,
                    wolPort = host.wolPort.toString(),
                    relayHostId = host.relayHostId,
                    relayCommand = host.relayCommand,
                    powerSleepCommand = host.powerSleepCommand,
                    powerRebootCommand = host.powerRebootCommand,
                    powerPoweroffCommand = host.powerPoweroffCommand,
                )
            }
        }
    }

    fun onNameChange(value: String) = update { it.copy(name = value) }
    fun onGroupChange(value: String) = update { it.copy(groupName = value) }
    fun onAddressChange(value: String) = update { it.copy(address = value) }
    fun onFallbackChange(value: String) = update { it.copy(fallbackAddress = value) }
    fun onFallbackPortChange(value: String) = update { it.copy(fallbackPort = value.filter(Char::isDigit).take(5)) }
    fun onPortChange(value: String) = update { it.copy(port = value.filter(Char::isDigit).take(5)) }
    fun onUsernameChange(value: String) = update { it.copy(username = value) }

    fun onAuthTypeChange(value: AuthType) = update { current ->
        if (current.authType == value) current
        else current.copy(authType = value, secret = "", secretVisible = false)
    }

    fun onSecretChange(value: String) = update { it.copy(secret = value) }
    fun onSecretVisibilityChange(visible: Boolean) = update { it.copy(secretVisible = visible) }
    fun onWolEnabledChange(enabled: Boolean) = update { it.copy(wolEnabled = enabled) }
    fun onMacChange(value: String) = update { it.copy(macAddress = value.uppercase().take(17)) }
    fun onBroadcastChange(value: String) = update { it.copy(broadcastAddress = value) }
    fun onWolPortChange(value: String) = update { it.copy(wolPort = value.filter(Char::isDigit).take(5)) }
    fun onRelayHostChange(hostId: Long?) = update { it.copy(relayHostId = hostId) }
    fun onRelayCommandChange(value: String) = update { it.copy(relayCommand = value) }
    fun onPowerSleepChange(value: String) = update { it.copy(powerSleepCommand = value) }
    fun onPowerRebootChange(value: String) = update { it.copy(powerRebootCommand = value) }
    fun onPowerPoweroffChange(value: String) = update { it.copy(powerPoweroffCommand = value) }

    fun save() {
        val current = _uiState.value
        if (current.isSaving || current.isLoading) return
        val input = current.toInput()
        val validation = HostValidator.validate(input)
        if (!validation.isValid) {
            _uiState.update { it.copy(fieldErrors = validation.errors, submitError = null) }
            return
        }

        _uiState.update { it.copy(isSaving = true, fieldErrors = emptyMap(), submitError = null) }
        viewModelScope.launch {
            try {
                when (val result = hostRepository.saveHost(input)) {
                    is HostSaveResult.Saved -> {
                        _uiState.update { it.copy(isSaving = false) }
                        _events.emit(HostFormEvent.Saved)
                    }
                    is HostSaveResult.Invalid -> {
                        _uiState.update { it.copy(isSaving = false, fieldErrors = result.errors) }
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(isSaving = false, submitError = HostFormError.SAVE_FAILED)
                }
            }
        }
    }

    private fun update(transform: (HostFormUiState) -> HostFormUiState) {
        _uiState.update { current ->
            val updated = transform(current).copy(submitError = null)
            if (current.fieldErrors.isNotEmpty()) {
                updated.copy(fieldErrors = HostValidator.validate(updated.toInput()).errors)
            } else {
                updated
            }
        }
    }

    private fun HostFormUiState.toInput(): HostInput = HostInput(
        id = hostId,
        name = name,
        groupName = groupName,
        address = address,
        fallbackAddress = fallbackAddress,
        fallbackPort = fallbackPort,
        port = port,
        username = username,
        authType = authType,
        secret = secret,
        secretId = existingSecretId,
        existingAuthType = existingAuthType,
        wolEnabled = wolEnabled,
        macAddress = macAddress,
        broadcastAddress = broadcastAddress,
        wolPort = wolPort,
        relayHostId = relayHostId,
        relayCommand = relayCommand,
        powerSleepCommand = powerSleepCommand,
        powerRebootCommand = powerRebootCommand,
        powerPoweroffCommand = powerPoweroffCommand,
    )

    companion object {
        fun factory(hostRepository: HostRepository, hostId: Long): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { HostFormViewModel(hostRepository, hostId) }
            }
    }
}
