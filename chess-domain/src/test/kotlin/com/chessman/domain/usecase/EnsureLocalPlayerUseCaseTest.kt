package com.chessman.domain.usecase

import com.chessman.domain.common.DomainResult
import com.chessman.domain.model.LocalPlayerProfile
import com.chessman.domain.repository.LocalPlayerRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EnsureLocalPlayerUseCaseTest {

    @Test
    fun `creates the default profile when none exists`() = runTest {
        val repository = FakeLocalPlayerRepository()
        val useCase = EnsureLocalPlayerUseCase(repository)

        val result = useCase(timestampEpochMillis = 1_000L)

        assertTrue(result is DomainResult.Success)
        val profile = (result as DomainResult.Success).value
        assertEquals(LocalPlayerProfile.DEFAULT_ID, profile.id)
        assertEquals(EnsureLocalPlayerUseCase.DEFAULT_DISPLAY_NAME, profile.displayName)
        assertEquals(1_000L, profile.createdAtEpochMillis)
        assertNotNull(repository.saved)
    }

    @Test
    fun `returns the existing profile without overwriting it`() = runTest {
        val existing = LocalPlayerProfile(
            id = LocalPlayerProfile.DEFAULT_ID,
            displayName = "Magnus",
            createdAtEpochMillis = 10L,
            updatedAtEpochMillis = 20L,
        )
        val repository = FakeLocalPlayerRepository(existing)
        val useCase = EnsureLocalPlayerUseCase(repository)

        val result = useCase(timestampEpochMillis = 5_000L)

        assertTrue(result is DomainResult.Success)
        assertEquals(existing, (result as DomainResult.Success).value)
        assertEquals(null, repository.saved)
    }

    private class FakeLocalPlayerRepository(
        private var profile: LocalPlayerProfile? = null,
    ) : LocalPlayerRepository {

        var saved: LocalPlayerProfile? = null

        override fun observeLocalPlayer(playerId: String): Flow<DomainResult<LocalPlayerProfile?>> =
            flowOf(DomainResult.Success(profile))

        override suspend fun getLocalPlayer(playerId: String): DomainResult<LocalPlayerProfile?> =
            DomainResult.Success(profile)

        override suspend fun saveLocalPlayer(profile: LocalPlayerProfile): DomainResult<Unit> {
            this.profile = profile
            saved = profile
            return DomainResult.Success(Unit)
        }

        override suspend fun deleteLocalPlayer(playerId: String): DomainResult<Unit> {
            profile = null
            return DomainResult.Success(Unit)
        }
    }
}
