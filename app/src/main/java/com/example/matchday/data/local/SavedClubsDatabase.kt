package com.example.matchday.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        SavedClubEntity::class,
        TournamentEntity::class,
        TeamEntity::class,
        MatchEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class SavedClubsDatabase : RoomDatabase() {
    abstract fun savedClubDao(): SavedClubDao
    abstract fun tournamentDao(): TournamentDao
    abstract fun teamDao(): TeamDao
    abstract fun matchDao(): MatchDao

    companion object {
        const val DATABASE_NAME = "saved_clubs.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `tournaments` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `teams` (
                        `id` TEXT NOT NULL,
                        `tournamentId` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`tournamentId`) REFERENCES `tournaments`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_teams_tournamentId` ON `teams` (`tournamentId`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `matches` (
                        `id` TEXT NOT NULL,
                        `tournamentId` TEXT NOT NULL,
                        `homeTeamId` TEXT NOT NULL,
                        `awayTeamId` TEXT NOT NULL,
                        `homeScore` INTEGER,
                        `awayScore` INTEGER,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`tournamentId`) REFERENCES `tournaments`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`homeTeamId`) REFERENCES `teams`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`awayTeamId`) REFERENCES `teams`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_matches_tournamentId` ON `matches` (`tournamentId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_matches_homeTeamId` ON `matches` (`homeTeamId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_matches_awayTeamId` ON `matches` (`awayTeamId`)"
                )
            }
        }
    }
}
