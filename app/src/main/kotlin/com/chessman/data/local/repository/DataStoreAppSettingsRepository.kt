package com.chessman.data.local.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.chessman.domain.model.AppLanguage
import com.chessman.domain.model.AppSettings
import com.chessman.domain.model.AppThemeMode
import com.chessman.domain.model.BoardTheme
import com.chessman.domain.model.GameMode
import com.chessman.domain.model.PieceTheme
import com.chessman.domain.repository.AppSettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Typed DataStore-backed implementation of [AppSettingsRepository].
 *
 * Shares the existing single `chessman_entry_preferences` [DataStore] instance and synchronizes
 * [AppThemeMode] with M03's `entry_theme_override` preference key so theme changes stay consistent
 * without duplicating DataStore files.
 */
@Singleton
class DataStoreAppSettingsRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : AppSettingsRepository {

    override val settings: Flow<AppSettings> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val defaults = AppSettings()
            val lastGameModeRaw = prefs[KEY_LAST_GAME_MODE]
            val lastGameMode = GameMode.entries.firstOrNull {
                it.name.equals(lastGameModeRaw?.trim(), ignoreCase = true)
            } ?: defaults.lastSelectedGameMode

            AppSettings(
                themeMode = AppThemeMode.fromStored(prefs[KEY_THEME_OVERRIDE]),
                language = AppLanguage.fromStored(prefs[KEY_LANGUAGE]),
                soundEnabled = prefs[KEY_SOUND_ENABLED] ?: defaults.soundEnabled,
                boardTheme = BoardTheme.fromStored(prefs[KEY_BOARD_THEME]),
                pieceTheme = PieceTheme.fromStored(prefs[KEY_PIECE_THEME]),
                coordinatesEnabled = prefs[KEY_COORDINATES_ENABLED] ?: defaults.coordinatesEnabled,
                legalMoveHintsEnabled = prefs[KEY_LEGAL_MOVE_HINTS_ENABLED]
                    ?: defaults.legalMoveHintsEnabled,
                lastSelectedGameMode = lastGameMode,
            )
        }

    override suspend fun setThemeMode(themeMode: AppThemeMode) {
        dataStore.edit { prefs ->
            when (themeMode) {
                AppThemeMode.DARK -> prefs[KEY_THEME_OVERRIDE] = "dark"
                AppThemeMode.LIGHT -> prefs[KEY_THEME_OVERRIDE] = "light"
                AppThemeMode.SYSTEM -> prefs.remove(KEY_THEME_OVERRIDE)
            }
        }
    }

    override suspend fun setLanguage(language: AppLanguage) {
        dataStore.edit { prefs ->
            prefs[KEY_LANGUAGE] = language.tag
        }
    }

    override suspend fun setSoundEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_SOUND_ENABLED] = enabled
        }
    }

    override suspend fun setBoardTheme(boardTheme: BoardTheme) {
        dataStore.edit { prefs ->
            prefs[KEY_BOARD_THEME] = boardTheme.name
        }
    }

    override suspend fun setPieceTheme(pieceTheme: PieceTheme) {
        dataStore.edit { prefs ->
            prefs[KEY_PIECE_THEME] = pieceTheme.name
        }
    }

    override suspend fun setCoordinatesEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_COORDINATES_ENABLED] = enabled
        }
    }

    override suspend fun setLegalMoveHintsEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_LEGAL_MOVE_HINTS_ENABLED] = enabled
        }
    }

    override suspend fun setLastSelectedGameMode(gameMode: GameMode) {
        dataStore.edit { prefs ->
            prefs[KEY_LAST_GAME_MODE] = gameMode.name
        }
    }

    override suspend fun resetSettings() {
        dataStore.edit { prefs ->
            prefs.remove(KEY_THEME_OVERRIDE)
            prefs.remove(KEY_LANGUAGE)
            prefs.remove(KEY_SOUND_ENABLED)
            prefs.remove(KEY_BOARD_THEME)
            prefs.remove(KEY_PIECE_THEME)
            prefs.remove(KEY_COORDINATES_ENABLED)
            prefs.remove(KEY_LEGAL_MOVE_HINTS_ENABLED)
            prefs.remove(KEY_LAST_GAME_MODE)
        }
    }

    internal companion object {
        // Shared with DataStoreEntryPreferencesRepository so theme updates stay unified.
        val KEY_THEME_OVERRIDE = stringPreferencesKey("entry_theme_override")
        val KEY_LANGUAGE = stringPreferencesKey("settings_language")
        val KEY_SOUND_ENABLED = booleanPreferencesKey("settings_sound_enabled")
        val KEY_BOARD_THEME = stringPreferencesKey("settings_board_theme")
        val KEY_PIECE_THEME = stringPreferencesKey("settings_piece_theme")
        val KEY_COORDINATES_ENABLED = booleanPreferencesKey("settings_coordinates_enabled")
        val KEY_LEGAL_MOVE_HINTS_ENABLED = booleanPreferencesKey("settings_legal_move_hints_enabled")
        val KEY_LAST_GAME_MODE = stringPreferencesKey("settings_last_selected_game_mode")
    }
}
