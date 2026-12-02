package com.example.matchday.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MatchDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(match: MatchEntity)

    @Query("SELECT * FROM matches ORDER BY rowid ASC")
    fun observeAll(): Flow<List<MatchEntity>>

    @Query("SELECT * FROM matches WHERE tournamentId = :tournamentId ORDER BY rowid ASC")
    fun observeByTournament(tournamentId: String): Flow<List<MatchEntity>>

    @Query("UPDATE matches SET homeScore = :homeScore, awayScore = :awayScore WHERE id = :matchId")
    suspend fun updateScore(matchId: String, homeScore: Int, awayScore: Int)

    @Query("DELETE FROM matches WHERE id = :matchId")
    suspend fun deleteById(matchId: String)
}
