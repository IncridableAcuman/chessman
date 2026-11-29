package com.chessman.presentation.ai

import com.chessman.domain.model.AppLanguage
import com.chessman.domain.model.AppSettings
import com.chessman.domain.model.AppThemeMode
import com.chessman.domain.model.BoardTheme
import com.chessman.domain.model.ChessDifficulty
import com.chessman.domain.model.GameMode
import com.chessman.domain.model.PieceColor
import com.chessman.domain.model.PieceTheme
import com.chessman.domain.repository.AppSettingsRepository
import com.chessman.presentation.game.TimeControlOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlin.random.Random

@OptIn(ExperimentalCoroutinesApi::class)
class AiSetupViewModelTest {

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
    fun `defaults to Medium, White, and 10 minutes when no prior preferences stored`() = runTest(testDispatcher) {
        val repo = FakeSettingsRepository(AppSettings())
        val vm = AiSetupViewModel(repo)
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals(ChessDifficulty.MEDIUM, state.selectedDifficulty)
        assertEquals(AiColorChoice.WHITE, state.selectedColor)
        assertEquals(TimeControlOption.TEN_MINUTES, state.selectedTimeControl)
        assertFalse(state.isStarting)
    }

    @Test
    fun `restores persisted AI preferences and saves updated choices on start`() = runTest(testDispatcher) {
        val repo = FakeSettingsRepository(
            AppSettings(
                lastAiDifficulty = ChessDifficulty.HARD,
                lastAiHumanColor = PieceColor.BLACK,
                lastAiTimeControlMinutes = 5,
            ),
        )
        val vm = AiSetupViewModel(repo)
        val effects = mutableListOf<AiSetupEffect>()
        val job = launch { vm.effects.collect { effects.add(it) } }
        advanceUntilIdle()

        assertEquals(ChessDifficulty.HARD, vm.uiState.value.selectedDifficulty)
        assertEquals(AiColorChoice.BLACK, vm.uiState.value.selectedColor)
        assertEquals(TimeControlOption.FIVE_MINUTES, vm.uiState.value.selectedTimeControl)

        vm.selectDifficulty(ChessDifficulty.EXPERT)
        vm.selectColor(AiColorChoice.RANDOM)
        vm.selectTimeControl(TimeControlOption.UNLIMITED)
        vm.startMatch(random = Random(0))
        advanceUntilIdle()

        assertEquals(1, effects.size)
        val launchRequest = (effects.single() as AiSetupEffect.StartAiMatch).launchRequest
        assertEquals(GameMode.VS_AI, launchRequest.mode)
        assertEquals(ChessDifficulty.EXPERT, launchRequest.aiDifficulty)
        assertEquals(null, launchRequest.timeMinutes)
        assertTrue(launchRequest.humanColor == PieceColor.WHITE || launchRequest.humanColor == PieceColor.BLACK)

        val persisted = repo.flow.value
        assertEquals(ChessDifficulty.EXPERT, persisted.lastAiDifficulty)
        assertEquals(launchRequest.humanColor, persisted.lastAiHumanColor)
        assertEquals(null, persisted.lastAiTimeControlMinutes)

        job.cancel()
    }

    private class FakeSettingsRepository(initial: AppSettings) : AppSettingsRepository {
        val flow = MutableStateFlow(initial)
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
        ) {
            flow.value = flow.value.copy(
                lastAiDifficulty = difficulty,
                lastAiHumanColor = humanColor,
                lastAiTimeControlMinutes = timeControlMinutes,
            )
        }
        override suspend fun resetSettings() {
            flow.value = AppSettings()
        }
    }
}
