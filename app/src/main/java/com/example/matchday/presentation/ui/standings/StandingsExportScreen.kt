package com.example.matchday.presentation.ui.standings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.matchday.R
import com.example.matchday.domain.model.StandingRow
import com.example.matchday.domain.model.standingsCsvFilename
import com.example.matchday.presentation.viewmodel.StandingsExportMessage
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
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    LaunchedEffect(export, context) {
        export.messages.collect { message ->
            val text = when (message) {
                StandingsExportMessage.Saved -> context.getString(R.string.standings_export_success)
            }
            snackbarHostState.showSnackbar(text)
        }
    }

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
        snackbarHostState = snackbarHostState,
        onExportRequest = export::requestExport,
        onExportDismiss = export::dismissConfirmation,
        onExportConfirm = {
            if (export.confirmExport(rows)) {
                createDocument.launch(standingsCsvFilename(tournamentName))
            }
        }
    )
}
