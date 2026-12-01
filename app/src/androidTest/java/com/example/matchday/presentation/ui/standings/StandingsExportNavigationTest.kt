package com.example.matchday.presentation.ui.standings

import android.accessibilityservice.AccessibilityService
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.matchday.MainActivity
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StandingsExportNavigationTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun leavingOneTournamentDoesNotCarryItsConfirmationIntoAnotherTournament() {
        createTournament("First Export Cup")
        createTournament("Second Export Cup")

        openStandings("First Export Cup")
        openExportConfirmation()
        composeRule.activityRule.scenario.recreate()
        composeRule.onNode(isDialog()).assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.onNode(isDialog()).assertDoesNotExist()
        repeat(2) { composeRule.onNodeWithText("Back").performClick() }

        openStandings("Second Export Cup")
        composeRule.onNode(isDialog()).assertDoesNotExist()
        openExportConfirmation()
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.onNode(isDialog()).assertDoesNotExist()
        composeRule.onNodeWithText("Second Export Cup").assertIsDisplayed()
    }

    @Test
    fun confirmingOpensSystemPickerAndSystemBackReturnsToStandings() {
        createTournament("System Picker Cup")
        openStandings("System Picker Cup")
        openExportConfirmation()
        composeRule.onNodeWithText("Export").performClick()

        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val appPackage = instrumentation.targetContext.packageName
        val automation = instrumentation.uiAutomation
        composeRule.waitUntil(timeoutMillis = 10_000) {
            val window = automation.rootInActiveWindow
            window != null && window.packageName != appPackage &&
                window.findAccessibilityNodeInfosByText("standings.csv").isNotEmpty()
        }
        assertTrue(automation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK))

        composeRule.onNodeWithText("System Picker Cup").assertIsDisplayed()
        openExportConfirmation()
        composeRule.onNodeWithText("Cancel").performClick()
    }

    private fun createTournament(name: String) {
        composeRule.onNodeWithText("+ Create Tournament").performClick()
        composeRule.onNode(hasSetTextAction()).performTextInput(name)
        composeRule.onNodeWithText("Create").performClick()
    }

    private fun openStandings(name: String) {
        composeRule.onNodeWithText(name).performClick()
        composeRule.onNodeWithText("Standings").performClick()
        composeRule.onNodeWithText(name).assertIsDisplayed()
    }

    private fun openExportConfirmation() {
        composeRule.onNodeWithContentDescription("Export CSV file for tournament standings").performClick()
        composeRule.onNode(isDialog()).assertIsDisplayed()
    }
}
