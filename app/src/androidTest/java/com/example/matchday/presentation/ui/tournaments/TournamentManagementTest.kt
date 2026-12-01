package com.example.matchday.presentation.ui.tournaments

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.matchday.domain.repository.TournamentRepository
import com.example.matchday.presentation.navigation.AppNavGraph
import com.example.matchday.presentation.ui.theme.MatchdayTheme
import com.example.matchday.presentation.viewmodel.AppViewModel
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext

@RunWith(AndroidJUnit4::class)
class TournamentManagementTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun tournamentActionsUpdateProgressAndStandingsAndRespectCancellation() {
        val koin = GlobalContext.get()
        val repository = koin.get<TournamentRepository>()
        val tournamentId = repository.createTournament("Campus Cup").getOrThrow()
        repository.createTournament("Other Cup").getOrThrow()
        val homeId = repository.addTeam(tournamentId, "Arsenal").getOrThrow()
        val awayId = repository.addTeam(tournamentId, "Barcelona").getOrThrow()
        repository.createMatch(tournamentId, homeId, awayId).getOrThrow()
        val viewModel = koin.get<AppViewModel>()
        composeRule.setContent {
            MatchdayTheme { AppNavGraph(viewModel) }
        }

        click("Campus Cup")
        see("Completed matches: 0/1")
        see("0% complete")
        click("Standings")
        composeRule.onNodeWithText("Leader").assertDoesNotExist()
        click("Back")

        click("Matches")
        click("Barcelona")
        val scoreFields = composeRule.onAllNodes(hasSetTextAction())
        scoreFields[0].performTextInput("0")
        scoreFields[1].performTextInput("2")
        click("Save score")
        see("0 - 2")
        click("Back")
        see("Completed matches: 1/1")
        see("100% complete")
        click("Standings")
        see("Leader")
        click("Back")

        click("Matches")
        click("Barcelona")
        click("Delete match")
        see("Delete Arsenal vs Barcelona? Its result will be removed from the standings.")
        click("Cancel")
        see("Editing finished match (0 - 2)")
        click("Delete match")
        click("Delete")
        see("No matches yet")
        click("Back")
        see("Completed matches: 0/0")
        see("0% complete")
        click("Standings")
        composeRule.onNodeWithText("Leader").assertDoesNotExist()
        click("Back")

        click("Rename tournament")
        val nameField = composeRule.onNode(hasSetTextAction())
        nameField.performTextReplacement(" ")
        click("Save")
        see("Tournament name must contain 1 to 60 characters")
        nameField.performTextReplacement("Renamed Cup")
        click("Save")
        see("Renamed Cup")
        click("Delete tournament")
        see("Delete “Renamed Cup” and all of its teams and matches?")
        click("Cancel")
        see("Renamed Cup")
        click("Delete tournament")
        click("Delete")
        see("Other Cup")
        composeRule.onNodeWithText("Renamed Cup").assertDoesNotExist()
    }

    private fun click(text: String) {
        composeRule.onNodeWithText(text).performClick()
    }

    private fun see(text: String) {
        composeRule.onNodeWithText(text).assertIsDisplayed()
    }
}
