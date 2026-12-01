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
        assertEquals(StandingsExportUiState.SelectingDocument, viewModel.uiState.value)

        viewModel.requestExport()
        assertFalse(viewModel.confirmExport())
        assertEquals(StandingsExportUiState.SelectingDocument, viewModel.uiState.value)

        viewModel.onDocumentPickerResult(null)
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
        assertEquals(StandingsExportUiState.SelectingDocument, firstTournament.uiState.value)
    }

    @Test
    fun storesSelectedUriOnlyWhileAwaitingThePickerResult() {
        val viewModel = StandingsExportViewModel()
        val uri = "content://documents/selected.csv"

        viewModel.onDocumentPickerResult(uri)
        assertEquals(StandingsExportUiState.Idle, viewModel.uiState.value)

        viewModel.requestExport()
        assertTrue(viewModel.confirmExport())
        viewModel.onDocumentPickerResult(uri)
        assertEquals(StandingsExportUiState.DocumentSelected(uri), viewModel.uiState.value)

        viewModel.requestExport()
        assertEquals(StandingsExportUiState.Confirming, viewModel.uiState.value)
    }

    @Test
    fun filePickerCancellationReturnsToIdle() {
        val viewModel = StandingsExportViewModel()
        viewModel.requestExport()
        assertTrue(viewModel.confirmExport())

        viewModel.onDocumentPickerResult(null)

        assertEquals(StandingsExportUiState.Idle, viewModel.uiState.value)
    }
}
