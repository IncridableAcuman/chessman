package com.chessman.presentation.home

import com.chessman.core.auth.AuthGateway
import com.chessman.core.auth.AuthSubmissionError
import com.chessman.core.auth.AuthSubmissionResult
import com.chessman.core.entry.EntrySessionState
import com.chessman.core.entry.FakeEntryPreferencesRepository
import com.chessman.core.entry.LocalSessionType
import com.chessman.domain.common.DomainResult
import com.chessman.domain.model.AppLanguage
import com.chessman.domain.model.AppSettings
import com.chessman.domain.model.AppThemeMode
import com.chessman.domain.model.BoardTheme
import com.chessman.domain.model.ChessGame
import com.chessman.domain.model.ChessPlayer
import com.chessman.domain.model.ChessPosition
import com.chessman.domain.model.GameMode
import com.chessman.domain.model.PieceColor
import com.chessman.domain.model.PieceTheme
import com.chessman.domain.model.SavedGameSummary
import com.chessman.domain.repository.AppSettingsRepository
import com.chessman.domain.repository.SavedGameRepository
import com.chessman.presentation.game.TimeControlOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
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
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `home viewModel launches local two-player, practice, and resume saved game`() = runTest(testDispatcher) {
        val entryRepo = FakeEntryPreferencesRepository(
            EntrySessionState(onboardingCompleted = true, sessionType = LocalSessionType.GUEST),
        )
        val summary = SavedGameSummary(
            gameId = "saved-7",
            mode = GameMode.LOCAL_MULTIPLAYER,
            whitePlayer = ChessPlayer.human("w", "White", PieceColor.WHITE),
            blackPlayer = ChessPlayer.human("b", "Black", PieceColor.BLACK),
            currentFen = ChessPosition.INITIAL_FEN,
            activeColor = PieceColor.BLACK,
            halfmoveClock = 0,
            fullmoveNumber = 1,
            moveCount = 3,
            savedAtEpochMillis = 5_000L,
        )
        val savedRepo = StubSavedGameRepository(listOf(summary))
        val settingsRepo = StubSettingsRepository()
        val vm = HomeViewModel(entryRepo, savedRepo, settingsRepo)

        val collectJob = launch { vm.uiState.collect {} }
        val effects = mutableListOf<HomeEffect>()
        val effectsJob = launch { vm.effects.collect { effects.add(it) } }
        advanceUntilIdle()

        assertEquals(listOf(summary), vm.uiState.value.savedGames)

        vm.selectTimeControl(TimeControlOption.FIFTEEN_MINUTES)
        vm.openAiSetup()
        vm.startLocalTwoPlayer()
        vm.startLocalPractice()
        vm.resumeSavedGame(summary)
        advanceUntilIdle()

        assertEquals(
            listOf(
                HomeEffect.NavigateToAiSetup,
                HomeEffect.NavigateToGame(GameMode.LOCAL_MULTIPLAYER, null, TimeControlOption.FIFTEEN_MINUTES),
                HomeEffect.NavigateToGame(GameMode.LOCAL_PRACTICE, null, TimeControlOption.UNLIMITED),
                HomeEffect.NavigateToGame(GameMode.LOCAL_MULTIPLAYER, "saved-7", TimeControlOption.UNLIMITED),
            ),
            effects,
        )

        vm.deleteSavedGame("saved-7")
        advanceUntilIdle()
        assertEquals(emptyList<SavedGameSummary>(), vm.uiState.value.savedGames)

        vm.toggleTheme(currentlyDark = true)
        vm.signOutToLogin()
        vm.replayOnboarding()
        advanceUntilIdle()
        assertEquals(false, entryRepo.entryState.first().darkThemeOverride)
        assertEquals(LocalSessionType.NONE, entryRepo.entryState.first().sessionType)
        assertFalse(entryRepo.entryState.first().onboardingCompleted)
        assertEquals(
            listOf(
                HomeEffect.NavigateToAiSetup,
                HomeEffect.NavigateToGame(GameMode.LOCAL_MULTIPLAYER, null, TimeControlOption.FIFTEEN_MINUTES),
                HomeEffect.NavigateToGame(GameMode.LOCAL_PRACTICE, null, TimeControlOption.UNLIMITED),
                HomeEffect.NavigateToGame(GameMode.LOCAL_MULTIPLAYER, "saved-7", TimeControlOption.UNLIMITED),
                HomeEffect.NavigateToLogin,
                HomeEffect.NavigateToOnboarding,
            ),
            effects,
        )

        collectJob.cancel()
        effectsJob.cancel()
    }

    @Test
    fun `home viewModel exposes authenticated username and revokes token on sign out`() = runTest(testDispatcher) {
        val entryRepo = FakeEntryPreferencesRepository(
            EntrySessionState(
                onboardingCompleted = true,
                sessionType = LocalSessionType.AUTHENTICATED,
                authToken = "token-xyz",
                authenticatedUserId = "u-1",
                authenticatedUsername = "uz_chess",
                authenticatedEmail = "uz@chessman.app",
            ),
        )
        var loggedOutToken: String? = null
        val authGateway = object : AuthGateway {
            override suspend fun login(identifier: String, password: String) =
                AuthSubmissionResult.Failure(AuthSubmissionError.BackendUnavailable)

            override suspend fun register(username: String, email: String, password: String) =
                AuthSubmissionResult.Failure(AuthSubmissionError.BackendUnavailable)

            override suspend fun logout(token: String) {
                loggedOutToken = token
            }
        }
        val vm = HomeViewModel(
            entryPreferencesRepository = entryRepo,
            savedGameRepository = StubSavedGameRepository(emptyList()),
            appSettingsRepository = StubSettingsRepository(),
            authGateway = authGateway,
        )
        val collectJob = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        assertEquals("uz_chess", vm.uiState.value.authenticatedUsername)

        vm.signOutToLogin()
        advanceUntilIdle()

        assertEquals("token-xyz", loggedOutToken)
        assertEquals(LocalSessionType.NONE, entryRepo.entryState.first().sessionType)
        collectJob.cancel()
    }

    private class StubSavedGameRepository(initial: List<SavedGameSummary>) : SavedGameRepository {
        private val flow = MutableStateFlow<DomainResult<List<SavedGameSummary>>>(DomainResult.Success(initial))
        override fun observeSavedGames(): Flow<DomainResult<List<SavedGameSummary>>> = flow.asStateFlow()
        override suspend fun saveGame(game: ChessGame, localPlayerId: String?, savedAtEpochMillis: Long) =
            DomainResult.Success(Unit)
        override suspend fun loadGame(gameId: String): DomainResult<ChessGame> =
            throw UnsupportedOperationException()
        override suspend fun deleteSavedGame(gameId: String): DomainResult<Unit> {
            val current = (flow.value as DomainResult.Success).value.filterNot { it.gameId == gameId }
            flow.value = DomainResult.Success(current)
            return DomainResult.Success(Unit)
        }
        override suspend fun completeGame(game: ChessGame, localPlayerId: String?, pgn: String?, durationMillis: Long?) =
            DomainResult.Success(Unit)
    }

    private class StubSettingsRepository : AppSettingsRepository {
        private val flow = MutableStateFlow(AppSettings())
        override val settings: Flow<AppSettings> = flow.asStateFlow()
        override suspend fun setThemeMode(themeMode: AppThemeMode) {}
        override suspend fun setLanguage(language: AppLanguage) {}
        override suspend fun setSoundEnabled(enabled: Boolean) {}
        override suspend fun setBoardTheme(boardTheme: BoardTheme) {}
        override suspend fun setPieceTheme(pieceTheme: PieceTheme) {}
        override suspend fun setCoordinatesEnabled(enabled: Boolean) {}
        override suspend fun setLegalMoveHintsEnabled(enabled: Boolean) {}
        override suspend fun setLastSelectedGameMode(gameMode: GameMode) {}
        override suspend fun setAiSetupPreferences(
            difficulty: com.chessman.domain.model.ChessDifficulty,
            humanColor: com.chessman.domain.model.PieceColor,
            timeControlMinutes: Int?,
        ) {}
        override suspend fun resetSettings() {}
    }
}
