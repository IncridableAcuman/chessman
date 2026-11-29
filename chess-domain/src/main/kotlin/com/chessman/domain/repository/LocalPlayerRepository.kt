package com.chessman.domain.repository

import com.chessman.domain.common.DomainResult
import com.chessman.domain.model.LocalPlayerProfile
import kotlinx.coroutines.flow.Flow

/**
 * Pure domain contract for managing the on-device player profile.
 */
interface LocalPlayerRepository {
    fun observeLocalPlayer(
        playerId: String = LocalPlayerProfile.DEFAULT_ID,
    ): Flow<DomainResult<LocalPlayerProfile?>>

    suspend fun getLocalPlayer(
        playerId: String = LocalPlayerProfile.DEFAULT_ID,
    ): DomainResult<LocalPlayerProfile?>

    suspend fun saveLocalPlayer(profile: LocalPlayerProfile): DomainResult<Unit>

    suspend fun deleteLocalPlayer(playerId: String): DomainResult<Unit>
}
