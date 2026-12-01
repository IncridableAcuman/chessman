package com.chessman.domain.model

/**
 * Immutable representation of a chess piece with its type and color.
 */
data class ChessPiece(
    val type: PieceType,
    val color: PieceColor,
) {
    val fenChar: Char
        get() = when (color) {
            PieceColor.WHITE -> type.fenCharLower.uppercaseChar()
            PieceColor.BLACK -> type.fenCharLower
        }

    companion object {
        fun fromFenChar(char: Char): ChessPiece? {
            val color = if (char.isUpperCase()) PieceColor.WHITE else PieceColor.BLACK
            val type = PieceType.fromFenCharLower(char.lowercaseChar()) ?: return null
            return ChessPiece(type = type, color = color)
        }
    }
}
