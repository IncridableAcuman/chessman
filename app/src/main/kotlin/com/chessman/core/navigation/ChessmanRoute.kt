package com.chessman.core.navigation

import com.chessman.domain.model.GameMode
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
    data class Game(
        val modeName: String = GameMode.LOCAL_MULTIPLAYER.name,
        val savedGameId: String? = null,
        val timeMinutes: Int = NO_CLOCK_MINUTES,
        val incrementSeconds: Int = 0,
    ) : ChessmanRoute {
        val gameMode: GameMode
            get() = GameMode.entries.firstOrNull { it.name == modeName } ?: GameMode.LOCAL_MULTIPLAYER

        val clockMinutesOrNull: Int?
            get() = timeMinutes.takeIf { it > 0 }

        companion object {
            const val NO_CLOCK_MINUTES: Int = -1
        }
    }
}
