package com.example.matchday.data.repository

import android.content.ContentResolver
import android.net.Uri
import com.example.matchday.data.export.writeStandingsCsv
import com.example.matchday.domain.model.StandingsExportError
import com.example.matchday.domain.model.StandingsExportFailure
import com.example.matchday.domain.model.StandingsExportSnapshot
import com.example.matchday.domain.repository.StandingsExportRepository
import java.io.FileNotFoundException
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class DocumentStandingsExportRepository(
    private val contentResolver: ContentResolver
) : StandingsExportRepository {
    override suspend fun write(destinationUri: String, snapshot: StandingsExportSnapshot): Result<Unit> =
        withContext(Dispatchers.IO) {
            val uri = Uri.parse(destinationUri)
            if (uri.scheme != ContentResolver.SCHEME_CONTENT || uri.authority.isNullOrBlank()) {
                return@withContext failure(StandingsExportError.INVALID_DESTINATION)
            }

            try {
                val stream = contentResolver.openOutputStream(uri, "wt")
                    ?: return@withContext failure(StandingsExportError.DESTINATION_UNAVAILABLE)
                stream.bufferedWriter(Charsets.UTF_8).use { writer ->
                    // The BOM lets Excel detect UTF-8 when opening the file directly.
                    writer.append('\uFEFF')
                    writeStandingsCsv(snapshot, writer)
                }
                Result.success(Unit)
            } catch (error: FileNotFoundException) {
                failure(StandingsExportError.DESTINATION_UNAVAILABLE, error)
            } catch (error: SecurityException) {
                failure(StandingsExportError.ACCESS_DENIED, error)
            } catch (error: IllegalArgumentException) {
                failure(StandingsExportError.INVALID_DESTINATION, error)
            } catch (error: IOException) {
                failure(StandingsExportError.WRITE_FAILED, error)
            }
        }

    private fun failure(reason: StandingsExportError, cause: Exception? = null): Result<Unit> =
        Result.failure(StandingsExportFailure(reason, cause))
}
