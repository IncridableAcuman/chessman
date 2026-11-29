package com.chessman.engine.uci

import com.chessman.domain.gateway.EngineSearchResult
import com.chessman.domain.model.ChessDifficulty
import com.chessman.domain.model.ChessPosition
import com.chessman.domain.rules.FenCodec

internal data class UciSearchInfo(
    val depth: Int? = null,
    val evaluationCentipawns: Int? = null,
    val mateInMoves: Int? = null,
)

internal data class UciBestMove(
    val bestMoveUci: String?,
    val ponderMoveUci: String?,
)

/**
 * Pure Kotlin formatter and parser for the Universal Chess Interface (UCI) protocol.
 */
internal object UciProtocolCodec {
    const val CMD_UCI: String = "uci"
    const val CMD_IS_READY: String = "isready"
    const val CMD_NEW_GAME: String = "ucinewgame"
    const val CMD_STOP: String = "stop"
    const val CMD_QUIT: String = "quit"

    const val RESP_UCI_OK: String = "uciok"
    const val RESP_READY_OK: String = "readyok"

    fun setOptionCommand(name: String, value: String): String =
        "setoption name $name value $value"

    fun difficultyOptionCommands(difficulty: ChessDifficulty): List<String> = listOf(
        setOptionCommand("Skill Level", difficulty.skillLevel.toString()),
    )

    fun positionFenCommand(position: ChessPosition): String =
        "position fen ${FenCodec.toFen(position)}"

    fun goCommand(difficulty: ChessDifficulty): String =
        "go depth ${difficulty.searchDepth} movetime ${difficulty.moveTimeMillis}"

    fun parseInfoLine(line: String): UciSearchInfo? {
        val trimmed = line.trim()
        if (!trimmed.startsWith("info ")) return null
        val tokens = trimmed.split(WHITESPACE_REGEX)
        if (tokens.size < 3) return null

        var depth: Int? = null
        var cp: Int? = null
        var mate: Int? = null
        var hasScore = false
        var isBound = false

        var i = 1
        while (i < tokens.size) {
            when (tokens[i]) {
                "depth" -> {
                    depth = tokens.getOrNull(i + 1)?.toIntOrNull()
                    i += 2
                }
                "score" -> {
                    val kind = tokens.getOrNull(i + 1)
                    val rawVal = tokens.getOrNull(i + 2)?.toIntOrNull()
                    when (kind) {
                        "cp" -> if (rawVal != null) {
                            cp = rawVal
                            mate = null
                            hasScore = true
                        }
                        "mate" -> if (rawVal != null) {
                            mate = rawVal
                            cp = null
                            hasScore = true
                        }
                    }
                    i += 3
                }
                "upperbound", "lowerbound" -> {
                    isBound = true
                    i++
                }
                else -> i++
            }
        }

        if (!hasScore || isBound) return null
        return UciSearchInfo(
            depth = depth,
            evaluationCentipawns = cp,
            mateInMoves = mate,
        )
    }

    fun parseBestMoveLine(line: String): UciBestMove? {
        val trimmed = line.trim()
        if (!trimmed.startsWith("bestmove ")) return null
        val tokens = trimmed.split(WHITESPACE_REGEX)
        val rawBest = tokens.getOrNull(1) ?: return null
        val validBest = rawBest.takeIf { it != "(none)" && it != "0000" && it.length in 4..5 }
        val ponderIndex = tokens.indexOf("ponder")
        val rawPonder = if (ponderIndex >= 0) tokens.getOrNull(ponderIndex + 1) else null
        val validPonder = rawPonder?.takeIf { it != "(none)" && it != "0000" && it.length in 4..5 }
        return UciBestMove(
            bestMoveUci = validBest,
            ponderMoveUci = validPonder,
        )
    }

    fun toSearchResult(
        bestMove: UciBestMove,
        lastInfo: UciSearchInfo?,
    ): EngineSearchResult? {
        val moveUci = bestMove.bestMoveUci ?: return null
        return EngineSearchResult(
            bestMoveUci = moveUci,
            ponderMoveUci = bestMove.ponderMoveUci,
            evaluationCentipawns = lastInfo?.evaluationCentipawns,
            mateInMoves = lastInfo?.mateInMoves,
            depth = lastInfo?.depth,
        )
    }

    private val WHITESPACE_REGEX = Regex("\\s+")
}
