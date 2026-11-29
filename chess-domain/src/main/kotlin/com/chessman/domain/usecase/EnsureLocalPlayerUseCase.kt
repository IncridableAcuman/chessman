package com.chessman.domain.usecase

import com.chessman.domain.common.DomainResult
import com.chessman.domain.model.LocalPlayerProfile
import com.chessman.domain.repository.LocalPlayerRepository

/**
 * Guarantees that the on-device player profile exists, creating it on first use.
 * Statistics and puzzle progression rows reference the local player, so profile,
 * history, and puzzle screens all rely on this use case instead of duplicating
 * the "create if missing" logic.
 */
class EnsureLocalPlayerUseCase(
    private val localPlayerRepository: LocalPlayerRepository,
) {

    suspend operator fun invoke(
        displayName: String = DEFAULT_DISPLAY_NAME,
        timestampEpochMillis: Long = 0L,
    ): DomainResult<LocalPlayerProfile> {
        return when (val existing = localPlayerRepository.getLocalPlayer()) {
            is DomainResult.Failure -> existing
            is DomainResult.Success -> existing.value?.let { DomainResult.Success(it) }
                ?: createProfile(displayName, timestampEpochMillis)
        }
    }

    private suspend fun createProfile(
        displayName: String,
        timestampEpochMillis: Long,
    ): DomainResult<LocalPlayerProfile> {
        val safeTimestamp = timestampEpochMillis.coerceAtLeast(0L)
        val profile = LocalPlayerProfile(
            id = LocalPlayerProfile.DEFAULT_ID,
            displayName = displayName.ifBlank { DEFAULT_DISPLAY_NAME },
            createdAtEpochMillis = safeTimestamp,
            updatedAtEpochMillis = safeTimestamp,
        )
        return when (val saved = localPlayerRepository.saveLocalPlayer(profile)) {
            is DomainResult.Failure -> saved
            is DomainResult.Success -> DomainResult.Success(profile)
        }
    }

    companion object {
        const val DEFAULT_DISPLAY_NAME: String = "Chessman Player"
    }
}
