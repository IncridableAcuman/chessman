package com.chessman.domain.usecase

import com.chessman.domain.common.DomainResult
import com.chessman.domain.common.map
import com.chessman.domain.model.ChessPosition
import com.chessman.domain.rules.ChessRulesEngine
import com.chessman.domain.rules.FenCodec
import com.chessman.domain.rules.PositionEvaluation

/**
 * Evaluates a [ChessPosition] or FEN string under FIDE rules.
 */
class EvaluatePositionUseCase {

    operator fun invoke(
        position: ChessPosition,
        repetitionCount: Int = 1,
    ): PositionEvaluation = ChessRulesEngine.evaluatePosition(position, repetitionCount)

    fun fromFen(fen: String): DomainResult<PositionEvaluation> =
        FenCodec.parse(fen).map { ChessRulesEngine.evaluatePosition(it) }
}
