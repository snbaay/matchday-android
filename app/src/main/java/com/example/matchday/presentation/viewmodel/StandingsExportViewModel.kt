package com.example.matchday.presentation.viewmodel

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

sealed interface StandingsExportUiState {
    data object Idle : StandingsExportUiState
    data object Confirming : StandingsExportUiState
    data object SelectingDocument : StandingsExportUiState
    data class DocumentSelected(val uri: String) : StandingsExportUiState
}

class StandingsExportViewModel : ViewModel() {
    private val mutableUiState = MutableStateFlow<StandingsExportUiState>(StandingsExportUiState.Idle)
    val uiState: StateFlow<StandingsExportUiState> = mutableUiState.asStateFlow()

    fun requestExport() {
        mutableUiState.update { state ->
            if (state == StandingsExportUiState.SelectingDocument) state
            else StandingsExportUiState.Confirming
        }
    }

    fun dismissConfirmation() {
        mutableUiState.compareAndSet(StandingsExportUiState.Confirming, StandingsExportUiState.Idle)
    }

    fun confirmExport(): Boolean = mutableUiState.compareAndSet(
        StandingsExportUiState.Confirming,
        StandingsExportUiState.SelectingDocument
    )

    fun onDocumentPickerResult(uri: String?) {
        val nextState = if (uri == null) StandingsExportUiState.Idle
        else StandingsExportUiState.DocumentSelected(uri)
        mutableUiState.compareAndSet(StandingsExportUiState.SelectingDocument, nextState)
    }
}
