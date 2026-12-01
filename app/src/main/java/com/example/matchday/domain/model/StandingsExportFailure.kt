package com.example.matchday.domain.model

enum class StandingsExportError {
    INVALID_DESTINATION,
    DESTINATION_UNAVAILABLE,
    ACCESS_DENIED,
    WRITE_FAILED
}

class StandingsExportFailure(
    val reason: StandingsExportError,
    cause: Exception? = null
) : Exception(reason.name, cause)
