package com.chessman.core.entry

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.chessman.core.auth.AuthGateway
import com.chessman.core.auth.AuthSubmissionError
import com.chessman.core.auth.AuthSubmissionResult
import com.chessman.core.auth.AuthenticatedSession
import com.chessman.core.auth.AuthenticatedUser
import com.chessman.core.navigation.ChessmanRoute
import com.chessman.presentation.splash.SplashEffect
import com.chessman.presentation.splash.SplashViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

internal class FakeEntryPreferencesRepository(
    initialState: EntrySessionState = EntrySessionState(),
) : EntryPreferencesRepository {
    private val state = MutableStateFlow(initialState)
    override val entryState: Flow<EntrySessionState> = state

    override suspend fun setOnboardingCompleted(completed: Boolean) {
        state.value = state.value.copy(onboardingCompleted = completed)
    }

    override suspend fun saveGuestSession(rememberedIdentifier: String?) {
        state.value = state.value.copy(
            onboardingCompleted = true,
            sessionType = LocalSessionType.GUEST,
            rememberedIdentifier = rememberedIdentifier ?: state.value.rememberedIdentifier,
            authToken = null,
            authenticatedUserId = null,
            authenticatedUsername = null,
            authenticatedEmail = null,
            authenticatedRating = null,
        )
    }

    override suspend fun saveAuthenticatedSession(
        token: String,
        userId: String,
        username: String,
        email: String,
        rememberedIdentifier: String?,
        rating: Int?,
    ) {
        state.value = state.value.copy(
            onboardingCompleted = true,
            sessionType = LocalSessionType.AUTHENTICATED,
            authToken = token,
            authenticatedUserId = userId,
            authenticatedUsername = username,
            authenticatedEmail = email,
            authenticatedRating = rating,
            rememberedIdentifier = rememberedIdentifier ?: state.value.rememberedIdentifier,
        )
    }

    override suspend fun updateRememberedIdentifier(identifier: String?) {
        state.value = state.value.copy(
            rememberedIdentifier = identifier?.trim()?.takeIf { it.isNotEmpty() },
        )
    }

    override suspend fun setDarkThemeOverride(darkTheme: Boolean?) {
        state.value = state.value.copy(darkThemeOverride = darkTheme)
    }

    override suspend fun clearSession() {
        state.value = state.value.copy(
            sessionType = LocalSessionType.NONE,
            authToken = null,
            authenticatedUserId = null,
            authenticatedUsername = null,
            authenticatedEmail = null,
            authenticatedRating = null,
        )
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class StartupDestinationAndSplashTest {

    private val testDispatcher = StandardTestDispatcher()

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `startup resolver routes first launch, returning logged-out, and returning guest users`() {
        val resolver = ResolveStartupDestinationUseCase()

        assertEquals(
            ChessmanRoute.Onboarding,
            resolver(EntrySessionState(onboardingCompleted = false, sessionType = LocalSessionType.NONE)),
        )
        assertEquals(
            ChessmanRoute.Login,
            resolver(EntrySessionState(onboardingCompleted = true, sessionType = LocalSessionType.NONE)),
        )
        assertEquals(
            ChessmanRoute.Home,
            resolver(EntrySessionState(onboardingCompleted = true, sessionType = LocalSessionType.GUEST)),
        )
        assertEquals(
            ChessmanRoute.Home,
            resolver(EntrySessionState(onboardingCompleted = true, sessionType = LocalSessionType.AUTHENTICATED)),
        )
    }

    @Test
    fun `splash viewModel resolves destination deterministically and emits once`() = runTest(testDispatcher) {
        val repo = FakeEntryPreferencesRepository(
            EntrySessionState(onboardingCompleted = true, sessionType = LocalSessionType.NONE),
        )
        val viewModel = SplashViewModel(repo, ResolveStartupDestinationUseCase()).apply {
            minRevealMillis = 0L
        }

        val emitted = mutableListOf<SplashEffect>()
        val collectJob = launch { viewModel.effects.collect { emitted.add(it) } }

        viewModel.startResolution()
        viewModel.startResolution() // duplicate invocation ignored
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isResolving)
        assertEquals(listOf(SplashEffect.NavigateTo(ChessmanRoute.Login)), emitted)
        assertEquals(true, repo.entryState.first().onboardingCompleted)
        collectJob.cancel()
    }

    @Test
    fun `splash viewModel routes first launch to onboarding and returning guest to home`() = runTest(testDispatcher) {
        val firstLaunchRepo = FakeEntryPreferencesRepository(EntrySessionState())
        val firstLaunchVm = SplashViewModel(firstLaunchRepo, ResolveStartupDestinationUseCase()).apply {
            minRevealMillis = 0L
        }
        val firstEmitted = mutableListOf<SplashEffect>()
        val firstJob = launch { firstLaunchVm.effects.collect { firstEmitted.add(it) } }
        firstLaunchVm.startResolution()
        advanceUntilIdle()
        assertEquals(listOf(SplashEffect.NavigateTo(ChessmanRoute.Onboarding)), firstEmitted)
        firstJob.cancel()

        val guestRepo = FakeEntryPreferencesRepository(
            EntrySessionState(onboardingCompleted = true, sessionType = LocalSessionType.GUEST),
        )
        val guestVm = SplashViewModel(guestRepo, ResolveStartupDestinationUseCase()).apply {
            minRevealMillis = 0L
        }
        val guestEmitted = mutableListOf<SplashEffect>()
        val guestJob = launch { guestVm.effects.collect { guestEmitted.add(it) } }
        guestVm.startResolution()
        advanceUntilIdle()
        assertEquals(listOf(SplashEffect.NavigateTo(ChessmanRoute.Home)), guestEmitted)
        guestJob.cancel()
    }

    @Test
    fun `datastore entry preferences repository persists and clears entry state`() = runTest(testDispatcher) {
        val prefsFile = File(tempFolder.newFolder("ds"), "entry.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { prefsFile },
        )
        val repository = DataStoreEntryPreferencesRepository(dataStore)

        val initial = repository.entryState.first()
        assertFalse(initial.onboardingCompleted)
        assertEquals(LocalSessionType.NONE, initial.sessionType)
        assertNull(initial.rememberedIdentifier)
        assertNull(initial.darkThemeOverride)

        repository.setOnboardingCompleted(true)
        repository.updateRememberedIdentifier("  gm_user  ")
        repository.setDarkThemeOverride(false)
        repository.saveGuestSession()

        val updated = repository.entryState.first()
        assertTrue(updated.onboardingCompleted)
        assertEquals(LocalSessionType.GUEST, updated.sessionType)
        assertEquals("gm_user", updated.rememberedIdentifier)
        assertEquals(false, updated.darkThemeOverride)

        repository.clearSession()
        val cleared = repository.entryState.first()
        assertEquals(LocalSessionType.NONE, cleared.sessionType)
        assertTrue(cleared.onboardingCompleted)

        repository.saveAuthenticatedSession(
            token = "jwt-token-123",
            userId = "user-uuid-1",
            username = "grandmaster_uz",
            email = "gm@chessman.app",
            rememberedIdentifier = "gm@chessman.app",
        )
        val authed = repository.entryState.first()
        assertEquals(LocalSessionType.AUTHENTICATED, authed.sessionType)
        assertEquals("jwt-token-123", authed.authToken)
        assertEquals("user-uuid-1", authed.authenticatedUserId)
        assertEquals("grandmaster_uz", authed.authenticatedUsername)
        assertEquals("gm@chessman.app", authed.authenticatedEmail)

        repository.clearSession()
        val afterLogout = repository.entryState.first()
        assertEquals(LocalSessionType.NONE, afterLogout.sessionType)
        assertNull(afterLogout.authToken)
        assertNull(afterLogout.authenticatedUsername)
        assertNull(afterLogout.authenticatedRating)
    }

    @Test
    fun `splash viewModel validates authenticated session with backend`() = runTest(testDispatcher) {
        val validRepo = FakeEntryPreferencesRepository(
            EntrySessionState(
                onboardingCompleted = true,
                sessionType = LocalSessionType.AUTHENTICATED,
                authToken = "active-jwt",
                authenticatedUserId = "u-1",
                authenticatedUsername = "old_name",
                authenticatedEmail = "old@chessman.app",
            ),
        )
        val refreshingGateway = object : AuthGateway {
            override suspend fun login(identifier: String, password: String) =
                AuthSubmissionResult.Failure(AuthSubmissionError.BackendUnavailable)

            override suspend fun register(username: String, email: String, password: String) =
                AuthSubmissionResult.Failure(AuthSubmissionError.BackendUnavailable)

            override suspend fun getCurrentUser(token: String) = AuthSubmissionResult.Success(
                AuthenticatedSession(
                    token = token,
                    user = AuthenticatedUser(
                        id = "u-1",
                        username = "gm_refreshed",
                        email = "gm@chessman.app",
                        rating = 1450,
                        createdAt = "2026-12-01T00:00:00Z",
                    ),
                ),
            )
        }
        val validVm = SplashViewModel(validRepo, ResolveStartupDestinationUseCase(), refreshingGateway).apply {
            minRevealMillis = 0L
        }
        val validEmitted = mutableListOf<SplashEffect>()
        val validJob = launch { validVm.effects.collect { validEmitted.add(it) } }
        validVm.startResolution()
        advanceUntilIdle()
        assertEquals(listOf(SplashEffect.NavigateTo(ChessmanRoute.Home)), validEmitted)
        assertEquals("gm_refreshed", validRepo.entryState.first().authenticatedUsername)
        assertEquals(1450, validRepo.entryState.first().authenticatedRating)
        validJob.cancel()

        // Revoked / expired token clears session and routes to Login.
        val revokedRepo = FakeEntryPreferencesRepository(
            EntrySessionState(
                onboardingCompleted = true,
                sessionType = LocalSessionType.AUTHENTICATED,
                authToken = "revoked-jwt",
                authenticatedUserId = "u-1",
                authenticatedUsername = "gm_refreshed",
            ),
        )
        val revokingGateway = object : AuthGateway {
            override suspend fun login(identifier: String, password: String) =
                AuthSubmissionResult.Failure(AuthSubmissionError.BackendUnavailable)

            override suspend fun register(username: String, email: String, password: String) =
                AuthSubmissionResult.Failure(AuthSubmissionError.BackendUnavailable)

            override suspend fun getCurrentUser(token: String) =
                AuthSubmissionResult.Failure(AuthSubmissionError.Unauthorized)
        }
        val revokedVm = SplashViewModel(revokedRepo, ResolveStartupDestinationUseCase(), revokingGateway).apply {
            minRevealMillis = 0L
        }
        val revokedEmitted = mutableListOf<SplashEffect>()
        val revokedJob = launch { revokedVm.effects.collect { revokedEmitted.add(it) } }
        revokedVm.startResolution()
        advanceUntilIdle()
        assertEquals(listOf(SplashEffect.NavigateTo(ChessmanRoute.Login)), revokedEmitted)
        assertEquals(LocalSessionType.NONE, revokedRepo.entryState.first().sessionType)
        assertNull(revokedRepo.entryState.first().authToken)
        revokedJob.cancel()
    }
}
