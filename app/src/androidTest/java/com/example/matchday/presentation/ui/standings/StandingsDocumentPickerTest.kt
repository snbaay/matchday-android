package com.example.matchday.presentation.ui.standings

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.core.app.ActivityOptionsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.matchday.domain.model.StandingRow
import com.example.matchday.domain.model.StandingsExportError
import com.example.matchday.domain.model.StandingsExportFailure
import com.example.matchday.domain.model.StandingsExportSnapshot
import com.example.matchday.domain.repository.StandingsExportRepository
import com.example.matchday.domain.usecase.ExportStandingsCsvUseCase
import com.example.matchday.presentation.ui.theme.MatchdayTheme
import com.example.matchday.presentation.viewmodel.StandingsExportUiState
import com.example.matchday.presentation.viewmodel.StandingsExportViewModel
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StandingsDocumentPickerTest {
    @get:Rule
    val composeRule = createComposeRule()
    private val picker = RecordingDocumentPicker()
    private val writtenUris = mutableListOf<String>()
    private var pendingWrite: CompletableDeferred<Result<Unit>>? = null
    private var backClicks = 0
    private val successMessage = "CSV exported successfully"
    private val writeErrorMessage = "Could not save the CSV file. Try again."
    private val export = StandingsExportViewModel(ExportStandingsCsvUseCase(object : StandingsExportRepository {
        override suspend fun write(destinationUri: String, snapshot: StandingsExportSnapshot): Result<Unit> {
            writtenUris += destinationUri
            return pendingWrite?.await() ?: Result.success(Unit)
        }
    }))
    private val tournamentName = mutableStateOf("Picker Cup")
    private val zeroStatRows = listOf(StandingRow("1", "Arsenal", 0, 0, 0, 0, 0, 0, 0))

    @Test
    fun emptyStandingsDisableExportAndDoNotOpenTheConfirmation() {
        showStandings(rows = emptyList())

        composeRule.onNodeWithContentDescription("Export CSV file for tournament standings")
            .assertIsNotEnabled().performTouchInput { click() }
        assertNoExportOutcome()
        composeRule.runOnIdle {
            assertEquals(StandingsExportUiState.Idle, export.uiState.value)
            assertTrue(picker.launches.isEmpty())
        }
    }

    @Test
    fun confirmationLaunchesCreateDocumentOnceAndDeliversTheUri() {
        showStandings()
        requestDocument()

        composeRule.runOnIdle {
            val intent = picker.launches.single().intent
            assertEquals(Intent.ACTION_CREATE_DOCUMENT, intent.action)
            assertEquals("text/csv", intent.type)
            assertEquals("Picker_Cup_standings.csv", intent.getStringExtra(Intent.EXTRA_TITLE))
            assertTrue(export.uiState.value is StandingsExportUiState.SelectingDocument)
            tournamentName.value = "Renamed Picker Cup"
        }
        composeRule.onNodeWithText("Renamed Picker Cup").assertIsDisplayed()

        val uri = "content://documents/chosen-standings.csv"
        returnDocument(uri)
        composeRule.runOnIdle {
            assertEquals(listOf(uri), writtenUris)
            assertEquals(StandingsExportUiState.Idle, export.uiState.value)
            assertEquals(1, picker.launches.size)
        }
    }

    @Test
    fun cancellingTheDialogAndPickerSkipsWritingAndAllowsAnotherAttempt() {
        showStandings()
        composeRule.onNodeWithContentDescription("Export CSV file for tournament standings").performClick()
        composeRule.onNodeWithText("Cancel").performClick()
        assertNoExportOutcome()
        composeRule.runOnIdle {
            assertEquals(StandingsExportUiState.Idle, export.uiState.value)
            assertTrue(picker.launches.isEmpty())
        }

        requestDocument()

        composeRule.runOnIdle {
            val launch = picker.launches.single()
            assertTrue(picker.dispatchResult(launch.requestCode, Activity.RESULT_CANCELED, null))
            assertEquals(StandingsExportUiState.Idle, export.uiState.value)
            assertTrue(writtenUris.isEmpty())
        }
        assertNoExportOutcome()
        requestDocument()
        val retryUri = "content://documents/after-cancel.csv"
        returnDocument(retryUri)
        composeRule.onNodeWithText(successMessage).assertIsDisplayed()
        composeRule.runOnIdle {
            assertEquals(2, picker.launches.size)
            assertEquals(listOf(retryUri), writtenUris)
        }
    }

    @Test
    fun progressIsVisibleDuringAWriteAndBlocksRepeatExportUntilCompletion() {
        val writeResult = CompletableDeferred<Result<Unit>>()
        pendingWrite = writeResult
        showStandings()
        requestDocument()

        val progress = exportProgress()
        progress.assertDoesNotExist()
        val uri = "content://documents/slow-standings.csv"
        returnDocument(uri)

        progress.assertIsDisplayed()
        composeRule.onNodeWithText(successMessage).assertDoesNotExist()
        val exportButton = composeRule.onNodeWithContentDescription("Export CSV file for tournament standings")
            .assertIsNotEnabled()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Exporting CSV…"))
        exportButton.performTouchInput {
            click()
            click()
        }
        composeRule.onNode(isDialog()).assertDoesNotExist()
        composeRule.onNodeWithText("Back").performClick()
        composeRule.runOnIdle {
            assertEquals(1, backClicks)
            assertEquals(listOf(uri), writtenUris)
            assertEquals(1, picker.launches.size)
            writeResult.complete(Result.success(Unit))
        }

        progress.assertDoesNotExist()
        exportButton.assertIsEnabled()
        composeRule.onNodeWithText(successMessage).assertIsDisplayed()
        composeRule.onAllNodesWithText(successMessage).assertCountEquals(1)
        composeRule.runOnIdle { tournamentName.value = "Recomposed Picker Cup" }
        composeRule.onNodeWithText("Recomposed Picker Cup").assertIsDisplayed()
        composeRule.onAllNodesWithText(successMessage).assertCountEquals(1)
        requestDocument()
        composeRule.runOnIdle {
            assertEquals(listOf(uri), writtenUris)
            assertEquals(2, picker.launches.size)
        }
    }

    @Test
    fun writeFailureShowsOnlyTheErrorThenAllowsSuccessfulRetry() {
        val writeResult = CompletableDeferred<Result<Unit>>()
        pendingWrite = writeResult
        showStandings()
        requestDocument()
        val failedUri = "content://documents/failed-standings.csv"
        returnDocument(failedUri)
        exportProgress().assertIsDisplayed()

        composeRule.runOnIdle {
            writeResult.complete(Result.failure(StandingsExportFailure(StandingsExportError.WRITE_FAILED)))
            pendingWrite = null
        }

        composeRule.onNodeWithText(writeErrorMessage).assertIsDisplayed()
        exportProgress().assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Export CSV file for tournament standings").assertIsEnabled()
        composeRule.onNodeWithText(successMessage).assertDoesNotExist()

        requestDocument()
        val retryUri = "content://documents/retry-standings.csv"
        returnDocument(retryUri)
        composeRule.runOnIdle {
            assertEquals(2, picker.launches.size)
            assertEquals(listOf(failedUri, retryUri), writtenUris)
        }
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithText(successMessage).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText(successMessage).assertIsDisplayed()
        composeRule.onNodeWithText(writeErrorMessage).assertDoesNotExist()
    }

    private fun exportProgress() = composeRule.onNode(
        SemanticsMatcher.expectValue(SemanticsProperties.ProgressBarRangeInfo, ProgressBarRangeInfo.Indeterminate),
        useUnmergedTree = true
    )

    private fun returnDocument(uri: String) {
        composeRule.runOnIdle {
            val launch = picker.launches.last()
            val result = Intent().setData(Uri.parse(uri))
            assertTrue(picker.dispatchResult(launch.requestCode, Activity.RESULT_OK, result))
        }
    }

    private fun assertNoExportOutcome() {
        composeRule.onNode(isDialog()).assertDoesNotExist()
        exportProgress().assertDoesNotExist()
        listOf(
            successMessage,
            writeErrorMessage,
            "Could not open the CSV file. Choose another location.",
            "Cannot save the CSV file here. Choose another location.",
            "Operation failed"
        ).forEach { composeRule.onNodeWithText(it).assertDoesNotExist() }
        composeRule.runOnIdle { assertTrue(writtenUris.isEmpty()) }
    }

    private fun showStandings(rows: List<StandingRow> = zeroStatRows) {
        composeRule.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides picker) {
                MatchdayTheme {
                    StandingsExportScreen(
                        tournamentName = tournamentName.value,
                        rows = rows,
                        onBack = { backClicks++ },
                        export = export
                    )
                }
            }
        }
    }

    private fun requestDocument() {
        composeRule.onNodeWithContentDescription("Export CSV file for tournament standings").performClick()
        composeRule.onNodeWithText("Export").performClick()
    }

    private class RecordingDocumentPicker : ActivityResultRegistryOwner {
        data class Launch(val requestCode: Int, val intent: Intent)

        val launches = mutableListOf<Launch>()
        override val activityResultRegistry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(
                requestCode: Int,
                contract: ActivityResultContract<I, O>,
                input: I,
                options: ActivityOptionsCompat?
            ) {
                val context = InstrumentationRegistry.getInstrumentation().targetContext
                launches += Launch(requestCode, contract.createIntent(context, input))
            }
        }

        fun dispatchResult(requestCode: Int, resultCode: Int, data: Intent?): Boolean =
            activityResultRegistry.dispatchResult(requestCode, resultCode, data)
    }
}
