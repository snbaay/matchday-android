package com.example.matchday.domain.repository

import com.example.matchday.domain.model.StandingsExportSnapshot

interface StandingsExportRepository {
    suspend fun write(destinationUri: String, snapshot: StandingsExportSnapshot): Result<Unit>
}
