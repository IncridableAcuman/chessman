package com.chessman.domain.model

/**
 * Outcome of a chess game, separating ongoing play, decisive wins, and automatic/claimed draws.
 */
sealed interface ChessGameResult {
    data object Ongoing : ChessGameResult

    data class Win(
        val winner: PieceColor,
        val reason: WinReason,
    ) : ChessGameResult

    data class Draw(
        val reason: DrawReason,
        val isAutomatic: Boolean,
    ) : ChessGameResult
}

enum class WinReason {
    CHECKMATE,
    RESIGNATION,
    TIMEOUT,
}

enum class DrawReason {
    STALEMATE,
    INSUFFICIENT_MATERIAL,
    THREEFOLD_REPETITION,
    FIVEFOLD_REPETITION,
    FIFTY_MOVE_RULE,
    SEVENTY_FIVE_MOVE_RULE,
    AGREEMENT,
}

/**
 * Claimable draw grounds under FIDE rules (Articles 9.2 and 9.3).
 */
enum class DrawClaimType {
    THREEFOLD_REPETITION,
    FIFTY_MOVE_RULE,
}

/**
 * Exposes which FIDE draws are currently claimable or triggered automatically.
 */
data class DrawAvailability(
    val canClaimThreefoldRepetition: Boolean = false,
    val canClaimFiftyMoveRule: Boolean = false,
    val isAutomaticFivefoldRepetition: Boolean = false,
    val isAutomaticSeventyFiveMoveRule: Boolean = false,
    val isAutomaticInsufficientMaterial: Boolean = false,
) {
    val hasClaimableDraw: Boolean
        get() = canClaimThreefoldRepetition || canClaimFiftyMoveRule
}
