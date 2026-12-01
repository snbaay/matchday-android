package com.example.matchday.data.export

import com.example.matchday.domain.model.StandingsExportSnapshot

private const val HEADER =
    "Position,Team,Played,Won,Drawn,Lost,GoalsFor,GoalsAgainst,GoalDifference,Points"
private const val LINE_END = "\r\n"

fun writeStandingsCsv(snapshot: StandingsExportSnapshot, output: Appendable) {
    output.append(HEADER).append(LINE_END)
    snapshot.rows.forEachIndexed { index, row ->
        val fields = listOf(
            index + 1,
            row.teamName,
            row.played,
            row.won,
            row.drawn,
            row.lost,
            row.goalsFor,
            row.goalsAgainst,
            row.goalDifference,
            row.points
        )
        output.append(fields.joinToString(",")).append(LINE_END)
    }
}
