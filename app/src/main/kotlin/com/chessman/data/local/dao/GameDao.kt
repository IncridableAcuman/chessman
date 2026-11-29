package com.chessman.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.chessman.data.local.entity.GameEntity
import com.chessman.data.local.entity.StoredGameResultType
import com.chessman.domain.model.GameMode
import kotlinx.coroutines.flow.Flow

@Dao
interface GameDao {

    @Upsert
    suspend fun upsert(game: GameEntity)

    @Update
    suspend fun update(game: GameEntity): Int

    @Query("SELECT * FROM games WHERE id = :gameId LIMIT 1")
    suspend fun findById(gameId: String): GameEntity?

    @Query("SELECT * FROM games ORDER BY started_at_epoch_millis DESC")
    fun observeAllOrderedByDate(): Flow<List<GameEntity>>

    @Query("SELECT * FROM games ORDER BY started_at_epoch_millis DESC LIMIT :limit")
    fun observeRecentGames(limit: Int): Flow<List<GameEntity>>

    @Query("SELECT * FROM games WHERE result_type = :resultType ORDER BY started_at_epoch_millis DESC")
    fun observeByResultType(resultType: StoredGameResultType): Flow<List<GameEntity>>

    @Query("SELECT * FROM games WHERE mode = :mode ORDER BY started_at_epoch_millis DESC")
    fun observeByMode(mode: GameMode): Flow<List<GameEntity>>

    @Query(
        """
        SELECT * FROM games
        WHERE (local_player_id = :playerId OR white_id = :playerId OR black_id = :playerId)
          AND result_type != 'ONGOING'
        ORDER BY started_at_epoch_millis DESC
        """,
    )
    fun observeCompletedGamesForPlayer(playerId: String): Flow<List<GameEntity>>

    @Query(
        """
        SELECT * FROM games
        WHERE (local_player_id = :playerId OR white_id = :playerId OR black_id = :playerId)
          AND result_type != 'ONGOING'
        ORDER BY started_at_epoch_millis DESC
        """,
    )
    suspend fun getCompletedGamesForPlayer(playerId: String): List<GameEntity>

    @Query("DELETE FROM games WHERE id = :gameId")
    suspend fun deleteById(gameId: String): Int

    @Query("DELETE FROM games")
    suspend fun deleteAll()
}
