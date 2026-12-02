package com.example.matchday.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TeamDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(team: TeamEntity)

    @Query("SELECT * FROM teams ORDER BY rowid ASC")
    fun observeAll(): Flow<List<TeamEntity>>

    @Query("SELECT * FROM teams WHERE tournamentId = :tournamentId ORDER BY rowid ASC")
    fun observeByTournament(tournamentId: String): Flow<List<TeamEntity>>
}
