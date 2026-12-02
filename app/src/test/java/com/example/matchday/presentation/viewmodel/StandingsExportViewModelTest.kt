package com.example.matchday.presentation.viewmodel

import com.example.matchday.domain.model.StandingRow
import com.example.matchday.domain.model.StandingsExportError
import com.example.matchday.domain.model.StandingsExportFailure
import com.example.matchday.domain.model.StandingsExportSnapshot
import com.example.matchday.domain.repository.StandingsExportRepository
import com.example.matchday.domain.usecase.ExportStandingsCsvUseCase
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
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
    private val zeroStatRows = listOf(StandingRow("1", "Arsenal", 0, 0, 0, 0, 0, 0, 0))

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
        assertFalse(viewModel.confirmExport(zeroStatRows))
    }

    @Test
    fun emptyStandingsCannotBeConfirmedOrWritten() = runTest {
        val viewModel = viewModel()
        val messages = mutableListOf<StandingsExportMessage>()
        backgroundScope.launch { viewModel.messages.toList(messages) }
        viewModel.requestExport()

        assertFalse(viewModel.confirmExport(emptyList()))
        viewModel.onDocumentPickerResult("content://documents/empty.csv")
        runCurrent()

        assertEquals(StandingsExportUiState.Idle, viewModel.uiState.value)
        assertTrue(writes.isEmpty())
        assertTrue(messages.isEmpty())
    }

    @Test
    fun exportsTheConfirmedSnapshotToTheSelectedUriOnce() = runTest {
        val writeResult = CompletableDeferred<Result<Unit>>()
        val viewModel = viewModel { writeResult.await() }
        val messages = mutableListOf<StandingsExportMessage>()
        val collector = backgroundScope.launch { viewModel.messages.toList(messages) }
        val leader = StandingRow("1", "A", 1, 1, 0, 0, 2, 0, 3)
        val runnerUp = StandingRow("2", "B", 1, 0, 0, 1, 0, 2, 0)
        val visibleRows = mutableListOf(leader, runnerUp)
        val uri = "content://documents/selected.csv"

        viewModel.onDocumentPickerResult(uri)
        viewModel.requestExport()
        assertTrue(viewModel.confirmExport(visibleRows))
        assertFalse(viewModel.confirmExport(listOf(leader, runnerUp)))
        visibleRows.clear()
        runCurrent()
        assertTrue(writes.isEmpty())

        viewModel.onDocumentPickerResult(uri)
        runCurrent()
        assertEquals(listOf(uri to listOf(leader, runnerUp)), writes)

        viewModel.onDocumentPickerResult(uri)
        viewModel.requestExport()
        assertFalse(viewModel.confirmExport(listOf(leader, runnerUp)))
        assertEquals(StandingsExportUiState.Exporting, viewModel.uiState.value)
        assertTrue(messages.isEmpty())
        writeResult.complete(Result.success(Unit))
        runCurrent()

        assertEquals(listOf(uri to listOf(leader, runnerUp)), writes)
        assertEquals(StandingsExportUiState.Idle, viewModel.uiState.value)
        assertEquals(listOf(StandingsExportMessage.Saved), messages)

        collector.cancel()
        backgroundScope.launch { viewModel.messages.toList(messages) }
        runCurrent()
        assertEquals(listOf(StandingsExportMessage.Saved), messages)
    }

    @Test
    fun cancellingPickerDiscardsOnlyTheCurrentTournamentSnapshot() = runTest {
        val first = viewModel()
        val second = viewModel()
        val messages = mutableListOf<StandingsExportMessage>()
        backgroundScope.launch { first.messages.toList(messages) }
        first.requestExport()
        assertEquals(StandingsExportUiState.Idle, second.uiState.value)
        second.requestExport()
        assertTrue(first.confirmExport(zeroStatRows))
        assertTrue(second.confirmExport(zeroStatRows))

        first.onDocumentPickerResult(null)
        runCurrent()

        assertEquals(StandingsExportUiState.Idle, first.uiState.value)
        assertTrue(second.uiState.value is StandingsExportUiState.SelectingDocument)
        assertTrue(writes.isEmpty())
        assertTrue(messages.isEmpty())
        first.requestExport()
        assertTrue(first.confirmExport(zeroStatRows))
    }

    @Test
    fun cancelledWriteReleasesThePendingExport() = runTest {
        val viewModel = viewModel { throw CancellationException("Export cancelled") }
        val messages = mutableListOf<StandingsExportMessage>()
        backgroundScope.launch { viewModel.messages.toList(messages) }
        viewModel.requestExport()
        assertTrue(viewModel.confirmExport(zeroStatRows))
        viewModel.onDocumentPickerResult("content://documents/selected.csv")
        runCurrent()

        assertEquals(StandingsExportUiState.Idle, viewModel.uiState.value)
        assertTrue(messages.isEmpty())
        viewModel.requestExport()
        assertEquals(StandingsExportUiState.Confirming, viewModel.uiState.value)
    }

    @Test
    fun failedWriteEmitsItsReasonAndAllowsAnotherExport() = runTest {
        val reason = StandingsExportError.WRITE_FAILED
        var result: Result<Unit> = Result.failure(StandingsExportFailure(reason))
        val viewModel = viewModel { result }
        val messages = mutableListOf<StandingsExportMessage>()
        backgroundScope.launch { viewModel.messages.toList(messages) }
        viewModel.requestExport()
        assertTrue(viewModel.confirmExport(zeroStatRows))
        viewModel.onDocumentPickerResult("content://documents/selected.csv")
        runCurrent()

        assertEquals(StandingsExportUiState.Idle, viewModel.uiState.value)
        val failure = StandingsExportMessage.WriteFailed(reason)
        assertEquals(listOf(failure), messages)

        result = Result.success(Unit)
        viewModel.requestExport()
        assertTrue(viewModel.confirmExport(zeroStatRows))
        viewModel.onDocumentPickerResult("content://documents/retry.csv")
        runCurrent()

        assertEquals(listOf(failure, StandingsExportMessage.Saved), messages)
        assertEquals(StandingsExportUiState.Idle, viewModel.uiState.value)
    }

    @Test
    fun unexpectedWriteFailureEmitsGenericFailure() = runTest {
        val viewModel = viewModel { Result.failure(IOException("Write failed")) }
        val messages = mutableListOf<StandingsExportMessage>()
        backgroundScope.launch { viewModel.messages.toList(messages) }
        viewModel.requestExport()
        assertTrue(viewModel.confirmExport(zeroStatRows))
        viewModel.onDocumentPickerResult("content://documents/selected.csv")
        runCurrent()

        assertEquals(listOf(StandingsExportMessage.WriteFailed(reason = null)), messages)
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
