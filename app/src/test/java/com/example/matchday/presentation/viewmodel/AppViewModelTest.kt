package com.example.matchday.presentation.viewmodel

import com.example.matchday.data.repository.InMemoryTournamentRepository
import com.example.matchday.data.local.InMemoryTournamentDataSource
import com.example.matchday.domain.usecase.AddTeamUseCase
import com.example.matchday.domain.usecase.CreateMatchUseCase
import com.example.matchday.domain.usecase.CreateTournamentUseCase
import com.example.matchday.domain.usecase.DeleteMatchUseCase
import com.example.matchday.domain.usecase.DeleteTournamentUseCase
import com.example.matchday.domain.usecase.GetStandingsUseCase
import com.example.matchday.domain.usecase.CalculateStandingsUseCase
import com.example.matchday.domain.usecase.ObserveTournamentsUseCase
import com.example.matchday.domain.usecase.RenameTournamentUseCase
import com.example.matchday.domain.usecase.SaveScoreUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppViewModelTest {
    @Test fun operationsFlowThroughUseCasesAndScoresRecalculate() {
        val repository = InMemoryTournamentRepository(InMemoryTournamentDataSource())
        val viewModel = AppViewModel(
            ObserveTournamentsUseCase(repository), CreateTournamentUseCase(repository),
            AddTeamUseCase(repository), CreateMatchUseCase(repository),
            SaveScoreUseCase(repository), GetStandingsUseCase(repository, CalculateStandingsUseCase()),
            DeleteTournamentUseCase(repository), RenameTournamentUseCase(repository),
            DeleteMatchUseCase(repository)
        )
        val tournament = viewModel.createTournament(" Cup ").getOrThrow()
        val home = viewModel.addTeam(tournament, "Arsenal").getOrThrow()
        val away = viewModel.addTeam(tournament, "Barcelona").getOrThrow()
        val match = viewModel.createMatch(tournament, home, away).getOrThrow()
        assertEquals(1, viewModel.uiState.value.data.matches.size)
        viewModel.saveScore(match, 3, 1).getOrThrow()
        assertEquals(3, viewModel.standingsFor(tournament).first().points)
        viewModel.saveScore(match, 0, 0).getOrThrow()
        assertEquals(listOf(1, 1), viewModel.standingsFor(tournament).map { it.points })
        assertEquals(1, viewModel.state.value.matches.size)
        assertTrue(viewModel.addTeam(tournament, " arsenal ").isFailure)

        assertTrue(viewModel.renameTournament(tournament, " ").isFailure)
        assertTrue(viewModel.renameTournament(tournament, "A".repeat(61)).isFailure)
        assertEquals("Cup", viewModel.uiState.value.data.tournaments.single().name)
        val longestName = "A".repeat(60)
        viewModel.renameTournament(tournament, "  $longestName  ").getOrThrow()
        assertEquals(longestName, viewModel.uiState.value.data.tournaments.single().name)
        assertEquals(tournament, viewModel.uiState.value.data.tournaments.single().id)
        assertEquals(match, viewModel.uiState.value.data.matches.single().id)

        viewModel.deleteMatch(match).getOrThrow()
        assertTrue(viewModel.uiState.value.data.matches.isEmpty())
        assertEquals(listOf(0, 0), viewModel.standingsFor(tournament).map { it.points })
        assertTrue(viewModel.deleteMatch(match).isFailure)
        viewModel.createMatch(tournament, home, away).getOrThrow()
    }

    @Test fun uiStateUpdatesAutomaticallyWhenRepositoryStateEmits() {
        val repository = InMemoryTournamentRepository(InMemoryTournamentDataSource())
        val viewModel = AppViewModel(
            ObserveTournamentsUseCase(repository), CreateTournamentUseCase(repository),
            AddTeamUseCase(repository), CreateMatchUseCase(repository),
            SaveScoreUseCase(repository), GetStandingsUseCase(repository, CalculateStandingsUseCase()),
            DeleteTournamentUseCase(repository), RenameTournamentUseCase(repository),
            DeleteMatchUseCase(repository)
        )

        val tournamentId = repository.createTournament("Persisted Cup").getOrThrow()

        assertEquals(listOf(tournamentId), viewModel.uiState.value.data.tournaments.map { it.id })
    }
}
