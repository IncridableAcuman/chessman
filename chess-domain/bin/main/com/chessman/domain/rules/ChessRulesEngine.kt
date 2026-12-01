package com.chessman.domain.rules

import com.chessman.domain.common.DomainError
import com.chessman.domain.common.DomainResult
import com.chessman.domain.model.CastlingRights
import com.chessman.domain.model.ChessBoard
import com.chessman.domain.model.ChessGameResult
import com.chessman.domain.model.ChessMove
import com.chessman.domain.model.ChessPiece
import com.chessman.domain.model.ChessPosition
import com.chessman.domain.model.DrawAvailability
import com.chessman.domain.model.DrawReason
import com.chessman.domain.model.GameStatus
import com.chessman.domain.model.MoveNotation
import com.chessman.domain.model.PieceColor
import com.chessman.domain.model.PieceType
import com.chessman.domain.model.Square
import com.chessman.domain.model.WinReason

/**
 * Canonical position identity used for FIDE threefold and fivefold repetition detection.
 * En passant target is included only when a legal en passant capture actually exists.
 */
data class PositionKey(
    private val cells: IntArray,
    val activeColor: PieceColor,
    val castlingRights: CastlingRights,
    val legalEnPassantTarget: Square?,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PositionKey) return false
        return activeColor == other.activeColor &&
            castlingRights == other.castlingRights &&
            legalEnPassantTarget == other.legalEnPassantTarget &&
            cells.contentEquals(other.cells)
    }

    override fun hashCode(): Int {
        var result = cells.contentHashCode()
        result = 31 * result + activeColor.hashCode()
        result = 31 * result + castlingRights.hashCode()
        result = 31 * result + (legalEnPassantTarget?.hashCode() ?: 0)
        return result
    }
}

/**
 * Result of evaluating a [ChessPosition] under FIDE rules.
 */
data class PositionEvaluation(
    val status: GameStatus,
    val result: ChessGameResult,
    val drawAvailability: DrawAvailability,
    val inCheck: Boolean,
    val legalMoves: List<ChessMove>,
)

/**
 * Stateless FIDE-compliant chess rules engine operating on immutable [ChessPosition] and [ChessMove] models.
 */
object ChessRulesEngine {

    fun generateLegalMoves(position: ChessPosition): List<ChessMove> {
        val internal = InternalBoard.fromPosition(position)
        val legalList = InternalBoard.MoveList()
        internal.generateLegalMoves(legalList)
        val result = ArrayList<ChessMove>(legalList.size)
        for (i in 0 until legalList.size) {
            result.add(internal.toChessMove(legalList.data[i]))
        }
        return result
    }

    fun generateLegalMovesFrom(position: ChessPosition, from: Square): List<ChessMove> =
        generateLegalMoves(position).filter { it.from == from }

    fun findLegalMove(
        position: ChessPosition,
        from: Square,
        to: Square,
        promotion: PieceType? = null,
    ): ChessMove? = generateLegalMoves(position).firstOrNull { move ->
        move.from == from && move.to == to && move.promotion == promotion
    }

    fun findLegalMoveByUci(position: ChessPosition, uci: String): ChessMove? {
        val normalized = uci.trim().lowercase()
        if (normalized.length !in 4..5) return null
        val from = Square.fromAlgebraicOrNull(normalized.substring(0, 2)) ?: return null
        val to = Square.fromAlgebraicOrNull(normalized.substring(2, 4)) ?: return null
        val promo = if (normalized.length == 5) {
            PieceType.fromFenCharLower(normalized[4]) ?: return null
        } else {
            null
        }
        return findLegalMove(position, from, to, promo)
    }

    fun isLegalMove(
        position: ChessPosition,
        from: Square,
        to: Square,
        promotion: PieceType? = null,
    ): Boolean = findLegalMove(position, from, to, promotion) != null

    fun isInCheck(position: ChessPosition, color: PieceColor = position.activeColor): Boolean =
        InternalBoard.fromPosition(position).isInCheck(color)

