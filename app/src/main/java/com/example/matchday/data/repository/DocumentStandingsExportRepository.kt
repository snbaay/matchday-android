package com.example.matchday.data.repository

import android.content.ContentResolver
import android.net.Uri
import com.example.matchday.data.export.writeStandingsCsv
import com.example.matchday.domain.model.StandingsExportSnapshot
import com.example.matchday.domain.repository.StandingsExportRepository
import java.io.FileNotFoundException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class DocumentStandingsExportRepository(
    private val contentResolver: ContentResolver
) : StandingsExportRepository {
    override suspend fun write(destinationUri: String, snapshot: StandingsExportSnapshot) =
        withContext(Dispatchers.IO) {
            val uri = Uri.parse(destinationUri)
            require(uri.scheme == ContentResolver.SCHEME_CONTENT && !uri.authority.isNullOrBlank())

            val stream = contentResolver.openOutputStream(uri, "wt")
                ?: throw FileNotFoundException("Document provider did not open an output stream")
            stream.bufferedWriter(Charsets.UTF_8).use { writer ->
                // The BOM lets Excel detect UTF-8 when opening the file directly.
                writer.append('\uFEFF')
                writeStandingsCsv(snapshot, writer)
            }
        }
}
