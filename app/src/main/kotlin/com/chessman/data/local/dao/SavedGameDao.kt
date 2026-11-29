package com.chessman.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.chessman.data.local.entity.GameEntity
import com.chessman.data.local.entity.SavedGameEntity
import com.chessman.data.local.entity.SavedGameWithGameEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedGameDao {

    @Upsert
    suspend fun upsert(savedGame: SavedGameEntity)

    @Upsert
    suspend fun upsertGame(game: GameEntity)

    @Query("SELECT * FROM saved_games WHERE game_id = :gameId LIMIT 1")
    suspend fun findById(gameId: String): SavedGameEntity?

    @Transaction
    @Query("SELECT * FROM saved_games WHERE game_id = :gameId LIMIT 1")
    suspend fun findWithGameById(gameId: String): SavedGameWithGameEntity?

    @Query("SELECT * FROM saved_games ORDER BY saved_at_epoch_millis DESC")
    fun observeAll(): Flow<List<SavedGameEntity>>

    @Transaction
    @Query("SELECT * FROM saved_games ORDER BY saved_at_epoch_millis DESC")
    fun observeAllWithGame(): Flow<List<SavedGameWithGameEntity>>

    @Query("DELETE FROM saved_games WHERE game_id = :gameId")
    suspend fun deleteById(gameId: String): Int

    /**
     * Atomically persists parent match metadata and full continuation state.
     */
    @Transaction
    suspend fun saveUnfinishedGame(game: GameEntity, savedGame: SavedGameEntity) {
        upsertGame(game)
        upsert(savedGame)
    }

    /**
     * Atomically updates a match record to its final outcome and removes its saved continuation row.
     */
    @Transaction
    suspend fun finalizeCompletedGame(completedGame: GameEntity) {
        upsertGame(completedGame)
        deleteById(completedGame.id)
    }
}
