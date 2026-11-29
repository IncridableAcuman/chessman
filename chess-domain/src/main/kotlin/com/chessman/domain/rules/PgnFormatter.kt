package com.chessman.domain.rules

import com.chessman.domain.model.ChessGame
import com.chessman.domain.model.ChessGameResult
import com.chessman.domain.model.PieceColor

/**
 * Formats a [ChessGame]'s move history and outcome into standard PGN movetext.
 */
object PgnFormatter {

    fun format(game: ChessGame): String {
        val tokens = mutableListOf<String>()
        var moveNumber = game.initialPosition.fullmoveNumber
        var color = game.initialPosition.activeColor

        game.moveHistory.forEachIndexed { index, move ->
            val san = move.notation?.san ?: move.uci
            if (color == PieceColor.WHITE) {
                tokens.add("$moveNumber. $san")
            } else {
                if (index == 0) {
                    tokens.add("$moveNumber... $san")
                } else {
                    tokens.add(san)
                }
                moveNumber++
            }
            color = color.opposite()
        }

        val resultToken = when (val res = game.result) {
            ChessGameResult.Ongoing -> "*"
            is ChessGameResult.Win -> if (res.winner == PieceColor.WHITE) "1-0" else "0-1"
            is ChessGameResult.Draw -> "1/2-1/2"
        }
        tokens.add(resultToken)
        return tokens.joinToString(" ")
    }
}
