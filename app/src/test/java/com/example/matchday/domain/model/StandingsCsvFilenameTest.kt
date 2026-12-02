package com.example.matchday.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StandingsCsvFilenameTest {
    @Test
    fun suggestsNameFromTheTournament() {
        assertEquals("SDU_Cup_standings.csv", standingsCsvFilename("SDU Cup"))
        assertEquals("Алматы-Cup_standings.csv", standingsCsvFilename("  Алматы-Cup  "))
    }

    @Test
    fun replacesUnsafeCharactersAndFallsBackWhenThereIsNoName() {
        assertEquals("SDU_Cup_2026_standings.csv", standingsCsvFilename("../ SDU \\ Cup: 2026?"))
        assertEquals("standings.csv", standingsCsvFilename("  ./\\:\u0000 "))
    }

    @Test
    fun longUnicodeNamesFitCommonFilesystemLimits() {
        val filename = standingsCsvFilename("字".repeat(100))
        assertTrue(filename.toByteArray(Charsets.UTF_8).size <= 255)
        assertTrue(filename.endsWith("_standings.csv"))
    }
}
