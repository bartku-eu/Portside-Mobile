package com.bartku.portsidemobile

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.bartku.portsidemobile.data.settings.AppLanguage
import com.bartku.portsidemobile.data.settings.AppSettings
import com.bartku.portsidemobile.data.settings.ThemeMode
import com.bartku.portsidemobile.ui.settings.SettingsScreen
import com.bartku.portsidemobile.ui.theme.PortsideTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "pl-rPL-w360dp-h800dp-xhdpi")
class SettingsScreenInteractionTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun setContent(
        onThemeChange: (ThemeMode) -> Unit = {},
        onLanguageChange: (AppLanguage) -> Unit = {},
        onProbeTimeoutChange: (Int) -> Unit = {},
        onRefreshIntervalChange: (Int) -> Unit = {},
        onTerminalFontSizeChange: (Int) -> Unit = {},
    ) {
        composeRule.setContent {
            PortsideTheme(darkTheme = true) {
                SettingsScreen(
                    settings = AppSettings(),
                    onThemeChange = onThemeChange,
                    onLanguageChange = onLanguageChange,
                    onProbeTimeoutChange = onProbeTimeoutChange,
                    onRefreshIntervalChange = onRefreshIntervalChange,
                    onTerminalFontSizeChange = onTerminalFontSizeChange,
                    buildDisplay = "Build 261217067 · Beta",
                )
            }
        }
    }

    @Test
    fun themeSelectorExpandsAndSelectsOption() {
        var selectedTheme: ThemeMode? = null
        setContent(onThemeChange = { selectedTheme = it })

        composeRule.onNodeWithText("Motyw").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Jasny").assertExists()
        composeRule.onAllNodes(hasText("Jasny")).assertCountEquals(1)

        composeRule.onNodeWithText("Jasny").performClick()
        composeRule.waitForIdle()
        assertEquals(ThemeMode.LIGHT, selectedTheme)
        composeRule.onNodeWithText("Jasny").assertDoesNotExist()
    }

    @Test
    fun openingAnotherChoiceCollapsesPreviousOne() {
        var selectedLanguage: AppLanguage? = null
        setContent(onLanguageChange = { selectedLanguage = it })

        composeRule.onNodeWithText("Motyw").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Jasny").assertExists()

        composeRule.onNodeWithText("Język").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Jasny").assertDoesNotExist()
        composeRule.onNodeWithText("Polski").assertExists()
        composeRule.onNodeWithText("Polski").performClick()
        composeRule.waitForIdle()
        assertEquals(AppLanguage.POLISH, selectedLanguage)
    }

    @Test
    fun infoSectionShowsAppAuthorAndSocialPlaceholders() {
        setContent()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("BARTKU.EU"))
        composeRule.waitForIdle()

        composeRule.onNodeWithText("INFORMACJE").assertExists()
        composeRule.onNodeWithText("Portside").assertExists()
        composeRule.onNodeWithText("Portside Mobile").assertDoesNotExist()
        composeRule.onNodeWithText("Build 261217067 · Beta").assertExists()
        composeRule.onNodeWithText("BARTKU.EU").assertExists()
        composeRule.onNodeWithText("Developer").assertDoesNotExist()
        composeRule.onNodeWithText("Strona internetowa: bartku.eu").assertDoesNotExist()
        composeRule.onNodeWithText("GitHub: github.bartku.eu").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Strona internetowa").assertExists()
        composeRule.onNodeWithContentDescription("Pinterest").assertExists()
        composeRule.onNodeWithContentDescription("Facebook").assertExists()
        composeRule.onNodeWithContentDescription("X").assertExists()
        composeRule.onNodeWithContentDescription("GitHub").assertExists()
    }

    @Test
    fun numericSelectorsUseExpandableRows() {
        var timeout: Int? = null
        var fontSize: Int? = null
        setContent(
            onProbeTimeoutChange = { timeout = it },
            onTerminalFontSizeChange = { fontSize = it },
        )

        composeRule.onNodeWithText("Domyślny timeout TCP").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("2 s").performClick()
        composeRule.waitForIdle()
        assertEquals(2000, timeout)

        composeRule.onNodeWithText("Rozmiar czcionki terminala").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("18 sp").performClick()
        composeRule.waitForIdle()
        assertEquals(18, fontSize)
    }
}
