package com.chessman.data.local.repository

import com.chessman.data.local.dao.GameDao
import com.chessman.data.local.dao.PlayerDao
import com.chessman.data.local.dao.PlayerStatisticsDao
import com.chessman.data.local.entity.GameEntity
import com.chessman.data.local.entity.PlayerStatisticsEntity
import com.chessman.data.local.mapper.GameHistoryMapper
import com.chessman.domain.common.DomainError
import com.chessman.domain.common.DomainResult
import com.chessman.domain.model.PlayerStatistics
import com.chessman.domain.repository.PlayerStatisticsRepository
import com.chessman.domain.usecase.CalculatePlayerStatisticsUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RoomPlayerStatisticsRepository @Inject constructor(
    private val playerDao: PlayerDao,
    private val gameDao: GameDao,
    private val playerStatisticsDao: PlayerStatisticsDao,
    private val calculatePlayerStatistics: CalculatePlayerStatisticsUseCase,
) : PlayerStatisticsRepository {

    override fun observeStatistics(playerId: String): Flow<DomainResult<PlayerStatistics>> {
        if (playerId.isBlank()) {
            return flowOf(
                DomainResult.Failure(DomainError.Validation("Player id must not be blank")),
            )
        }
        return combine(
            gameDao.observeCompletedGamesForPlayer(playerId),
            playerStatisticsDao.observeByPlayerId(playerId),
        ) { games, statsEntity ->
            buildStatisticsResult(playerId, games, statsEntity)
        }.catch { throwable ->
            if (throwable is CancellationException) throw throwable
            emit(
                DomainResult.Failure(
                    DomainError.Unexpected(
                        message = "Failed to observe statistics for '$playerId': ${throwable.message ?: throwable::class.simpleName}",
                        cause = throwable,
                    ),
                ),
            )
        }
    }

    override suspend fun getStatistics(playerId: String): DomainResult<PlayerStatistics> =
        runPersistenceOperation("getStatistics") {
            if (playerId.isBlank()) {
                return@runPersistenceOperation DomainResult.Failure(
                    DomainError.Validation("Player id must not be blank"),
                )
            }
            val games = gameDao.getCompletedGamesForPlayer(playerId)
            val statsEntity = playerStatisticsDao.findByPlayerId(playerId)
            buildStatisticsResult(playerId, games, statsEntity)
        }

    override suspend fun updateProgression(
        playerId: String,
        currentRating: Int?,
        puzzlesSolvedDelta: Int,
        puzzleSolvedCorrectly: Boolean?,
        updatedAtEpochMillis: Long,
    ): DomainResult<PlayerStatistics> = runPersistenceOperation("updateProgression") {
        if (playerId.isBlank()) {
            return@runPersistenceOperation DomainResult.Failure(
                DomainError.Validation("Player id must not be blank"),
            )
        }
        if (currentRating != null && currentRating < 0) {
            return@runPersistenceOperation DomainResult.Failure(
                DomainError.Validation("Rating must be non-negative, got $currentRating"),
            )
        }
        if (puzzlesSolvedDelta < 0) {
            return@runPersistenceOperation DomainResult.Failure(
                DomainError.Validation("puzzlesSolvedDelta must be non-negative, got $puzzlesSolvedDelta"),
            )
        }
        if (updatedAtEpochMillis < 0L) {
            return@runPersistenceOperation DomainResult.Failure(
                DomainError.Validation("updatedAtEpochMillis must be non-negative"),
            )
        }
        playerDao.findById(playerId)
            ?: return@runPersistenceOperation DomainResult.Failure(
                DomainError.NotFound("Player '$playerId' not found"),
            )

        val existing = playerStatisticsDao.findByPlayerId(playerId)
        val prevCurrentRating = existing?.currentRating ?: CalculatePlayerStatisticsUseCase.DEFAULT_RATING
        val nextCurrentRating = currentRating ?: prevCurrentRating
        val prevBestRating = existing?.bestRating ?: prevCurrentRating
        val nextBestRating = maxOf(prevBestRating, nextCurrentRating)

        val nextPuzzlesSolved = (existing?.puzzlesSolved ?: 0) + puzzlesSolvedDelta
        val prevCurrentStreak = existing?.currentPuzzleStreak ?: 0
        val nextCurrentStreak = when (puzzleSolvedCorrectly) {
            true -> prevCurrentStreak + 1
            false -> 0
            null -> prevCurrentStreak
        }
        val nextBestStreak = maxOf(existing?.bestPuzzleStreak ?: 0, nextCurrentStreak)

        val updatedEntity = PlayerStatisticsEntity(
            playerId = playerId,
            currentRating = nextCurrentRating,
            bestRating = nextBestRating,
            puzzlesSolved = nextPuzzlesSolved,
            currentPuzzleStreak = nextCurrentStreak,
            bestPuzzleStreak = nextBestStreak,
            updatedAtEpochMillis = updatedAtEpochMillis,
        )
        playerStatisticsDao.upsert(updatedEntity)

        val games = gameDao.getCompletedGamesForPlayer(playerId)
        buildStatisticsResult(playerId, games, updatedEntity)
    }

    override suspend fun resetProgression(
        playerId: String,
        updatedAtEpochMillis: Long,
    ): DomainResult<Unit> = runPersistenceOperation("resetProgression") {
        if (playerId.isBlank()) {
            return@runPersistenceOperation DomainResult.Failure(
                DomainError.Validation("Player id must not be blank"),
            )
        }
        if (updatedAtEpochMillis < 0L) {
            return@runPersistenceOperation DomainResult.Failure(
                DomainError.Validation("updatedAtEpochMillis must be non-negative"),
            )
        }
        playerDao.findById(playerId)
            ?: return@runPersistenceOperation DomainResult.Failure(
                DomainError.NotFound("Player '$playerId' not found"),
            )

        playerStatisticsDao.upsert(
            PlayerStatisticsEntity(
                playerId = playerId,
                currentRating = CalculatePlayerStatisticsUseCase.DEFAULT_RATING,
                bestRating = CalculatePlayerStatisticsUseCase.DEFAULT_RATING,
                puzzlesSolved = 0,
                currentPuzzleStreak = 0,
                bestPuzzleStreak = 0,
                updatedAtEpochMillis = updatedAtEpochMillis,
            ),
        )
        DomainResult.Success(Unit)
    }

    private fun buildStatisticsResult(
        playerId: String,
        games: List<GameEntity>,
        statsEntity: PlayerStatisticsEntity?,
    ): DomainResult<PlayerStatistics> {
        val records = when (val mapped = mapListResults(games, GameHistoryMapper::toDomain)) {
            is DomainResult.Success -> mapped.value
            is DomainResult.Failure -> return mapped
        }
        val currentRating = statsEntity?.currentRating ?: CalculatePlayerStatisticsUseCase.DEFAULT_RATING
        val peakRating = statsEntity?.bestRating ?: currentRating
        return DomainResult.Success(
            calculatePlayerStatistics(
                games = records,
                playerId = playerId,
                currentRating = currentRating,
                peakRating = peakRating,
                puzzlesSolved = statsEntity?.puzzlesSolved ?: 0,
                currentPuzzleStreak = statsEntity?.currentPuzzleStreak ?: 0,
                bestPuzzleStreak = statsEntity?.bestPuzzleStreak ?: 0,
                updatedAtEpochMillis = statsEntity?.updatedAtEpochMillis ?: 0L,
            ),
        )
    }
}
