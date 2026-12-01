package com.example.matchday.presentation.viewmodel

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class StandingsExportUiState {
    Idle,
    Confirming,
    Confirmed
}

class StandingsExportViewModel : ViewModel() {
    private val mutableUiState = MutableStateFlow(StandingsExportUiState.Idle)
    val uiState: StateFlow<StandingsExportUiState> = mutableUiState.asStateFlow()

    fun requestExport() {
        mutableUiState.value = StandingsExportUiState.Confirming
    }

    fun dismissConfirmation() {
        mutableUiState.compareAndSet(StandingsExportUiState.Confirming, StandingsExportUiState.Idle)
    }

    fun confirmExport(): Boolean = mutableUiState.compareAndSet(
        StandingsExportUiState.Confirming,
        StandingsExportUiState.Confirmed
    )
}
