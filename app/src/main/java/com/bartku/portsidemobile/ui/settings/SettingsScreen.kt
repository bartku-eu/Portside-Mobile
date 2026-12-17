package com.bartku.portsidemobile.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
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
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bartku.portsidemobile.BuildConfig
import com.bartku.portsidemobile.R
import com.bartku.portsidemobile.data.settings.AppLanguage
import com.bartku.portsidemobile.data.settings.AppSettings
import com.bartku.portsidemobile.data.settings.ThemeMode
import com.bartku.portsidemobile.ui.components.PortsideLogo
import com.bartku.portsidemobile.ui.components.SectionCard
import kotlinx.coroutines.launch

private const val GITHUB_URL = "https://github.com/baciany"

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
    buildDisplay: String? = null,
    generatedPublicKey: String? = null,
    onGenerateKey: () -> Unit = {},
    onCopyPublicKey: () -> String? = { null },
    onCopyPrivateKey: () -> String? = { null },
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
    val copiedMessage = stringResource(R.string.settings_key_copied)
    val copyKey: (String?) -> Unit = { value ->
        if (value != null) {
            val clipboard = context.getSystemService(ClipboardManager::class.java)
            clipboard?.setPrimaryClip(ClipData.newPlainText("Portside", value))
            scope.launch { snackbarHostState.showSnackbar(copiedMessage) }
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
