package com.chessman.engine.uci

import com.chessman.domain.model.ChessDifficulty
import com.chessman.domain.model.ChessPosition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UciProtocolCodecTest {

    @Test
    fun `formats position fen, difficulty options, and go commands`() {
        val initial = ChessPosition.initial()
        assertEquals(
            "position fen rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1",
            UciProtocolCodec.positionFenCommand(initial),
        )
        assertEquals(
            listOf("setoption name Skill Level value 10"),
            UciProtocolCodec.difficultyOptionCommands(ChessDifficulty.MEDIUM),
        )
        assertEquals(
            "go depth 9 movetime 600",
            UciProtocolCodec.goCommand(ChessDifficulty.MEDIUM),
        )
    }

    @Test
    fun `parses info centipawn and mate scores while ignoring bound lines`() {
        val cpInfo = UciProtocolCodec.parseInfoLine(
            "info depth 12 seldepth 16 multipv 1 score cp 42 nodes 1234 nps 50000 pv e2e4 e7e5",
        )
        assertNotNull(cpInfo)
        assertEquals(12, cpInfo?.depth)
        assertEquals(42, cpInfo?.evaluationCentipawns)
        assertNull(cpInfo?.mateInMoves)

        val mateInfo = UciProtocolCodec.parseInfoLine(
            "info depth 8 score mate -2 nodes 500 pv d8h4",
        )
        assertNotNull(mateInfo)
        assertEquals(8, mateInfo?.depth)
        assertNull(mateInfo?.evaluationCentipawns)
        assertEquals(-2, mateInfo?.mateInMoves)

        assertNull(
            UciProtocolCodec.parseInfoLine("info depth 10 score cp 15 lowerbound nodes 200 pv e2e4"),
        )
        assertNull(UciProtocolCodec.parseInfoLine("info string NNUE evaluation using nn-1a298aa575a0.nnue"))
    }

    @Test
    fun `parses bestmove with optional ponder and handles none`() {
        val normal = UciProtocolCodec.parseBestMoveLine("bestmove e2e4 ponder e7e5")
        assertEquals("e2e4", normal?.bestMoveUci)
        assertEquals("e7e5", normal?.ponderMoveUci)

        val promo = UciProtocolCodec.parseBestMoveLine("bestmove a7a8q")
        assertEquals("a7a8q", promo?.bestMoveUci)
        assertNull(promo?.ponderMoveUci)

        val none = UciProtocolCodec.parseBestMoveLine("bestmove (none)")
        assertNotNull(none)
        assertNull(none?.bestMoveUci)
        assertTrue(
            UciProtocolCodec.toSearchResult(none!!, null) == null,
        )
    }
}
