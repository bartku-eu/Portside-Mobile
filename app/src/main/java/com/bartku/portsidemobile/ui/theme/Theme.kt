package com.bartku.portsidemobile.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

object PortsidePalette {
    val Navy = Color(0xFF0F172A)
    val Slate = Color(0xFF1E293B)
    val Cyan = Color(0xFF38BDF8)
    val Green = Color(0xFF22C55E)
    val Red = Color(0xFFEF4444)
    val Amber = Color(0xFFF59E0B)
}

data class PortsideStatusColors(
    val online: Color,
    val offline: Color,
    val waking: Color,
    val checking: Color,
    val onlineContainer: Color,
    val offlineContainer: Color,
    val wakingContainer: Color,
    val checkingContainer: Color,
)

val LocalPortsideStatusColors = staticCompositionLocalOf {
    PortsideStatusColors(
        online = PortsidePalette.Green,
        offline = PortsidePalette.Red,
        waking = PortsidePalette.Amber,
        checking = Color(0xFF94A3B8),
        onlineContainer = Color(0xFF123D2B),
        offlineContainer = Color(0xFF4A1E24),
        wakingContainer = Color(0xFF4A3212),
        checkingContainer = Color(0xFF273449),
    )
}

private val DarkColors = darkColorScheme(
    primary = Color(0xFF38BDF8),
    onPrimary = Color(0xFF062235),
    primaryContainer = Color(0xFF0C4A6E),
    onPrimaryContainer = Color(0xFFE0F2FE),
    secondary = Color(0xFF7DD3FC),
    onSecondary = Color(0xFF082F49),
    secondaryContainer = Color(0xFF164E63),
    onSecondaryContainer = Color(0xFFE0F2FE),
    tertiary = Color(0xFFF59E0B),
    onTertiary = Color(0xFF3B2300),
    tertiaryContainer = Color(0xFF5C3A08),
    onTertiaryContainer = Color(0xFFFDE7B0),
    background = Color(0xFF0F172A),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF1E293B),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF273449),
    onSurfaceVariant = Color(0xFFCBD5E1),
    outline = Color(0xFF64748B),
    outlineVariant = Color(0xFF334155),
    error = Color(0xFFEF4444),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2),
    surfaceContainerLowest = Color(0xFF0B1220),
    surfaceContainerLow = Color(0xFF172235),
    surfaceContainer = Color(0xFF1E293B),
    surfaceContainerHigh = Color(0xFF26344A),
    surfaceContainerHighest = Color(0xFF2E3D55),
    scrim = Color(0xFF000000),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF0369A1),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE0F2FE),
    onPrimaryContainer = Color(0xFF0C4A6E),
    secondary = Color(0xFF0284C7),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFBAE6FD),
    onSecondaryContainer = Color(0xFF082F49),
    tertiary = Color(0xFFB45309),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF78350F),
    background = Color(0xFFF8FAFC),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE2E8F0),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFF64748B),
    outlineVariant = Color(0xFFCBD5E1),
    error = Color(0xFFDC2626),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFF1F5F9),
    surfaceContainerHighest = Color(0xFFE2E8F0),
    scrim = Color(0xFF000000),
)

private val LightStatusColors = PortsideStatusColors(
    online = Color(0xFF15803D),
    offline = Color(0xFFDC2626),
    waking = Color(0xFFB45309),
    checking = Color(0xFF64748B),
    onlineContainer = Color(0xFFDCFCE7),
    offlineContainer = Color(0xFFFEE2E2),
    wakingContainer = Color(0xFFFEF3C7),
    checkingContainer = Color(0xFFE2E8F0),
)

private val PortsideShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun PortsideTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    val statusColors = if (darkTheme) LocalPortsideStatusColors.current else LightStatusColors
    CompositionLocalProvider(LocalPortsideStatusColors provides statusColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            shapes = PortsideShapes,
            content = content,
        )
    }
}