    fun isSquareAttacked(
        board: ChessBoard,
        square: Square,
        attackerColor: PieceColor,
    ): Boolean {
        val internal = InternalBoard(
            cells = board.copyCells(),
            activeColor = attackerColor,
            castlingMask = 0,
            epIndex = -1,
            halfmoveClock = 0,
            fullmoveNumber = 1,
        )
        return internal.isSquareAttacked(square.index, attackerColor)
    }

    /**
     * Validates and applies a move from [from] to [to] (with optional [promotion]),
     * returning the updated [ChessPosition] and the executed [ChessMove] with [MoveNotation] populated.
     */
    fun makeMove(
        position: ChessPosition,
        from: Square,
        to: Square,
        promotion: PieceType? = null,
    ): DomainResult<Pair<ChessPosition, ChessMove>> {
        val legalMoves = generateLegalMoves(position)
        val matched = legalMoves.firstOrNull {
            it.from == from && it.to == to && it.promotion == promotion
        } ?: return DomainResult.Failure(
            DomainError.Validation(
                "Illegal move ${from.algebraic}${to.algebraic}${promotion?.fenCharLower ?: ""} for ${position.activeColor}",
            ),
        )

        val nextPosition = applyMoveUnchecked(position, matched)
        val san = SanCodec.toSan(position, matched, legalMoves, nextPosition)
        val annotatedMove = matched.copy(
            notation = MoveNotation(uci = matched.uci, san = san),
        )
        return DomainResult.Success(nextPosition to annotatedMove)
    }

    /**
     * Applies an already-validated [ChessMove] to [position].
     */
    fun applyLegalMove(position: ChessPosition, move: ChessMove): DomainResult<ChessPosition> {
        val legal = findLegalMove(position, move.from, move.to, move.promotion)
            ?: return DomainResult.Failure(
                DomainError.Validation("Move ${move.uci} is not legal in the current position"),
            )
        return DomainResult.Success(applyMoveUnchecked(position, legal))
    }

    internal fun applyMoveUnchecked(position: ChessPosition, move: ChessMove): ChessPosition {
        var nextBoard = if (move.promotion != null) {
            position.board.movePiece(
                from = move.from,
                to = move.to,
                replacementPiece = ChessPiece(move.promotion, move.piece.color),
            )
        } else {
            position.board.movePiece(from = move.from, to = move.to)
        }

        if (move.isEnPassant) {
            val capturedPawnSquare = Square.of(move.to.file, move.from.rank)
            nextBoard = nextBoard.withoutPiece(capturedPawnSquare)
        }

        if (move.isCastling) {
            val rank = move.from.rank
            if (move.isKingsideCastling) {
                nextBoard = nextBoard.movePiece(Square.of(7, rank), Square.of(5, rank))
            } else {
                nextBoard = nextBoard.movePiece(Square.of(0, rank), Square.of(3, rank))
            }
        }

        var nextCastling = position.castlingRights
        if (move.piece.type == PieceType.KING) {
            nextCastling = nextCastling.withoutColor(move.piece.color)
        } else if (move.piece.type == PieceType.ROOK) {
            nextCastling = nextCastling.withoutRookSquare(move.from)
        }
        if (move.capturedPiece?.type == PieceType.ROOK) {
            nextCastling = nextCastling.withoutRookSquare(move.to)
        }

        val nextEnPassant = if (
            move.piece.type == PieceType.PAWN &&
            kotlin.math.abs(move.to.rank - move.from.rank) == 2
        ) {
            Square.of(move.from.file, (move.from.rank + move.to.rank) / 2)
        } else {
            null
        }

        val nextHalfmove = if (move.piece.type == PieceType.PAWN || move.isCapture) {
            0
        } else {
            position.halfmoveClock + 1
        }

        val nextFullmove = if (position.activeColor == PieceColor.BLACK) {
            position.fullmoveNumber + 1
        } else {
            position.fullmoveNumber
        }

        return ChessPosition(
            board = nextBoard,
            activeColor = position.activeColor.opposite(),
            castlingRights = nextCastling,
            enPassantTarget = nextEnPassant,
            halfmoveClock = nextHalfmove,
            fullmoveNumber = nextFullmove,
        )
    }

