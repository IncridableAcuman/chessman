package com.chessman.domain.rules

import com.chessman.domain.common.DomainError
import com.chessman.domain.common.DomainResult
import com.chessman.domain.model.CastlingRights
import com.chessman.domain.model.ChessBoard
import com.chessman.domain.model.ChessPiece
import com.chessman.domain.model.ChessPosition
import com.chessman.domain.model.PieceColor
import com.chessman.domain.model.PieceType
import com.chessman.domain.model.Square

/**
 * Forsyth-Edwards Notation (FEN) parser and serializer for standard chess positions.
 */
object FenCodec {

    fun toFen(position: ChessPosition): String = buildString {
        for (rank in 7 downTo 0) {
            var emptyRun = 0
            for (file in 0..7) {
                val piece = position.board[file, rank]
                if (piece == null) {
                    emptyRun++
                } else {
                    if (emptyRun > 0) {
                        append(emptyRun)
                        emptyRun = 0
                    }
                    append(piece.fenChar)
                }
            }
            if (emptyRun > 0) {
                append(emptyRun)
            }
            if (rank > 0) {
                append('/')
            }
        }
        append(' ')
        append(position.activeColor.fenChar)
        append(' ')
        append(position.castlingRights.toFen())
        append(' ')
        append(position.enPassantTarget?.algebraic ?: "-")
        append(' ')
        append(position.halfmoveClock)
        append(' ')
        append(position.fullmoveNumber)
    }

    fun parseOrThrow(fen: String): ChessPosition = when (val result = parse(fen)) {
        is DomainResult.Success -> result.value
        is DomainResult.Failure -> throw IllegalArgumentException(result.error.message)
    }

    fun parse(fen: String): DomainResult<ChessPosition> {
        val trimmed = fen.trim()
        if (trimmed.isEmpty()) {
            return failure("FEN string must not be blank")
        }

        val parts = trimmed.split(WHITESPACE_REGEX)
        if (parts.size != 6) {
            return failure("FEN must have exactly 6 space-separated fields, got ${parts.size}")
        }

        val placementField = parts[0]
        val activeColorField = parts[1]
        val castlingField = parts[2]
        val epField = parts[3]
        val halfmoveField = parts[4]
        val fullmoveField = parts[5]

        val board = parsePlacement(placementField)
            ?: return failure("Invalid FEN board placement: '$placementField'")

        val kingValidation = validateKingsAndPawns(board)
        if (kingValidation != null) return failure(kingValidation)

        if (activeColorField.length != 1) {
            return failure("Invalid FEN active color: '$activeColorField'")
        }
        val activeColor = PieceColor.fromFenChar(activeColorField[0])
            ?: return failure("Invalid FEN active color: '$activeColorField'")

        val castlingRights = CastlingRights.fromFenOrNull(castlingField)
            ?: return failure("Invalid FEN castling rights: '$castlingField'")

        val castlingValidation = validateCastlingRightsAgainstBoard(board, castlingRights)
        if (castlingValidation != null) return failure(castlingValidation)

        val enPassantTarget = if (epField == "-") {
            null
        } else {
            val sq = Square.fromAlgebraicOrNull(epField)
                ?: return failure("Invalid FEN en passant square: '$epField'")
            val expectedRank = if (activeColor == PieceColor.WHITE) 5 else 2
            if (sq.rank != expectedRank) {
                return failure("Invalid FEN en passant rank '${epField}' for $activeColor")
            }
            if (board[sq] != null) {
                return failure("FEN en passant square '${epField}' is not empty")
            }
            sq
        }

        val halfmoveClock = halfmoveField.toIntOrNull()
            ?: return failure("Invalid FEN halfmove clock: '$halfmoveField'")
        if (halfmoveClock < 0) {
            return failure("FEN halfmove clock must be >= 0, got $halfmoveClock")
        }

        val fullmoveNumber = fullmoveField.toIntOrNull()
            ?: return failure("Invalid FEN fullmove number: '$fullmoveField'")
        if (fullmoveNumber < 1) {
            return failure("FEN fullmove number must be >= 1, got $fullmoveNumber")
        }

        val position = ChessPosition(
            board = board,
            activeColor = activeColor,
            castlingRights = castlingRights,
            enPassantTarget = enPassantTarget,
            halfmoveClock = halfmoveClock,
            fullmoveNumber = fullmoveNumber,
        )

        // Side not to move cannot already be in check.
        if (ChessRulesEngine.isInCheck(position, activeColor.opposite())) {
            return failure("Illegal FEN position: non-active king (${activeColor.opposite()}) is in check")
        }

        return DomainResult.Success(position)
    }

    private fun parsePlacement(placement: String): ChessBoard? {
        val ranks = placement.split('/')
        if (ranks.size != 8) return null

        val placements = HashMap<Square, ChessPiece>(32)
        for (fenRankIndex in 0 until 8) {
            val rank = 7 - fenRankIndex
            val rankStr = ranks[fenRankIndex]
            if (rankStr.isEmpty()) return null

            var file = 0
            for (ch in rankStr) {
                if (ch in '1'..'8') {
                    file += ch - '0'
                } else {
                    if (file > 7) return null
                    val piece = ChessPiece.fromFenChar(ch) ?: return null
                    placements[Square.of(file, rank)] = piece
                    file++
                }
            }
            if (file != 8) return null
        }
        return ChessBoard.fromPieces(placements)
    }

    private fun validateKingsAndPawns(board: ChessBoard): String? {
        var whiteKings = 0
        var blackKings = 0
        for ((square, piece) in board.pieces()) {
            when (piece.type) {
                PieceType.KING -> {
                    if (piece.color == PieceColor.WHITE) whiteKings++ else blackKings++
                }
                PieceType.PAWN -> {
                    if (square.rank == 0 || square.rank == 7) {
                        return "Illegal FEN position: pawn on back rank at ${square.algebraic}"
                    }
                }
                else -> Unit
            }
        }
        if (whiteKings != 1) return "FEN must contain exactly 1 White king, found $whiteKings"
        if (blackKings != 1) return "FEN must contain exactly 1 Black king, found $blackKings"
        return null
    }

    private fun validateCastlingRightsAgainstBoard(
        board: ChessBoard,
        rights: CastlingRights,
    ): String? {
        val whiteKing = ChessPiece(PieceType.KING, PieceColor.WHITE)
        val whiteRook = ChessPiece(PieceType.ROOK, PieceColor.WHITE)
        val blackKing = ChessPiece(PieceType.KING, PieceColor.BLACK)
        val blackRook = ChessPiece(PieceType.ROOK, PieceColor.BLACK)

        if (rights.whiteKingside && (board[Square.E1] != whiteKing || board[Square.H1] != whiteRook)) {
            return "Invalid FEN castling right 'K': missing White king on e1 or rook on h1"
        }
        if (rights.whiteQueenside && (board[Square.E1] != whiteKing || board[Square.A1] != whiteRook)) {
            return "Invalid FEN castling right 'Q': missing White king on e1 or rook on a1"
        }
        if (rights.blackKingside && (board[Square.E8] != blackKing || board[Square.H8] != blackRook)) {
            return "Invalid FEN castling right 'k': missing Black king on e8 or rook on h8"
        }
        if (rights.blackQueenside && (board[Square.E8] != blackKing || board[Square.A8] != blackRook)) {
            return "Invalid FEN castling right 'q': missing Black king on e8 or rook on a8"
        }
        return null
    }

    private fun failure(message: String): DomainResult.Failure =
        DomainResult.Failure(DomainError.Validation(message))

    private val WHITESPACE_REGEX = Regex("\\s+")
}
