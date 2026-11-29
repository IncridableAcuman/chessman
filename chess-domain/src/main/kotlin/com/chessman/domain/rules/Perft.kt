package com.chessman.domain.rules

import com.chessman.domain.model.ChessPosition

/**
 * Perft (performance test / move path enumeration) utility built on the same
 * move generation core used by [ChessRulesEngine].
 */
object Perft {

    fun countNodes(position: ChessPosition, depth: Int): Long {
        require(depth >= 0) { "Perft depth must be >= 0, got $depth" }
        if (depth == 0) return 1L
        val board = InternalBoard.fromPosition(position)
        val scratchPool = Array(depth + 1) { PerftScratch() }
        return perftRecursive(board, depth, scratchPool)
    }

    fun divide(position: ChessPosition, depth: Int): Map<String, Long> {
        require(depth >= 1) { "Perft divide depth must be >= 1, got $depth" }
        val board = InternalBoard.fromPosition(position)
        val rootMoves = InternalBoard.MoveList()
        board.generateLegalMoves(rootMoves)

        val scratchPool = Array(depth + 1) { PerftScratch() }
        val undo = InternalBoard.UndoState()
        val results = LinkedHashMap<String, Long>(rootMoves.size)

        for (i in 0 until rootMoves.size) {
            val packed = rootMoves.data[i]
            val uci = board.toChessMove(packed).uci
            board.makePackedMove(packed, undo)
            val count = if (depth == 1) 1L else perftRecursive(board, depth - 1, scratchPool)
            board.unmakePackedMove(packed, undo)
            results[uci] = count
        }
        return results
    }

    private fun perftRecursive(
        board: InternalBoard,
        depth: Int,
        scratchPool: Array<PerftScratch>,
    ): Long {
        val scratch = scratchPool[depth]
        board.generateLegalMoves(scratch.legal, scratch.pseudo, scratch.undo)
        if (depth == 1) {
            return scratch.legal.size.toLong()
        }

        var nodes = 0L
        val count = scratch.legal.size
        for (i in 0 until count) {
            val move = scratch.legal.data[i]
            board.makePackedMove(move, scratch.undo)
            nodes += perftRecursive(board, depth - 1, scratchPool)
            board.unmakePackedMove(move, scratch.undo)
        }
        return nodes
    }

    private class PerftScratch {
        val legal = InternalBoard.MoveList()
        val pseudo = InternalBoard.MoveList()
        val undo = InternalBoard.UndoState()
    }
}
