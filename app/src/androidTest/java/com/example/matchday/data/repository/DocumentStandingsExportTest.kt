package com.example.matchday.data.repository

import android.content.ContentValues
import android.os.Environment
import android.provider.MediaStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.example.matchday.domain.model.StandingRow
import com.example.matchday.domain.model.StandingsExportError
import com.example.matchday.domain.model.StandingsExportFailure
import com.example.matchday.domain.model.StandingsExportSnapshot
import com.example.matchday.domain.usecase.ExportStandingsCsvUseCase
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext

private const val HEADER =
    "Position,Team,Played,Won,Drawn,Lost,GoalsFor,GoalsAgainst,GoalDifference,Points"

@RunWith(AndroidJUnit4::class)
class DocumentStandingsExportTest {
    @Test
    @SdkSuppress(minSdkVersion = 29)
    fun writesUtf8ToAContentUriAndTruncatesWhenRewritingIt() = runBlocking {
        val resolver = InstrumentationRegistry.getInstrumentation().targetContext.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "matchday-test-" + UUID.randomUUID() + ".csv")
            put(MediaStore.MediaColumns.MIME_TYPE, "text/csv")
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = checkNotNull(resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values))
        val export = GlobalContext.get().get<ExportStandingsCsvUseCase>()

        try {
            val row = StandingRow("one", "ФК \"Қайрат\", Алматы", 1, 1, 0, 0, 2, 1, 3)
            runBlocking(Dispatchers.Main) {
                export(uri.toString(), StandingsExportSnapshot(listOf(row))).getOrThrow()
            }
            val contents = resolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
            assertEquals(
                "\uFEFF" + HEADER + "\r\n1,\"ФК \"\"Қайрат\"\", Алматы\",1,1,0,0,2,1,1,3\r\n",
                contents
            )

            export(uri.toString(), StandingsExportSnapshot(emptyList())).getOrThrow()
            val rewritten = resolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
            assertEquals("\uFEFF" + HEADER + "\r\n", rewritten)
        } finally {
            resolver.delete(uri, null, null)
        }
    }

    @Test
    fun reportsInvalidAndUnavailableDestinations() = runBlocking {
        val export = GlobalContext.get().get<ExportStandingsCsvUseCase>()
        val snapshot = StandingsExportSnapshot(emptyList())

        val invalid = export("file:///tmp/matchday.csv", snapshot).exceptionOrNull() as StandingsExportFailure
        assertEquals(StandingsExportError.INVALID_DESTINATION, invalid.reason)

        val unavailable = export(
            "content://com.example.matchday.missing-provider/standings.csv",
            snapshot
        ).exceptionOrNull() as StandingsExportFailure
        assertEquals(StandingsExportError.DESTINATION_UNAVAILABLE, unavailable.reason)
    }
}
