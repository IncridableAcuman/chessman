package com.chessman.domain.model

import com.chessman.domain.gateway.EngineSearchResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChessModelsTest {

    @Test
    fun `square coordinates, coloring, and offsets behave accurately`() {
        assertEquals("a1", Square.A1.algebraic)
        assertFalse(Square.A1.isLightSquare)
        assertTrue(Square.H1.isLightSquare)
        assertTrue(Square.A8.isLightSquare)
        assertFalse(Square.H8.isLightSquare)

        assertEquals(Square.fromAlgebraic("e4"), Square.of(4, 3))
        assertEquals(Square.fromAlgebraic("f5"), Square.of(4, 3).offset(1, 1))
        assertNull(Square.A1.offset(-1, 0))
        assertNull(Square.fromAlgebraicOrNull("i9"))
        assertNull(Square.fromAlgebraicOrNull("e"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `square rejects out-of-bounds index`() {
        Square(64)
    }

    @Test
    fun `chess board immutability, equality, and piece lookups work`() {
        val initial = ChessBoard.initial()
        assertEquals(32, initial.pieces().size)
        assertEquals(16, initial.pieces(PieceColor.WHITE).size)
        assertEquals(Square.E1, initial.findKing(PieceColor.WHITE))
        assertEquals(Square.E8, initial.findKing(PieceColor.BLACK))

        val moved = initial.movePiece(Square.fromAlgebraic("e2"), Square.fromAlgebraic("e4"))
        assertNull(moved[Square.fromAlgebraic("e2")])
        assertEquals(ChessPiece(PieceType.PAWN, PieceColor.WHITE), moved[Square.fromAlgebraic("e4")])
        // Original remains unchanged
        assertEquals(ChessPiece(PieceType.PAWN, PieceColor.WHITE), initial[Square.fromAlgebraic("e2")])
        assertNotEquals(initial, moved)
    }

    @Test
    fun `castling rights roundtrip and mutation helpers`() {
        assertEquals("KQkq", CastlingRights.ALL.toFen())
        assertEquals("-", CastlingRights.NONE.toFen())
        assertEquals(CastlingRights.ALL, CastlingRights.fromFenOrNull("KQkq"))
        assertNull(CastlingRights.fromFenOrNull("KK"))
        assertNull(CastlingRights.fromFenOrNull("X"))

        val withoutWhite = CastlingRights.ALL.withoutColor(PieceColor.WHITE)
        assertEquals("kq", withoutWhite.toFen())
        assertEquals("Kq", CastlingRights.ALL.withoutRookSquare(Square.A1).withoutRookSquare(Square.H8).toFen())
    }

    @Test
    fun `chess clock ticks, increments, and detects flag`() {
        var clock = ChessClock.minutes(1, incrementSeconds = 2).start(PieceColor.WHITE)
        clock = clock.tick(15_000L)
        assertEquals(45_000L, clock.whiteRemainingMillis)
        clock = clock.completeMoveFor(PieceColor.WHITE)
        assertEquals(47_000L, clock.whiteRemainingMillis)
        assertEquals(PieceColor.BLACK, clock.activeColor)

        clock = clock.tick(100_000L)
        assertEquals(0L, clock.blackRemainingMillis)
        assertTrue(clock.isFlagged(PieceColor.BLACK))
        // No increment added when flagged
        clock = clock.completeMoveFor(PieceColor.BLACK)
        assertEquals(0L, clock.blackRemainingMillis)
    }

    @Test
    fun `chess move, piece, notation, and gateway result invariants`() {
        val wp = ChessPiece.fromFenChar('N')
        assertEquals(ChessPiece(PieceType.KNIGHT, PieceColor.WHITE), wp)
        assertEquals('N', wp?.fenChar)
        assertNull(ChessPiece.fromFenChar('X'))

        val promoMove = ChessMove(
            from = Square.fromAlgebraic("e7"),
            to = Square.E8,
            piece = ChessPiece(PieceType.PAWN, PieceColor.WHITE),
            promotion = PieceType.KNIGHT,
        )
        assertEquals("e7e8n", promoMove.uci)
        assertFalse(promoMove.isCapture)

        val engineResult = EngineSearchResult(bestMoveUci = "e2e4", evaluationCentipawns = 25, depth = 12)
        assertEquals("e2e4", engineResult.bestMoveUci)
    }
}
