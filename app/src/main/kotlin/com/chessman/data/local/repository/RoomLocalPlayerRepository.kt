package com.chessman.data.local.repository

import com.chessman.data.local.dao.PlayerDao
import com.chessman.data.local.mapper.LocalPlayerMapper
import com.chessman.domain.common.DomainError
import com.chessman.domain.common.DomainResult
import com.chessman.domain.model.LocalPlayerProfile
import com.chessman.domain.repository.LocalPlayerRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RoomLocalPlayerRepository @Inject constructor(
    private val playerDao: PlayerDao,
) : LocalPlayerRepository {

    override fun observeLocalPlayer(playerId: String): Flow<DomainResult<LocalPlayerProfile?>> {
        if (playerId.isBlank()) {
            return kotlinx.coroutines.flow.flowOf(
                DomainResult.Failure(DomainError.Validation("Player id must not be blank")),
            )
        }
        return playerDao.observeById(playerId).mapAsDomainResult("observeLocalPlayer") { entity ->
            if (entity == null) {
                DomainResult.Success(null)
            } else {
                DomainResult.Success(LocalPlayerMapper.toDomain(entity))
            }
        }
    }

    override suspend fun getLocalPlayer(playerId: String): DomainResult<LocalPlayerProfile?> =
        runPersistenceOperation("getLocalPlayer") {
            if (playerId.isBlank()) {
                return@runPersistenceOperation DomainResult.Failure(
                    DomainError.Validation("Player id must not be blank"),
                )
            }
            val entity = playerDao.findById(playerId)
            DomainResult.Success(entity?.let(LocalPlayerMapper::toDomain))
        }

    override suspend fun saveLocalPlayer(profile: LocalPlayerProfile): DomainResult<Unit> =
        runPersistenceOperation("saveLocalPlayer") {
            playerDao.upsert(LocalPlayerMapper.toEntity(profile))
            DomainResult.Success(Unit)
        }

    override suspend fun deleteLocalPlayer(playerId: String): DomainResult<Unit> =
        runPersistenceOperation("deleteLocalPlayer") {
            if (playerId.isBlank()) {
                return@runPersistenceOperation DomainResult.Failure(
                    DomainError.Validation("Player id must not be blank"),
                )
            }
            playerDao.deleteById(playerId)
            DomainResult.Success(Unit)
        }
}
