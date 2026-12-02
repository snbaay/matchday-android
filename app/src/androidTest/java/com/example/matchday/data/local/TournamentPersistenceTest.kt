package com.example.matchday.data.local

import android.database.sqlite.SQLiteDatabase
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.matchday.data.repository.LocalTournamentRepository
import com.example.matchday.domain.usecase.AddTeamUseCase
import com.example.matchday.domain.usecase.CalculateStandingsUseCase
import com.example.matchday.domain.usecase.CreateMatchUseCase
import com.example.matchday.domain.usecase.CreateTournamentUseCase
import com.example.matchday.domain.usecase.DeleteMatchUseCase
import com.example.matchday.domain.usecase.DeleteTournamentUseCase
import com.example.matchday.domain.usecase.GetStandingsUseCase
import com.example.matchday.domain.usecase.ObserveTournamentsUseCase
import com.example.matchday.domain.usecase.RenameTournamentUseCase
import com.example.matchday.domain.usecase.SaveScoreUseCase
import com.example.matchday.presentation.viewmodel.AppViewModel
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TournamentPersistenceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun restoresTournamentsTeamsMatchesScoresAndStandingsAfterReopeningDatabase() = runBlocking {
        val databaseName = "tournament-persistence-${UUID.randomUUID()}"
        try {
            var firstTournamentId = ""
            var finishedMatchId = ""
            var unfinishedMatchId = ""

            withSession(databaseName) { database, viewModel ->
                firstTournamentId = viewModel.createTournament("Spring Cup").getOrThrow()
                val secondTournamentId = viewModel.createTournament("Autumn Cup").getOrThrow()

                val alphaId = viewModel.addTeam(firstTournamentId, "Alpha").getOrThrow()
                val betaId = viewModel.addTeam(firstTournamentId, "Beta").getOrThrow()
                val gammaId = viewModel.addTeam(secondTournamentId, "Gamma").getOrThrow()
                val deltaId = viewModel.addTeam(secondTournamentId, "Delta").getOrThrow()

                finishedMatchId = viewModel.createMatch(firstTournamentId, alphaId, betaId).getOrThrow()
                unfinishedMatchId = viewModel.createMatch(secondTournamentId, gammaId, deltaId).getOrThrow()
                viewModel.saveScore(finishedMatchId, 2, 0).getOrThrow()
                viewModel.renameTournament(firstTournamentId, "Spring Cup Final").getOrThrow()

                withTimeout(10_000) {
                    database.matchDao().observeAll().first { matches ->
                        matches.any { it.id == finishedMatchId && it.homeScore == 2 && it.awayScore == 0 } &&
                            matches.any { it.id == unfinishedMatchId && it.homeScore == null && it.awayScore == null }
                    }
                    database.tournamentDao().observeAll().first { tournaments ->
                        tournaments.any { it.id == firstTournamentId && it.name == "Spring Cup Final" }
                    }
                }
            }

            withSession(databaseName) { _, viewModel ->
                val restored = withTimeout(10_000) {
                    viewModel.uiState.first { it.data.tournaments.size == 2 && it.data.matches.size == 2 }
                }.data

                assertEquals(listOf("Spring Cup Final", "Autumn Cup"), restored.tournaments.map { it.name })
                assertEquals(4, restored.teams.size)

                val restoredFinished = restored.matches.first { it.id == finishedMatchId }
                assertEquals(2, restoredFinished.homeScore)
                assertEquals(0, restoredFinished.awayScore)

                val restoredUnfinished = restored.matches.first { it.id == unfinishedMatchId }
                assertNull(restoredUnfinished.homeScore)
                assertNull(restoredUnfinished.awayScore)

                val standings = viewModel.standingsFor(firstTournamentId)
                assertEquals(listOf("Alpha", "Beta"), standings.map { it.teamName })
                assertEquals(listOf(3, 0), standings.map { it.points })
            }
        } finally {
            context.deleteDatabase(databaseName)
        }
        Unit
    }

    @Test
    fun deletingTournamentCascadesOnlyItsRowsAndPreservesSavedClubs() = runBlocking {
        val databaseName = "tournament-cascade-${UUID.randomUUID()}"
        try {
            withSession(databaseName) { database, viewModel ->
                database.savedClubDao().insert(
                    SavedClubEntity(id = "club-1", name = "FK Kairat", badgeUrl = null, note = "Home club")
                )
                val removedId = viewModel.createTournament("Cup 1").getOrThrow()
                val keptId = viewModel.createTournament("Cup 2").getOrThrow()
                for (id in listOf(removedId, keptId)) {
                    val home = viewModel.addTeam(id, "Team A").getOrThrow()
                    val away = viewModel.addTeam(id, "Team B").getOrThrow()
                    viewModel.createMatch(id, home, away).getOrThrow()
                }
                withTimeout(10_000) {
                    database.matchDao().observeAll().first { it.size == 2 }
                }

                viewModel.deleteTournament(removedId).getOrThrow()
                withTimeout(10_000) {
                    database.tournamentDao().observeAll().first { it.size == 1 }
                }

                assertEquals(listOf(keptId), database.tournamentDao().observeAll().first().map { it.id })
                assertTrue(database.teamDao().observeAll().first().all { it.tournamentId == keptId })
                assertEquals(2, database.teamDao().observeAll().first().size)
                assertTrue(database.matchDao().observeAll().first().all { it.tournamentId == keptId })
                assertEquals(1, database.matchDao().observeAll().first().size)
                assertEquals(
                    listOf(SavedClubEntity("club-1", "FK Kairat", null, "Home club")),
                    database.savedClubDao().observeAll().first()
                )
            }
        } finally {
            context.deleteDatabase(databaseName)
        }
        Unit
    }

    @Test
    fun migrationFromVersion1PreservesSavedClubsAndSupportsTournaments() = runBlocking {
        val databaseName = "tournament-migration-${UUID.randomUUID()}"
        val dbFile = context.getDatabasePath(databaseName)
        dbFile.parentFile?.mkdirs()
        try {
            val v1Db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
            try {
                v1Db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `saved_clubs` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `badgeUrl` TEXT,
                        `note` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                v1Db.execSQL(
                    "INSERT INTO `saved_clubs` (`id`, `name`, `badgeUrl`, `note`) VALUES ('10', 'Arsenal', NULL, 'Keep note')"
                )
                v1Db.version = 1
            } finally {
                v1Db.close()
            }

            withSession(databaseName) { database, viewModel ->
                val savedClubs = database.savedClubDao().observeAll().first()
                assertEquals(listOf(SavedClubEntity("10", "Arsenal", null, "Keep note")), savedClubs)

                val tournamentId = viewModel.createTournament("Migrated Cup").getOrThrow()
                withTimeout(10_000) {
                    database.tournamentDao().observeAll().first { list -> list.any { it.id == tournamentId } }
                }
            }
        } finally {
            context.deleteDatabase(databaseName)
        }
        Unit
    }

    private suspend fun withSession(
        databaseName: String,
        block: suspend (SavedClubsDatabase, AppViewModel) -> Unit
    ) {
        val database = Room.databaseBuilder(context, SavedClubsDatabase::class.java, databaseName)
            .addMigrations(SavedClubsDatabase.MIGRATION_1_2)
            .build()
        val repoJob = SupervisorJob()
        val store = ViewModelStore()
        try {
            val repository = LocalTournamentRepository(
                tournamentDao = database.tournamentDao(),
                teamDao = database.teamDao(),
                matchDao = database.matchDao(),
                scope = CoroutineScope(repoJob + Dispatchers.IO)
            )
            val factory = viewModelFactory {
                initializer {
                    AppViewModel(
                        ObserveTournamentsUseCase(repository),
                        CreateTournamentUseCase(repository),
                        AddTeamUseCase(repository),
                        CreateMatchUseCase(repository),
                        SaveScoreUseCase(repository),
                        GetStandingsUseCase(repository, CalculateStandingsUseCase()),
                        DeleteTournamentUseCase(repository),
                        RenameTournamentUseCase(repository),
                        DeleteMatchUseCase(repository)
                    )
                }
            }
            val viewModel = withContext(Dispatchers.Main) {
                ViewModelProvider.create(store, factory)[AppViewModel::class]
            }
            block(database, viewModel)
        } finally {
            withContext(Dispatchers.Main) { store.clear() }
            repoJob.cancelAndJoin()
            database.close()
        }
    }
}
