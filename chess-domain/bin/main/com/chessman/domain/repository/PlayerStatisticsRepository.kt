package com.chessman.domain.repository

import com.chessman.domain.common.DomainResult
import com.chessman.domain.model.LocalPlayerProfile
import com.chessman.domain.model.PlayerStatistics
import kotlinx.coroutines.flow.Flow

/**
 * Pure domain contract for local player statistics.
 * Game counts (total/wins/losses/draws) are derived from persisted completed matches,
 * while rating and puzzle progression metrics are persisted directly.
 */
interface PlayerStatisticsRepository {
    fun observeStatistics(
        playerId: String = LocalPlayerProfile.DEFAULT_ID,
    ): Flow<DomainResult<PlayerStatistics>>

    suspend fun getStatistics(
        playerId: String = LocalPlayerProfile.DEFAULT_ID,
    ): DomainResult<PlayerStatistics>

    suspend fun updateProgression(
        playerId: String = LocalPlayerProfile.DEFAULT_ID,
        currentRating: Int? = null,
        puzzlesSolvedDelta: Int = 0,
        puzzleSolvedCorrectly: Boolean? = null,
        updatedAtEpochMillis: Long,
    ): DomainResult<PlayerStatistics>

    suspend fun resetProgression(
        playerId: String = LocalPlayerProfile.DEFAULT_ID,
        updatedAtEpochMillis: Long,
    ): DomainResult<Unit>
}
