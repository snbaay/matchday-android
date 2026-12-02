package com.example.matchday.presentation.ui.standings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.matchday.domain.model.StandingRow
import com.example.matchday.domain.model.standingsCsvFilename
import com.example.matchday.presentation.viewmodel.StandingsExportUiState
import com.example.matchday.presentation.viewmodel.StandingsExportViewModel

@Composable
fun StandingsExportScreen(
    tournamentName: String,
    rows: List<StandingRow>,
    onBack: () -> Unit,
    export: StandingsExportViewModel
) {
    val exportState by export.uiState.collectAsStateWithLifecycle()
    val createDocument = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        export.onDocumentPickerResult(uri?.toString())
    }

    StandingsScreen(
        tournamentName = tournamentName,
        rows = rows,
        onBack = onBack,
        showExportConfirmation = exportState == StandingsExportUiState.Confirming,
        isExporting = exportState == StandingsExportUiState.Exporting,
        onExportRequest = export::requestExport,
        onExportDismiss = export::dismissConfirmation,
        onExportConfirm = {
            if (export.confirmExport(rows)) {
                createDocument.launch(standingsCsvFilename(tournamentName))
            }
        }
    )
}
