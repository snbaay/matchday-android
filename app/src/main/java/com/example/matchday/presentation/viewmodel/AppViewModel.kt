package com.example.matchday.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.matchday.domain.model.AppData
import com.example.matchday.domain.model.StandingRow
import com.example.matchday.domain.usecase.AddTeamUseCase
import com.example.matchday.domain.usecase.CreateMatchUseCase
import com.example.matchday.domain.usecase.CreateTournamentUseCase
import com.example.matchday.domain.usecase.DeleteMatchUseCase
import com.example.matchday.domain.usecase.DeleteTournamentUseCase
import com.example.matchday.domain.usecase.GetStandingsUseCase
import com.example.matchday.domain.usecase.ObserveTournamentsUseCase
import com.example.matchday.domain.usecase.RenameTournamentUseCase
import com.example.matchday.domain.usecase.SaveScoreUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AppViewModel(
    observeTournaments: ObserveTournamentsUseCase,
    private val createTournamentUseCase: CreateTournamentUseCase,
    private val addTeamUseCase: AddTeamUseCase,
    private val createMatchUseCase: CreateMatchUseCase,
    private val saveScoreUseCase: SaveScoreUseCase,
    private val getStandingsUseCase: GetStandingsUseCase,
    private val deleteTournamentUseCase: DeleteTournamentUseCase,
    private val renameTournamentUseCase: RenameTournamentUseCase,
    private val deleteMatchUseCase: DeleteMatchUseCase
) : ViewModel() {
    val state: StateFlow<AppData> = observeTournaments()
    private val mutableUiState = MutableStateFlow(AppUiState(state.value))
    val uiState: StateFlow<AppUiState> = mutableUiState.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.Unconfined) {
            state.collect { data ->
                mutableUiState.value = AppUiState(data)
            }
        }
    }

    fun createTournament(name: String): Result<String> = createTournamentUseCase(name)

    fun renameTournament(tournamentId: String, name: String): Result<Unit> =
        renameTournamentUseCase(tournamentId, name)

    fun deleteTournament(tournamentId: String): Result<Unit> = deleteTournamentUseCase(tournamentId)

    fun addTeam(tournamentId: String, name: String): Result<String> =
        addTeamUseCase(tournamentId, name)

    fun createMatch(
        tournamentId: String,
        homeTeamId: String,
        awayTeamId: String
    ): Result<String> = createMatchUseCase(tournamentId, homeTeamId, awayTeamId)

    fun saveScore(matchId: String, homeScore: Int, awayScore: Int): Result<Unit> =
        saveScoreUseCase(matchId, homeScore, awayScore)

    fun deleteMatch(matchId: String): Result<Unit> = deleteMatchUseCase(matchId)

    fun standingsFor(tournamentId: String): List<StandingRow> {
        return getStandingsUseCase(tournamentId)
    }
}
