package com.chessman.presentation.settings

import com.chessman.domain.model.AppLanguage
import com.chessman.domain.model.AppSettings
import com.chessman.domain.model.AppThemeMode
import com.chessman.domain.model.BoardTheme
import com.chessman.domain.model.ChessDifficulty
import com.chessman.domain.model.GameMode
import com.chessman.domain.model.PieceColor
import com.chessman.domain.model.PieceTheme
import com.chessman.domain.repository.AppSettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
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

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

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
    fun `settings viewmodel persists each preference and resets to defaults`() = runTest(testDispatcher) {
        val repository = FakeAppSettingsRepository()
        val viewModel = SettingsViewModel(repository)
        backgroundScope.launch { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.setThemeMode(AppThemeMode.DARK)
        viewModel.setLanguage(AppLanguage.RU)
        viewModel.setBoardTheme(BoardTheme.OCEAN)
        viewModel.setPieceTheme(PieceTheme.MINIMAL)
        viewModel.setCoordinatesEnabled(false)
        viewModel.setLegalMoveHintsEnabled(false)
        viewModel.setSoundEnabled(false)
        advanceUntilIdle()

        val settings = viewModel.uiState.value.settings
        assertEquals(AppThemeMode.DARK, settings.themeMode)
        assertEquals(AppLanguage.RU, settings.language)
        assertEquals(BoardTheme.OCEAN, settings.boardTheme)
        assertEquals(PieceTheme.MINIMAL, settings.pieceTheme)
        assertFalse(settings.coordinatesEnabled)
        assertFalse(settings.legalMoveHintsEnabled)
        assertFalse(settings.soundEnabled)

        viewModel.requestReset()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isResetDialogVisible)

        viewModel.confirmReset()
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isResetDialogVisible)
        assertEquals(AppSettings(), viewModel.uiState.value.settings)
        assertEquals(1, repository.resetCount)
    }

    @Test
    fun `dismissing the reset dialog keeps current values`() = runTest(testDispatcher) {
        val repository = FakeAppSettingsRepository(AppSettings(themeMode = AppThemeMode.LIGHT))
        val viewModel = SettingsViewModel(repository)
        backgroundScope.launch { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.requestReset()
        advanceUntilIdle()
        viewModel.dismissReset()
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isResetDialogVisible)
        assertEquals(AppThemeMode.LIGHT, viewModel.uiState.value.settings.themeMode)
        assertEquals(0, repository.resetCount)
    }

    private class FakeAppSettingsRepository(
        initial: AppSettings = AppSettings(),
    ) : AppSettingsRepository {

        private val state = MutableStateFlow(initial)
        override val settings: Flow<AppSettings> = state.asStateFlow()
        var resetCount: Int = 0

        override suspend fun setThemeMode(themeMode: AppThemeMode) {
            state.update { it.copy(themeMode = themeMode) }
        }

        override suspend fun setLanguage(language: AppLanguage) {
            state.update { it.copy(language = language) }
        }

        override suspend fun setSoundEnabled(enabled: Boolean) {
            state.update { it.copy(soundEnabled = enabled) }
        }

        override suspend fun setBoardTheme(boardTheme: BoardTheme) {
            state.update { it.copy(boardTheme = boardTheme) }
        }

        override suspend fun setPieceTheme(pieceTheme: PieceTheme) {
            state.update { it.copy(pieceTheme = pieceTheme) }
        }

        override suspend fun setCoordinatesEnabled(enabled: Boolean) {
            state.update { it.copy(coordinatesEnabled = enabled) }
        }

        override suspend fun setLegalMoveHintsEnabled(enabled: Boolean) {
            state.update { it.copy(legalMoveHintsEnabled = enabled) }
        }

        override suspend fun setLastSelectedGameMode(gameMode: GameMode) {
            state.update { it.copy(lastSelectedGameMode = gameMode) }
        }

        override suspend fun setAiSetupPreferences(
            difficulty: ChessDifficulty,
            humanColor: PieceColor,
            timeControlMinutes: Int?,
        ) {
            state.update {
                it.copy(
                    lastAiDifficulty = difficulty,
                    lastAiHumanColor = humanColor,
                    lastAiTimeControlMinutes = timeControlMinutes,
                )
            }
        }

        override suspend fun resetSettings() {
            resetCount += 1
            state.value = AppSettings()
        }
    }
}
