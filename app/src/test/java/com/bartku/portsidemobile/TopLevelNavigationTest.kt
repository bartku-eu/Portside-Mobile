package com.bartku.portsidemobile

import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.bartku.portsidemobile.ui.navigateTopLevel
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class TopLevelNavigationTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun setGraph(): NavHostController {
        lateinit var controller: NavHostController
        composeRule.setContent {
            controller = rememberNavController()
            NavHost(controller, startDestination = "dashboard") {
                composable("dashboard") { Text("Dashboard screen") }
                composable("sessions") { Text("Sessions picker") }
                composable(
                    route = "terminal?hostId={hostId}",
                    arguments = listOf(
                        navArgument("hostId") {
                            type = NavType.LongType
                            defaultValue = 0L
                        },
                    ),
                ) { Text("Terminal screen") }
                composable("settings") { Text("Settings screen") }
            }
        }
        return controller
    }

    @Test
    fun dashboardDrawerSelectionLeavesTerminalOpenedFromHost() {
        val navController = setGraph()
        composeRule.runOnIdle { navController.navigate("terminal?hostId=1") }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Terminal screen").assertExists()

        composeRule.runOnIdle { navController.navigateTopLevel("dashboard") }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Dashboard screen").assertExists()
        composeRule.onNodeWithText("Terminal screen").assertDoesNotExist()
    }

    @Test
    fun selectingSessionsInDrawerReturnsToPickerFromTerminal() {
        val navController = setGraph()
        composeRule.runOnIdle { navController.navigate("terminal?hostId=1") }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Terminal screen").assertExists()

        composeRule.runOnIdle { navController.navigateTopLevel("sessions") }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Sessions picker").assertExists()
        composeRule.onNodeWithText("Terminal screen").assertDoesNotExist()
    }

    @Test
    fun topLevelSelectionsAlwaysChangeTheVisibleDestination() {
        val navController = setGraph()

        composeRule.runOnIdle { navController.navigateTopLevel("sessions") }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Sessions picker").assertExists()

        composeRule.runOnIdle { navController.navigateTopLevel("settings") }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Settings screen").assertExists()

        composeRule.runOnIdle { navController.navigateTopLevel("dashboard") }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Dashboard screen").assertExists()
    }
}
