package com.chessman.domain.model

/**
 * Immutable castling availability flags for both sides.
 */
data class CastlingRights(
    val whiteKingside: Boolean = true,
    val whiteQueenside: Boolean = true,
    val blackKingside: Boolean = true,
    val blackQueenside: Boolean = true,
) {
    fun canCastleKingside(color: PieceColor): Boolean = when (color) {
        PieceColor.WHITE -> whiteKingside
        PieceColor.BLACK -> blackKingside
    }

    fun canCastleQueenside(color: PieceColor): Boolean = when (color) {
        PieceColor.WHITE -> whiteQueenside
        PieceColor.BLACK -> blackQueenside
    }

    fun withoutColor(color: PieceColor): CastlingRights = when (color) {
        PieceColor.WHITE -> copy(whiteKingside = false, whiteQueenside = false)
        PieceColor.BLACK -> copy(blackKingside = false, blackQueenside = false)
    }

    fun withoutRookSquare(square: Square): CastlingRights = when (square) {
        Square.H1 -> copy(whiteKingside = false)
        Square.A1 -> copy(whiteQueenside = false)
        Square.H8 -> copy(blackKingside = false)
        Square.A8 -> copy(blackQueenside = false)
        else -> this
    }

    fun toFen(): String {
        val sb = StringBuilder(4)
        if (whiteKingside) sb.append('K')
        if (whiteQueenside) sb.append('Q')
        if (blackKingside) sb.append('k')
        if (blackQueenside) sb.append('q')
        return if (sb.isEmpty()) "-" else sb.toString()
    }

    companion object {
        val ALL = CastlingRights(true, true, true, true)
        val NONE = CastlingRights(false, false, false, false)

        fun fromFenOrNull(fen: String): CastlingRights? {
            if (fen == "-") return NONE
            if (fen.isEmpty() || fen.length > 4) return null
            var wk = false
            var wq = false
            var bk = false
            var bq = false
            for (ch in fen) {
                when (ch) {
                    'K' -> if (wk) return null else wk = true
                    'Q' -> if (wq) return null else wq = true
                    'k' -> if (bk) return null else bk = true
                    'q' -> if (bq) return null else bq = true
                    else -> return null
                }
            }
            return CastlingRights(wk, wq, bk, bq)
        }
    }
}
