package com.chessman.domain.repository

import com.chessman.domain.common.DomainResult
import com.chessman.domain.model.ChessGame
import com.chessman.domain.model.SavedGameSummary
import kotlinx.coroutines.flow.Flow

/**
 * Pure domain contract for saving and resuming unfinished chess matches.
 */
interface SavedGameRepository {
    fun observeSavedGames(): Flow<DomainResult<List<SavedGameSummary>>>

    suspend fun saveGame(
        game: ChessGame,
        localPlayerId: String? = null,
        savedAtEpochMillis: Long = game.updatedAtEpochMillis,
    ): DomainResult<Unit>

    suspend fun loadGame(gameId: String): DomainResult<ChessGame>

    suspend fun deleteSavedGame(gameId: String): DomainResult<Unit>

    /**
     * Atomically updates a match record to its terminal state and removes its unfinished save entry.
     */
    suspend fun completeGame(
        game: ChessGame,
        localPlayerId: String? = null,
        pgn: String? = null,
        durationMillis: Long? = null,
    ): DomainResult<Unit>
}
