package com.chessman.domain.rules

import com.chessman.domain.common.DomainResult
import com.chessman.domain.model.ChessGameResult
import com.chessman.domain.model.ChessPosition
import com.chessman.domain.model.DrawReason
import com.chessman.domain.model.GameStatus
import com.chessman.domain.model.PieceColor
import com.chessman.domain.model.PieceType
import com.chessman.domain.model.Square
import com.chessman.domain.model.WinReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChessRulesEngineTest {

    @Test
    fun `castling allowed only when path clear and king not in through or into check`() {
        // Both castling options open for White
        val openPos = FenCodec.parseOrThrow("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1")
        val kingMoves = ChessRulesEngine.generateLegalMovesFrom(openPos, Square.E1).map { it.uci }.toSet()
        assertTrue("e1g1" in kingMoves)
        assertTrue("e1c1" in kingMoves)

        // Attacking f1 blocks kingside castling; attacking d1 blocks queenside castling
        val attackedTransit = FenCodec.parseOrThrow("4k3/8/8/8/8/5r2/8/R3K2R w KQ - 0 1")
        val movesAttackedF1 = ChessRulesEngine.generateLegalMovesFrom(attackedTransit, Square.E1).map { it.uci }.toSet()
        assertFalse("e1g1" in movesAttackedF1)
        assertTrue("e1c1" in movesAttackedF1)

        // Queenside b1 attacked does NOT block queenside castling (only e1, d1, c1 matter)
        val b1Attacked = FenCodec.parseOrThrow("1r2k3/8/8/8/8/8/8/R3K2R w KQ - 0 1")
        val movesB1Attacked = ChessRulesEngine.generateLegalMovesFrom(b1Attacked, Square.E1).map { it.uci }.toSet()
        assertTrue("e1c1" in movesB1Attacked)

        // In check blocks all castling
        val inCheck = FenCodec.parseOrThrow("4r1k1/8/8/8/8/8/8/R3K2R w KQ - 0 1")
        val movesInCheck = ChessRulesEngine.generateLegalMovesFrom(inCheck, Square.E1).map { it.uci }.toSet()
        assertFalse("e1g1" in movesInCheck)
        assertFalse("e1c1" in movesInCheck)
    }

    @Test
    fun `capturing opponent corner rook revokes castling right`() {
        val pos = FenCodec.parseOrThrow("r3k2r/8/8/8/8/8/1B6/4K3 w kq - 0 1")
        val next = ChessRulesEngine.makeMove(pos, Square.fromAlgebraic("b2"), Square.H8)
        assertTrue(next is DomainResult.Success)
        val nextPos = (next as DomainResult.Success).value.first
        assertFalse(nextPos.castlingRights.blackKingside)
        assertTrue(nextPos.castlingRights.blackQueenside)
    }

    @Test
    fun `en passant works normally and rejects horizontal discovered check`() {
        // Legal en passant capture e5xd6
        val legalEp = FenCodec.parseOrThrow("4k3/8/8/3pP3/8/8/8/4K3 w - d6 0 1")
        val epMoves = ChessRulesEngine.generateLegalMovesFrom(legalEp, Square.fromAlgebraic("e5"))
        assertTrue(epMoves.any { it.isEnPassant && it.to == Square.fromAlgebraic("d6") })

        val applied = ChessRulesEngine.makeMove(legalEp, Square.fromAlgebraic("e5"), Square.fromAlgebraic("d6"))
        assertTrue(applied is DomainResult.Success)
        val afterEp = (applied as DomainResult.Success).value.first
        assertNull(afterEp.board[Square.fromAlgebraic("d5")])
        assertEquals(PieceColor.WHITE, afterEp.board[Square.fromAlgebraic("d6")]?.color)

        // Horizontal discovered check: Ka5, Pe5, pd5, rh5 -> e5xd6 leaves Ka5 attacked by rh5
        val illegalEpPin = FenCodec.parseOrThrow("4k3/8/8/K2pP2r/8/8/8/8 w - d6 0 1")
        val pinnedMoves = ChessRulesEngine.generateLegalMovesFrom(illegalEpPin, Square.fromAlgebraic("e5"))
        assertFalse(pinnedMoves.any { it.isEnPassant })
    }

    @Test
    fun `pawn promotion generates all four targets on push and capture`() {
        val pos = FenCodec.parseOrThrow("k2r4/4P3/8/8/8/8/8/4K3 w - - 0 1")
        val e7Moves = ChessRulesEngine.generateLegalMovesFrom(pos, Square.fromAlgebraic("e7"))
        val pushPromos = e7Moves.filter { it.to == Square.E8 }.map { it.promotion }.toSet()
        val capPromos = e7Moves.filter { it.to == Square.D8 }.map { it.promotion }.toSet()

        assertEquals(PieceType.PROMOTION_TARGETS.toSet(), pushPromos)
        assertEquals(PieceType.PROMOTION_TARGETS.toSet(), capPromos)
    }

    @Test
    fun `pins and double check restrict legal moves`() {
        // Absolute pin: White bishop on e2 pinned to Ke1 by black rook on e8
        val pinnedPos = FenCodec.parseOrThrow("4r2k/8/8/8/8/8/4B3/4K3 w - - 0 1")
        assertTrue(ChessRulesEngine.generateLegalMovesFrom(pinnedPos, Square.fromAlgebraic("e2")).isEmpty())

        // Double check: White king on e1 attacked by Nd3 + Re8 -> only king moves allowed
        val doubleCheck = FenCodec.parseOrThrow("k3r3/8/8/8/8/3n4/8/3QK2R w - - 0 1")
        val allMoves = ChessRulesEngine.generateLegalMoves(doubleCheck)
        assertTrue(allMoves.isNotEmpty())
        assertTrue(allMoves.all { it.piece.type == PieceType.KING })
    }

    @Test
    fun `discovered check delivers check status`() {
        val pos = FenCodec.parseOrThrow("4k3/8/8/8/8/8/4B3/4R1K1 w - - 0 1")
        val res = ChessRulesEngine.makeMove(pos, Square.fromAlgebraic("e2"), Square.fromAlgebraic("b5"))
        assertTrue(res is DomainResult.Success)
        val (nextPos, move) = (res as DomainResult.Success).value
        assertTrue(ChessRulesEngine.isInCheck(nextPos))
        assertEquals("Bb5+", move.notation?.san)
    }

    @Test
    fun `checkmate and stalemate detected accurately`() {
        // Fool's mate
        var pos = ChessPosition.initial()
        pos = ChessRulesEngine.makeMove(pos, Square.fromAlgebraic("f2"), Square.fromAlgebraic("f3")).let { (it as DomainResult.Success).value.first }
        pos = ChessRulesEngine.makeMove(pos, Square.fromAlgebraic("e7"), Square.fromAlgebraic("e5")).let { (it as DomainResult.Success).value.first }
        pos = ChessRulesEngine.makeMove(pos, Square.fromAlgebraic("g2"), Square.fromAlgebraic("g4")).let { (it as DomainResult.Success).value.first }
        val mateMove = ChessRulesEngine.makeMove(pos, Square.fromAlgebraic("d8"), Square.fromAlgebraic("h4")) as DomainResult.Success

        assertEquals("Qh4#", mateMove.value.second.notation?.san)
        val mateEval = ChessRulesEngine.evaluatePosition(mateMove.value.first)
        assertEquals(GameStatus.CHECKMATE, mateEval.status)
        assertEquals(ChessGameResult.Win(PieceColor.BLACK, WinReason.CHECKMATE), mateEval.result)

        // Stalemate: Black king on h8, White queen g6 + king f7
        val stalematePos = FenCodec.parseOrThrow("7k/5K2/6Q1/8/8/8/8/8 b - - 0 1")
        val staleEval = ChessRulesEngine.evaluatePosition(stalematePos)
        assertEquals(GameStatus.STALEMATE, staleEval.status)
        assertEquals(ChessGameResult.Draw(DrawReason.STALEMATE, isAutomatic = true), staleEval.result)
    }

    @Test
    fun `insufficient material covers FIDE dead position combinations`() {
        assertTrue(ChessRulesEngine.isInsufficientMaterial(FenCodec.parseOrThrow("4k3/8/8/8/8/8/8/4K3 w - - 0 1").board))
        assertTrue(ChessRulesEngine.isInsufficientMaterial(FenCodec.parseOrThrow("4k3/8/8/8/8/8/4N3/4K3 w - - 0 1").board))
        assertTrue(ChessRulesEngine.isInsufficientMaterial(FenCodec.parseOrThrow("4k3/8/8/8/8/8/4B3/4K3 w - - 0 1").board))
        // Same-color bishops (c1 dark, f8 dark) -> insufficient
        assertTrue(ChessRulesEngine.isInsufficientMaterial(FenCodec.parseOrThrow("4kb2/8/8/8/8/8/8/2B1K3 w - - 0 1").board))
        // Opposite-color bishops (c1 dark, c8 light) -> NOT insufficient
        assertFalse(ChessRulesEngine.isInsufficientMaterial(FenCodec.parseOrThrow("2b1k3/8/8/8/8/8/8/2B1K3 w - - 0 1").board))
        // K+N+N vs K -> NOT automatic insufficient material under FIDE rules
        assertFalse(ChessRulesEngine.isInsufficientMaterial(FenCodec.parseOrThrow("4k3/8/8/8/8/8/3NN3/4K3 w - - 0 1").board))
    }

    @Test
    fun `checkmate overrides fifty and seventy-five move rule`() {
        val mateAtHighClock = FenCodec.parseOrThrow("7k/6Q1/6K1/8/8/8/8/8 b - - 150 90")
        val eval = ChessRulesEngine.evaluatePosition(mateAtHighClock)
        assertEquals(GameStatus.CHECKMATE, eval.status)
        assertEquals(ChessGameResult.Win(PieceColor.WHITE, WinReason.CHECKMATE), eval.result)
    }

    @Test
    fun `repetition positionKey respects FIDE legal en passant distinction`() {
        // Position with pseudo-ep e6 where White actually has pawn on d5 -> legal ep exists
        val withLegalEp = FenCodec.parseOrThrow("4k3/8/8/3Pp3/8/8/8/4K3 w - e6 0 1")
        // Same placement without ep target
        val withoutEp = FenCodec.parseOrThrow("4k3/8/8/3Pp3/8/8/8/4K3 w - - 0 1")
        assertFalse(ChessRulesEngine.positionKey(withLegalEp) == ChessRulesEngine.positionKey(withoutEp))

        // Position where ep target e6 exists in FEN, but White has NO pawn able to capture on e6
        val withUnusableEp = FenCodec.parseOrThrow("4k3/8/8/4p3/8/8/8/4K3 w - e6 0 1")
        val sameNoEp = FenCodec.parseOrThrow("4k3/8/8/4p3/8/8/8/4K3 w - - 0 1")
        assertEquals(ChessRulesEngine.positionKey(withUnusableEp), ChessRulesEngine.positionKey(sameNoEp))
    }
}
