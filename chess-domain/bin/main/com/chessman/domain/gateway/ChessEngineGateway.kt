package com.chessman.domain.gateway

import com.chessman.domain.common.DomainResult
import com.chessman.domain.model.ChessDifficulty
import com.chessman.domain.model.ChessPosition

/**
 * Result returned by an external chess engine search.
 */
data class EngineSearchResult(
    val bestMoveUci: String,
    val ponderMoveUci: String? = null,
    val evaluationCentipawns: Int? = null,
    val mateInMoves: Int? = null,
    val depth: Int? = null,
) {
    init {
        require(bestMoveUci.length in 4..5) { "Invalid UCI move from engine: '$bestMoveUci'" }
    }
}

/**
 * Pure domain port for AI chess engine implementations (implemented by `:chess-engine` via Stockfish JNI).
 */
interface ChessEngineGateway {
    suspend fun initialize(): DomainResult<Unit>

    suspend fun findBestMove(
        position: ChessPosition,
        difficulty: ChessDifficulty,
    ): DomainResult<EngineSearchResult>

    suspend fun stopSearch()

    suspend fun shutdown()
}
