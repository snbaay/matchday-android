package com.example.matchday.data.export

import com.example.matchday.domain.model.StandingRow
import com.example.matchday.domain.model.StandingsExportSnapshot
import org.junit.Assert.assertEquals
import org.junit.Test

class StandingsCsvTest {
    @Test
    fun writesOnlyTheHeaderWhenStandingsAreEmpty() {
        assertEquals("Position,Team\r\n", csvFor(emptyList()))
    }

    @Test
    fun writesPositionsInTheDisplayedOrder() {
        val rows = listOf(
            StandingRow("z", "Barcelona", 2, 2, 0, 0, 5, 1, 6),
            StandingRow("a", "Arsenal", 2, 0, 1, 1, 1, 3, 1)
        )

        assertEquals("Position,Team\r\n1,Barcelona\r\n2,Arsenal\r\n", csvFor(rows))
    }

    private fun csvFor(rows: List<StandingRow>): String =
        buildString { writeStandingsCsv(StandingsExportSnapshot(rows), this) }
}
