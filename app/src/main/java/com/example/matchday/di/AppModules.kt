package com.example.matchday.di

import androidx.room.Room
import com.example.matchday.data.extension.clubPreferencesDataStore
import com.example.matchday.data.local.MatchDao
import com.example.matchday.data.local.SavedClubDao
import com.example.matchday.data.local.SavedClubsDatabase
import com.example.matchday.data.local.TeamDao
import com.example.matchday.data.local.TournamentDao
import com.example.matchday.data.remote.ClubSearchApi
import com.example.matchday.data.remote.createClubSearchApi
import com.example.matchday.data.repository.DataStoreClubSortPreferences
import com.example.matchday.data.repository.DocumentStandingsExportRepository
import com.example.matchday.data.repository.LocalSavedClubsRepository
import com.example.matchday.data.repository.LocalTournamentRepository
import com.example.matchday.data.repository.RemoteClubSearchRepository
import com.example.matchday.domain.repository.ClubSearchRepository
import com.example.matchday.domain.repository.ClubSortPreferences
import com.example.matchday.domain.repository.SavedClubsRepository
import com.example.matchday.domain.repository.StandingsExportRepository
import com.example.matchday.domain.repository.TournamentRepository
import com.example.matchday.domain.usecase.AddTeamUseCase
import com.example.matchday.domain.usecase.CreateMatchUseCase
import com.example.matchday.domain.usecase.CreateTournamentUseCase
import com.example.matchday.domain.usecase.CalculateStandingsUseCase
import com.example.matchday.domain.usecase.DeleteMatchUseCase
import com.example.matchday.domain.usecase.DeleteSavedClubUseCase
import com.example.matchday.domain.usecase.DeleteTournamentUseCase
import com.example.matchday.domain.usecase.ExportStandingsCsvUseCase
import com.example.matchday.domain.usecase.GetStandingsUseCase
import com.example.matchday.domain.usecase.ObserveClubSortOrderUseCase
import com.example.matchday.domain.usecase.ObserveSavedClubsUseCase
import com.example.matchday.domain.usecase.ObserveTournamentsUseCase
import com.example.matchday.domain.usecase.RenameTournamentUseCase
import com.example.matchday.domain.usecase.SaveClubUseCase
import com.example.matchday.domain.usecase.SaveScoreUseCase
import com.example.matchday.domain.usecase.SearchClubsUseCase
import com.example.matchday.domain.usecase.SetClubSortOrderUseCase
import com.example.matchday.domain.usecase.UpdateClubNoteUseCase
import com.example.matchday.presentation.viewmodel.AppViewModel
import com.example.matchday.presentation.viewmodel.ClubSearchViewModel
import com.example.matchday.presentation.viewmodel.SavedClubsViewModel
import com.example.matchday.presentation.viewmodel.StandingsExportViewModel
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.bind
import org.koin.dsl.module

val dataModule = module {
    single<ClubSearchApi> { createClubSearchApi() }
    singleOf(::RemoteClubSearchRepository) bind ClubSearchRepository::class
    single {
        Room.databaseBuilder(
            androidContext(),
            SavedClubsDatabase::class.java,
            SavedClubsDatabase.DATABASE_NAME
        )
            .addMigrations(SavedClubsDatabase.MIGRATION_1_2)
            .build()
    }
    single<SavedClubDao> { get<SavedClubsDatabase>().savedClubDao() }
    single<TournamentDao> { get<SavedClubsDatabase>().tournamentDao() }
    single<TeamDao> { get<SavedClubsDatabase>().teamDao() }
    single<MatchDao> { get<SavedClubsDatabase>().matchDao() }
    single<TournamentRepository> { LocalTournamentRepository(get(), get(), get()) }
    singleOf(::LocalSavedClubsRepository) bind SavedClubsRepository::class
    single<ClubSortPreferences> { DataStoreClubSortPreferences(androidContext().clubPreferencesDataStore) }
    single<StandingsExportRepository> { DocumentStandingsExportRepository(androidContext().contentResolver) }
}

val domainModule = module {
    singleOf(::ObserveTournamentsUseCase)
    singleOf(::CreateTournamentUseCase)
    singleOf(::RenameTournamentUseCase)
    singleOf(::DeleteTournamentUseCase)
    singleOf(::AddTeamUseCase)
    singleOf(::CreateMatchUseCase)
    singleOf(::SaveScoreUseCase)
    singleOf(::DeleteMatchUseCase)
    singleOf(::CalculateStandingsUseCase)
    singleOf(::GetStandingsUseCase)
    singleOf(::ExportStandingsCsvUseCase)
    singleOf(::SearchClubsUseCase)
    singleOf(::ObserveSavedClubsUseCase)
    singleOf(::SaveClubUseCase)
    singleOf(::UpdateClubNoteUseCase)
    singleOf(::DeleteSavedClubUseCase)
    singleOf(::ObserveClubSortOrderUseCase)
    singleOf(::SetClubSortOrderUseCase)
}

val presentationModule = module {
    viewModelOf(::AppViewModel)
    viewModelOf(::ClubSearchViewModel)
    viewModelOf(::SavedClubsViewModel)
    viewModelOf(::StandingsExportViewModel)
}
