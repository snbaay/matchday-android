package com.example.matchday.domain.usecase

import com.example.matchday.domain.model.StandingsExportSnapshot
import com.example.matchday.domain.repository.StandingsExportRepository

class ExportStandingsCsvUseCase(private val repository: StandingsExportRepository) {
    suspend operator fun invoke(destinationUri: String, snapshot: StandingsExportSnapshot): Result<Unit> =
        repository.write(destinationUri, snapshot)
}
