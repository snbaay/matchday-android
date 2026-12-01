package com.example.matchday.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class StandingsExportSnapshotTest {
    @Test
    fun copiesRowsInTheDisplayedOrder() {
        val first = StandingRow("2", "Barcelona", 1, 1, 0, 0, 2, 0, 3)
        val second = StandingRow("1", "Arsenal", 1, 0, 0, 1, 0, 2, 0)
        val displayedRows = mutableListOf(first, second)

        val snapshot = StandingsExportSnapshot(displayedRows)
        displayedRows.reverse()
        displayedRows.removeAt(0)

        assertEquals(listOf(first, second), snapshot.rows)
    }
}
