package com.chessman.domain.rules

import com.chessman.domain.model.CastlingRights
import com.chessman.domain.model.ChessBoard
import com.chessman.domain.model.ChessMove
import com.chessman.domain.model.ChessPiece
import com.chessman.domain.model.ChessPosition
import com.chessman.domain.model.PieceColor
import com.chessman.domain.model.PieceType
import com.chessman.domain.model.Square
import kotlin.math.abs

/**
 * Compact mutable board state used internally by the rules engine and Perft
 * so move generation, attack detection, and make/unmake avoid allocations.
 */
internal class InternalBoard(
    val cells: IntArray,
    var activeColor: PieceColor,
    var castlingMask: Int,
    var epIndex: Int,
    var halfmoveClock: Int,
    var fullmoveNumber: Int,
) {
    class UndoState {
        var castlingMask: Int = 0
        var epIndex: Int = -1
        var halfmoveClock: Int = 0
        var fullmoveNumber: Int = 1
    }

    class MoveList(capacity: Int = 256) {
        var data: IntArray = IntArray(capacity)
            private set
        var size: Int = 0
            private set

        fun clear() {
            size = 0
        }

        fun add(move: Int) {
            if (size == data.size) {
                data = data.copyOf(data.size * 2)
            }
            data[size++] = move
        }
    }

    fun findKingIndex(color: PieceColor): Int {
        val target = if (color == PieceColor.WHITE) KING_CODE else -KING_CODE
        for (i in 0 until 64) {
            if (cells[i] == target) return i
        }
        return -1
    }

    fun isInCheck(color: PieceColor = activeColor): Boolean {
        val kingSq = findKingIndex(color)
        if (kingSq < 0) return false
        return isSquareAttacked(kingSq, color.opposite())
    }

    fun isSquareAttacked(sq: Int, attacker: PieceColor): Boolean {
        val file = sq and 7
        val rank = sq ushr 3
        val sign = if (attacker == PieceColor.WHITE) 1 else -1

        // Pawn attacks
        val pawnCode = sign * PAWN_CODE
        if (attacker == PieceColor.WHITE) {
            if (rank > 0) {
                if (file > 0 && cells[((rank - 1) shl 3) or (file - 1)] == pawnCode) return true
                if (file < 7 && cells[((rank - 1) shl 3) or (file + 1)] == pawnCode) return true
            }
        } else {
            if (rank < 7) {
                if (file > 0 && cells[((rank + 1) shl 3) or (file - 1)] == pawnCode) return true
                if (file < 7 && cells[((rank + 1) shl 3) or (file + 1)] == pawnCode) return true
            }
        }

        // Knight attacks
        val knightCode = sign * KNIGHT_CODE
        for (i in KNIGHT_DF.indices) {
            val nf = file + KNIGHT_DF[i]
            val nr = rank + KNIGHT_DR[i]
            if (nf in 0..7 && nr in 0..7 && cells[(nr shl 3) or nf] == knightCode) {
                return true
            }
        }

        // King attacks
        val kingCode = sign * KING_CODE
        for (i in KING_DF.indices) {
            val kf = file + KING_DF[i]
            val kr = rank + KING_DR[i]
            if (kf in 0..7 && kr in 0..7 && cells[(kr shl 3) or kf] == kingCode) {
                return true
            }
        }

        // Orthogonal rays (Rook / Queen)
        val rookCode = sign * ROOK_CODE
        val queenCode = sign * QUEEN_CODE
        for (d in ORTHO_DIRS.indices) {
            val df = ORTHO_DIRS[d][0]
            val dr = ORTHO_DIRS[d][1]
            var cf = file + df
            var cr = rank + dr
            while (cf in 0..7 && cr in 0..7) {
                val c = cells[(cr shl 3) or cf]
                if (c != 0) {
                    if (c == rookCode || c == queenCode) return true
                    break
                }
                cf += df
                cr += dr
            }
        }

        // Diagonal rays (Bishop / Queen)
        val bishopCode = sign * BISHOP_CODE
        for (d in DIAG_DIRS.indices) {
            val df = DIAG_DIRS[d][0]
            val dr = DIAG_DIRS[d][1]
            var cf = file + df
            var cr = rank + dr
            while (cf in 0..7 && cr in 0..7) {
                val c = cells[(cr shl 3) or cf]
                if (c != 0) {
                    if (c == bishopCode || c == queenCode) return true
                    break
                }
                cf += df
                cr += dr
            }
        }

        return false
    }

    fun generateLegalMoves(
        legalOut: MoveList,
        pseudoScratch: MoveList = MoveList(),
        undoScratch: UndoState = UndoState(),
    ) {
        legalOut.clear()
        pseudoScratch.clear()
        generatePseudoLegalMoves(pseudoScratch)

        val mover = activeColor
        for (i in 0 until pseudoScratch.size) {
            val move = pseudoScratch.data[i]
            makePackedMove(move, undoScratch)
            val kingSq = findKingIndex(mover)
            val legal = kingSq >= 0 && !isSquareAttacked(kingSq, mover.opposite())
            unmakePackedMove(move, undoScratch)
            if (legal) {
                legalOut.add(move)
            }
        }
    }

    fun generatePseudoLegalMoves(out: MoveList) {
        val mover = activeColor
        val isWhite = mover == PieceColor.WHITE
        val enemySign = if (isWhite) -1 else 1

        for (sq in 0 until 64) {
            val code = cells[sq]
            if (code == 0) continue
            if (isWhite && code < 0) continue
            if (!isWhite && code > 0) continue

            val file = sq and 7
            val rank = sq ushr 3
            when (abs(code)) {
                PAWN_CODE -> generatePawnMoves(sq, file, rank, code, isWhite, out)
                KNIGHT_CODE -> generateSteppingMoves(sq, file, rank, code, enemySign, KNIGHT_DF, KNIGHT_DR, out)
                BISHOP_CODE -> generateSlidingMoves(sq, file, rank, code, enemySign, DIAG_DIRS, out)
                ROOK_CODE -> generateSlidingMoves(sq, file, rank, code, enemySign, ORTHO_DIRS, out)
                QUEEN_CODE -> {
                    generateSlidingMoves(sq, file, rank, code, enemySign, ORTHO_DIRS, out)
                    generateSlidingMoves(sq, file, rank, code, enemySign, DIAG_DIRS, out)
                }
                KING_CODE -> {
                    generateSteppingMoves(sq, file, rank, code, enemySign, KING_DF, KING_DR, out)
                    generateCastlingMoves(sq, code, isWhite, out)
                }
            }
        }
    }

    private fun generatePawnMoves(
        sq: Int,
        file: Int,
        rank: Int,
        code: Int,
        isWhite: Boolean,
        out: MoveList,
    ) {
        val dir = if (isWhite) 1 else -1
        val startRank = if (isWhite) 1 else 6
        val promoRank = if (isWhite) 7 else 0
        val nextRank = rank + dir

        if (nextRank !in 0..7) return

        // Single push
        val pushSq = (nextRank shl 3) or file
        if (cells[pushSq] == 0) {
            if (nextRank == promoRank) {
                addPromotions(sq, pushSq, code, 0, out)
            } else {
                out.add(packMove(sq, pushSq, 0, FLAG_NONE, code, 0))
                // Double push
                if (rank == startRank) {
                    val doubleSq = ((rank + 2 * dir) shl 3) or file
                    if (cells[doubleSq] == 0) {
                        out.add(packMove(sq, doubleSq, 0, FLAG_DOUBLE_PUSH, code, 0))
                    }
                }
            }
        }

        // Diagonal captures & en passant
        for (df in intArrayOf(-1, 1)) {
            val cf = file + df
            if (cf !in 0..7) continue
            val targetSq = (nextRank shl 3) or cf
            val targetCode = cells[targetSq]
            val isEnemy = if (isWhite) targetCode < 0 else targetCode > 0
            if (isEnemy) {
                if (nextRank == promoRank) {
                    addPromotions(sq, targetSq, code, targetCode, out)
                } else {
                    out.add(packMove(sq, targetSq, 0, FLAG_NONE, code, targetCode))
                }
            } else if (targetSq == epIndex) {
                val capturedPawnSq = (rank shl 3) or cf
                val capturedPawnCode = cells[capturedPawnSq]
                val expectedEnemyPawn = if (isWhite) -PAWN_CODE else PAWN_CODE
                if (capturedPawnCode == expectedEnemyPawn) {
                    out.add(packMove(sq, targetSq, 0, FLAG_EN_PASSANT, code, capturedPawnCode))
                }
            }
        }
    }

    private fun addPromotions(
        from: Int,
        to: Int,
        movedCode: Int,
        capturedCode: Int,
        out: MoveList,
    ) {
        out.add(packMove(from, to, QUEEN_CODE, FLAG_NONE, movedCode, capturedCode))
        out.add(packMove(from, to, ROOK_CODE, FLAG_NONE, movedCode, capturedCode))
        out.add(packMove(from, to, BISHOP_CODE, FLAG_NONE, movedCode, capturedCode))
        out.add(packMove(from, to, KNIGHT_CODE, FLAG_NONE, movedCode, capturedCode))
    }

    private fun generateSteppingMoves(
        sq: Int,
        file: Int,
        rank: Int,
        code: Int,
        enemySign: Int,
        dfList: IntArray,
        drList: IntArray,
        out: MoveList,
    ) {
        for (i in dfList.indices) {
            val nf = file + dfList[i]
            val nr = rank + drList[i]
            if (nf !in 0..7 || nr !in 0..7) continue
            val targetSq = (nr shl 3) or nf
            val targetCode = cells[targetSq]
            if (targetCode == 0 || targetCode * enemySign > 0) {
                out.add(packMove(sq, targetSq, 0, FLAG_NONE, code, targetCode))
            }
        }
    }

    private fun generateSlidingMoves(
        sq: Int,
        file: Int,
        rank: Int,
        code: Int,
        enemySign: Int,
        dirs: Array<IntArray>,
        out: MoveList,
    ) {
        for (d in dirs.indices) {
            val df = dirs[d][0]
            val dr = dirs[d][1]
            var cf = file + df
            var cr = rank + dr
            while (cf in 0..7 && cr in 0..7) {
                val targetSq = (cr shl 3) or cf
                val targetCode = cells[targetSq]
                if (targetCode == 0) {
                    out.add(packMove(sq, targetSq, 0, FLAG_NONE, code, 0))
                } else {
                    if (targetCode * enemySign > 0) {
                        out.add(packMove(sq, targetSq, 0, FLAG_NONE, code, targetCode))
                    }
                    break
                }
                cf += df
                cr += dr
            }
        }
    }

    private fun generateCastlingMoves(
        kingSq: Int,
        kingCode: Int,
        isWhite: Boolean,
        out: MoveList,
    ) {
        val expectedKingSq = if (isWhite) E1 else E8
        if (kingSq != expectedKingSq) return

        val opponent = if (isWhite) PieceColor.BLACK else PieceColor.WHITE
        val expectedRookCode = if (isWhite) ROOK_CODE else -ROOK_CODE

        // Kingside
        val ksRight = if (isWhite) WK_BIT else BK_BIT
        if ((castlingMask and ksRight) != 0) {
            val fSq = kingSq + 1
            val gSq = kingSq + 2
            val hSq = kingSq + 3
            if (cells[fSq] == 0 && cells[gSq] == 0 && cells[hSq] == expectedRookCode) {
                if (!isSquareAttacked(kingSq, opponent) &&
                    !isSquareAttacked(fSq, opponent) &&
                    !isSquareAttacked(gSq, opponent)
                ) {
                    out.add(packMove(kingSq, gSq, 0, FLAG_CASTLING, kingCode, 0))
                }
            }
        }

        // Queenside
        val qsRight = if (isWhite) WQ_BIT else BQ_BIT
        if ((castlingMask and qsRight) != 0) {
            val dSq = kingSq - 1
            val cSq = kingSq - 2
            val bSq = kingSq - 3
            val aSq = kingSq - 4
            if (cells[dSq] == 0 && cells[cSq] == 0 && cells[bSq] == 0 && cells[aSq] == expectedRookCode) {
                if (!isSquareAttacked(kingSq, opponent) &&
                    !isSquareAttacked(dSq, opponent) &&
                    !isSquareAttacked(cSq, opponent)
                ) {
                    out.add(packMove(kingSq, cSq, 0, FLAG_CASTLING, kingCode, 0))
                }
            }
        }
    }

    fun makePackedMove(move: Int, undo: UndoState) {
        undo.castlingMask = castlingMask
        undo.epIndex = epIndex
        undo.halfmoveClock = halfmoveClock
        undo.fullmoveNumber = fullmoveNumber

        val from = moveFrom(move)
        val to = moveTo(move)
        val promo = movePromo(move)
        val flag = moveFlag(move)
        val movedCode = moveMovedCode(move)
        val capturedCode = moveCapturedCode(move)

        cells[from] = 0

        if (flag == FLAG_EN_PASSANT) {
            val capSq = (from and 56) or (to and 7)
            cells[capSq] = 0
        }

        cells[to] = if (promo != 0) {
            if (activeColor == PieceColor.WHITE) promo else -promo
        } else {
            movedCode
        }

        if (flag == FLAG_CASTLING) {
            if (to - from == 2) {
                cells[from + 1] = cells[from + 3]
                cells[from + 3] = 0
            } else {
                cells[from - 1] = cells[from - 4]
                cells[from - 4] = 0
            }
        }

        castlingMask = castlingMask and CASTLING_UPDATE_MASK[from] and CASTLING_UPDATE_MASK[to]
        epIndex = if (flag == FLAG_DOUBLE_PUSH) (from + to) ushr 1 else -1

        if (abs(movedCode) == PAWN_CODE || capturedCode != 0) {
            halfmoveClock = 0
        } else {
            halfmoveClock += 1
        }

        if (activeColor == PieceColor.BLACK) {
            fullmoveNumber += 1
        }
        activeColor = activeColor.opposite()
    }

    fun unmakePackedMove(move: Int, undo: UndoState) {
        activeColor = activeColor.opposite()
        castlingMask = undo.castlingMask
        epIndex = undo.epIndex
        halfmoveClock = undo.halfmoveClock
        fullmoveNumber = undo.fullmoveNumber

        val from = moveFrom(move)
        val to = moveTo(move)
        val flag = moveFlag(move)
        val movedCode = moveMovedCode(move)
        val capturedCode = moveCapturedCode(move)

        cells[from] = movedCode
        if (flag == FLAG_EN_PASSANT) {
            cells[to] = 0
            val capSq = (from and 56) or (to and 7)
            cells[capSq] = capturedCode
        } else {
            cells[to] = capturedCode
        }

        if (flag == FLAG_CASTLING) {
            if (to - from == 2) {
                cells[from + 3] = cells[from + 1]
                cells[from + 1] = 0
            } else {
                cells[from - 4] = cells[from - 1]
                cells[from - 1] = 0
            }
        }
    }

    fun toPosition(): ChessPosition = ChessPosition(
        board = ChessBoard.fromCellsCopy(cells),
        activeColor = activeColor,
        castlingRights = CastlingRights(
            whiteKingside = (castlingMask and WK_BIT) != 0,
            whiteQueenside = (castlingMask and WQ_BIT) != 0,
            blackKingside = (castlingMask and BK_BIT) != 0,
            blackQueenside = (castlingMask and BQ_BIT) != 0,
        ),
        enPassantTarget = if (epIndex >= 0) Square(epIndex) else null,
        halfmoveClock = halfmoveClock,
        fullmoveNumber = fullmoveNumber,
    )

    fun toChessMove(move: Int): ChessMove {
        val from = Square(moveFrom(move))
        val to = Square(moveTo(move))
        val movedPiece = decodePiece(moveMovedCode(move))
            ?: error("Invalid moved piece code in packed move")
        val capturedPiece = decodePiece(moveCapturedCode(move))
        val promo = movePromo(move).let { if (it == 0) null else PieceType.entries[it - 1] }
        val flag = moveFlag(move)
        return ChessMove(
            from = from,
            to = to,
            piece = movedPiece,
            capturedPiece = capturedPiece,
            promotion = promo,
            isCastling = flag == FLAG_CASTLING,
            isEnPassant = flag == FLAG_EN_PASSANT,
        )
    }

    companion object {
        const val PAWN_CODE = 1
        const val KNIGHT_CODE = 2
        const val BISHOP_CODE = 3
        const val ROOK_CODE = 4
        const val QUEEN_CODE = 5
        const val KING_CODE = 6

        const val WK_BIT = 1
        const val WQ_BIT = 2
        const val BK_BIT = 4
        const val BQ_BIT = 8

        const val FLAG_NONE = 0
        const val FLAG_CASTLING = 1
        const val FLAG_EN_PASSANT = 2
        const val FLAG_DOUBLE_PUSH = 3

        private const val A1 = 0
        private const val E1 = 4
        private const val H1 = 7
        private const val A8 = 56
        private const val E8 = 60
        private const val H8 = 63

        private val KNIGHT_DF = intArrayOf(-2, -1, 1, 2, 2, 1, -1, -2)
        private val KNIGHT_DR = intArrayOf(-1, -2, -2, -1, 1, 2, 2, 1)
        private val KING_DF = intArrayOf(-1, 0, 1, -1, 1, -1, 0, 1)
        private val KING_DR = intArrayOf(-1, -1, -1, 0, 0, 1, 1, 1)
        private val ORTHO_DIRS = arrayOf(
            intArrayOf(1, 0),
            intArrayOf(-1, 0),
            intArrayOf(0, 1),
            intArrayOf(0, -1),
        )
        private val DIAG_DIRS = arrayOf(
            intArrayOf(1, 1),
            intArrayOf(1, -1),
            intArrayOf(-1, 1),
            intArrayOf(-1, -1),
        )

        private val CASTLING_UPDATE_MASK = IntArray(64) { 0b1111 }.apply {
            this[E1] = 0b1100
            this[H1] = 0b1110
            this[A1] = 0b1101
            this[E8] = 0b0011
            this[H8] = 0b1011
            this[A8] = 0b0111
        }

        fun fromPosition(position: ChessPosition): InternalBoard {
            var mask = 0
            if (position.castlingRights.whiteKingside) mask = mask or WK_BIT
            if (position.castlingRights.whiteQueenside) mask = mask or WQ_BIT
            if (position.castlingRights.blackKingside) mask = mask or BK_BIT
            if (position.castlingRights.blackQueenside) mask = mask or BQ_BIT
            return InternalBoard(
                cells = position.board.copyCells(),
                activeColor = position.activeColor,
                castlingMask = mask,
                epIndex = position.enPassantTarget?.index ?: -1,
                halfmoveClock = position.halfmoveClock,
                fullmoveNumber = position.fullmoveNumber,
            )
        }

        fun packMove(
            from: Int,
            to: Int,
            promo: Int,
            flag: Int,
            movedCode: Int,
            capturedCode: Int,
        ): Int = (from and 0x3F) or
            ((to and 0x3F) shl 6) or
            ((promo and 0x7) shl 12) or
            ((flag and 0x3) shl 15) or
            (((movedCode + 6) and 0xF) shl 17) or
            (((capturedCode + 6) and 0xF) shl 21)

        fun moveFrom(move: Int): Int = move and 0x3F
        fun moveTo(move: Int): Int = (move ushr 6) and 0x3F
        fun movePromo(move: Int): Int = (move ushr 12) and 0x7
        fun moveFlag(move: Int): Int = (move ushr 15) and 0x3
        fun moveMovedCode(move: Int): Int = ((move ushr 17) and 0xF) - 6
        fun moveCapturedCode(move: Int): Int = ((move ushr 21) and 0xF) - 6

        fun decodePiece(code: Int): ChessPiece? {
            if (code == 0) return null
            val color = if (code > 0) PieceColor.WHITE else PieceColor.BLACK
            val ordinal = abs(code) - 1
            return ChessPiece(PieceType.entries[ordinal], color)
        }
    }
}
