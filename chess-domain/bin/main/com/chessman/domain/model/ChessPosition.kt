package com.chessman.domain.model

/**
 * Complete immutable chess position corresponding to all six FEN fields.
 */
data class ChessPosition(
    val board: ChessBoard,
    val activeColor: PieceColor,
    val castlingRights: CastlingRights,
    val enPassantTarget: Square?,
    val halfmoveClock: Int = 0,
    val fullmoveNumber: Int = 1,
) {
    init {
        require(halfmoveClock >= 0) { "halfmoveClock must be >= 0, got $halfmoveClock" }
        require(fullmoveNumber >= 1) { "fullmoveNumber must be >= 1, got $fullmoveNumber" }
        if (enPassantTarget != null) {
            val expectedRank = if (activeColor == PieceColor.WHITE) 5 else 2
            require(enPassantTarget.rank == expectedRank) {
                "En passant target $enPassantTarget invalid for activeColor $activeColor"
            }
            require(board[enPassantTarget] == null) {
                "En passant target square $enPassantTarget must be empty"
            }
        }
    }

    companion object {
        const val INITIAL_FEN: String =
            "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

        fun initial(): ChessPosition = ChessPosition(
            board = ChessBoard.initial(),
            activeColor = PieceColor.WHITE,
            castlingRights = CastlingRights.ALL,
            enPassantTarget = null,
            halfmoveClock = 0,
            fullmoveNumber = 1,
        )
    }
}
