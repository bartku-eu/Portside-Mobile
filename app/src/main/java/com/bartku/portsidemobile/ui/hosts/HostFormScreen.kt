package com.bartku.portsidemobile.ui.hosts

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bartku.portsidemobile.AppContainer
import com.bartku.portsidemobile.R
import com.bartku.portsidemobile.data.model.AuthType
import com.bartku.portsidemobile.data.model.Host
import com.bartku.portsidemobile.data.model.HostField
import com.bartku.portsidemobile.data.model.HostFieldError
import com.bartku.portsidemobile.data.model.HostValidator
import com.bartku.portsidemobile.ui.components.SectionCard

data class HostFormActions(
    val onBack: () -> Unit = {},
    val onNameChange: (String) -> Unit = {},
    val onGroupChange: (String) -> Unit = {},
    val onAddressChange: (String) -> Unit = {},
    val onFallbackChange: (String) -> Unit = {},
    val onFallbackPortChange: (String) -> Unit = {},
    val onPortChange: (String) -> Unit = {},
    val onUsernameChange: (String) -> Unit = {},
    val onAuthTypeChange: (AuthType) -> Unit = {},
    val onSecretChange: (String) -> Unit = {},
    val onSecretVisibilityChange: (Boolean) -> Unit = {},
    val onWolEnabledChange: (Boolean) -> Unit = {},
    val onMacChange: (String) -> Unit = {},
    val onBroadcastChange: (String) -> Unit = {},
    val onWolPortChange: (String) -> Unit = {},
    val onRelayHostChange: (Long?) -> Unit = {},
    val onRelayCommandChange: (String) -> Unit = {},
    val onPowerSleepChange: (String) -> Unit = {},
    val onPowerRebootChange: (String) -> Unit = {},
    val onPowerPoweroffChange: (String) -> Unit = {},
    val onSave: () -> Unit = {},
)

