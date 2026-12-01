package com.example.matchday.data.export

private const val HEADER = "Position,Team"
private const val LINE_END = "\r\n"

fun writeStandingsCsvHeader(output: Appendable) {
    output.append(HEADER).append(LINE_END)
}
