package com.chessman.domain.repository

import com.chessman.domain.model.AppLanguage
import com.chessman.domain.model.AppSettings
import com.chessman.domain.model.AppThemeMode
import com.chessman.domain.model.BoardTheme
import com.chessman.domain.model.ChessDifficulty
import com.chessman.domain.model.GameMode
import com.chessman.domain.model.PieceColor
import com.chessman.domain.model.PieceTheme
import kotlinx.coroutines.flow.Flow

/**
 * Pure domain contract for reading and updating typed application preferences.
 */
interface AppSettingsRepository {
    val settings: Flow<AppSettings>

    suspend fun setThemeMode(themeMode: AppThemeMode)
    suspend fun setLanguage(language: AppLanguage)
    suspend fun setSoundEnabled(enabled: Boolean)
    suspend fun setBoardTheme(boardTheme: BoardTheme)
    suspend fun setPieceTheme(pieceTheme: PieceTheme)
    suspend fun setCoordinatesEnabled(enabled: Boolean)
    suspend fun setLegalMoveHintsEnabled(enabled: Boolean)
    suspend fun setLastSelectedGameMode(gameMode: GameMode)
    suspend fun setAiSetupPreferences(
        difficulty: ChessDifficulty,
        humanColor: PieceColor,
        timeControlMinutes: Int?,
    )
    suspend fun resetSettings()
}
