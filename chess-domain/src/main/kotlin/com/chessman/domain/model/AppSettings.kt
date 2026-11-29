package com.chessman.domain.model

/**
 * Supported application theme modes.
 */
enum class AppThemeMode {
    SYSTEM,
    LIGHT,
    DARK;

    companion object {
        fun fromStored(value: String?): AppThemeMode = when (value?.trim()?.lowercase()) {
            "dark" -> DARK
            "light" -> LIGHT
            "system" -> SYSTEM
            else -> SYSTEM
        }
    }
}

/**
 * Supported application localization languages matching `values`, `values-uz`, and `values-ru`.
 */
enum class AppLanguage(val tag: String) {
    EN("en"),
    UZ("uz"),
    RU("ru");

    companion object {
        fun fromStored(value: String?): AppLanguage =
            entries.firstOrNull {
                it.name.equals(value?.trim(), ignoreCase = true) ||
                    it.tag.equals(value?.trim(), ignoreCase = true)
            } ?: EN
    }
}

/**
 * Visual board color palettes selectable in settings.
 */
enum class BoardTheme {
    CLASSIC,
    WALNUT,
    TOURNAMENT_GREEN,
    SLATE,
    OCEAN;

    companion object {
        fun fromStored(value: String?): BoardTheme =
            entries.firstOrNull { it.name.equals(value?.trim(), ignoreCase = true) } ?: CLASSIC
    }
}

/**
 * Chess piece visual style presets selectable in settings.
 */
enum class PieceTheme {
    STAUNTON,
    NEO,
    MINIMAL;

    companion object {
        fun fromStored(value: String?): PieceTheme =
            entries.firstOrNull { it.name.equals(value?.trim(), ignoreCase = true) } ?: STAUNTON
    }
}

/**
 * Typed, UI-independent application preferences.
 */
data class AppSettings(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val language: AppLanguage = AppLanguage.EN,
    val soundEnabled: Boolean = true,
    val boardTheme: BoardTheme = BoardTheme.CLASSIC,
    val pieceTheme: PieceTheme = PieceTheme.STAUNTON,
    val coordinatesEnabled: Boolean = true,
    val legalMoveHintsEnabled: Boolean = true,
    val lastSelectedGameMode: GameMode = GameMode.LOCAL_MULTIPLAYER,
    val lastAiDifficulty: ChessDifficulty = ChessDifficulty.MEDIUM,
    val lastAiHumanColor: PieceColor = PieceColor.WHITE,
    val lastAiTimeControlMinutes: Int? = DEFAULT_AI_TIME_CONTROL_MINUTES,
) {
    companion object {
        const val DEFAULT_AI_TIME_CONTROL_MINUTES: Int = 10
    }
}
