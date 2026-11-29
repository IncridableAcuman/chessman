package com.chessman.domain.repository

import com.chessman.domain.common.DomainResult
import com.chessman.domain.model.GameHistoryRecord
import com.chessman.domain.model.GameMode
import com.chessman.domain.model.GameResultFilter
import kotlinx.coroutines.flow.Flow

/**
 * Pure domain contract for querying and managing local chess game history.
 */
interface GameHistoryRepository {
    fun observeAllGames(): Flow<DomainResult<List<GameHistoryRecord>>>

    fun observeRecentGames(limit: Int): Flow<DomainResult<List<GameHistoryRecord>>>

    fun observeGamesByResult(filter: GameResultFilter): Flow<DomainResult<List<GameHistoryRecord>>>

    fun observeGamesByMode(mode: GameMode): Flow<DomainResult<List<GameHistoryRecord>>>

    suspend fun getGameById(gameId: String): DomainResult<GameHistoryRecord>

    suspend fun saveGame(record: GameHistoryRecord): DomainResult<Unit>

    suspend fun updateGame(record: GameHistoryRecord): DomainResult<Unit>

    suspend fun deleteGame(gameId: String): DomainResult<Unit>

    suspend fun deleteAllHistory(): DomainResult<Unit>
}
