package com.example.matchday.domain.model

private const val MAX_FILENAME_STEM_LENGTH = 75

fun standingsCsvFilename(tournamentName: String): String {
    val stem = buildString {
        val characters = tournamentName.codePoints().iterator()
        while (characters.hasNext() && length < MAX_FILENAME_STEM_LENGTH) {
            val codePoint = characters.nextInt()
            if (Character.isLetterOrDigit(codePoint) || codePoint == '-'.code) {
                appendCodePoint(codePoint)
            } else if (isNotEmpty() && last() != '_') {
                append('_')
            }
        }
    }.trim('_', '-')

    return if (stem.isEmpty()) "standings.csv" else stem + "_standings.csv"
}
