package com.chessman.domain.model

/**
 * Represents the two sides in a chess game.
 */
enum class PieceColor(val fenChar: Char) {
    WHITE('w'),
    BLACK('b');

    fun opposite(): PieceColor = when (this) {
        WHITE -> BLACK
        BLACK -> WHITE
    }

    companion object {
        fun fromFenChar(char: Char): PieceColor? = when (char) {
            'w' -> WHITE
            'b' -> BLACK
            else -> null
        }
    }
}
