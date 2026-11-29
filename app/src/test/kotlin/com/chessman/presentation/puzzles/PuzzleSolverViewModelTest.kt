package com.chessman.presentation.puzzles

import androidx.lifecycle.SavedStateHandle
import com.chessman.core.common.TimeProvider
import com.chessman.data.puzzle.PuzzleCatalog
import com.chessman.data.puzzle.PuzzleSessionProgress
import com.chessman.domain.common.DomainResult
import com.chessman.domain.model.AppLanguage
import com.chessman.domain.model.AppSettings
import com.chessman.domain.model.AppThemeMode
import com.chessman.domain.model.BoardTheme
import com.chessman.domain.model.ChessDifficulty
import com.chessman.domain.model.GameMode
import com.chessman.domain.model.LocalPlayerProfile
import com.chessman.domain.model.PieceColor
import com.chessman.domain.model.PieceTheme
import com.chessman.domain.model.PlayerStatistics
import com.chessman.domain.model.Square
import com.chessman.domain.repository.AppSettingsRepository
import com.chessman.domain.repository.LocalPlayerRepository
import com.chessman.domain.repository.PlayerStatisticsRepository
import com.chessman.domain.usecase.EnsureLocalPlayerUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PuzzleSolverViewModelTest {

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
    fun `solving puzzle updates statistics once per session and wrong move resets streak`() = runTest(testDispatcher) {
        val catalog = PuzzleCatalog()
        val progress = PuzzleSessionProgress()
        val statsRepo = FakePlayerStatisticsRepository()
        val playerRepo = FakeLocalPlayerRepository()
        val settingsRepo = FakeAppSettingsRepository()
        val timeProvider = object : TimeProvider {
            override fun currentTimeMillis(): Long = 10_000L
            override fun elapsedRealtimeMillis(): Long = 1_000L
        }

        val vm = PuzzleSolverViewModel(
            savedStateHandle = SavedStateHandle(mapOf(PuzzleSolverViewModel.PUZZLE_ID_ARG to "back_rank_rook")),
            puzzleCatalog = catalog,
            puzzleSessionProgress = progress,
            playerStatisticsRepository = statsRepo,
            ensureLocalPlayer = EnsureLocalPlayerUseCase(playerRepo),
            appSettingsRepository = settingsRepo,
            timeProvider = timeProvider,
        )
        advanceUntilIdle()

        // Request hint
        vm.requestHint()
        assertNotNull(vm.uiState.value.hint)
        assertEquals("a1", vm.uiState.value.hint?.fromAlgebraic)
        assertEquals("a8", vm.uiState.value.hint?.toAlgebraic)

        // Play wrong move first (a1 -> a2)
        vm.onSquareTapped(Square.fromAlgebraic("a1"))
        vm.onSquareTapped(Square.fromAlgebraic("a2"))
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isSolved)
        assertEquals(0, statsRepo.statsFlow.value.currentPuzzleStreak)

        // Play winning move (a1 -> a8)
        vm.onSquareTapped(Square.fromAlgebraic("a1"))
        vm.onSquareTapped(Square.fromAlgebraic("a8"))
        advanceUntilIdle()
        assertTrue(vm.uiState.value.isSolved)
        assertTrue("back_rank_rook" in progress.solved.value)
        assertEquals(1, statsRepo.statsFlow.value.puzzlesSolved)
        assertEquals(1, statsRepo.statsFlow.value.currentPuzzleStreak)

        // Restarting and re-solving same puzzle in same session does not double-count solved total
        vm.restart()
        vm.onSquareTapped(Square.fromAlgebraic("a1"))
        vm.onSquareTapped(Square.fromAlgebraic("a8"))
        advanceUntilIdle()
        assertTrue(vm.uiState.value.isSolved)
        assertEquals(1, statsRepo.statsFlow.value.puzzlesSolved)
    }

    private class FakePlayerStatisticsRepository : PlayerStatisticsRepository {
        val statsFlow = MutableStateFlow(PlayerStatistics())

        override fun observeStatistics(playerId: String): Flow<DomainResult<PlayerStatistics>> =
            MutableStateFlow(DomainResult.Success(statsFlow.value)).asStateFlow()

        override suspend fun getStatistics(playerId: String): DomainResult<PlayerStatistics> =
            DomainResult.Success(statsFlow.value)

        override suspend fun updateProgression(
            playerId: String,
            currentRating: Int?,
            puzzlesSolvedDelta: Int,
            puzzleSolvedCorrectly: Boolean?,
            updatedAtEpochMillis: Long,
        ): DomainResult<PlayerStatistics> {
            val prev = statsFlow.value
            val nextStreak = when (puzzleSolvedCorrectly) {
                true -> prev.currentPuzzleStreak + 1
                false -> 0
                null -> prev.currentPuzzleStreak
            }
            val updated = prev.copy(
                puzzlesSolved = prev.puzzlesSolved + puzzlesSolvedDelta,
                currentPuzzleStreak = nextStreak,
                bestPuzzleStreak = maxOf(prev.bestPuzzleStreak, nextStreak),
                updatedAtEpochMillis = updatedAtEpochMillis,
            )
            statsFlow.value = updated
            return DomainResult.Success(updated)
        }

        override suspend fun resetProgression(playerId: String, updatedAtEpochMillis: Long): DomainResult<Unit> =
            DomainResult.Success(Unit)
    }

    private class FakeLocalPlayerRepository : LocalPlayerRepository {
        private val flow = MutableStateFlow<DomainResult<LocalPlayerProfile?>>(DomainResult.Success(null))
        override fun observeLocalPlayer(playerId: String): Flow<DomainResult<LocalPlayerProfile?>> = flow.asStateFlow()
        override suspend fun getLocalPlayer(playerId: String): DomainResult<LocalPlayerProfile?> = flow.value
        override suspend fun saveLocalPlayer(profile: LocalPlayerProfile): DomainResult<Unit> {
            flow.value = DomainResult.Success(profile)
            return DomainResult.Success(Unit)
        }
        override suspend fun deleteLocalPlayer(playerId: String): DomainResult<Unit> = DomainResult.Success(Unit)
    }

    private class FakeAppSettingsRepository : AppSettingsRepository {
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
            difficulty: ChessDifficulty,
            humanColor: PieceColor,
            timeControlMinutes: Int?,
        ) {}
        override suspend fun resetSettings() {}
    }
}
