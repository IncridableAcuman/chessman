package com.chessman.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.chessman.data.local.entity.PlayerStatisticsEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PlayerStatisticsDao {

    @Upsert
    suspend fun upsert(statistics: PlayerStatisticsEntity)

    @Query("SELECT * FROM player_statistics WHERE player_id = :playerId LIMIT 1")
    suspend fun findByPlayerId(playerId: String): PlayerStatisticsEntity?

    @Query("SELECT * FROM player_statistics WHERE player_id = :playerId LIMIT 1")
    fun observeByPlayerId(playerId: String): Flow<PlayerStatisticsEntity?>

    @Query("DELETE FROM player_statistics WHERE player_id = :playerId")
    suspend fun deleteByPlayerId(playerId: String): Int
}
