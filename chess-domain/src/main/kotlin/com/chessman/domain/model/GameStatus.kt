package com.chessman.domain.model

/**
 * Finite game lifecycle status.
 */
enum class GameStatus {
    ACTIVE,
    CHECK,
    CHECKMATE,
    STALEMATE,
    RESIGNED,
    TIMEOUT,
    DRAW_AGREEMENT,
    DRAW_THREEFOLD_REPETITION,
    DRAW_FIVEFOLD_REPETITION,
    DRAW_FIFTY_MOVE_RULE,
    DRAW_SEVENTY_FIVE_MOVE_RULE,
    DRAW_INSUFFICIENT_MATERIAL;

    val isTerminal: Boolean
        get() = this != ACTIVE && this != CHECK
}
