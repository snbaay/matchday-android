package com.example.matchday.presentation.ui.standings

import android.accessibilityservice.AccessibilityService
import android.app.UiAutomation
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.ParcelFileDescriptor
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.matchday.MainActivity
import com.example.matchday.domain.repository.TournamentRepository
import java.util.UUID
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext

@RunWith(AndroidJUnit4::class)
class StandingsExportNavigationTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()
    private val repository = GlobalContext.get().get<TournamentRepository>()
    private val tournamentIds = mutableListOf<String>()

    @After
    fun removeTestTournaments() {
        tournamentIds.forEach { repository.deleteTournament(it).getOrThrow() }
    }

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
                window.findAccessibilityNodeInfosByText("System_Picker_Cup_standings.csv").isNotEmpty()
        }
        assertTrue(automation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK))

        composeRule.onNodeWithText("System Picker Cup").assertIsDisplayed()
        openExportConfirmation()
        composeRule.onNodeWithText("Cancel").performClick()
    }

    @Test
    fun savesTheDisplayedStandingsThroughTheSystemPicker() {
        val tournamentName = "CSV-" + UUID.randomUUID().toString().take(8)
        val fileName = tournamentName + "_standings.csv"
        val tournament = createTournament(tournamentName)
        val otherTournament = createTournament("Other CSV Cup")
        repository.addTeam(otherTournament, "Other Team").getOrThrow()
        val home = repository.addTeam(tournament, "Arsenal").getOrThrow()
        val away = repository.addTeam(tournament, "Barcelona").getOrThrow()
        val match = repository.createMatch(tournament, home, away).getOrThrow()
        repository.saveScore(match, 2, 0).getOrThrow()
        repository.saveScore(match, 1, 5).getOrThrow()

        openStandings(tournamentName)
        val leader = composeRule.onNodeWithText("Barcelona").assertIsDisplayed()
        val runnerUp = composeRule.onNodeWithText("Arsenal").assertIsDisplayed()
        assertTrue(leader.getUnclippedBoundsInRoot().top < runnerUp.getUnclippedBoundsInRoot().top)
        composeRule.onNodeWithText("+4").assertIsDisplayed()
        composeRule.onNodeWithText("-4").assertIsDisplayed()
        composeRule.onNodeWithText("Other Team").assertDoesNotExist()

        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val filePath = "/sdcard/Download/$fileName"
        try {
            openExportConfirmation()
            composeRule.onNodeWithText("Export").performClick()
            composeRule.waitUntil(timeoutMillis = 10_000) {
                automation.rootInActiveWindow?.findAccessibilityNodeInfosByText(fileName)?.isNotEmpty() == true
            }
            if (automation.rootInActiveWindow.findAccessibilityNodeInfosByText("Downloads").isEmpty()) {
                clickPickerNode(automation, "Show roots")
                clickPickerNode(automation, "Downloads")
            }
            clickPickerNode(automation, "Save")

            var csv = ""
            composeRule.waitUntil(timeoutMillis = 10_000) {
                csv = runShell(automation, "cat $filePath 2>/dev/null")
                csv.endsWith("\r\n") && csv.count { it == '\n' } >= 3
            }
            assertEquals(
                "\uFEFFPosition,Team,Played,Won,Drawn,Lost,GoalsFor,GoalsAgainst,GoalDifference,Points\r\n" +
                    "1,Barcelona,1,1,0,0,5,1,4,3\r\n" +
                    "2,Arsenal,1,0,0,1,1,5,-4,0\r\n",
                csv
            )
            composeRule.onNodeWithText(tournamentName).assertIsDisplayed()
            val message = "CSV exported successfully"
            composeRule.onNodeWithText(message).assertIsDisplayed()
            composeRule.onAllNodesWithText(message).assertCountEquals(1)

            val originalRequest = composeRule.activity.requestedOrientation
            val originalOrientation = composeRule.activity.resources.configuration.orientation
            val targetOrientation = if (originalOrientation == Configuration.ORIENTATION_PORTRAIT) {
                ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            } else {
                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }
            val scenario = composeRule.activityRule.scenario
            try {
                scenario.onActivity { it.requestedOrientation = targetOrientation }
                composeRule.waitUntil(timeoutMillis = 10_000) {
                    composeRule.activity.resources.configuration.orientation != originalOrientation
                }
                composeRule.onNodeWithText(tournamentName).assertIsDisplayed()
                composeRule.onNodeWithText(message).assertDoesNotExist()
            } finally {
                scenario.onActivity { it.requestedOrientation = originalRequest }
            }
        } finally {
            runShell(automation, "rm -f $filePath")
        }
    }

    private fun clickPickerNode(automation: UiAutomation, label: String) {
        composeRule.waitUntil(timeoutMillis = 10_000) {
            val root = automation.rootInActiveWindow ?: return@waitUntil false
            root.findAccessibilityNodeInfosByText(label).any { node ->
                (node.text?.toString().equals(label, ignoreCase = true) ||
                    node.contentDescription?.toString().equals(label, ignoreCase = true)) &&
                    (node.takeIf { it.isClickable } ?: node.parent)
                        ?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
            }
        }
    }

    private fun runShell(automation: UiAutomation, command: String): String =
        ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand(command))
            .bufferedReader(Charsets.UTF_8).use { it.readText() }

    private fun createTournament(name: String): String {
        val id = repository.createTournament(name).getOrThrow()
        tournamentIds += id
        return id
    }

    private fun openStandings(name: String) {
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText(name))
        composeRule.onNodeWithText(name).performClick()
        composeRule.onNodeWithText("Standings").performClick()
        composeRule.onNodeWithText(name).assertIsDisplayed()
    }

    private fun openExportConfirmation() {
        composeRule.onNodeWithContentDescription("Export CSV file for tournament standings").performClick()
        composeRule.onNode(isDialog()).assertIsDisplayed()
    }
}
