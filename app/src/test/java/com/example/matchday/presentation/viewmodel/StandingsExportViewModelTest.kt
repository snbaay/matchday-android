package com.example.matchday.presentation.viewmodel

import com.example.matchday.domain.model.StandingRow
import com.example.matchday.domain.model.StandingsExportSnapshot
import com.example.matchday.domain.repository.StandingsExportRepository
import com.example.matchday.domain.usecase.ExportStandingsCsvUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StandingsExportViewModelTest {
    private val writes = mutableListOf<Pair<String, List<StandingRow>>>()

    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun requestOpensConfirmationAndDismissReturnsToIdle() {
        val viewModel = viewModel()
        assertEquals(StandingsExportUiState.Idle, viewModel.uiState.value)

        viewModel.requestExport()
        assertEquals(StandingsExportUiState.Confirming, viewModel.uiState.value)
        viewModel.dismissConfirmation()

        assertEquals(StandingsExportUiState.Idle, viewModel.uiState.value)
        assertFalse(viewModel.confirmExport(emptyList()))
    }

    @Test
    fun exportsTheConfirmedSnapshotToTheSelectedUriOnce() = runTest {
        val writeResult = CompletableDeferred<Result<Unit>>()
        val viewModel = viewModel { writeResult.await() }
        val leader = StandingRow("1", "A", 1, 1, 0, 0, 2, 0, 3)
        val runnerUp = StandingRow("2", "B", 1, 0, 0, 1, 0, 2, 0)
        val visibleRows = mutableListOf(leader, runnerUp)
        val uri = "content://documents/selected.csv"

        viewModel.onDocumentPickerResult(uri)
        viewModel.requestExport()
        assertTrue(viewModel.confirmExport(visibleRows))
        assertFalse(viewModel.confirmExport(visibleRows))
        visibleRows.clear()
        runCurrent()
        assertTrue(writes.isEmpty())

        viewModel.onDocumentPickerResult(uri)
        runCurrent()
        assertEquals(listOf(uri to listOf(leader, runnerUp)), writes)

        viewModel.onDocumentPickerResult(uri)
        viewModel.requestExport()
        assertFalse(viewModel.confirmExport(visibleRows))
        assertEquals(StandingsExportUiState.Exporting, viewModel.uiState.value)
        writeResult.complete(Result.success(Unit))
        runCurrent()

        assertEquals(listOf(uri to listOf(leader, runnerUp)), writes)
        assertEquals(StandingsExportUiState.Idle, viewModel.uiState.value)
    }

    @Test
    fun cancellingPickerDiscardsOnlyTheCurrentTournamentSnapshot() = runTest {
        val first = viewModel()
        val second = viewModel()
        first.requestExport()
        assertEquals(StandingsExportUiState.Idle, second.uiState.value)
        second.requestExport()
        assertTrue(first.confirmExport(emptyList()))
        assertTrue(second.confirmExport(emptyList()))

        first.onDocumentPickerResult(null)
        runCurrent()

        assertEquals(StandingsExportUiState.Idle, first.uiState.value)
        assertTrue(second.uiState.value is StandingsExportUiState.SelectingDocument)
        assertTrue(writes.isEmpty())
    }

    @Test
    fun cancelledWriteReleasesThePendingExport() = runTest {
        val viewModel = viewModel { throw CancellationException("Export cancelled") }
        viewModel.requestExport()
        assertTrue(viewModel.confirmExport(emptyList()))
        viewModel.onDocumentPickerResult("content://documents/selected.csv")
        runCurrent()

        assertEquals(StandingsExportUiState.Idle, viewModel.uiState.value)
        viewModel.requestExport()
        assertEquals(StandingsExportUiState.Confirming, viewModel.uiState.value)
    }

    private fun viewModel(writeResult: suspend () -> Result<Unit> = { Result.success(Unit) }): StandingsExportViewModel {
        val repository = object : StandingsExportRepository {
            override suspend fun write(destinationUri: String, snapshot: StandingsExportSnapshot): Result<Unit> {
                writes += destinationUri to snapshot.rows
                return writeResult()
            }
        }
        return StandingsExportViewModel(ExportStandingsCsvUseCase(repository))
    }
}
