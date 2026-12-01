package com.example.matchday.data.export

import com.example.matchday.domain.model.StandingRow
import com.example.matchday.domain.model.StandingsExportSnapshot
import org.junit.Assert.assertEquals
import org.junit.Test

private const val HEADER =
    "Position,Team,Played,Won,Drawn,Lost,GoalsFor,GoalsAgainst,GoalDifference,Points"

class StandingsCsvTest {
    @Test
    fun writesOnlyTheHeaderWhenStandingsAreEmpty() {
        assertEquals(HEADER + "\r\n", csvFor(emptyList()))
    }

    @Test
    fun writesPositionsInTheDisplayedOrder() {
        val rows = listOf(
            StandingRow("z", "Barcelona", 2, 2, 0, 0, 5, 1, 6),
            StandingRow("a", "Arsenal", 2, 0, 1, 1, 1, 3, 1)
        )

        assertEquals(
            HEADER + "\r\n1,Barcelona,2,2,0,0,5,1,4,6\r\n2,Arsenal,2,0,1,1,1,3,-2,1\r\n",
            csvFor(rows)
        )
    }

    @Test
    fun preservesUnicodeAndEscapesSpecialCharactersInTeamNames() {
        val names = listOf(
            "Қайрат" to "Қайрат",
            "Алматы, ФК" to "\"Алматы, ФК\"",
            "ФК \"Қайрат\"" to "\"ФК \"\"Қайрат\"\"\"",
            "Astana\rNorth" to "\"Astana\rNorth\"",
            "Astana\nYouth" to "\"Astana\nYouth\"",
            "Astana\r\nWomen" to "\"Astana\r\nWomen\""
        )

        for ((name, escaped) in names) {
            val row = StandingRow("1", name, 0, 0, 0, 0, 0, 0, 0)
            assertEquals(HEADER + "\r\n1," + escaped + ",0,0,0,0,0,0,0,0\r\n", csvFor(listOf(row)))
        }
    }

    private fun csvFor(rows: List<StandingRow>): String =
        buildString { writeStandingsCsv(StandingsExportSnapshot(rows), this) }
}
