package com.bartku.portsidemobile.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bartku.portsidemobile.BuildConfig
import com.bartku.portsidemobile.R
import com.bartku.portsidemobile.backup.BackupManager
import com.bartku.portsidemobile.data.settings.AppLanguage
import com.bartku.portsidemobile.data.settings.AppSettings
import com.bartku.portsidemobile.data.settings.ThemeMode
import com.bartku.portsidemobile.ssh.KnownHostKey
import com.bartku.portsidemobile.ui.components.PortsideLogo
import com.bartku.portsidemobile.ui.components.SectionCard
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val GITHUB_URL = "https://github.com/baciany"
private const val BIOMETRIC_ALLOWED =
    BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    onThemeChange: (ThemeMode) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onProbeTimeoutChange: (Int) -> Unit,
    onRefreshIntervalChange: (Int) -> Unit,
    onTerminalFontSizeChange: (Int) -> Unit = {},
    onOpenDrawer: () -> Unit = {},
    onBiometricLockChange: (Boolean) -> Unit = {},
    buildDisplay: String? = null,
    generatedPublicKey: String? = null,
    onGenerateKey: () -> Unit = {},
    onCopyPublicKey: () -> String? = { null },
    onCopyPrivateKey: () -> String? = { null },
    knownHosts: List<KnownHostKey> = emptyList(),
    onRemoveKnownHost: (KnownHostKey) -> Unit = {},
    backupManager: BackupManager? = null,
) {
    val resolvedBuildDisplay = buildDisplay ?: if (BuildConfig.PHASE == "RTM") {
        stringResource(
            R.string.settings_build_footer,
            BuildConfig.BUILD_ID,
            BuildConfig.VERSION_NAME,
        )
    } else {
        stringResource(
            R.string.settings_build_footer,
            BuildConfig.BUILD_ID,
            BuildConfig.PHASE,
        )
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    val linkComingSoon = stringResource(R.string.settings_link_coming_soon)
    val context = LocalContext.current
    val resources = LocalResources.current
    val copiedMessage = stringResource(R.string.settings_key_copied)
    val copyKey: (String?) -> Unit = { value ->
        if (value != null) {
            val clipboard = context.getSystemService(ClipboardManager::class.java)
            clipboard?.setPrimaryClip(ClipData.newPlainText("Portside", value))
            scope.launch { snackbarHostState.showSnackbar(copiedMessage) }
        }
    }
    val biometricUnavailableMessage = stringResource(R.string.settings_biometric_unavailable)
    val biometricEnabledMessage = stringResource(R.string.settings_biometric_enabled)
    val biometricDisabledMessage = stringResource(R.string.settings_biometric_disabled)

    var showExportDialog by remember { mutableStateOf(false) }
    var pendingExportPassword by remember { mutableStateOf<String?>(null) }
    var pendingImportJson by remember { mutableStateOf<String?>(null) }
    var importPasswordError by remember { mutableStateOf<String?>(null) }
    var pendingRemoveHost by remember { mutableStateOf<KnownHostKey?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        val manager = backupManager
        val password = pendingExportPassword
        pendingExportPassword = null
        if (uri != null && manager != null) {
            scope.launch {
                try {
                    val json = withContext(Dispatchers.IO) { manager.exportJson(password) }
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { output ->
                            output.write(json.toByteArray(Charsets.UTF_8))
                        } ?: error("Nie można zapisać pliku.")
                    }
                    snackbarHostState.showSnackbar(resources.getString(R.string.settings_backup_export_success))
                } catch (error: Exception) {
                    snackbarHostState.showSnackbar(
                        resources.getString(R.string.settings_backup_export_failed, error.message ?: "?"),
                    )
                }
            }
        }
    }

    val importBackup: suspend (BackupManager, String, String?) -> Unit = { manager, json, password ->
        try {
            val result = manager.importJson(json, password)
            pendingImportJson = null
            importPasswordError = null
            snackbarHostState.showSnackbar(
                resources.getString(
                    R.string.settings_backup_import_success,
                    result.importedHosts,
                    result.importedSnippets,
                ),
            )
        } catch (error: Exception) {
            if (pendingImportJson != null) {
                importPasswordError = error.message ?: resources.getString(R.string.settings_backup_import_failed, "?")
            } else {
                snackbarHostState.showSnackbar(
                    resources.getString(R.string.settings_backup_import_failed, error.message ?: "?"),
                )
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        val manager = backupManager
        if (uri != null && manager != null) {
            scope.launch {
                val readResult = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                            ?: error("Nie można odczytać pliku.")
                    }
                }
                val json = readResult.getOrNull()
                if (json == null) {
                    snackbarHostState.showSnackbar(
                        resources.getString(
                            R.string.settings_backup_import_failed,
                            readResult.exceptionOrNull()?.message ?: "?",
                        ),
                    )
                    return@launch
                }
                if (manager.isEncrypted(json)) {
                    pendingImportJson = json
                    importPasswordError = null
                } else {
                    importBackup(manager, json, null)
                }
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                ),
                navigationIcon = {
                    IconButton(onClick = onOpenDrawer) {
                        Icon(
                            imageVector = Icons.Rounded.Menu,
                            contentDescription = stringResource(R.string.navigation_open_menu),
                        )
                    }
                },
                title = {
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                SectionCard(title = stringResource(R.string.settings_section_appearance)) {
                    SettingGroupLabel(stringResource(R.string.settings_theme))
                    ChipRow {
                        FilterChip(
                            selected = settings.theme == ThemeMode.DARK,
                            onClick = { onThemeChange(ThemeMode.DARK) },
                            label = { Text(stringResource(R.string.settings_theme_dark)) },
                        )
                        FilterChip(
                            selected = settings.theme == ThemeMode.LIGHT,
                            onClick = { onThemeChange(ThemeMode.LIGHT) },
                            label = { Text(stringResource(R.string.settings_theme_light)) },
                        )
                        FilterChip(
                            selected = settings.theme == ThemeMode.SYSTEM,
                            onClick = { onThemeChange(ThemeMode.SYSTEM) },
                            label = { Text(stringResource(R.string.settings_theme_system)) },
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    SettingGroupLabel(stringResource(R.string.settings_language))
                    ChipRow {
                        FilterChip(
                            selected = settings.language == AppLanguage.SYSTEM,
                            onClick = { onLanguageChange(AppLanguage.SYSTEM) },
                            label = { Text(stringResource(R.string.settings_language_system)) },
                        )
                        FilterChip(
                            selected = settings.language == AppLanguage.POLISH,
                            onClick = { onLanguageChange(AppLanguage.POLISH) },
                            label = { Text(stringResource(R.string.settings_language_pl)) },
                        )
                        FilterChip(
                            selected = settings.language == AppLanguage.ENGLISH,
                            onClick = { onLanguageChange(AppLanguage.ENGLISH) },
                            label = { Text(stringResource(R.string.settings_language_en)) },
                        )
                    }
                }
            }

            item {
                SectionCard(title = stringResource(R.string.settings_section_connection)) {
                    SettingGroupLabel(stringResource(R.string.settings_timeout))
                    Text(
                        text = stringResource(R.string.settings_timeout_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(6.dp))
                    ChipRow {
                        FilterChip(
                            selected = settings.probeTimeoutMs == 1000,
                            onClick = { onProbeTimeoutChange(1000) },
                            label = { Text(stringResource(R.string.settings_timeout_1s)) },
                        )
                        FilterChip(
                            selected = settings.probeTimeoutMs == 1500,
                            onClick = { onProbeTimeoutChange(1500) },
                            label = { Text(stringResource(R.string.settings_timeout_1500ms)) },
                        )
                        FilterChip(
                            selected = settings.probeTimeoutMs == 2000,
                            onClick = { onProbeTimeoutChange(2000) },
                            label = { Text(stringResource(R.string.settings_timeout_2s)) },
                        )
                        FilterChip(
                            selected = settings.probeTimeoutMs == 3000,
                            onClick = { onProbeTimeoutChange(3000) },
                            label = { Text(stringResource(R.string.settings_timeout_3s)) },
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    SettingGroupLabel(stringResource(R.string.settings_refresh))
                    Text(
                        text = stringResource(R.string.settings_refresh_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(6.dp))
                    ChipRow {
                        FilterChip(
                            selected = settings.refreshIntervalSeconds == 15,
                            onClick = { onRefreshIntervalChange(15) },
                            label = { Text(stringResource(R.string.settings_refresh_15s)) },
                        )
                        FilterChip(
                            selected = settings.refreshIntervalSeconds == 30,
                            onClick = { onRefreshIntervalChange(30) },
                            label = { Text(stringResource(R.string.settings_refresh_30s)) },
                        )
                        FilterChip(
                            selected = settings.refreshIntervalSeconds == 60,
                            onClick = { onRefreshIntervalChange(60) },
                            label = { Text(stringResource(R.string.settings_refresh_60s)) },
                        )
                        FilterChip(
                            selected = settings.refreshIntervalSeconds == 120,
                            onClick = { onRefreshIntervalChange(120) },
                            label = { Text(stringResource(R.string.settings_refresh_120s)) },
                        )
                    }
                }
            }

            item {
                SectionCard(title = stringResource(R.string.settings_section_terminal)) {
                    SettingGroupLabel(stringResource(R.string.settings_terminal_font))
                    Text(
                        text = stringResource(R.string.settings_terminal_font_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(6.dp))
                    ChipRow {
                        listOf(10, 12, 14, 16, 18, 20, 24).forEach { size ->
                            FilterChip(
                                selected = settings.terminalFontSizeSp == size,
                                onClick = { onTerminalFontSizeChange(size) },
                                label = { Text("$size sp") },
                            )
                        }
                    }
                }
            }

            item {
                SectionCard(title = stringResource(R.string.settings_section_security)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            SettingGroupLabel(stringResource(R.string.settings_biometric_lock))
                            Text(
                                text = stringResource(R.string.settings_biometric_lock_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Switch(
                            checked = settings.biometricLockEnabled,
                            onCheckedChange = { checked ->
                                if (checked) {
                                    val canAuthenticate = BiometricManager.from(context)
                                        .canAuthenticate(BIOMETRIC_ALLOWED) == BiometricManager.BIOMETRIC_SUCCESS
                                    if (canAuthenticate) {
                                        onBiometricLockChange(true)
                                        scope.launch { snackbarHostState.showSnackbar(biometricEnabledMessage) }
                                    } else {
                                        scope.launch { snackbarHostState.showSnackbar(biometricUnavailableMessage) }
                                    }
                                } else {
                                    onBiometricLockChange(false)
                                    scope.launch { snackbarHostState.showSnackbar(biometricDisabledMessage) }
                                }
                            },
                        )
                    }
                }
            }

            item {
                SectionCard(title = stringResource(R.string.settings_section_known_hosts)) {
                    Text(
                        text = stringResource(R.string.settings_known_hosts_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    if (knownHosts.isEmpty()) {
                        Text(
                            text = stringResource(R.string.settings_known_hosts_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        knownHosts.forEachIndexed { index, knownHost ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${knownHost.host}:${knownHost.port}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = knownHost.algorithm,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = knownHost.fingerprint,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                TextButton(onClick = { pendingRemoveHost = knownHost }) {
                                    Text(stringResource(R.string.settings_known_hosts_remove))
                                }
                            }
                            if (index < knownHosts.lastIndex) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                    modifier = Modifier.padding(vertical = 4.dp),
                                )
                            }
                        }
                    }
                }
            }

            item {
                SectionCard(title = stringResource(R.string.settings_section_backup)) {
                    Text(
                        text = stringResource(R.string.settings_backup_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { showExportDialog = true },
                            enabled = backupManager != null,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.settings_backup_export),
                                maxLines = 1,
                            )
                        }
                        OutlinedButton(
                            onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                            enabled = backupManager != null,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.settings_backup_import),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            item {
                SectionCard(title = stringResource(R.string.settings_section_keys)) {
                    Text(
                        text = stringResource(R.string.settings_keys_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = onGenerateKey) {
                        Text(
                            stringResource(
                                if (generatedPublicKey == null) R.string.settings_key_generate
                                else R.string.settings_key_regenerate,
                            ),
                        )
                    }
                    if (generatedPublicKey != null) {
                        Spacer(Modifier.height(12.dp))
                        SettingGroupLabel(stringResource(R.string.settings_key_public))
                        Spacer(Modifier.height(4.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            SelectionContainer {
                                Text(
                                    text = generatedPublicKey,
                                    modifier = Modifier.padding(10.dp),
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(onClick = { copyKey(onCopyPublicKey()) }) {
                                Text(stringResource(R.string.settings_key_copy_public))
                            }
                            TextButton(onClick = { copyKey(onCopyPrivateKey()) }) {
                                Text(stringResource(R.string.settings_key_copy_private))
                            }
                        }
                    }
                }
            }

            item {
                SectionCard(title = stringResource(R.string.settings_section_about)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PortsideLogo(
                            modifier = Modifier.size(64.dp),
                            contentDescription = null,
                        )
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.settings_about_name),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.settings_about_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = stringResource(R.string.settings_about_purpose),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item {
                SectionHeader(text = stringResource(R.string.settings_author))
            }

            item {
                AuthorCard(
                    onGithubClick = { uriHandler.openUri(GITHUB_URL) },
                    onComingSoon = {
                        scope.launch {
                            snackbarHostState.showSnackbar(linkComingSoon)
                        }
                    },
                )
            }

            item {
                Text(
                    text = resolvedBuildDisplay,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 8.dp),
                )
            }
        }
    }

    if (showExportDialog) {
        BackupExportDialog(
            onDismiss = { showExportDialog = false },
            onConfirm = { password ->
                showExportDialog = false
                pendingExportPassword = password
                val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmm"))
                exportLauncher.launch("portside-backup-$stamp.json")
            },
        )
    }

    pendingImportJson?.let { json ->
        BackupPasswordDialog(
            errorMessage = importPasswordError,
            onDismiss = {
                pendingImportJson = null
                importPasswordError = null
            },
            onConfirm = { password ->
                val manager = backupManager
                if (manager != null) {
                    scope.launch { importBackup(manager, json, password) }
                }
            },
        )
    }

    pendingRemoveHost?.let { host ->
        AlertDialog(
            onDismissRequest = { pendingRemoveHost = null },
            title = { Text(stringResource(R.string.settings_known_hosts_remove_title)) },
            text = {
                Text(stringResource(R.string.settings_known_hosts_remove_body, host.host, host.port))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRemoveKnownHost(host)
                        pendingRemoveHost = null
                    },
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemoveHost = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun BackupExportDialog(
    onDismiss: () -> Unit,
    onConfirm: (String?) -> Unit,
) {
    var password by remember { mutableStateOf("") }
    var repeated by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val mismatch = stringResource(R.string.settings_backup_password_mismatch)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_backup_export_title)) },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.settings_backup_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        error = null
                    },
                    label = { Text(stringResource(R.string.settings_backup_password)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = repeated,
                    onValueChange = {
                        repeated = it
                        error = null
                    },
                    label = { Text(stringResource(R.string.settings_backup_password_repeat)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
                error?.let {
                    Text(
                        text = it,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (password.isNotEmpty() && password != repeated) {
                        error = mismatch
                    } else {
                        onConfirm(password.takeIf { it.isNotEmpty() })
                    }
                },
            ) {
                Text(stringResource(R.string.action_export))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun BackupPasswordDialog(
    errorMessage: String?,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var password by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }
    val requiredMessage = stringResource(R.string.settings_backup_password_required)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_backup_import_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        localError = null
                    },
                    label = { Text(stringResource(R.string.settings_backup_import_password)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
                (errorMessage ?: localError)?.let {
                    Text(
                        text = it,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (password.isBlank()) {
                        localError = requiredMessage
                    } else {
                        onConfirm(password)
                    }
                },
            ) {
                Text(stringResource(R.string.action_import))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun AuthorCard(
    onGithubClick: () -> Unit,
    onComingSoon: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.settings_author_studio),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(20.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SocialButton(
                    iconRes = R.drawable.ic_social_pinterest,
                    label = stringResource(R.string.settings_social_pinterest),
                    onClick = onComingSoon,
                )
                SocialButton(
                    iconRes = R.drawable.ic_social_facebook,
                    label = stringResource(R.string.settings_social_facebook),
                    onClick = onComingSoon,
                )
                SocialButton(
                    iconRes = R.drawable.ic_social_x,
                    label = stringResource(R.string.settings_social_x),
                    onClick = onComingSoon,
                )
                SocialButton(
                    iconRes = R.drawable.ic_social_github,
                    label = stringResource(R.string.settings_social_github),
                    onClick = onGithubClick,
                )
            }
            Spacer(Modifier.height(20.dp))
            Text(
                text = stringResource(R.string.settings_copyright),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun SocialButton(
    iconRes: Int,
    label: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.size(52.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = label,
                modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, top = 10.dp, bottom = 2.dp),
    )
}

@Composable
private fun SettingGroupLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurface,
    )
}

@Composable
private fun ChipRow(content: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        content()
    }
}
