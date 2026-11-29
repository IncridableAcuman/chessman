package com.chessman.data.puzzle

import com.chessman.domain.common.DomainResult
import com.chessman.domain.model.PieceColor
import com.chessman.domain.model.PuzzleTheme
import com.chessman.domain.rules.ChessRulesEngine
import com.chessman.domain.rules.FenCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PuzzleCatalogTest {

    private val catalog = PuzzleCatalog()

    @Test
    fun `every puzzle has a unique id and a valid puzzle definition`() {
        assertTrue("Catalog must not be empty", catalog.puzzles.isNotEmpty())
        assertEquals(
            "Puzzle ids must be unique",
            catalog.puzzles.size,
            catalog.puzzles.map { it.id }.toSet().size,
        )
        assertNotNull("A daily puzzle must be selected", catalog.dailyPuzzle)
        assertTrue("Daily puzzle must be flagged", catalog.dailyPuzzle.isDaily)
    }

    @Test
    fun `every solution is legal and solves its puzzle`() {
        for (puzzle in catalog.puzzles) {
            val parsed = FenCodec.parse(puzzle.initialFen)
            assertTrue(
                "Puzzle '${puzzle.id}' has an invalid FEN: $parsed",
                parsed is DomainResult.Success,
            )
            var position = (parsed as DomainResult.Success).value

            assertEquals(
                "Puzzle '${puzzle.id}' must start with White to move",
                PieceColor.WHITE,
                position.activeColor,
            )
            assertFalse(
                "Puzzle '${puzzle.id}' must not start with a side already in check",
                ChessRulesEngine.isInCheck(position),
            )

            for (uci in puzzle.solutionUciMoves) {
                val move = ChessRulesEngine.findLegalMoveByUci(position, uci)
                assertNotNull(
                    "Solution move '$uci' is illegal in puzzle '${puzzle.id}'",
                    move,
                )
                val applied = ChessRulesEngine.applyLegalMove(position, move!!)
                assertTrue(
                    "Solution move '$uci' could not be applied in puzzle '${puzzle.id}'",
                    applied is DomainResult.Success,
                )
                position = (applied as DomainResult.Success).value
            }

            assertTrue(
                "Puzzle '${puzzle.id}' must end with the opponent in check",
                ChessRulesEngine.isInCheck(position),
            )
            if (puzzle.theme == PuzzleTheme.MATE_IN_ONE) {
                assertTrue(
                    "Puzzle '${puzzle.id}' is declared mate in one but is not checkmate",
                    ChessRulesEngine.generateLegalMoves(position).isEmpty(),
                )
            } else {
                assertTrue(
                    "Puzzle '${puzzle.id}' should not already be mate for its declared theme",
                    ChessRulesEngine.generateLegalMoves(position).isNotEmpty(),
                )
            }
        }
    }

    @Test
    fun `unknown puzzle ids resolve to null`() {
        assertEquals(null, catalog.findById("does_not_exist"))
    }
}
