package com.example.matchday.data.export

import org.junit.Assert.assertEquals
import org.junit.Test

class StandingsCsvTest {
    @Test
    fun writesHeaderWithPositionBeforeTeamName() {
        assertEquals("Position,Team\r\n", buildString { writeStandingsCsvHeader(this) })
    }
}
