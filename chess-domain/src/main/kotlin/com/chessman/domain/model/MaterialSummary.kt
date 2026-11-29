package com.chessman.domain.model

/**
 * Pure domain summary of captured pieces and material advantage for a [ChessGame].
 */
data class MaterialSummary(
    val capturedByWhite: List<ChessPiece> = emptyList(),
    val capturedByBlack: List<ChessPiece> = emptyList(),
    val whiteAdvantage: Int = 0,
    val blackAdvantage: Int = 0,
) {
    companion object {
        private val displayComparator = compareByDescending<ChessPiece> { it.type.materialValue }
            .thenBy { it.type.ordinal }

        fun fromGame(game: ChessGame): MaterialSummary {
            val capturedByWhite = mutableListOf<ChessPiece>()
            val capturedByBlack = mutableListOf<ChessPiece>()
            for (move in game.moveHistory) {
                val captured = move.capturedPiece ?: continue
                if (captured.color == PieceColor.BLACK) {
                    capturedByWhite.add(captured)
                } else {
                    capturedByBlack.add(captured)
                }
            }

            var whiteMaterial = 0
            var blackMaterial = 0
            for ((_, piece) in game.currentPosition.board.pieces()) {
                if (piece.color == PieceColor.WHITE) {
                    whiteMaterial += piece.type.materialValue
                } else {
                    blackMaterial += piece.type.materialValue
                }
            }

            return MaterialSummary(
                capturedByWhite = capturedByWhite.sortedWith(displayComparator),
                capturedByBlack = capturedByBlack.sortedWith(displayComparator),
                whiteAdvantage = (whiteMaterial - blackMaterial).coerceAtLeast(0),
                blackAdvantage = (blackMaterial - whiteMaterial).coerceAtLeast(0),
            )
        }
    }
}
