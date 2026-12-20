package com.bartku.portsidemobile.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ThemeMode {
    DARK,
    LIGHT,
    SYSTEM,
}

enum class AppLanguage(val tag: String?) {
    SYSTEM(null),
    POLISH("pl"),
    ENGLISH("en"),
}

data class AppSettings(
    val theme: ThemeMode = ThemeMode.DARK,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val probeTimeoutMs: Int = 1500,
    val refreshIntervalSeconds: Int = 30,
    val terminalFontSizeSp: Int = 12,
    val biometricLockEnabled: Boolean = false,
    val dashboardFiltersVisible: Boolean = true,
    val filesShowHidden: Boolean = false,
)

interface SettingsRepository {
    val settings: Flow<AppSettings>
    suspend fun setTheme(theme: ThemeMode)
    suspend fun setLanguage(language: AppLanguage)
    suspend fun setProbeTimeout(ms: Int)
    suspend fun setRefreshInterval(seconds: Int)
    suspend fun setTerminalFontSize(sp: Int)
    suspend fun setBiometricLockEnabled(enabled: Boolean)
    suspend fun setDashboardFiltersVisible(visible: Boolean)
    suspend fun setFilesShowHidden(showHidden: Boolean)
}

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "portside_settings")

class DataStoreSettingsRepository(
    private val context: Context,
) : SettingsRepository {
    private val dataStore: DataStore<Preferences> get() = context.applicationContext.settingsDataStore

    override val settings: Flow<AppSettings> = dataStore.data.map { preferences ->
        AppSettings(
            theme = preferences[Keys.THEME]?.let { value ->
                ThemeMode.entries.firstOrNull { it.name == value }
            } ?: ThemeMode.DARK,
            language = preferences[Keys.LANGUAGE]?.let { value ->
                AppLanguage.entries.firstOrNull { it.name == value }
            } ?: AppLanguage.SYSTEM,
            probeTimeoutMs = (preferences[Keys.PROBE_TIMEOUT] ?: 1500).coerceIn(300, 10_000),
            refreshIntervalSeconds = (preferences[Keys.REFRESH_INTERVAL] ?: 30).coerceIn(5, 600),
            terminalFontSizeSp = (preferences[Keys.TERMINAL_FONT_SIZE] ?: 12).coerceIn(8, 32),
            biometricLockEnabled = preferences[Keys.BIOMETRIC_LOCK] ?: false,
            dashboardFiltersVisible = preferences[Keys.DASHBOARD_FILTERS_VISIBLE] ?: true,
            filesShowHidden = preferences[Keys.FILES_SHOW_HIDDEN] ?: false,
        )
    }

    override suspend fun setTheme(theme: ThemeMode) {
        dataStore.edit { it[Keys.THEME] = theme.name }
    }

    override suspend fun setLanguage(language: AppLanguage) {
        dataStore.edit { it[Keys.LANGUAGE] = language.name }
    }

    override suspend fun setProbeTimeout(ms: Int) {
        dataStore.edit { it[Keys.PROBE_TIMEOUT] = ms.coerceIn(300, 10_000) }
    }

    override suspend fun setRefreshInterval(seconds: Int) {
        dataStore.edit { it[Keys.REFRESH_INTERVAL] = seconds.coerceIn(5, 600) }
    }

    override suspend fun setTerminalFontSize(sp: Int) {
        dataStore.edit { it[Keys.TERMINAL_FONT_SIZE] = sp.coerceIn(8, 32) }
    }

    override suspend fun setBiometricLockEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.BIOMETRIC_LOCK] = enabled }
    }

    override suspend fun setDashboardFiltersVisible(visible: Boolean) {
        dataStore.edit { it[Keys.DASHBOARD_FILTERS_VISIBLE] = visible }
    }

    override suspend fun setFilesShowHidden(showHidden: Boolean) {
        dataStore.edit { it[Keys.FILES_SHOW_HIDDEN] = showHidden }
    }

    private object Keys {
        val THEME = stringPreferencesKey("theme")
        val LANGUAGE = stringPreferencesKey("language")
        val PROBE_TIMEOUT = intPreferencesKey("probe_timeout_ms")
        val REFRESH_INTERVAL = intPreferencesKey("refresh_interval_seconds")
        val TERMINAL_FONT_SIZE = intPreferencesKey("terminal_font_size_sp")
        val BIOMETRIC_LOCK = booleanPreferencesKey("biometric_lock_enabled")
        val DASHBOARD_FILTERS_VISIBLE = booleanPreferencesKey("dashboard_filters_visible")
        val FILES_SHOW_HIDDEN = booleanPreferencesKey("files_show_hidden")
    }
}
