package com.example.matchday.presentation.ui.standings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.espresso.Espresso.pressBack
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.matchday.domain.model.StandingRow
import com.example.matchday.presentation.ui.theme.MatchdayTheme
import com.example.matchday.presentation.viewmodel.StandingsExportUiState
import com.example.matchday.presentation.viewmodel.StandingsExportViewModel
import org.koin.core.context.GlobalContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StandingsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()
    private val exportDescription = "Export CSV file for tournament standings"
    private val rows = listOf(StandingRow("1", "Arsenal", 0, 0, 0, 0, 0, 0, 0))

    @Test
    fun exportActionFitsBesideTitleAndBackOnSmallScreen() {
        val tournamentName = "International Student Football Championship"
        composeRule.setContent {
            MatchdayTheme {
                Box(Modifier.width(320.dp).testTag("narrow-standings")) {
                    StandingsScreen(
                        tournamentName = tournamentName,
                        rows = rows,
                        onBack = {},
                        showExportConfirmation = false,
                        onExportRequest = {},
                        onExportDismiss = {},
                        onExportConfirm = {}
                    )
                }
            }
        }

        val back = composeRule.onNodeWithText("Back").assertIsDisplayed()
        val title = composeRule.onNodeWithText(tournamentName).assertIsDisplayed()
        val export = composeRule.onNodeWithContentDescription(exportDescription)
            .assertIsDisplayed()
            .assertHasClickAction()
            .assertIsEnabled()
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Text))
        composeRule.onAllNodesWithContentDescription(exportDescription).assertCountEquals(1)

        val backBounds = back.getUnclippedBoundsInRoot()
        val titleBounds = title.getUnclippedBoundsInRoot()
        val exportBounds = export.getUnclippedBoundsInRoot()
        val screenBounds = composeRule.onNodeWithTag("narrow-standings").getUnclippedBoundsInRoot()
        assertTrue(backBounds.right <= titleBounds.left)
        assertTrue(titleBounds.right <= exportBounds.left)
        assertTrue(exportBounds.right <= screenBounds.right)
    }

    @Test
    fun exportActionOpensConfirmationAndCancelClosesItWithoutExporting() {
        val viewModel = openExportConfirmation()

        composeRule.onNodeWithText("Export CSV").assertIsDisplayed()
        composeRule.onNodeWithText("Export").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()

        composeRule.onNode(isDialog()).assertDoesNotExist()
        composeRule.runOnIdle { assertEquals(StandingsExportUiState.Idle, viewModel.uiState.value) }
    }

    @Test
    fun systemBackClosesConfirmationAndKeepsStandingsVisible() {
        val viewModel = openExportConfirmation()

        pressBack()

        composeRule.onNode(isDialog()).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(exportDescription).assertIsDisplayed()
        composeRule.runOnIdle { assertEquals(StandingsExportUiState.Idle, viewModel.uiState.value) }
    }

    @Test
    fun repeatedConfirmClickEventsCloseTheDialogAndConfirmTheRequest() {
        val viewModel = openExportConfirmation()

        composeRule.onNodeWithText("Export").performSemanticsAction(SemanticsActions.OnClick) { click ->
            click()
            click()
        }

        composeRule.onNode(isDialog()).assertDoesNotExist()
        composeRule.runOnIdle {
            assertTrue(viewModel.uiState.value is StandingsExportUiState.SelectingDocument)
        }
    }

    private fun openExportConfirmation(): StandingsExportViewModel {
        val viewModel = GlobalContext.get().get<StandingsExportViewModel>()
        composeRule.setContent {
            MatchdayTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                StandingsScreen(
                    tournamentName = "SDU FIFA Cup",
                    rows = rows,
                    onBack = {},
                    showExportConfirmation = state == StandingsExportUiState.Confirming,
                    onExportRequest = viewModel::requestExport,
                    onExportDismiss = viewModel::dismissConfirmation,
                    onExportConfirm = { viewModel.confirmExport(rows) }
                )
            }
        }
        composeRule.onNodeWithContentDescription(exportDescription).performClick()
        composeRule.onNode(isDialog()).assertIsDisplayed()
        return viewModel
    }
}
