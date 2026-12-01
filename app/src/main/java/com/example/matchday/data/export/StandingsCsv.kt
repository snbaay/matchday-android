package com.example.matchday.data.export

import com.example.matchday.domain.model.StandingsExportSnapshot

private const val HEADER = "Position,Team"
private const val LINE_END = "\r\n"

fun writeStandingsCsv(snapshot: StandingsExportSnapshot, output: Appendable) {
    output.append(HEADER).append(LINE_END)
    snapshot.rows.forEachIndexed { index, row ->
        output.append("${index + 1},${row.teamName}").append(LINE_END)
    }
}
