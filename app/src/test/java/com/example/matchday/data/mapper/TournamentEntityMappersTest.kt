package com.example.matchday.data.mapper

import com.example.matchday.domain.model.Match
import com.example.matchday.domain.model.Team
import com.example.matchday.domain.model.Tournament
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TournamentEntityMappersTest {
    @Test
    fun tournamentRoundTripPreservesFields() {
        val tournament = Tournament(id = "t1", name = "Spring Cup")

        assertEquals(tournament, tournament.toEntity().toDomain())
    }

    @Test
    fun teamRoundTripPreservesTournamentRelation() {
        val team = Team(id = "team1", tournamentId = "t1", name = "Kairat")

        assertEquals(team, team.toEntity().toDomain())
    }

    @Test
    fun unfinishedMatchPreservesNullScores() {
        val match = Match(
            id = "m1",
            tournamentId = "t1",
            homeTeamId = "team1",
            awayTeamId = "team2"
        )

        val mapped = match.toEntity().toDomain()
        assertEquals(match, mapped)
        assertNull(mapped.homeScore)
        assertNull(mapped.awayScore)
    }

    @Test
    fun finishedMatchPreservesScores() {
        val match = Match(
            id = "m2",
            tournamentId = "t1",
            homeTeamId = "team1",
            awayTeamId = "team2",
            homeScore = 3,
            awayScore = 1
        )

        assertEquals(match, match.toEntity().toDomain())
    }
}
