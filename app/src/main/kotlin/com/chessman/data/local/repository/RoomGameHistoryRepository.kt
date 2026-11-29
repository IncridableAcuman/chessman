package com.chessman.data.local.repository

import com.chessman.data.local.dao.GameDao
import com.chessman.data.local.entity.StoredGameResultType
import com.chessman.data.local.mapper.GameHistoryMapper
import com.chessman.domain.common.DomainError
import com.chessman.domain.common.DomainResult
import com.chessman.domain.model.GameHistoryRecord
import com.chessman.domain.model.GameMode
import com.chessman.domain.model.GameResultFilter
import com.chessman.domain.repository.GameHistoryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RoomGameHistoryRepository @Inject constructor(
    private val gameDao: GameDao,
) : GameHistoryRepository {

    override fun observeAllGames(): Flow<DomainResult<List<GameHistoryRecord>>> =
        gameDao.observeAllOrderedByDate().mapAsDomainResult("observeAllGames") { entities ->
            mapListResults(entities, GameHistoryMapper::toDomain)
        }

    override fun observeRecentGames(limit: Int): Flow<DomainResult<List<GameHistoryRecord>>> {
        if (limit <= 0) {
            return flowOf(
                DomainResult.Failure(DomainError.Validation("Recent games limit must be > 0, got $limit")),
            )
        }
        return gameDao.observeRecentGames(limit).mapAsDomainResult("observeRecentGames") { entities ->
            mapListResults(entities, GameHistoryMapper::toDomain)
        }
    }

    override fun observeGamesByResult(filter: GameResultFilter): Flow<DomainResult<List<GameHistoryRecord>>> {
        val storedType = when (filter) {
            GameResultFilter.ONGOING -> StoredGameResultType.ONGOING
            GameResultFilter.WIN -> StoredGameResultType.WIN
            GameResultFilter.DRAW -> StoredGameResultType.DRAW
        }
        return gameDao.observeByResultType(storedType).mapAsDomainResult("observeGamesByResult") { entities ->
            mapListResults(entities, GameHistoryMapper::toDomain)
        }
    }

    override fun observeGamesByMode(mode: GameMode): Flow<DomainResult<List<GameHistoryRecord>>> =
        gameDao.observeByMode(mode).mapAsDomainResult("observeGamesByMode") { entities ->
            mapListResults(entities, GameHistoryMapper::toDomain)
        }

    override suspend fun getGameById(gameId: String): DomainResult<GameHistoryRecord> =
        runPersistenceOperation("getGameById") {
            if (gameId.isBlank()) {
                return@runPersistenceOperation DomainResult.Failure(
                    DomainError.Validation("Game id must not be blank"),
                )
            }
            val entity = gameDao.findById(gameId)
                ?: return@runPersistenceOperation DomainResult.Failure(
                    DomainError.NotFound("Game '$gameId' not found"),
                )
            GameHistoryMapper.toDomain(entity)
        }

    override suspend fun saveGame(record: GameHistoryRecord): DomainResult<Unit> =
        runPersistenceOperation("saveGame") {
            gameDao.upsert(GameHistoryMapper.toEntity(record))
            DomainResult.Success(Unit)
        }

    override suspend fun updateGame(record: GameHistoryRecord): DomainResult<Unit> =
        runPersistenceOperation("updateGame") {
            val updatedRows = gameDao.update(GameHistoryMapper.toEntity(record))
            if (updatedRows == 0) {
                DomainResult.Failure(DomainError.NotFound("Game '${record.gameId}' not found for update"))
            } else {
                DomainResult.Success(Unit)
            }
        }

    override suspend fun deleteGame(gameId: String): DomainResult<Unit> =
        runPersistenceOperation("deleteGame") {
            if (gameId.isBlank()) {
                return@runPersistenceOperation DomainResult.Failure(
                    DomainError.Validation("Game id must not be blank"),
                )
            }
            gameDao.deleteById(gameId)
            DomainResult.Success(Unit)
        }

    override suspend fun deleteAllHistory(): DomainResult<Unit> =
        runPersistenceOperation("deleteAllHistory") {
            gameDao.deleteAll()
            DomainResult.Success(Unit)
        }
}