@Composable
fun HostFormRoute(
    container: AppContainer,
    hostId: Long,
    onBack: () -> Unit,
    onSaved: () -> Unit,
) {
    val viewModel: HostFormViewModel = viewModel(
        key = "host-form-$hostId",
        factory = HostFormViewModel.factory(container.hostRepository, hostId),
    )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val relayHosts by viewModel.relayHosts.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            if (event is HostFormEvent.Saved) onSaved()
        }
    }

    HostFormScreen(
        state = uiState,
        relayHosts = relayHosts,
        actions = HostFormActions(
            onBack = onBack,
            onNameChange = viewModel::onNameChange,
            onGroupChange = viewModel::onGroupChange,
            onAddressChange = viewModel::onAddressChange,
            onFallbackChange = viewModel::onFallbackChange,
            onFallbackPortChange = viewModel::onFallbackPortChange,
            onPortChange = viewModel::onPortChange,
            onUsernameChange = viewModel::onUsernameChange,
            onAuthTypeChange = viewModel::onAuthTypeChange,
            onSecretChange = viewModel::onSecretChange,
            onSecretVisibilityChange = viewModel::onSecretVisibilityChange,
            onWolEnabledChange = viewModel::onWolEnabledChange,
            onMacChange = viewModel::onMacChange,
            onBroadcastChange = viewModel::onBroadcastChange,
            onWolPortChange = viewModel::onWolPortChange,
            onRelayHostChange = viewModel::onRelayHostChange,
            onRelayCommandChange = viewModel::onRelayCommandChange,
            onPowerSleepChange = viewModel::onPowerSleepChange,
            onPowerRebootChange = viewModel::onPowerRebootChange,
            onPowerPoweroffChange = viewModel::onPowerPoweroffChange,
            onSave = viewModel::save,
        ),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HostFormScreen(
    state: HostFormUiState,
    relayHosts: List<Host> = emptyList(),
    actions: HostFormActions = HostFormActions(),
) {
    val context = LocalContext.current
    var keyFileError by remember { mutableStateOf<String?>(null) }
    val keyFileTooLarge = stringResource(R.string.form_key_file_too_large)
    val keyFileInvalid = stringResource(R.string.form_key_file_invalid)
    val keyFileUnreadable = stringResource(R.string.form_key_file_unreadable)
    val keyFileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            when (val result = readPrivateKeyFile(context, uri)) {
                is PrivateKeyFileResult.Success -> {
                    keyFileError = null
                    actions.onSecretChange(result.text)
                }
                PrivateKeyFileResult.TooLarge -> keyFileError = keyFileTooLarge
                PrivateKeyFileResult.Invalid -> keyFileError = keyFileInvalid
                PrivateKeyFileResult.Unreadable -> keyFileError = keyFileUnreadable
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
                title = {
                    Text(
                        text = stringResource(
                            if (state.isEditing) R.string.form_title_edit else R.string.form_title_new,
                        ),
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = actions.onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
            )
        },
    ) { padding ->
        when {
            state.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(16.dp))
                        Text(stringResource(R.string.form_loading))
                    }
                }
            }
            state.submitError == HostFormError.HOST_NOT_FOUND -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = stringResource(R.string.form_not_found),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(16.dp))
                        TextButton(onClick = actions.onBack) {
                            Text(stringResource(R.string.action_back))
                        }
                    }
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .imePadding(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    if (state.fieldErrors.isNotEmpty() && state.submitError == null) {
                        item {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                            ) {
                                Text(
                                    text = stringResource(R.string.form_fix_errors),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }
                    }
                    if (state.submitError == HostFormError.SAVE_FAILED) {
                        item {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                            ) {
                                Text(
                                    text = stringResource(R.string.form_save_failed),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }
                    }

                    item {
                        SectionCard(title = stringResource(R.string.form_section_basic)) {
                            HostTextField(
                                value = state.name,
                                onValueChange = actions.onNameChange,
                                label = stringResource(R.string.form_name),
                                placeholder = stringResource(R.string.form_name_placeholder),
                                error = fieldError(state, HostField.NAME),
                                enabled = !state.isSaving,
                            )
                            Spacer(Modifier.height(12.dp))
                            HostTextField(
                                value = state.groupName,
                                onValueChange = actions.onGroupChange,
                                label = stringResource(R.string.form_group),
                                placeholder = stringResource(R.string.form_group_placeholder),
                                error = fieldError(state, HostField.GROUP),
                                helper = stringResource(R.string.form_group_hint),
                                enabled = !state.isSaving,
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = state.groupName.equals(HostValidator.DEFAULT_GROUP, ignoreCase = true),
                                    onClick = { actions.onGroupChange(HostValidator.DEFAULT_GROUP) },
                                    label = { Text(stringResource(R.string.form_group_lan), maxLines = 1) },
                                    enabled = !state.isSaving,
                                )
                                FilterChip(
                                    selected = state.groupName.equals(HostValidator.TAILSCALE_GROUP, ignoreCase = true),
                                    onClick = { actions.onGroupChange(HostValidator.TAILSCALE_GROUP) },
                                    label = { Text(stringResource(R.string.form_group_tailscale), maxLines = 1) },
                                    enabled = !state.isSaving,
                                )
                            }
                        }
                    }

                    item {
                        SectionCard(title = stringResource(R.string.form_section_connection)) {
                            HostTextField(
                                value = state.address,
                                onValueChange = actions.onAddressChange,
                                label = stringResource(R.string.form_address),
                                placeholder = stringResource(R.string.form_address_placeholder),
                                error = fieldError(state, HostField.ADDRESS),
                                keyboardType = KeyboardType.Uri,
                                enabled = !state.isSaving,
                            )
                            Spacer(Modifier.height(12.dp))
                            HostTextField(
                                value = state.fallbackAddress,
                                onValueChange = actions.onFallbackChange,
                                label = stringResource(R.string.form_fallback),
                                placeholder = stringResource(R.string.form_fallback_placeholder),
                                error = fieldError(state, HostField.FALLBACK_ADDRESS),
                                keyboardType = KeyboardType.Uri,
                                enabled = !state.isSaving,
                            )
                            if (state.fallbackAddress.isNotBlank()) {
                                Spacer(Modifier.height(12.dp))
                                HostTextField(
                                    value = state.fallbackPort,
                                    onValueChange = actions.onFallbackPortChange,
                                    label = stringResource(R.string.form_fallback_port),
                                    placeholder = stringResource(R.string.form_fallback_port_placeholder),
                                    error = fieldError(state, HostField.FALLBACK_PORT),
                                    keyboardType = KeyboardType.Number,
                                    enabled = !state.isSaving,
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                HostTextField(
                                    value = state.port,
                                    onValueChange = actions.onPortChange,
                                    label = stringResource(R.string.form_port),
                                    error = fieldError(state, HostField.PORT),
                                    keyboardType = KeyboardType.Number,
                                    enabled = !state.isSaving,
                                    modifier = Modifier.weight(0.38f),
                                )
                                HostTextField(
                                    value = state.username,
                                    onValueChange = actions.onUsernameChange,
                                    label = stringResource(R.string.form_username),
                                    placeholder = stringResource(R.string.form_username_placeholder),
                                    error = fieldError(state, HostField.USERNAME),
                                    enabled = !state.isSaving,
                                    modifier = Modifier.weight(0.62f),
                                )
                            }
                        }
                    }

                    item {
                        SectionCard(title = stringResource(R.string.form_section_auth)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = state.authType == AuthType.PASSWORD,
                                    onClick = { actions.onAuthTypeChange(AuthType.PASSWORD) },
                                    label = { Text(stringResource(R.string.form_auth_password)) },
                                    enabled = !state.isSaving,
                                )
                                FilterChip(
                                    selected = state.authType == AuthType.PRIVATE_KEY,
                                    onClick = { actions.onAuthTypeChange(AuthType.PRIVATE_KEY) },
                                    label = { Text(stringResource(R.string.form_auth_private_key)) },
                                    enabled = !state.isSaving,
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            CredentialField(
                                state = state,
                                actions = actions,
                                error = fieldError(state, HostField.SECRET),
                                keyFileError = keyFileError,
                                onKeyFileErrorClear = { keyFileError = null },
                                onPickKeyFile = { keyFileLauncher.launch(arrayOf("*/*")) },
                            )
                        }
                    }

                    item {
                        SectionCard(title = stringResource(R.string.form_section_wol)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !state.isSaving) {
                                        actions.onWolEnabledChange(!state.wolEnabled)
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.form_wol_enabled),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = stringResource(R.string.form_wol_enabled_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Switch(
                                    checked = state.wolEnabled,
                                    onCheckedChange = actions.onWolEnabledChange,
                                    enabled = !state.isSaving,
                                )
                            }
                            if (state.wolEnabled) {
                                Spacer(Modifier.height(14.dp))
                                HostTextField(
                                    value = state.macAddress,
                                    onValueChange = actions.onMacChange,
                                    label = stringResource(R.string.form_mac),
                                    placeholder = stringResource(R.string.form_mac_placeholder),
                                    error = fieldError(state, HostField.MAC_ADDRESS),
                                    keyboardType = KeyboardType.Ascii,
                                    enabled = !state.isSaving,
                                )
                                Spacer(Modifier.height(12.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    HostTextField(
                                        value = state.broadcastAddress,
                                        onValueChange = actions.onBroadcastChange,
                                        label = stringResource(R.string.form_broadcast),
                                        placeholder = stringResource(R.string.form_broadcast_placeholder),
                                        error = fieldError(state, HostField.BROADCAST_ADDRESS),
                                        keyboardType = KeyboardType.Uri,
                                        enabled = !state.isSaving,
                                        modifier = Modifier.weight(0.66f),
                                    )
                                    HostTextField(
                                        value = state.wolPort,
                                        onValueChange = actions.onWolPortChange,
                                        label = stringResource(R.string.form_wol_port),
                                        error = fieldError(state, HostField.WOL_PORT),
                                        keyboardType = KeyboardType.Number,
                                        enabled = !state.isSaving,
                                        modifier = Modifier.weight(0.34f),
                                    )
                                }
                            }
                        }
                    }

                    item {
                        SectionCard(title = stringResource(R.string.form_section_control)) {
                            Text(
                                text = stringResource(R.string.form_relay_host),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                FilterChip(
                                    selected = state.relayHostId == null,
                                    onClick = { actions.onRelayHostChange(null) },
                                    label = { Text(stringResource(R.string.form_relay_none)) },
                                    enabled = !state.isSaving,
                                )
                                relayHosts.filter { it.id != state.hostId }.forEach { relay ->
                                    FilterChip(
                                        selected = state.relayHostId == relay.id,
                                        onClick = { actions.onRelayHostChange(relay.id) },
                                        label = { Text(relay.name, maxLines = 1) },
                                        enabled = !state.isSaving,
                                    )
                                }
                            }
                            if (state.relayHostId != null) {
                                Spacer(Modifier.height(10.dp))
                                HostTextField(
                                    value = state.relayCommand,
                                    onValueChange = actions.onRelayCommandChange,
                                    label = stringResource(R.string.form_relay_command),
                                    helper = stringResource(R.string.form_relay_command_hint),
                                    error = fieldError(state, HostField.RELAY_COMMAND),
                                    enabled = !state.isSaving,
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            HostTextField(
                                value = state.powerSleepCommand,
                                onValueChange = actions.onPowerSleepChange,
                                label = stringResource(R.string.form_power_sleep),
                                error = fieldError(state, HostField.POWER_SLEEP),
                                enabled = !state.isSaving,
                            )
                            Spacer(Modifier.height(12.dp))
                            HostTextField(
                                value = state.powerRebootCommand,
                                onValueChange = actions.onPowerRebootChange,
                                label = stringResource(R.string.form_power_reboot),
                                error = fieldError(state, HostField.POWER_REBOOT),
                                enabled = !state.isSaving,
                            )
                            Spacer(Modifier.height(12.dp))
                            HostTextField(
                                value = state.powerPoweroffCommand,
                                onValueChange = actions.onPowerPoweroffChange,
                                label = stringResource(R.string.form_power_poweroff),
                                error = fieldError(state, HostField.POWER_POWEROFF),
                                enabled = !state.isSaving,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.form_power_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    item {
                        Button(
                            onClick = actions.onSave,
                            enabled = !state.isSaving,
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(vertical = 12.dp),
                        ) {
                            if (state.isSaving) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.form_saving))
                            } else {
                                Text(stringResource(R.string.form_save))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CredentialField(
    state: HostFormUiState,
    actions: HostFormActions,
    error: String?,
    keyFileError: String? = null,
    onKeyFileErrorClear: () -> Unit = {},
    onPickKeyFile: (() -> Unit)? = null,
) {
    val isKey = state.authType == AuthType.PRIVATE_KEY
    val hasExistingSecret = !state.existingSecretId.isNullOrBlank()
    val keepingExisting = hasExistingSecret && state.authType == state.existingAuthType
    val label = when {
        keepingExisting && isKey -> stringResource(R.string.form_secret_new_key)
        keepingExisting -> stringResource(R.string.form_secret_new_password)
        isKey -> stringResource(R.string.form_secret_key)
        else -> stringResource(R.string.form_secret_password)
    }
    val helper = when {
        keepingExisting -> stringResource(R.string.form_secret_keep_hint)
        state.existingAuthType != null && state.existingAuthType != state.authType ->
            stringResource(R.string.form_secret_change_hint)
        else -> null
    }
    val showError = fieldError(state, HostField.SECRET) ?: keyFileError ?: error
    val transformation: VisualTransformation =
        if (state.secretVisible) VisualTransformation.None else PasswordVisualTransformation()

    Column(modifier = Modifier.fillMaxWidth()) {
    OutlinedTextField(
        value = state.secret,
        onValueChange = {
            onKeyFileErrorClear()
            actions.onSecretChange(it)
        },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label) },
        placeholder = {
            Text(
                stringResource(
                    if (isKey) R.string.form_secret_placeholder_key else R.string.form_secret_placeholder_password,
                ),
            )
        },
        isError = showError != null,
        supportingText = when {
            showError != null -> { { Text(showError) } }
            helper != null -> { { Text(helper) } }
            else -> null
        },
        visualTransformation = transformation,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (isKey) KeyboardType.Ascii else KeyboardType.Password,
        ),
        singleLine = !isKey,
        minLines = if (isKey) 5 else 1,
        maxLines = if (isKey) 8 else 1,
        textStyle = if (isKey) MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace) else MaterialTheme.typography.bodyLarge,
        trailingIcon = {
            IconButton(onClick = { actions.onSecretVisibilityChange(!state.secretVisible) }) {
                Icon(
                    imageVector = if (state.secretVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = stringResource(
                        if (state.secretVisible) R.string.form_secret_hide else R.string.form_secret_show,
                    ),
                )
            }
        },
        enabled = !state.isSaving,
    )
        if (isKey && onPickKeyFile != null) {
            Spacer(Modifier.height(6.dp))
            OutlinedButton(
                onClick = onPickKeyFile,
                enabled = !state.isSaving,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.form_secret_import_file))
            }
        }
    }
}

@Composable
private fun HostTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    error: String? = null,
    helper: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    enabled: Boolean = true,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        isError = error != null,
        supportingText = when {
            error != null -> { { Text(error) } }
            helper != null -> { { Text(helper) } }
            else -> null
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        enabled = enabled,
    )
}

@Composable
private fun fieldError(state: HostFormUiState, field: HostField): String? {
    val error = state.fieldErrors[field] ?: return null
    return when (field to error) {
        HostField.ADDRESS to HostFieldError.INVALID_ADDRESS ->
            stringResource(R.string.error_invalid_address)
        HostField.FALLBACK_ADDRESS to HostFieldError.INVALID_ADDRESS ->
            stringResource(R.string.error_invalid_fallback)
        HostField.PORT to HostFieldError.INVALID_PORT,
        HostField.FALLBACK_PORT to HostFieldError.INVALID_PORT,
        HostField.WOL_PORT to HostFieldError.INVALID_PORT ->
            stringResource(R.string.error_invalid_port)
        HostField.SECRET to HostFieldError.INVALID_SECRET ->
            stringResource(R.string.error_invalid_secret)
        HostField.SECRET to HostFieldError.SECRET_REQUIRED ->
            stringResource(R.string.error_secret_required)
        HostField.MAC_ADDRESS to HostFieldError.INVALID_MAC ->
            stringResource(R.string.error_invalid_mac)
        HostField.BROADCAST_ADDRESS to HostFieldError.INVALID_BROADCAST ->
            stringResource(R.string.error_invalid_broadcast)
        else -> when (error) {
            HostFieldError.REQUIRED -> stringResource(R.string.error_required)
            HostFieldError.TOO_LONG -> stringResource(R.string.error_too_long)
            HostFieldError.INVALID_USERNAME -> stringResource(R.string.error_invalid_username)
            else -> stringResource(R.string.error_required)
        }
    }
}
