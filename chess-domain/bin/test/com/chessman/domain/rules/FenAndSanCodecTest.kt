package com.chessman.domain.rules

import com.chessman.domain.common.DomainResult
import com.chessman.domain.model.ChessPosition
import com.chessman.domain.model.PieceType
import com.chessman.domain.model.Square
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FenAndSanCodecTest {

    @Test
    fun `fen roundtrip preserves initial and complex positions`() {
        val fens = listOf(
            ChessPosition.INITIAL_FEN,
            "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1",
            "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq e3 0 1",
            "8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 12 42",
        )
        for (fen in fens) {
            val parsed = FenCodec.parse(fen)
            assertTrue("Expected valid FEN: $fen", parsed is DomainResult.Success)
            assertEquals(fen, FenCodec.toFen((parsed as DomainResult.Success).value))
        }
    }

    @Test
    fun `fen rejects invalid positions`() {
        val invalidFens = listOf(
            "",
            "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0", // 5 fields
            "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP w KQkq - 0 1", // 7 ranks
            "rnbqkbnr/ppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1", // rank sum 7
            "rnbq1bnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1", // missing black king
            "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNK w KQkq - 0 1", // 2 white kings
            "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/PNBQKBNR w KQkq - 0 1", // pawn on rank 1
            "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBN1 w KQkq - 0 1", // K right without h1 rook
            "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq e4 0 1", // wrong ep rank for white
            "4k3/8/8/8/8/8/8/4K2r b - - 0 1", // white in check while black to move
        )
        for (fen in invalidFens) {
            assertTrue("Expected FEN rejection for: $fen", FenCodec.parse(fen) is DomainResult.Failure)
        }
    }

    @Test
    fun `san handles disambiguation by file, rank, and full square`() {
        // File disambiguation: two knights on b1 and f3 can both move to d2
        val fileDisambig = FenCodec.parseOrThrow("4k3/8/8/8/8/5N2/8/1N2K3 w - - 0 1")
        val knightB1ToD2 = ChessRulesEngine.makeMove(fileDisambig, Square.B1, Square.fromAlgebraic("d2")) as DomainResult.Success
        assertEquals("Nbd2", knightB1ToD2.value.second.notation?.san)

        // Rank disambiguation: two rooks on a1 and a5 can both move to a3
        val rankDisambig = FenCodec.parseOrThrow("4k3/8/8/R7/8/8/8/R3K3 w - - 0 1")
        val rookA1ToA3 = ChessRulesEngine.makeMove(rankDisambig, Square.A1, Square.fromAlgebraic("a3")) as DomainResult.Success
        assertEquals("R1a3", rookA1ToA3.value.second.notation?.san)

        // Full square disambiguation: three queens on a1, a5, e1 can all reach e5 -> Qa1 needs Qa1e5
        val fullDisambig = FenCodec.parseOrThrow("8/7k/8/Q7/8/8/8/Q3Q1K1 w - - 0 1")
        val queenA1ToE5 = ChessRulesEngine.makeMove(fullDisambig, Square.A1, Square.fromAlgebraic("e5")) as DomainResult.Success
        assertEquals("Qa1e5", queenA1ToE5.value.second.notation?.san)
    }

    @Test
    fun `san handles castling, underpromotion, check, checkmate, and roundtrip parsing`() {
        // Underpromotion with checkmate: f7->f8=R#
        val promoMate = FenCodec.parseOrThrow("7k/5P2/6K1/8/8/8/8/8 w - - 0 1")
        val underpromo = ChessRulesEngine.makeMove(promoMate, Square.fromAlgebraic("f7"), Square.F8, PieceType.ROOK) as DomainResult.Success
        assertEquals("f8=R#", underpromo.value.second.notation?.san)

        val parsed = SanCodec.parseSan(promoMate, "f8=R#") as DomainResult.Success
        assertEquals("f7f8r", parsed.value.uci)

        // Castling SAN + 0-0 alias parsing
        val castlePos = FenCodec.parseOrThrow("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1")
        val oo = ChessRulesEngine.makeMove(castlePos, Square.E1, Square.G1) as DomainResult.Success
        assertEquals("O-O", oo.value.second.notation?.san)
        val ooo = ChessRulesEngine.makeMove(castlePos, Square.E1, Square.C1) as DomainResult.Success
        assertEquals("O-O-O", ooo.value.second.notation?.san)
        assertEquals("e1g1", (SanCodec.parseSan(castlePos, "0-0") as DomainResult.Success).value.uci)
        assertEquals("e1c1", (SanCodec.parseSan(castlePos, "0-0-0") as DomainResult.Success).value.uci)
    }
}
