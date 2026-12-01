package com.chessman.domain.model

/**
 * Immutable representation of a chess move, including special-rule metadata.
 */
data class ChessMove(
    val from: Square,
    val to: Square,
    val piece: ChessPiece,
    val capturedPiece: ChessPiece? = null,
    val promotion: PieceType? = null,
    val isCastling: Boolean = false,
    val isEnPassant: Boolean = false,
    val notation: MoveNotation? = null,
) {
    init {
        require(from != to) { "Move origin and destination cannot be identical ($from)" }
        if (promotion != null) {
            require(piece.type == PieceType.PAWN) { "Only pawns can promote, got ${piece.type}" }
            require(promotion in PieceType.PROMOTION_TARGETS) {
                "Invalid promotion target: $promotion"
            }
            val expectedRank = if (piece.color == PieceColor.WHITE) 7 else 0
            require(to.rank == expectedRank) {
                "Promotion destination $to is not on back rank for ${piece.color}"
            }
        }
        if (isCastling) {
            require(piece.type == PieceType.KING) { "Only kings can castle" }
        }
        if (isEnPassant) {
            require(piece.type == PieceType.PAWN) { "Only pawns can capture en passant" }
            require(capturedPiece?.type == PieceType.PAWN) { "En passant must capture an opponent pawn" }
        }
        if (capturedPiece != null) {
            require(capturedPiece.color != piece.color) { "Cannot capture own piece" }
        }
    }

    val uci: String
        get() = buildString(5) {
            append(from.algebraic)
            append(to.algebraic)
            if (promotion != null) {
                append(promotion.fenCharLower)
            }
        }

    val isCapture: Boolean get() = capturedPiece != null
    val isKingsideCastling: Boolean get() = isCastling && to.file == 6
    val isQueensideCastling: Boolean get() = isCastling && to.file == 2
}
