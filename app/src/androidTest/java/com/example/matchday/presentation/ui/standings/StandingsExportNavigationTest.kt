package com.example.matchday.presentation.ui.standings

import android.accessibilityservice.AccessibilityService
import android.app.UiAutomation
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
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
        createTournamentWithTeam("First Export Cup")
        createTournamentWithTeam("Second Export Cup")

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
        createTournamentWithTeam("System Picker Cup")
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
        val suggestedName = tournamentName + "_standings.csv"
        val updatedFile = "$tournamentName-updated.csv"
        val header = "\uFEFFPosition,Team,Played,Won,Drawn,Lost,GoalsFor,GoalsAgainst,GoalDifference,Points\r\n"
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation

        createTournamentWithTeam("Other CSV Cup", "Other Team")
        click("+ Create Tournament")
        composeRule.onNode(hasSetTextAction()).performTextInput(tournamentName)
        click("Create")
        tournamentIds += repository.state.value.tournaments.single { it.name == tournamentName }.id
        openStandings(tournamentName)
        composeRule.onNodeWithContentDescription("Export CSV file for tournament standings").assertIsNotEnabled()
        click("Back")
        click("Teams")
        addTeam("Arsenal")
        addTeam("Barcelona")
        click("Back")
        click("Matches")
        click("+ Create Match")
        click("Create")
        composeRule.onNodeWithText("Planned").assertIsDisplayed()
        click("Back")

        try {
            click("Standings")
            assertTeamOrder("Arsenal", "Barcelona")
            assertEquals(
                header + "1,Arsenal,0,0,0,0,0,0,0,0\r\n2,Barcelona,0,0,0,0,0,0,0,0\r\n",
                saveCsv(automation, suggestedName, suggestedName)
            )
            click("Back")
            click("Matches")
            setScore("2", "0")
            composeRule.onNodeWithText("2 - 0").assertIsDisplayed()
            setScore("1", "5")
            composeRule.onNodeWithText("1 - 5").assertIsDisplayed()
            click("Back")
            click("Standings")
            assertTeamOrder("Barcelona", "Arsenal")
            composeRule.onNodeWithText("+4").assertIsDisplayed()
            composeRule.onNodeWithText("-4").assertIsDisplayed()
            composeRule.onNodeWithText("Other Team").assertDoesNotExist()

            assertEquals(
                header + "1,Barcelona,1,1,0,0,5,1,4,3\r\n2,Arsenal,1,0,0,1,1,5,-4,0\r\n",
                saveCsv(automation, suggestedName, updatedFile)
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
            click("Back")
            composeRule.onNodeWithText("Standings").assertIsDisplayed()
            click("Back")
            composeRule.onNodeWithText("Tournaments").assertIsDisplayed()
        } finally {
            runShell(automation, "rm -f /sdcard/Download/$suggestedName /sdcard/Download/$updatedFile")
        }
    }

    private fun saveCsv(automation: UiAutomation, suggestedName: String, fileName: String): String {
        openExportConfirmation()
        click("Export")
        composeRule.waitUntil(timeoutMillis = 10_000) {
            automation.rootInActiveWindow?.findAccessibilityNodeInfosByText(suggestedName)?.isNotEmpty() == true
        }
        if (automation.rootInActiveWindow.findAccessibilityNodeInfosByText("Downloads").isEmpty()) {
            clickPickerNode(automation, "Show roots")
            clickPickerNode(automation, "Downloads")
        }
        if (fileName != suggestedName) {
            val arguments = Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, fileName)
            }
            composeRule.waitUntil(timeoutMillis = 10_000) {
                automation.rootInActiveWindow?.findAccessibilityNodeInfosByText(suggestedName)
                    ?.any { it.isEditable && it.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, arguments) } == true
            }
        }
        clickPickerNode(automation, "Save")

        var csv = ""
        composeRule.waitUntil(timeoutMillis = 10_000) {
            csv = runShell(automation, "cat /sdcard/Download/$fileName 2>/dev/null")
            csv.endsWith("\r\n") && csv.count { it == '\n' } >= 3
        }
        return csv
    }

    private fun addTeam(name: String) {
        click("Add Team")
        composeRule.onNode(hasSetTextAction() and hasText("Team name")).performTextInput(name)
        click("Save")
        composeRule.onNodeWithText(name).assertIsDisplayed()
    }

    private fun setScore(home: String, away: String) {
        click("Barcelona")
        val fields = composeRule.onAllNodes(hasSetTextAction())
        fields[0].performTextReplacement(home)
        fields[1].performTextReplacement(away)
        click("Save score")
    }

    private fun assertTeamOrder(first: String, second: String) {
        val leader = composeRule.onNodeWithText(first).assertIsDisplayed()
        val runnerUp = composeRule.onNodeWithText(second).assertIsDisplayed()
        assertTrue(leader.getUnclippedBoundsInRoot().top < runnerUp.getUnclippedBoundsInRoot().top)
    }

    private fun click(text: String) {
        composeRule.onNodeWithText(text).performClick()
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

    private fun createTournamentWithTeam(name: String, teamName: String = "Arsenal") {
        val id = repository.createTournament(name).getOrThrow()
        tournamentIds += id
        repository.addTeam(id, teamName).getOrThrow()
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
