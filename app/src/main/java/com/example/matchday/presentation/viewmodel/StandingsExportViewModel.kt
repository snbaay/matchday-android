package com.example.matchday.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.matchday.domain.model.StandingRow
import com.example.matchday.domain.model.StandingsExportSnapshot
import com.example.matchday.domain.usecase.ExportStandingsCsvUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface StandingsExportUiState {
    data object Idle : StandingsExportUiState
    data object Confirming : StandingsExportUiState
    data class SelectingDocument(val snapshot: StandingsExportSnapshot) : StandingsExportUiState
    data object Exporting : StandingsExportUiState
}

class StandingsExportViewModel(
    private val exportStandingsCsv: ExportStandingsCsvUseCase
) : ViewModel() {
    private val mutableUiState = MutableStateFlow<StandingsExportUiState>(StandingsExportUiState.Idle)
    val uiState: StateFlow<StandingsExportUiState> = mutableUiState.asStateFlow()

    fun requestExport() {
        mutableUiState.update { state ->
            when (state) {
                is StandingsExportUiState.SelectingDocument, StandingsExportUiState.Exporting -> state
                else -> StandingsExportUiState.Confirming
            }
        }
    }

    fun dismissConfirmation() {
        mutableUiState.compareAndSet(StandingsExportUiState.Confirming, StandingsExportUiState.Idle)
    }

    fun confirmExport(rows: List<StandingRow>): Boolean = mutableUiState.compareAndSet(
        StandingsExportUiState.Confirming,
        StandingsExportUiState.SelectingDocument(StandingsExportSnapshot(rows))
    )

    fun onDocumentPickerResult(uri: String?) {
        val selection = mutableUiState.value as? StandingsExportUiState.SelectingDocument ?: return
        if (uri == null) {
            mutableUiState.compareAndSet(selection, StandingsExportUiState.Idle)
            return
        }
        if (!mutableUiState.compareAndSet(selection, StandingsExportUiState.Exporting)) return

        viewModelScope.launch {
            try {
                exportStandingsCsv(uri, selection.snapshot)
            } finally {
                mutableUiState.value = StandingsExportUiState.Idle
            }
        }
    }
}
