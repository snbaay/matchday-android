package com.example.matchday.data.repository

import com.example.matchday.data.local.MatchDao
import com.example.matchday.data.local.MatchEntity
import com.example.matchday.data.local.TeamDao
import com.example.matchday.data.local.TeamEntity
import com.example.matchday.data.local.TournamentDao
import com.example.matchday.data.local.TournamentEntity
import com.example.matchday.domain.model.TournamentError
import com.example.matchday.domain.model.TournamentFailure
import com.example.matchday.domain.usecase.CalculateStandingsUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LocalTournamentRepositoryTest {
    @Test
    fun persistsAndRestoresTournamentsTeamsMatchesAndScores() = runTest(UnconfinedTestDispatcher()) {
        val storage = FakeTournamentStorage()
        val firstSession = LocalTournamentRepository(
            tournamentDao = storage.tournamentDao,
            teamDao = storage.teamDao,
            matchDao = storage.matchDao,
            scope = backgroundScope
        )

        val firstTournamentId = firstSession.createTournament("  Spring Cup  ").getOrThrow()
        val secondTournamentId = firstSession.createTournament("Autumn League").getOrThrow()
        val alphaId = firstSession.addTeam(firstTournamentId, "  Alpha  ").getOrThrow()
        val betaId = firstSession.addTeam(firstTournamentId, "Beta").getOrThrow()
        val gammaId = firstSession.addTeam(secondTournamentId, "Alpha").getOrThrow()
        val deltaId = firstSession.addTeam(secondTournamentId, "Delta").getOrThrow()

        val finishedMatchId = firstSession.createMatch(firstTournamentId, alphaId, betaId).getOrThrow()
        val pendingMatchId = firstSession.createMatch(secondTournamentId, gammaId, deltaId).getOrThrow()
        firstSession.saveScore(finishedMatchId, 2, 1).getOrThrow()
        firstSession.renameTournament(firstTournamentId, "  Updated Cup  ").getOrThrow()

        val restartedSession = LocalTournamentRepository(
            tournamentDao = storage.tournamentDao,
            teamDao = storage.teamDao,
            matchDao = storage.matchDao,
            scope = backgroundScope
        )

        val restored = restartedSession.state.value
        assertEquals(listOf("Updated Cup", "Autumn League"), restored.tournaments.map { it.name })
        assertEquals(4, restored.teams.size)
        assertEquals(2, restored.matches.size)

        val restoredFinished = restored.matches.first { it.id == finishedMatchId }
        assertEquals(2, restoredFinished.homeScore)
        assertEquals(1, restoredFinished.awayScore)

        val restoredPending = restored.matches.first { it.id == pendingMatchId }
        assertNull(restoredPending.homeScore)
        assertNull(restoredPending.awayScore)

        val standings = CalculateStandingsUseCase()(
            restored.teams.filter { it.tournamentId == firstTournamentId },
            restored.matches.filter { it.tournamentId == firstTournamentId }
        )
        assertEquals(listOf("Alpha", "Beta"), standings.map { it.teamName })
        assertEquals(listOf(3, 0), standings.map { it.points })
    }

    @Test
    fun deleteTournamentCascadesOnlyItsTeamsAndMatches() = runTest(UnconfinedTestDispatcher()) {
        val storage = FakeTournamentStorage()
        val repository = LocalTournamentRepository(
            tournamentDao = storage.tournamentDao,
            teamDao = storage.teamDao,
            matchDao = storage.matchDao,
            scope = backgroundScope
        )

        val removedId = repository.createTournament("Cup 1").getOrThrow()
        val retainedId = repository.createTournament("Cup 2").getOrThrow()
        for (tournamentId in listOf(removedId, retainedId)) {
            val homeId = repository.addTeam(tournamentId, "Arsenal").getOrThrow()
            val awayId = repository.addTeam(tournamentId, "Barcelona").getOrThrow()
            val matchId = repository.createMatch(tournamentId, homeId, awayId).getOrThrow()
            repository.saveScore(matchId, 3, 1).getOrThrow()
        }

        repository.deleteTournament(removedId).getOrThrow()

        val remaining = repository.state.value
        assertEquals(listOf(retainedId), remaining.tournaments.map { it.id })
        assertTrue(remaining.teams.all { it.tournamentId == retainedId })
        assertEquals(2, remaining.teams.size)
        assertTrue(remaining.matches.all { it.tournamentId == retainedId })
        assertEquals(1, remaining.matches.size)

        val error = repository.deleteTournament(removedId).exceptionOrNull() as TournamentFailure
        assertEquals(TournamentError.TOURNAMENT_NOT_FOUND, error.error)
    }

    @Test
    fun enforcesValidationRulesWithoutPersistingInvalidChanges() = runTest(UnconfinedTestDispatcher()) {
        val storage = FakeTournamentStorage()
        val repository = LocalTournamentRepository(
            tournamentDao = storage.tournamentDao,
            teamDao = storage.teamDao,
            matchDao = storage.matchDao,
            scope = backgroundScope
        )

        assertFailure(repository.createTournament("   "), TournamentError.INVALID_TOURNAMENT_NAME)
        assertFailure(repository.createTournament("A".repeat(61)), TournamentError.INVALID_TOURNAMENT_NAME)
        assertFailure(repository.renameTournament("missing", "Valid"), TournamentError.TOURNAMENT_NOT_FOUND)

        val tournamentId = repository.createTournament("Cup").getOrThrow()
        val otherTournamentId = repository.createTournament("Other").getOrThrow()
        assertFailure(repository.renameTournament(tournamentId, ""), TournamentError.INVALID_TOURNAMENT_NAME)

        assertFailure(repository.addTeam(tournamentId, "  "), TournamentError.INVALID_TEAM_NAME)
        assertFailure(repository.addTeam(tournamentId, "A".repeat(41)), TournamentError.INVALID_TEAM_NAME)
        assertFailure(repository.addTeam("missing", "Real"), TournamentError.TOURNAMENT_NOT_FOUND)

        val teamA = repository.addTeam(tournamentId, "Real Madrid").getOrThrow()
        val teamB = repository.addTeam(tournamentId, "Barcelona").getOrThrow()
        val otherTeam = repository.addTeam(otherTournamentId, "Chelsea").getOrThrow()
        assertFailure(repository.addTeam(tournamentId, "  real madrid "), TournamentError.DUPLICATE_TEAM)

        assertFailure(repository.createMatch("missing", teamA, teamB), TournamentError.TOURNAMENT_NOT_FOUND)
        assertFailure(repository.createMatch(tournamentId, teamA, teamA), TournamentError.SAME_TEAM)
        assertFailure(repository.createMatch(tournamentId, teamA, otherTeam), TournamentError.WRONG_TOURNAMENT)

        val matchId = repository.createMatch(tournamentId, teamA, teamB).getOrThrow()
        assertFailure(repository.createMatch(tournamentId, teamA, teamB), TournamentError.DUPLICATE_MATCH)
        assertFailure(repository.createMatch(tournamentId, teamB, teamA), TournamentError.DUPLICATE_MATCH)

        assertFailure(repository.saveScore(matchId, -1, 0), TournamentError.INVALID_SCORE)
        assertFailure(repository.saveScore(matchId, 0, 100), TournamentError.INVALID_SCORE)
        assertFailure(repository.saveScore("missing", 1, 1), TournamentError.MATCH_NOT_FOUND)

        repository.deleteMatch(matchId).getOrThrow()
        assertTrue(repository.state.value.matches.isEmpty())
        assertFailure(repository.deleteMatch(matchId), TournamentError.MATCH_NOT_FOUND)
    }

    private fun assertFailure(result: Result<*>, expected: TournamentError) {
        val failure = result.exceptionOrNull() as? TournamentFailure
        assertEquals(expected, failure?.error)
    }

    private class FakeTournamentStorage {
        private val tournaments = MutableStateFlow<List<TournamentEntity>>(emptyList())
        private val teams = MutableStateFlow<List<TeamEntity>>(emptyList())
        private val matches = MutableStateFlow<List<MatchEntity>>(emptyList())

        val tournamentDao = object : TournamentDao {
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

        val teamDao = object : TeamDao {
            override suspend fun insert(team: TeamEntity) {
                teams.value = teams.value + team
            }

            override fun observeAll(): Flow<List<TeamEntity>> = teams

            override fun observeByTournament(tournamentId: String): Flow<List<TeamEntity>> =
                teams.map { list -> list.filter { it.tournamentId == tournamentId } }
        }

        val matchDao = object : MatchDao {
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
