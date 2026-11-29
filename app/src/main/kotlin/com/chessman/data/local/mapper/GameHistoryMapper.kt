package com.chessman.data.local.mapper

import com.chessman.data.local.entity.GameEntity
import com.chessman.data.local.entity.PlayerSnapshotEmbedded
import com.chessman.data.local.entity.StoredGameResultType
import com.chessman.domain.common.DomainError
import com.chessman.domain.common.DomainResult
import com.chessman.domain.model.ChessGame
import com.chessman.domain.model.ChessGameResult
import com.chessman.domain.model.ChessPlayer
import com.chessman.domain.model.GameHistoryRecord
import com.chessman.domain.model.PieceColor
import com.chessman.domain.rules.FenCodec

object GameHistoryMapper {

    fun toDomain(entity: GameEntity): DomainResult<GameHistoryRecord> = try {
        val result = when (entity.resultType) {
            StoredGameResultType.ONGOING -> ChessGameResult.Ongoing
            StoredGameResultType.WIN -> {
                val winner = entity.winnerColor
                    ?: return DomainResult.Failure(
                        DomainError.Validation("Corrupt WIN game '${entity.id}': missing winnerColor"),
                    )
                val reason = entity.winReason
                    ?: return DomainResult.Failure(
                        DomainError.Validation("Corrupt WIN game '${entity.id}': missing winReason"),
                    )
                ChessGameResult.Win(winner = winner, reason = reason)
            }
            StoredGameResultType.DRAW -> {
                val reason = entity.drawReason
                    ?: return DomainResult.Failure(
                        DomainError.Validation("Corrupt DRAW game '${entity.id}': missing drawReason"),
                    )
                ChessGameResult.Draw(
                    reason = reason,
                    isAutomatic = entity.isAutomaticDraw ?: false,
                )
            }
        }

        val whitePlayer = toDomainPlayer(entity.whitePlayer, PieceColor.WHITE)
        val blackPlayer = toDomainPlayer(entity.blackPlayer, PieceColor.BLACK)

        DomainResult.Success(
            GameHistoryRecord(
                gameId = entity.id,
                localPlayerId = entity.localPlayerId,
                whitePlayer = whitePlayer,
                blackPlayer = blackPlayer,
                mode = entity.mode,
                status = entity.status,
                result = result,
                startedAtEpochMillis = entity.startedAtEpochMillis,
                endedAtEpochMillis = entity.endedAtEpochMillis,
                initialFen = entity.initialFen,
                finalFen = entity.finalFen,
                moveCount = entity.moveCount,
                pgn = entity.pgn,
                durationMillis = entity.durationMillis,
            ),
        )
    } catch (e: IllegalArgumentException) {
        DomainResult.Failure(
            DomainError.Validation("Invalid persisted game record '${entity.id}': ${e.message}"),
        )
    }

    fun toEntity(record: GameHistoryRecord): GameEntity {
        val (resultType, winnerColor, winReason, drawReason, isAutomaticDraw) =
            decomposeResult(record.result)

        return GameEntity(
            id = record.gameId,
            localPlayerId = record.localPlayerId,
            mode = record.mode,
            status = record.status,
            resultType = resultType,
            winnerColor = winnerColor,
            winReason = winReason,
            drawReason = drawReason,
            isAutomaticDraw = isAutomaticDraw,
            whitePlayer = toEmbeddedPlayer(record.whitePlayer),
            blackPlayer = toEmbeddedPlayer(record.blackPlayer),
            initialFen = record.initialFen,
            finalFen = record.finalFen,
            moveCount = record.moveCount,
            pgn = record.pgn,
            durationMillis = record.durationMillis,
            startedAtEpochMillis = record.startedAtEpochMillis,
            endedAtEpochMillis = record.endedAtEpochMillis,
        )
    }

    fun fromChessGame(
        game: ChessGame,
        localPlayerId: String? = null,
        pgn: String? = null,
        durationMillis: Long? = null,
    ): GameEntity = toEntity(
        GameHistoryRecord(
            gameId = game.id,
            localPlayerId = localPlayerId,
            whitePlayer = game.whitePlayer,
            blackPlayer = game.blackPlayer,
            mode = game.mode,
            status = game.status,
            result = game.result,
            startedAtEpochMillis = game.createdAtEpochMillis,
            endedAtEpochMillis = if (game.status.isTerminal) game.updatedAtEpochMillis else null,
            initialFen = FenCodec.toFen(game.initialPosition),
            finalFen = FenCodec.toFen(game.currentPosition),
            moveCount = game.plyCount,
            pgn = pgn,
            durationMillis = durationMillis,
        ),
    )

    fun toDomainPlayer(embedded: PlayerSnapshotEmbedded, color: PieceColor): ChessPlayer = ChessPlayer(
        id = embedded.id,
        name = embedded.name,
        color = color,
        isHuman = embedded.isHuman,
        rating = embedded.rating,
        difficulty = embedded.difficulty,
    )

    fun toEmbeddedPlayer(player: ChessPlayer): PlayerSnapshotEmbedded = PlayerSnapshotEmbedded(
        id = player.id,
        name = player.name,
        isHuman = player.isHuman,
        rating = player.rating,
        difficulty = player.difficulty,
    )

    private fun decomposeResult(result: ChessGameResult): DecomposedResult = when (result) {
        ChessGameResult.Ongoing -> DecomposedResult(
            resultType = StoredGameResultType.ONGOING,
            winnerColor = null,
            winReason = null,
            drawReason = null,
            isAutomaticDraw = null,
        )
        is ChessGameResult.Win -> DecomposedResult(
            resultType = StoredGameResultType.WIN,
            winnerColor = result.winner,
            winReason = result.reason,
            drawReason = null,
            isAutomaticDraw = null,
        )
        is ChessGameResult.Draw -> DecomposedResult(
            resultType = StoredGameResultType.DRAW,
            winnerColor = null,
            winReason = null,
            drawReason = result.reason,
            isAutomaticDraw = result.isAutomatic,
        )
    }

    private data class DecomposedResult(
        val resultType: StoredGameResultType,
        val winnerColor: PieceColor?,
        val winReason: com.chessman.domain.model.WinReason?,
        val drawReason: com.chessman.domain.model.DrawReason?,
        val isAutomaticDraw: Boolean?,
    )
}
