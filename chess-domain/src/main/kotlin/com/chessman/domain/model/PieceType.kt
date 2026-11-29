package com.chessman.domain.model

/**
 * Represents the six standard chess piece types.
 */
enum class PieceType(
    val fenCharLower: Char,
    val sanLetter: Char?,
    val materialValue: Int,
) {
    PAWN('p', null, 1),
    KNIGHT('n', 'N', 3),
    BISHOP('b', 'B', 3),
    ROOK('r', 'R', 5),
    QUEEN('q', 'Q', 9),
    KING('k', 'K', 0);

    companion object {
        val PROMOTION_TARGETS: List<PieceType> = listOf(QUEEN, ROOK, BISHOP, KNIGHT)

        fun fromFenCharLower(char: Char): PieceType? = entries.firstOrNull { it.fenCharLower == char }

        fun fromSanLetter(char: Char): PieceType? = entries.firstOrNull { it.sanLetter == char }
    }
}
