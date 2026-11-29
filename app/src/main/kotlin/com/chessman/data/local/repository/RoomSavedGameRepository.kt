package com.chessman.data.local.repository

import com.chessman.data.local.dao.SavedGameDao
import com.chessman.data.local.mapper.GameHistoryMapper
import com.chessman.data.local.mapper.SavedGameMapper
import com.chessman.domain.common.DomainError
import com.chessman.domain.common.DomainResult
import com.chessman.domain.model.ChessGame
import com.chessman.domain.model.SavedGameSummary
import com.chessman.domain.repository.SavedGameRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RoomSavedGameRepository @Inject constructor(
    private val savedGameDao: SavedGameDao,
) : SavedGameRepository {

    override fun observeSavedGames(): Flow<DomainResult<List<SavedGameSummary>>> =
        savedGameDao.observeAllWithGame().mapAsDomainResult("observeSavedGames") { list ->
            mapListResults(list, SavedGameMapper::toSummary)
        }

    override suspend fun saveGame(
        game: ChessGame,
        localPlayerId: String?,
        savedAtEpochMillis: Long,
    ): DomainResult<Unit> = runPersistenceOperation("saveUnfinishedGame") {
        if (game.status.isTerminal) {
            return@runPersistenceOperation DomainResult.Failure(
                DomainError.Validation("Cannot save finished game (${game.status}) as an unfinished game"),
            )
        }
        if (savedAtEpochMillis < 0L) {
            return@runPersistenceOperation DomainResult.Failure(
                DomainError.Validation("savedAtEpochMillis must be non-negative"),
            )
        }
        val gameEntity = GameHistoryMapper.fromChessGame(
            game = game,
            localPlayerId = localPlayerId,
        )
        val savedEntity = SavedGameMapper.toSavedEntity(
            game = game,
            savedAtEpochMillis = savedAtEpochMillis,
        )
        savedGameDao.saveUnfinishedGame(gameEntity, savedEntity)
        DomainResult.Success(Unit)
    }

    override suspend fun loadGame(gameId: String): DomainResult<ChessGame> =
        runPersistenceOperation("loadSavedGame") {
            if (gameId.isBlank()) {
                return@runPersistenceOperation DomainResult.Failure(
                    DomainError.Validation("Game id must not be blank"),
                )
            }
            val withGame = savedGameDao.findWithGameById(gameId)
                ?: return@runPersistenceOperation DomainResult.Failure(
                    DomainError.NotFound("Saved game '$gameId' not found"),
                )
            SavedGameMapper.toDomainGame(withGame)
        }

    override suspend fun deleteSavedGame(gameId: String): DomainResult<Unit> =
        runPersistenceOperation("deleteSavedGame") {
            if (gameId.isBlank()) {
                return@runPersistenceOperation DomainResult.Failure(
                    DomainError.Validation("Game id must not be blank"),
                )
            }
            savedGameDao.deleteById(gameId)
            DomainResult.Success(Unit)
        }

    override suspend fun completeGame(
        game: ChessGame,
        localPlayerId: String?,
        pgn: String?,
        durationMillis: Long?,
    ): DomainResult<Unit> = runPersistenceOperation("completeSavedGame") {
        if (!game.status.isTerminal) {
            return@runPersistenceOperation DomainResult.Failure(
                DomainError.Validation("Cannot finalize non-terminal game (${game.status})"),
            )
        }
        val completedEntity = GameHistoryMapper.fromChessGame(
            game = game,
            localPlayerId = localPlayerId,
            pgn = pgn,
            durationMillis = durationMillis,
        )
        savedGameDao.finalizeCompletedGame(completedEntity)
        DomainResult.Success(Unit)
    }
}
