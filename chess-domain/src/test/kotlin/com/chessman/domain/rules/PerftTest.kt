package com.chessman.domain.rules

import com.chessman.domain.model.ChessPosition
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Validates legal move generation against Chess Programming Wiki reference Perft node counts.
 */
class PerftTest {

    @Test
    fun `perft initial position depths 1 to 5`() {
        val pos = ChessPosition.initial()
        assertEquals(1L, Perft.countNodes(pos, 0))
        assertEquals(20L, Perft.countNodes(pos, 1))
        assertEquals(400L, Perft.countNodes(pos, 2))
        assertEquals(8_902L, Perft.countNodes(pos, 3))
        assertEquals(197_281L, Perft.countNodes(pos, 4))
        assertEquals(4_865_609L, Perft.countNodes(pos, 5))
    }

    @Test
    fun `perft kiwipete position depths 1 to 4`() {
        val pos = FenCodec.parseOrThrow(
            "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1",
        )
        assertEquals(48L, Perft.countNodes(pos, 1))
        assertEquals(2_039L, Perft.countNodes(pos, 2))
        assertEquals(97_862L, Perft.countNodes(pos, 3))
        assertEquals(4_085_603L, Perft.countNodes(pos, 4))
    }

    @Test
    fun `perft position 3 horizontal en passant and pins depths 1 to 5`() {
        val pos = FenCodec.parseOrThrow("8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1")
        assertEquals(14L, Perft.countNodes(pos, 1))
        assertEquals(191L, Perft.countNodes(pos, 2))
        assertEquals(2_812L, Perft.countNodes(pos, 3))
        assertEquals(43_238L, Perft.countNodes(pos, 4))
        assertEquals(674_624L, Perft.countNodes(pos, 5))
    }

    @Test
    fun `perft position 4 promotions and castling depths 1 to 4`() {
        val pos = FenCodec.parseOrThrow(
            "r3k2r/Pppp1ppp/1b3nbN/nP6/BBP1P3/q4N2/Pp1P2PP/R2Q1RK1 w kq - 0 1",
        )
        assertEquals(6L, Perft.countNodes(pos, 1))
        assertEquals(264L, Perft.countNodes(pos, 2))
        assertEquals(9_467L, Perft.countNodes(pos, 3))
        assertEquals(422_333L, Perft.countNodes(pos, 4))
    }

    @Test
    fun `perft position 5 promotion checks and castling depths 1 to 4`() {
        val pos = FenCodec.parseOrThrow(
            "rnbq1k1r/pp1Pbppp/2p5/8/2B5/8/PPP1NnPP/RNBQK2R w KQ - 1 8",
        )
        assertEquals(44L, Perft.countNodes(pos, 1))
        assertEquals(1_486L, Perft.countNodes(pos, 2))
        assertEquals(62_379L, Perft.countNodes(pos, 3))
        assertEquals(2_103_487L, Perft.countNodes(pos, 4))
    }

    @Test
    fun `perft position 6 symmetric middlegame depths 1 to 4`() {
        val pos = FenCodec.parseOrThrow(
            "r4rk1/1pp1qppp/p1np1n2/2b1p1B1/2B1P1b1/P1NP1N2/1PP1QPPP/R4RK1 w - - 0 10",
        )
        assertEquals(46L, Perft.countNodes(pos, 1))
        assertEquals(2_079L, Perft.countNodes(pos, 2))
        assertEquals(89_890L, Perft.countNodes(pos, 3))
        assertEquals(3_894_594L, Perft.countNodes(pos, 4))
    }

    @Test
    fun `perft divide sums equal total node count`() {
        val pos = ChessPosition.initial()
        val divided = Perft.divide(pos, 3)
        assertEquals(20, divided.size)
        assertEquals(8_902L, divided.values.sum())
    }
}
