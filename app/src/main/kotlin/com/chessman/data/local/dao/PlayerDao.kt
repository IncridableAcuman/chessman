package com.chessman.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.chessman.data.local.entity.LocalPlayerEntity
import com.chessman.data.local.entity.LocalPlayerWithStatsEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PlayerDao {

    @Upsert
    suspend fun upsert(player: LocalPlayerEntity)

    @Query("SELECT * FROM players WHERE id = :playerId LIMIT 1")
    suspend fun findById(playerId: String): LocalPlayerEntity?

    @Query("SELECT * FROM players WHERE id = :playerId LIMIT 1")
    fun observeById(playerId: String): Flow<LocalPlayerEntity?>

    @Query("SELECT * FROM players ORDER BY created_at_epoch_millis ASC LIMIT 1")
    fun observePrimaryPlayer(): Flow<LocalPlayerEntity?>

    @Transaction
    @Query("SELECT * FROM players WHERE id = :playerId LIMIT 1")
    fun observePlayerWithStats(playerId: String): Flow<LocalPlayerWithStatsEntity?>

    @Query("DELETE FROM players WHERE id = :playerId")
    suspend fun deleteById(playerId: String): Int
}
