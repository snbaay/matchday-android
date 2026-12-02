package com.example.matchday.data.repository

import com.example.matchday.data.local.MatchDao
import com.example.matchday.data.local.TeamDao
import com.example.matchday.data.local.TournamentDao
import com.example.matchday.data.mapper.toDomain
import com.example.matchday.data.mapper.toEntity
import com.example.matchday.domain.model.AppData
import com.example.matchday.domain.model.Match
import com.example.matchday.domain.model.Team
import com.example.matchday.domain.model.Tournament
import com.example.matchday.domain.model.TournamentError
import com.example.matchday.domain.model.TournamentFailure
import com.example.matchday.domain.repository.TournamentRepository
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class LocalTournamentRepository(
    private val tournamentDao: TournamentDao,
    private val teamDao: TeamDao,
    private val matchDao: MatchDao,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) : TournamentRepository {
    private val stateLock = Any()
    private val mutableState = MutableStateFlow(AppData())
    override val state: StateFlow<AppData> = mutableState.asStateFlow()

    private var latestRoomData = AppData()
    private var pendingWrites = 0
    private var needsRoomSync = false
    private val writeQueue = Channel<suspend () -> Unit>(Channel.UNLIMITED)

    init {
        scope.launch {
            combine(
                tournamentDao.observeAll(),
                teamDao.observeAll(),
                matchDao.observeAll()
            ) { tournaments, teams, matches ->
                AppData(
                    tournaments = tournaments.map { it.toDomain() },
                    teams = teams.map { it.toDomain() },
                    matches = matches.map { it.toDomain() }
                )
            }.collect { roomData ->
                synchronized(stateLock) {
                    latestRoomData = roomData
                    if (pendingWrites == 0) {
                        mutableState.value = roomData
                    }
                }
            }
        }

        scope.launch {
            for (write in writeQueue) {
                var failed = false
                try {
                    write()
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (_: Exception) {
                    failed = true
                } finally {
                    synchronized(stateLock) {
                        pendingWrites -= 1
                        if (failed) {
                            needsRoomSync = true
                        }
                        if (pendingWrites == 0 && needsRoomSync) {
                            mutableState.value = latestRoomData
                            needsRoomSync = false
                        }
                    }
                }
            }
        }
    }

    private fun validTournamentName(name: String): String? =
        name.trim().takeIf { it.isNotEmpty() && it.length <= MAX_TOURNAMENT_NAME_LENGTH }

    private fun applyMutation(
        transform: (AppData) -> AppData,
        persist: suspend () -> Unit
    ) {
        pendingWrites += 1
        mutableState.value = transform(mutableState.value)
        writeQueue.trySend(persist)
    }

    override fun createTournament(name: String): Result<String> = synchronized(stateLock) {
        val trimmedName = validTournamentName(name)
            ?: return Result.failure(TournamentFailure(TournamentError.INVALID_TOURNAMENT_NAME))

        val tournament = Tournament(UUID.randomUUID().toString(), trimmedName)
        applyMutation(
            transform = { current -> current.copy(tournaments = current.tournaments + tournament) },
            persist = { tournamentDao.insert(tournament.toEntity()) }
        )
        Result.success(tournament.id)
    }

    override fun renameTournament(tournamentId: String, name: String): Result<Unit> =
        synchronized(stateLock) {
            val trimmedName = validTournamentName(name)
                ?: return Result.failure(TournamentFailure(TournamentError.INVALID_TOURNAMENT_NAME))
            if (mutableState.value.tournaments.none { it.id == tournamentId }) {
                return Result.failure(TournamentFailure(TournamentError.TOURNAMENT_NOT_FOUND))
            }

            applyMutation(
                transform = { data ->
                    data.copy(tournaments = data.tournaments.map { tournament ->
                        if (tournament.id == tournamentId) tournament.copy(name = trimmedName) else tournament
                    })
                },
                persist = { tournamentDao.updateName(tournamentId, trimmedName) }
            )
            Result.success(Unit)
        }

    override fun deleteTournament(tournamentId: String): Result<Unit> = synchronized(stateLock) {
        if (mutableState.value.tournaments.none { it.id == tournamentId }) {
            return Result.failure(TournamentFailure(TournamentError.TOURNAMENT_NOT_FOUND))
        }

        applyMutation(
            transform = { data ->
                data.copy(
                    tournaments = data.tournaments.filterNot { it.id == tournamentId },
                    teams = data.teams.filterNot { it.tournamentId == tournamentId },
                    matches = data.matches.filterNot { it.tournamentId == tournamentId }
                )
            },
            persist = { tournamentDao.deleteById(tournamentId) }
        )
        Result.success(Unit)
    }

    override fun addTeam(tournamentId: String, name: String): Result<String> =
        synchronized(stateLock) {
            val trimmedName = name.trim()
            if (trimmedName.isBlank() || trimmedName.length > MAX_TEAM_NAME_LENGTH) {
                return Result.failure(TournamentFailure(TournamentError.INVALID_TEAM_NAME))
            }

            val current = mutableState.value
            if (current.tournaments.none { it.id == tournamentId }) {
                return Result.failure(TournamentFailure(TournamentError.TOURNAMENT_NOT_FOUND))
            }
            if (current.teams.any {
                    it.tournamentId == tournamentId && it.name.equals(trimmedName, ignoreCase = true)
                }
            ) {
                return Result.failure(TournamentFailure(TournamentError.DUPLICATE_TEAM))
            }

            val team = Team(UUID.randomUUID().toString(), tournamentId, trimmedName)
            applyMutation(
                transform = { data -> data.copy(teams = data.teams + team) },
                persist = { teamDao.insert(team.toEntity()) }
            )
            Result.success(team.id)
        }

    override fun createMatch(
        tournamentId: String,
        homeTeamId: String,
        awayTeamId: String
    ): Result<String> = synchronized(stateLock) {
        val current = mutableState.value
        if (current.tournaments.none { it.id == tournamentId }) {
            return Result.failure(TournamentFailure(TournamentError.TOURNAMENT_NOT_FOUND))
        }
        if (homeTeamId == awayTeamId) {
            return Result.failure(TournamentFailure(TournamentError.SAME_TEAM))
        }
        val homeTeam = current.teams.find { it.id == homeTeamId }
        val awayTeam = current.teams.find { it.id == awayTeamId }
        if (homeTeam == null || awayTeam == null ||
            homeTeam.tournamentId != tournamentId || awayTeam.tournamentId != tournamentId
        ) {
            return Result.failure(TournamentFailure(TournamentError.WRONG_TOURNAMENT))
        }
        val duplicate = current.matches.any {
            it.tournamentId == tournamentId &&
                ((it.homeTeamId == homeTeamId && it.awayTeamId == awayTeamId) ||
                    (it.homeTeamId == awayTeamId && it.awayTeamId == homeTeamId))
        }
        if (duplicate) {
            return Result.failure(TournamentFailure(TournamentError.DUPLICATE_MATCH))
        }

        val match = Match(UUID.randomUUID().toString(), tournamentId, homeTeamId, awayTeamId)
        applyMutation(
            transform = { data -> data.copy(matches = data.matches + match) },
            persist = { matchDao.insert(match.toEntity()) }
        )
        Result.success(match.id)
    }

    override fun saveScore(matchId: String, homeScore: Int, awayScore: Int): Result<Unit> =
        synchronized(stateLock) {
            if (homeScore !in MIN_SCORE..MAX_SCORE || awayScore !in MIN_SCORE..MAX_SCORE) {
                return Result.failure(TournamentFailure(TournamentError.INVALID_SCORE))
            }
            if (mutableState.value.matches.none { it.id == matchId }) {
                return Result.failure(TournamentFailure(TournamentError.MATCH_NOT_FOUND))
            }

            applyMutation(
                transform = { data ->
                    data.copy(matches = data.matches.map { match ->
                        if (match.id == matchId) {
                            match.copy(homeScore = homeScore, awayScore = awayScore)
                        } else {
                            match
                        }
                    })
                },
                persist = { matchDao.updateScore(matchId, homeScore, awayScore) }
            )
            Result.success(Unit)
        }

    override fun deleteMatch(matchId: String): Result<Unit> = synchronized(stateLock) {
        if (mutableState.value.matches.none { it.id == matchId }) {
            return Result.failure(TournamentFailure(TournamentError.MATCH_NOT_FOUND))
        }

        applyMutation(
            transform = { data ->
                data.copy(matches = data.matches.filterNot { it.id == matchId })
            },
            persist = { matchDao.deleteById(matchId) }
        )
        Result.success(Unit)
    }

    private companion object {
        const val MAX_TOURNAMENT_NAME_LENGTH = 60
        const val MAX_TEAM_NAME_LENGTH = 40
        const val MIN_SCORE = 0
        const val MAX_SCORE = 99
    }
}
