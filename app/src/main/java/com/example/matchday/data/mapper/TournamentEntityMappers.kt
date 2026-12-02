package com.example.matchday.data.mapper

import com.example.matchday.data.local.MatchEntity
import com.example.matchday.data.local.TeamEntity
import com.example.matchday.data.local.TournamentEntity
import com.example.matchday.domain.model.Match
import com.example.matchday.domain.model.Team
import com.example.matchday.domain.model.Tournament

fun TournamentEntity.toDomain(): Tournament = Tournament(
    id = id,
    name = name
)

fun Tournament.toEntity(): TournamentEntity = TournamentEntity(
    id = id,
    name = name
)

fun TeamEntity.toDomain(): Team = Team(
    id = id,
    tournamentId = tournamentId,
    name = name
)

fun Team.toEntity(): TeamEntity = TeamEntity(
    id = id,
    tournamentId = tournamentId,
    name = name
)

fun MatchEntity.toDomain(): Match = Match(
    id = id,
    tournamentId = tournamentId,
    homeTeamId = homeTeamId,
    awayTeamId = awayTeamId,
    homeScore = homeScore,
    awayScore = awayScore
)

fun Match.toEntity(): MatchEntity = MatchEntity(
    id = id,
    tournamentId = tournamentId,
    homeTeamId = homeTeamId,
    awayTeamId = awayTeamId,
    homeScore = homeScore,
    awayScore = awayScore
)
