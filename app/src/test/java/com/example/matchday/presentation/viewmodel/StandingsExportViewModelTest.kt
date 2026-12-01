package com.example.matchday.presentation.viewmodel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StandingsExportViewModelTest {
    @Test
    fun requestOpensConfirmationAndDismissReturnsToIdle() {
        val viewModel = StandingsExportViewModel()
        assertEquals(StandingsExportUiState.Idle, viewModel.uiState.value)

        viewModel.requestExport()
        assertEquals(StandingsExportUiState.Confirming, viewModel.uiState.value)

        viewModel.dismissConfirmation()
        assertEquals(StandingsExportUiState.Idle, viewModel.uiState.value)
        assertFalse(viewModel.confirmExport())
    }

    @Test
    fun confirmationIsAcceptedOncePerRequest() {
        val viewModel = StandingsExportViewModel()
        assertFalse(viewModel.confirmExport())

        viewModel.requestExport()
        assertTrue(viewModel.confirmExport())
        assertFalse(viewModel.confirmExport())
        assertEquals(StandingsExportUiState.Confirmed, viewModel.uiState.value)

        viewModel.requestExport()
        assertTrue(viewModel.confirmExport())
    }

    @Test
    fun confirmingOneTournamentDoesNotChangeTheOtherTournamentState() {
        val firstTournament = StandingsExportViewModel()
        val secondTournament = StandingsExportViewModel()

        firstTournament.requestExport()
        assertEquals(StandingsExportUiState.Idle, secondTournament.uiState.value)

        secondTournament.requestExport()
        assertTrue(firstTournament.confirmExport())
        assertEquals(StandingsExportUiState.Confirming, secondTournament.uiState.value)

        secondTournament.dismissConfirmation()
        assertEquals(StandingsExportUiState.Confirmed, firstTournament.uiState.value)
    }
}
