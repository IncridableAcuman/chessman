package com.chessman.core.navigation

import com.chessman.domain.model.ChessDifficulty
import com.chessman.domain.model.GameMode
import com.chessman.domain.model.PieceColor
import kotlinx.serialization.Serializable

/**
 * Type-safe Navigation Compose route contracts.
 */
sealed interface ChessmanRoute {
    @Serializable
    data object Splash : ChessmanRoute

    @Serializable
    data object Onboarding : ChessmanRoute

    @Serializable
    data object Login : ChessmanRoute

    @Serializable
    data object Register : ChessmanRoute

    @Serializable
    data object Home : ChessmanRoute

    @Serializable
    data object AiSetup : ChessmanRoute

    @Serializable
    data object Settings : ChessmanRoute

    @Serializable
    data object Profile : ChessmanRoute

    @Serializable
    data object MatchHistory : ChessmanRoute

    @Serializable
    data object Puzzles : ChessmanRoute

    @Serializable
    data class PuzzleSolver(
        val puzzleId: String,
    ) : ChessmanRoute

    @Serializable
    data class Game(
        val modeName: String = GameMode.LOCAL_MULTIPLAYER.name,
        val savedGameId: String? = null,
        val timeMinutes: Int = NO_CLOCK_MINUTES,
        val incrementSeconds: Int = 0,
        val aiDifficultyName: String? = null,
        val humanColorName: String? = null,
    ) : ChessmanRoute {
        val gameMode: GameMode
            get() = GameMode.entries.firstOrNull { it.name == modeName } ?: GameMode.LOCAL_MULTIPLAYER

        val clockMinutesOrNull: Int?
            get() = timeMinutes.takeIf { it > 0 }

        val aiDifficultyOrNull: ChessDifficulty?
            get() = aiDifficultyName?.let { raw -> ChessDifficulty.entries.firstOrNull { it.name == raw } }

        val humanColorOrNull: PieceColor?
            get() = humanColorName?.let { raw -> PieceColor.entries.firstOrNull { it.name == raw } }

        companion object {
            const val NO_CLOCK_MINUTES: Int = -1
        }
    }
}
