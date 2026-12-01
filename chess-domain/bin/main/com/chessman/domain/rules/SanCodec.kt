package com.chessman.domain.rules

import com.chessman.domain.common.DomainError
import com.chessman.domain.common.DomainResult
import com.chessman.domain.model.ChessMove
import com.chessman.domain.model.ChessPosition
import com.chessman.domain.model.PieceType

/**
 * Standard Algebraic Notation (SAN) generator and parser.
 */
object SanCodec {

    fun toSan(
        position: ChessPosition,
        move: ChessMove,
        legalMoves: List<ChessMove> = ChessRulesEngine.generateLegalMoves(position),
        nextPosition: ChessPosition = ChessRulesEngine.applyMoveUnchecked(position, move),
    ): String {
        val base = buildBaseSan(move, legalMoves)
        val suffix = when {
            !ChessRulesEngine.isInCheck(nextPosition) -> ""
            ChessRulesEngine.generateLegalMoves(nextPosition).isEmpty() -> "#"
            else -> "+"
        }
        return base + suffix
    }

    fun parseSan(position: ChessPosition, san: String): DomainResult<ChessMove> {
        val normalized = san.trim()
            .replace("0-0-0", "O-O-O")
            .replace("0-0", "O-O")
        if (normalized.isEmpty()) {
            return DomainResult.Failure(DomainError.Validation("SAN move must not be blank"))
        }

        val legalMoves = ChessRulesEngine.generateLegalMoves(position)
        val candidates = legalMoves.map { move ->
            val generatedSan = toSan(position, move, legalMoves)
            move to generatedSan
        }

        val exact = candidates.firstOrNull { (_, generated) -> generated == normalized }
        if (exact != null) {
            return DomainResult.Success(exact.first)
        }

        val strippedInput = normalized.trimEnd('+', '#')
        val strippedMatch = candidates.firstOrNull { (_, generated) ->
            generated.trimEnd('+', '#') == strippedInput
        }
        return if (strippedMatch != null && !normalized.endsWith("+") && !normalized.endsWith("#")) {
            DomainResult.Success(strippedMatch.first)
        } else {
            DomainResult.Failure(
                DomainError.Validation("Illegal or unrecognized SAN move '$san' in current position"),
            )
        }
    }

    private fun buildBaseSan(move: ChessMove, legalMoves: List<ChessMove>): String {
        if (move.isCastling) {
            return if (move.isKingsideCastling) "O-O" else "O-O-O"
        }

        return buildString {
            if (move.piece.type == PieceType.PAWN) {
                if (move.isCapture) {
                    append(move.from.fileChar)
                    append('x')
                }
                append(move.to.algebraic)
                if (move.promotion != null) {
                    append('=')
                    append(move.promotion.sanLetter)
                }
            } else {
                append(move.piece.type.sanLetter)
                append(disambiguation(move, legalMoves))
                if (move.isCapture) {
                    append('x')
                }
                append(move.to.algebraic)
            }
        }
    }

    private fun disambiguation(move: ChessMove, legalMoves: List<ChessMove>): String {
        val ambiguous = legalMoves.filter { other ->
            other.piece == move.piece &&
                other.to == move.to &&
                other.from != move.from
        }
        if (ambiguous.isEmpty()) return ""

        val sameFile = ambiguous.any { it.from.file == move.from.file }
        if (!sameFile) return move.from.fileChar.toString()

        val sameRank = ambiguous.any { it.from.rank == move.from.rank }
        if (!sameRank) return move.from.rankNumber.toString()

        return move.from.algebraic
    }
}
