package com.bartku.portsidemobile.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.bartku.portsidemobile.data.settings.AppLanguage
import com.bartku.portsidemobile.data.settings.AppSettings
import com.bartku.portsidemobile.data.settings.SettingsRepository
import com.bartku.portsidemobile.data.settings.ThemeMode
import com.bartku.portsidemobile.terminal.GeneratedKeyManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val repository: SettingsRepository,
    private val keyManager: GeneratedKeyManager,
) : ViewModel() {
    private val _generatedPublicKey = MutableStateFlow(keyManager.publicKey())
    val generatedPublicKey: StateFlow<String?> = _generatedPublicKey.asStateFlow()
    val settings: StateFlow<AppSettings?> = repository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null,
    )

    fun setTheme(theme: ThemeMode) {
        viewModelScope.launch { repository.setTheme(theme) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { repository.setLanguage(language) }
    }

    fun setProbeTimeout(ms: Int) {
        viewModelScope.launch { repository.setProbeTimeout(ms) }
    }

    fun setRefreshInterval(seconds: Int) {
        viewModelScope.launch { repository.setRefreshInterval(seconds) }
    }

    fun setTerminalFontSize(sp: Int) {
        viewModelScope.launch { repository.setTerminalFontSize(sp) }
    }

    fun generateEd25519Key() {
        _generatedPublicKey.value = keyManager.generateEd25519().publicKey()
    }

    fun currentPublicKey(): String? = keyManager.publicKey()

    fun currentPrivateKey(): String? = keyManager.privateKey()

    companion object {
        fun factory(
            repository: SettingsRepository,
            keyManager: GeneratedKeyManager,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { SettingsViewModel(repository, keyManager) }
        }
    }
}
