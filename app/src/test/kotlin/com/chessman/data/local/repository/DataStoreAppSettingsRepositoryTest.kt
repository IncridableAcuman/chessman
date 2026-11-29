package com.chessman.data.local.repository

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.chessman.core.entry.DataStoreEntryPreferencesRepository
import com.chessman.core.entry.LocalSessionType
import com.chessman.domain.model.AppLanguage
import com.chessman.domain.model.AppSettings
import com.chessman.domain.model.AppThemeMode
import com.chessman.domain.model.BoardTheme
import com.chessman.domain.model.ChessDifficulty
import com.chessman.domain.model.GameMode
import com.chessman.domain.model.PieceColor
import com.chessman.domain.model.PieceTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class DataStoreAppSettingsRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `default settings and typed updates persist cleanly`() = runTest {
        val prefsFile = File(tempFolder.newFolder("ds-settings"), "settings.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { prefsFile },
        )
        val settingsRepo = DataStoreAppSettingsRepository(dataStore)
        val entryRepo = DataStoreEntryPreferencesRepository(dataStore)

        // Verify defaults
        assertEquals(AppSettings(), settingsRepo.settings.first())

        // Update all settings
        settingsRepo.setThemeMode(AppThemeMode.DARK)
        settingsRepo.setLanguage(AppLanguage.UZ)
        settingsRepo.setSoundEnabled(false)
        settingsRepo.setBoardTheme(BoardTheme.WALNUT)
        settingsRepo.setPieceTheme(PieceTheme.NEO)
        settingsRepo.setCoordinatesEnabled(false)
        settingsRepo.setLegalMoveHintsEnabled(false)
        settingsRepo.setLastSelectedGameMode(GameMode.VS_AI)
        settingsRepo.setAiSetupPreferences(
            difficulty = ChessDifficulty.EXPERT,
            humanColor = PieceColor.BLACK,
            timeControlMinutes = null,
        )

        val updated = settingsRepo.settings.first()
        assertEquals(AppThemeMode.DARK, updated.themeMode)
        assertEquals(AppLanguage.UZ, updated.language)
        assertFalse(updated.soundEnabled)
        assertEquals(BoardTheme.WALNUT, updated.boardTheme)
        assertEquals(PieceTheme.NEO, updated.pieceTheme)
        assertFalse(updated.coordinatesEnabled)
        assertFalse(updated.legalMoveHintsEnabled)
        assertEquals(GameMode.VS_AI, updated.lastSelectedGameMode)
        assertEquals(ChessDifficulty.EXPERT, updated.lastAiDifficulty)
        assertEquals(PieceColor.BLACK, updated.lastAiHumanColor)
        assertEquals(null, updated.lastAiTimeControlMinutes)

        // Theme mode synchronizes with existing EntryPreferencesRepository on the same DataStore
        assertEquals(true, entryRepo.entryState.first().darkThemeOverride)
        settingsRepo.setThemeMode(AppThemeMode.LIGHT)
        assertEquals(false, entryRepo.entryState.first().darkThemeOverride)
        settingsRepo.setThemeMode(AppThemeMode.SYSTEM)
        assertEquals(null, entryRepo.entryState.first().darkThemeOverride)

        // Language RU
        settingsRepo.setLanguage(AppLanguage.RU)
        assertEquals(AppLanguage.RU, settingsRepo.settings.first().language)
    }

    @Test
    fun `onboarding and guest session remain functional and survive settings reset`() = runTest {
        val prefsFile = File(tempFolder.newFolder("ds-shared"), "shared.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { prefsFile },
        )
        val settingsRepo = DataStoreAppSettingsRepository(dataStore)
        val entryRepo = DataStoreEntryPreferencesRepository(dataStore)

        entryRepo.setOnboardingCompleted(true)
        entryRepo.saveGuestSession("guest_master")
        settingsRepo.setLanguage(AppLanguage.RU)
        settingsRepo.setThemeMode(AppThemeMode.LIGHT)

        // Resetting settings must not wipe onboarding or guest session
        settingsRepo.resetSettings()

        assertEquals(AppSettings(), settingsRepo.settings.first())
        val entryState = entryRepo.entryState.first()
        assertTrue(entryState.onboardingCompleted)
        assertEquals(LocalSessionType.GUEST, entryState.sessionType)
        assertEquals("guest_master", entryState.rememberedIdentifier)
    }

    @Test
    fun `invalid stored preference values never crash and fall back to defaults`() = runTest {
        val prefsFile = File(tempFolder.newFolder("ds-corrupt"), "corrupt.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { prefsFile },
        )
        dataStore.edit { prefs ->
            prefs[DataStoreAppSettingsRepository.KEY_THEME_OVERRIDE] = "rainbow_neon"
            prefs[DataStoreAppSettingsRepository.KEY_LANGUAGE] = "klingon"
            prefs[DataStoreAppSettingsRepository.KEY_BOARD_THEME] = "marble_invalid"
            prefs[DataStoreAppSettingsRepository.KEY_PIECE_THEME] = "3d_invalid"
            prefs[DataStoreAppSettingsRepository.KEY_LAST_GAME_MODE] = "BULLET_99"
            prefs[DataStoreAppSettingsRepository.KEY_AI_DIFFICULTY] = "GRANDMASTER_9000"
            prefs[DataStoreAppSettingsRepository.KEY_AI_HUMAN_COLOR] = "RED"
            prefs[DataStoreAppSettingsRepository.KEY_AI_TIME_MINUTES] = -99
            prefs[stringPreferencesKey("unrelated_corrupt_key")] = "xyz"
        }

        val settingsRepo = DataStoreAppSettingsRepository(dataStore)
        val settings = settingsRepo.settings.first()
        assertEquals(AppSettings(), settings)
    }
}
