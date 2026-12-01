package com.example.matchday.presentation.ui.standings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.matchday.presentation.ui.theme.MatchdayTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StandingsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun exportActionFitsBesideTitleAndBackOnSmallScreen() {
        val tournamentName = "International Student Football Championship"
        val exportDescription = "Export CSV file for tournament standings"
        var exportCalls = 0

        composeRule.setContent {
            MatchdayTheme {
                Box(Modifier.width(320.dp).testTag("narrow-standings")) {
                    StandingsScreen(
                        tournamentName = tournamentName,
                        rows = emptyList(),
                        onBack = {},
                        onExportCsv = { exportCalls++ }
                    )
                }
            }
        }

        val back = composeRule.onNodeWithText("Back").assertIsDisplayed()
        val title = composeRule.onNodeWithText(tournamentName).assertIsDisplayed()
        val export = composeRule.onNodeWithContentDescription(exportDescription)
            .assertIsDisplayed()
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Text))
        composeRule.onAllNodesWithContentDescription(exportDescription).assertCountEquals(1)

        val backBounds = back.getUnclippedBoundsInRoot()
        val titleBounds = title.getUnclippedBoundsInRoot()
        val exportBounds = export.getUnclippedBoundsInRoot()
        val screenBounds = composeRule.onNodeWithTag("narrow-standings").getUnclippedBoundsInRoot()
        assertTrue(backBounds.right <= titleBounds.left)
        assertTrue(titleBounds.right <= exportBounds.left)
        assertTrue(exportBounds.right <= screenBounds.right)

        export.performClick()
        composeRule.runOnIdle { assertEquals(1, exportCalls) }
    }
}