    /**
     * Checks FIDE dead-position insufficient material conditions:
     * - K vs K
     * - K+N vs K
     * - K+B vs K
     * - K+B* vs K+B* where every bishop on the board stands on the same square color.
     *
     * Note: K+N+N vs K is NOT automatic insufficient material under FIDE rules because
     * checkmate can still be constructed by legal moves.
     */
    fun isInsufficientMaterial(board: ChessBoard): Boolean {
        val pieces = board.pieces()
        var knightCount = 0
        var bishopSquareColor: Boolean? = null

        for ((square, piece) in pieces) {
            when (piece.type) {
                PieceType.PAWN, PieceType.ROOK, PieceType.QUEEN -> return false
                PieceType.KNIGHT -> knightCount++
                PieceType.BISHOP -> {
                    val isLight = square.isLightSquare
                    if (bishopSquareColor == null) {
                        bishopSquareColor = isLight
                    } else if (bishopSquareColor != isLight) {
                        return false
                    }
                }
                PieceType.KING -> Unit
            }
        }

        if (knightCount == 0) {
            // Only kings, or kings + same-color bishops
            return true
        }
        // Single knight against bare king (no bishops)
        return knightCount == 1 && bishopSquareColor == null
    }

    fun positionKey(position: ChessPosition, legalMoves: List<ChessMove> = generateLegalMoves(position)): PositionKey {
        val legalEp = if (position.enPassantTarget != null && legalMoves.any { it.isEnPassant }) {
            position.enPassantTarget
        } else {
            null
        }
        return PositionKey(
            cells = position.board.copyCells(),
            activeColor = position.activeColor,
            castlingRights = position.castlingRights,
            legalEnPassantTarget = legalEp,
        )
    }

    fun evaluatePosition(
        position: ChessPosition,
        repetitionCount: Int = 1,
    ): PositionEvaluation {
        val legalMoves = generateLegalMoves(position)
        val inCheck = isInCheck(position)

        if (legalMoves.isEmpty()) {
            return if (inCheck) {
                PositionEvaluation(
                    status = GameStatus.CHECKMATE,
                    result = ChessGameResult.Win(
                        winner = position.activeColor.opposite(),
                        reason = WinReason.CHECKMATE,
                    ),
                    drawAvailability = DrawAvailability(),
                    inCheck = true,
                    legalMoves = legalMoves,
                )
            } else {
                PositionEvaluation(
                    status = GameStatus.STALEMATE,
                    result = ChessGameResult.Draw(
                        reason = DrawReason.STALEMATE,
                        isAutomatic = true,
                    ),
                    drawAvailability = DrawAvailability(),
                    inCheck = false,
                    legalMoves = legalMoves,
                )
            }
        }

        val insufficient = isInsufficientMaterial(position.board)
        val fivefold = repetitionCount >= 5
        val seventyFiveMove = position.halfmoveClock >= 150
        val threefold = repetitionCount >= 3
        val fiftyMove = position.halfmoveClock >= 100

        val drawAvailability = DrawAvailability(
            canClaimThreefoldRepetition = threefold,
            canClaimFiftyMoveRule = fiftyMove,
            isAutomaticFivefoldRepetition = fivefold,
            isAutomaticSeventyFiveMoveRule = seventyFiveMove,
            isAutomaticInsufficientMaterial = insufficient,
        )

        val (status, result) = when {
            insufficient -> GameStatus.DRAW_INSUFFICIENT_MATERIAL to ChessGameResult.Draw(
                reason = DrawReason.INSUFFICIENT_MATERIAL,
                isAutomatic = true,
            )
            fivefold -> GameStatus.DRAW_FIVEFOLD_REPETITION to ChessGameResult.Draw(
                reason = DrawReason.FIVEFOLD_REPETITION,
                isAutomatic = true,
            )
            seventyFiveMove -> GameStatus.DRAW_SEVENTY_FIVE_MOVE_RULE to ChessGameResult.Draw(
                reason = DrawReason.SEVENTY_FIVE_MOVE_RULE,
                isAutomatic = true,
            )
            inCheck -> GameStatus.CHECK to ChessGameResult.Ongoing
            else -> GameStatus.ACTIVE to ChessGameResult.Ongoing
        }

        return PositionEvaluation(
            status = status,
            result = result,
            drawAvailability = drawAvailability,
            inCheck = inCheck,
            legalMoves = legalMoves,
        )
    }
}
