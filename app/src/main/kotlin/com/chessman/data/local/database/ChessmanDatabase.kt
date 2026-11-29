package com.chessman.data.local.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.chessman.data.local.dao.GameDao
import com.chessman.data.local.dao.PlayerDao
import com.chessman.data.local.dao.PlayerStatisticsDao
import com.chessman.data.local.dao.SavedGameDao
import com.chessman.data.local.entity.GameEntity
import com.chessman.data.local.entity.LocalPlayerEntity
import com.chessman.data.local.entity.PlayerStatisticsEntity
import com.chessman.data.local.entity.SavedGameEntity

/**
 * Primary Room database for Chessman local persistence.
 *
 * Schema changes MUST increment [VERSION], export updated schema JSON to `app/schemas`,
 * and register explicit [androidx.room.migration.Migration] instances in
 * [ChessmanDatabaseMigrations]. Destructive migrations are intentionally disallowed.
 */
@Database(
    entities = [
        LocalPlayerEntity::class,
        GameEntity::class,
        SavedGameEntity::class,
        PlayerStatisticsEntity::class,
    ],
    version = ChessmanDatabase.VERSION,
    exportSchema = true,
)
@TypeConverters(ChessmanTypeConverters::class)
abstract class ChessmanDatabase : RoomDatabase() {

    abstract fun playerDao(): PlayerDao
    abstract fun gameDao(): GameDao
    abstract fun savedGameDao(): SavedGameDao
    abstract fun playerStatisticsDao(): PlayerStatisticsDao

    companion object {
        const val DATABASE_NAME: String = "chessman_local.db"
        const val VERSION: Int = 1
    }
}
