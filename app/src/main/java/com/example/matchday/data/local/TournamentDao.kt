package com.example.matchday.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TournamentDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(tournament: TournamentEntity)

    @Query("SELECT * FROM tournaments ORDER BY rowid ASC")
    fun observeAll(): Flow<List<TournamentEntity>>

    @Query("UPDATE tournaments SET name = :name WHERE id = :tournamentId")
    suspend fun updateName(tournamentId: String, name: String)

    @Query("DELETE FROM tournaments WHERE id = :tournamentId")
    suspend fun deleteById(tournamentId: String)
}
