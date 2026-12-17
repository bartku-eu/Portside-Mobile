package com.bartku.portsidemobile.ui.settings

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bartku.portsidemobile.BuildConfig
import com.bartku.portsidemobile.R
import com.bartku.portsidemobile.data.settings.AppLanguage
import com.bartku.portsidemobile.data.settings.AppSettings
import com.bartku.portsidemobile.data.settings.ThemeMode
import com.bartku.portsidemobile.ui.components.PortsideLogo
import com.bartku.portsidemobile.ui.components.SectionCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    onThemeChange: (ThemeMode) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onProbeTimeoutChange: (Int) -> Unit,
    onRefreshIntervalChange: (Int) -> Unit,
    buildDisplay: String? = null,
) {
    val resolvedBuildDisplay = buildDisplay ?: if (BuildConfig.PHASE == "RTM") {
        stringResource(
            R.string.settings_build_display,
            BuildConfig.VERSION_NAME,
            BuildConfig.BUILD_ID,
        )
    } else {
        stringResource(
            R.string.settings_build_display,
            BuildConfig.PHASE,
            BuildConfig.BUILD_ID,
        )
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
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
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
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = resolvedBuildDisplay,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = stringResource(R.string.settings_about_purpose),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(16.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(12.dp))
                    SettingGroupLabel(stringResource(R.string.settings_about_links))
                    LinkPlaceholder(label = stringResource(R.string.settings_link_website))
                    LinkPlaceholder(label = stringResource(R.string.settings_link_support))
                }
            }
        }
    }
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

@Composable
private fun LinkPlaceholder(label: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = stringResource(R.string.settings_link_soon),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
