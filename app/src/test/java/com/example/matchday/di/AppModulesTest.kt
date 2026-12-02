package com.example.matchday.di

import com.example.matchday.data.local.FakeSavedClubDao
import com.example.matchday.data.local.MatchDao
import com.example.matchday.data.local.MatchEntity
import com.example.matchday.data.local.SavedClubDao
import com.example.matchday.data.local.TeamDao
import com.example.matchday.data.local.TeamEntity
import com.example.matchday.data.local.TournamentDao
import com.example.matchday.data.local.TournamentEntity
import com.example.matchday.data.repository.LocalTournamentRepository
import com.example.matchday.domain.model.Club
import com.example.matchday.domain.model.ClubSortOrder
import com.example.matchday.domain.model.SavedClub
import com.example.matchday.domain.repository.ClubSortPreferences
import com.example.matchday.domain.repository.SavedClubsRepository
import com.example.matchday.domain.repository.TournamentRepository
import com.example.matchday.domain.usecase.SearchClubsUseCase
import com.example.matchday.presentation.viewmodel.AppViewModel
import com.example.matchday.presentation.viewmodel.ClubSearchUiState
import com.example.matchday.presentation.viewmodel.ClubSearchViewModel
import com.example.matchday.presentation.viewmodel.SavedClubsUiState
import com.example.matchday.presentation.viewmodel.SavedClubsViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.koin.dsl.koinApplication
import org.koin.dsl.module

class AppModulesTest {
    @Test
    fun modulesResolveViewModelAndSharedRepository() {
        val tournaments = MutableStateFlow<List<TournamentEntity>>(emptyList())
        val teams = MutableStateFlow<List<TeamEntity>>(emptyList())
        val matches = MutableStateFlow<List<MatchEntity>>(emptyList())
        val testTournamentDaoModule = module {
            single<TournamentDao> {
                object : TournamentDao {
                    override suspend fun insert(tournament: TournamentEntity) {
                        tournaments.value = tournaments.value + tournament
                    }

                    override fun observeAll(): Flow<List<TournamentEntity>> = tournaments

                    override suspend fun updateName(tournamentId: String, name: String) {
                        tournaments.value = tournaments.value.map {
                            if (it.id == tournamentId) it.copy(name = name) else it
                        }
                    }

                    override suspend fun deleteById(tournamentId: String) {
                        tournaments.value = tournaments.value.filterNot { it.id == tournamentId }
                        teams.value = teams.value.filterNot { it.tournamentId == tournamentId }
                        matches.value = matches.value.filterNot { it.tournamentId == tournamentId }
                    }
                }
            }
            single<TeamDao> {
                object : TeamDao {
                    override suspend fun insert(team: TeamEntity) {
                        teams.value = teams.value + team
                    }

                    override fun observeAll(): Flow<List<TeamEntity>> = teams

                    override fun observeByTournament(tournamentId: String): Flow<List<TeamEntity>> =
                        teams.map { list -> list.filter { it.tournamentId == tournamentId } }
                }
            }
            single<MatchDao> {
                object : MatchDao {
                    override suspend fun insert(match: MatchEntity) {
                        matches.value = matches.value + match
                    }

                    override fun observeAll(): Flow<List<MatchEntity>> = matches

                    override fun observeByTournament(tournamentId: String): Flow<List<MatchEntity>> =
                        matches.map { list -> list.filter { it.tournamentId == tournamentId } }

                    override suspend fun updateScore(matchId: String, homeScore: Int, awayScore: Int) {
                        matches.value = matches.value.map {
                            if (it.id == matchId) it.copy(homeScore = homeScore, awayScore = awayScore) else it
                        }
                    }

                    override suspend fun deleteById(matchId: String) {
                        matches.value = matches.value.filterNot { it.id == matchId }
                    }
                }
            }
        }
        val app = koinApplication {
            allowOverride(true)
            modules(dataModule, domainModule, presentationModule, testTournamentDaoModule)
        }
        try {
            val viewModel = app.koin.get<AppViewModel>()
            val repository = app.koin.get<TournamentRepository>()
            assertTrue(repository is LocalTournamentRepository)
            val id = viewModel.createTournament("Cup").getOrThrow()
            assertEquals(id, repository.state.value.tournaments.single().id)
            assertEquals(id, viewModel.uiState.value.data.tournaments.single().id)
        } finally {
            app.close()
        }
    }

    @Test
    fun resolvesClubSearchDependencies() = runBlocking {
        val app = koinApplication { modules(dataModule, domainModule, presentationModule) }
        try {
            val search = app.koin.get<SearchClubsUseCase>()
            assertEquals(emptyList<Club>(), search(""))
            assertEquals(ClubSearchUiState(), app.koin.get<ClubSearchViewModel>().uiState.value)
        } finally {
            app.close()
        }
    }

    @Test
    fun resolvesSavedClubsDependencies() = runBlocking {
        val sortFlow = MutableStateFlow(ClubSortOrder.ASCENDING)
        val testLocalModule = module {
            single<SavedClubDao> { FakeSavedClubDao() }
            single<ClubSortPreferences> {
                object : ClubSortPreferences {
                    override val sortOrder = sortFlow
                    override suspend fun setSortOrder(order: ClubSortOrder) {
                        sortFlow.value = order
                    }
                }
            }
        }
        val app = koinApplication {
            allowOverride(true)
            modules(dataModule, domainModule, presentationModule, testLocalModule)
        }
        try {
            val repository = app.koin.get<SavedClubsRepository>()
            val viewModel = app.koin.get<SavedClubsViewModel>()
            repository.saveClub(Club("1", "Real Madrid", null), note = "15x UCL")
            assertEquals(
                listOf(SavedClub("1", "Real Madrid", null, "15x UCL")),
                repository.observeSavedClubs().first()
            )
            assertEquals(
                SavedClubsUiState.Content(
                    listOf(SavedClub("1", "Real Madrid", null, "15x UCL")),
                    ClubSortOrder.ASCENDING
                ),
                viewModel.uiState.filterIsInstance<SavedClubsUiState.Content>().first()
            )
        } finally {
            app.close()
        }
    }
}
