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
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.app.ActivityOptionsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.matchday.domain.model.StandingsExportSnapshot
import com.example.matchday.domain.repository.StandingsExportRepository
import com.example.matchday.domain.usecase.ExportStandingsCsvUseCase
import com.example.matchday.presentation.ui.theme.MatchdayTheme
import com.example.matchday.presentation.viewmodel.StandingsExportUiState
import com.example.matchday.presentation.viewmodel.StandingsExportViewModel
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
    private val export = StandingsExportViewModel(ExportStandingsCsvUseCase(object : StandingsExportRepository {
        override suspend fun write(destinationUri: String, snapshot: StandingsExportSnapshot): Result<Unit> {
            writtenUris += destinationUri
            return Result.success(Unit)
        }
    }))
    private val tournamentName = mutableStateOf("Picker Cup")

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

        val uri = Uri.parse("content://documents/chosen-standings.csv")
        composeRule.runOnIdle {
            val launch = picker.launches.single()
            assertTrue(picker.dispatchResult(launch.requestCode, Activity.RESULT_OK, Intent().setData(uri)))
        }
        composeRule.runOnIdle {
            assertEquals(listOf(uri.toString()), writtenUris)
            assertEquals(StandingsExportUiState.Idle, export.uiState.value)
            assertEquals(1, picker.launches.size)
        }
    }

    @Test
    fun cancelledDocumentReturnsToIdleAndAllowsAnotherAttempt() {
        showStandings()
        requestDocument()

        composeRule.runOnIdle {
            val launch = picker.launches.single()
            assertTrue(picker.dispatchResult(launch.requestCode, Activity.RESULT_CANCELED, null))
            assertEquals(StandingsExportUiState.Idle, export.uiState.value)
            assertTrue(writtenUris.isEmpty())
        }
        composeRule.onNode(isDialog()).assertDoesNotExist()
        requestDocument()
        composeRule.runOnIdle { assertEquals(2, picker.launches.size) }
    }

    private fun showStandings() {
        composeRule.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides picker) {
                MatchdayTheme {
                    StandingsExportScreen(
                        tournamentName = tournamentName.value,
                        rows = emptyList(),
                        onBack = {},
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
