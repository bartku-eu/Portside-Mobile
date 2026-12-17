package com.bartku.portsidemobile

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.bartku.portsidemobile.data.settings.AppSettings
import com.bartku.portsidemobile.ui.settings.SettingsScreen
import com.bartku.portsidemobile.ui.theme.PortsideTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "pl-rPL-w360dp-h1700dp-xhdpi")
class SettingsAuthorScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun capture(name: String, darkTheme: Boolean, content: @Composable () -> Unit) {
        composeRule.setContent {
            PortsideTheme(darkTheme = darkTheme) {
                content()
            }
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("screenshots/$name.png")
    }

    @Test
    fun settingsAuthorDark() {
        capture("settings_author_dark", darkTheme = true) {
            SettingsScreen(
                settings = AppSettings(),
                onThemeChange = {},
                onLanguageChange = {},
                onProbeTimeoutChange = {},
                onRefreshIntervalChange = {},
                buildDisplay = "Build 261217001 · Pre-Alpha",
            )
        }
    }

    @Test
    fun settingsAuthorLight() {
        capture("settings_author_light", darkTheme = false) {
            SettingsScreen(
                settings = AppSettings(),
                onThemeChange = {},
                onLanguageChange = {},
                onProbeTimeoutChange = {},
                onRefreshIntervalChange = {},
                buildDisplay = "Build 261217001 · Pre-Alpha",
            )
        }
    }
}
