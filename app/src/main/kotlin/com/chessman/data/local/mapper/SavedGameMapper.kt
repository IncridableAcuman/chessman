package com.chessman.data.local.mapper

import com.chessman.data.local.entity.SavedGameEntity
import com.chessman.data.local.entity.SavedGameWithGameEntity
import com.chessman.domain.common.DomainError
import com.chessman.domain.common.DomainResult
import com.chessman.domain.model.ChessClock
import com.chessman.domain.model.ChessGame
import com.chessman.domain.model.ChessMove
import com.chessman.domain.model.ChessPosition
import com.chessman.domain.model.GameRedoEntry
import com.chessman.domain.model.PieceColor
import com.chessman.domain.model.SavedGameSummary
import com.chessman.domain.rules.ChessRulesEngine
import com.chessman.domain.rules.FenCodec
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
internal data class SerializableClock(
    val baseTimeMillis: Long,
    val incrementMillis: Long,
    val whiteRemainingMillis: Long,
    val blackRemainingMillis: Long,
    val activeColor: String?,
    val isRunning: Boolean,
)

@Serializable
internal data class SerializableRedoEntry(
    val uci: String,
    val clockAfter: SerializableClock?,
)

object SavedGameMapper {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun toSavedEntity(
        game: ChessGame,
        savedAtEpochMillis: Long,
    ): SavedGameEntity = SavedGameEntity(
        gameId = game.id,
        currentFen = FenCodec.toFen(game.currentPosition),
        activeColor = game.currentPosition.activeColor,
        halfmoveClock = game.currentPosition.halfmoveClock,
        fullmoveNumber = game.currentPosition.fullmoveNumber,
        moveUciHistoryJson = json.encodeToString(game.moveHistory.map { it.uci }),
        clockHistoryJson = json.encodeToString(game.clockHistory.map { it?.toSerializable() }),
        redoEntriesJson = json.encodeToString(
            game.redoEntries.map { entry ->
                SerializableRedoEntry(
                    uci = entry.move.uci,
                    clockAfter = entry.clockAfter?.toSerializable(),
                )
            },
        ),
        currentClockJson = game.clock?.let { json.encodeToString(it.toSerializable()) },
        savedAtEpochMillis = savedAtEpochMillis,
    )

    fun toSummary(withGame: SavedGameWithGameEntity): DomainResult<SavedGameSummary> = try {
        val game = withGame.game
        val saved = withGame.savedGame
        DomainResult.Success(
            SavedGameSummary(
                gameId = saved.gameId,
                mode = game.mode,
                whitePlayer = GameHistoryMapper.toDomainPlayer(game.whitePlayer, PieceColor.WHITE),
                blackPlayer = GameHistoryMapper.toDomainPlayer(game.blackPlayer, PieceColor.BLACK),
                currentFen = saved.currentFen,
                activeColor = saved.activeColor,
                halfmoveClock = saved.halfmoveClock,
                fullmoveNumber = saved.fullmoveNumber,
                moveCount = game.moveCount,
                savedAtEpochMillis = saved.savedAtEpochMillis,
            ),
        )
    } catch (e: IllegalArgumentException) {
        DomainResult.Failure(
            DomainError.Validation("Invalid saved game summary '${withGame.savedGame.gameId}': ${e.message}"),
        )
    }

    fun toDomainGame(withGame: SavedGameWithGameEntity): DomainResult<ChessGame> {
        val gameEntity = withGame.game
        val savedEntity = withGame.savedGame

        val whitePlayer = try {
            GameHistoryMapper.toDomainPlayer(gameEntity.whitePlayer, PieceColor.WHITE)
        } catch (e: IllegalArgumentException) {
            return DomainResult.Failure(DomainError.Validation("Invalid white player: ${e.message}"))
        }
        val blackPlayer = try {
            GameHistoryMapper.toDomainPlayer(gameEntity.blackPlayer, PieceColor.BLACK)
        } catch (e: IllegalArgumentException) {
            return DomainResult.Failure(DomainError.Validation("Invalid black player: ${e.message}"))
        }

        val initialPosition = when (val parsed = FenCodec.parse(gameEntity.initialFen)) {
            is DomainResult.Success -> parsed.value
            is DomainResult.Failure -> return parsed
        }

        val moveUciList: List<String>
        val serializedClockHistory: List<SerializableClock?>
        val serializedRedoEntries: List<SerializableRedoEntry>
        val serializedCurrentClock: SerializableClock?
        try {
            moveUciList = json.decodeFromString(savedEntity.moveUciHistoryJson)
            serializedClockHistory = json.decodeFromString(savedEntity.clockHistoryJson)
            serializedRedoEntries = json.decodeFromString(savedEntity.redoEntriesJson)
            serializedCurrentClock = savedEntity.currentClockJson?.let { json.decodeFromString(it) }
        } catch (e: Exception) {
            return DomainResult.Failure(
                DomainError.Validation("Corrupt saved game payload for '${savedEntity.gameId}': ${e.message}"),
            )
        }

        val moveHistory = ArrayList<ChessMove>(moveUciList.size)
        val positionHistory = ArrayList<ChessPosition>(moveUciList.size + 1)
        positionHistory.add(initialPosition)

        var cursorPosition = initialPosition
        for ((plyIndex, uci) in moveUciList.withIndex()) {
            val legalMove = ChessRulesEngine.findLegalMoveByUci(cursorPosition, uci)
                ?: return DomainResult.Failure(
                    DomainError.Validation(
                        "Cannot replay move #$plyIndex ('$uci') for saved game '${savedEntity.gameId}'",
                    ),
                )
            val (nextPosition, annotatedMove) = when (
                val moveRes = ChessRulesEngine.makeMove(
                    position = cursorPosition,
                    from = legalMove.from,
                    to = legalMove.to,
                    promotion = legalMove.promotion,
                )
            ) {
                is DomainResult.Success -> moveRes.value
                is DomainResult.Failure -> return moveRes
            }
            moveHistory.add(annotatedMove)
            positionHistory.add(nextPosition)
            cursorPosition = nextPosition
        }

        val replayedFen = FenCodec.toFen(cursorPosition)
        if (replayedFen != savedEntity.currentFen) {
            return DomainResult.Failure(
                DomainError.Validation(
                    "Saved FEN mismatch for '${savedEntity.gameId}': expected '${savedEntity.currentFen}', got '$replayedFen'",
                ),
            )
        }

        if (serializedClockHistory.size != moveHistory.size + 1) {
            return DomainResult.Failure(
                DomainError.Validation(
                    "Saved clock history size (${serializedClockHistory.size}) does not match moves (${moveHistory.size})",
                ),
            )
        }

        val clockHistory = try {
            serializedClockHistory.map { it?.toDomain() }
        } catch (e: IllegalArgumentException) {
            return DomainResult.Failure(DomainError.Validation("Invalid clock history: ${e.message}"))
        }

        val currentClock = try {
            serializedCurrentClock?.toDomain()
        } catch (e: IllegalArgumentException) {
            return DomainResult.Failure(DomainError.Validation("Invalid current clock: ${e.message}"))
        }

        // Redo entries are stored as a stack whose last element is replayed first.
        val reconstructedRedoReversed = ArrayList<GameRedoEntry>(serializedRedoEntries.size)
        var redoCursor = cursorPosition
        for (entryDto in serializedRedoEntries.asReversed()) {
            val redoLegal = ChessRulesEngine.findLegalMoveByUci(redoCursor, entryDto.uci)
                ?: return DomainResult.Failure(
                    DomainError.Validation(
                        "Cannot replay redo move '${entryDto.uci}' for saved game '${savedEntity.gameId}'",
                    ),
                )
            val (nextRedoPosition, annotatedRedoMove) = when (
                val moveRes = ChessRulesEngine.makeMove(
                    position = redoCursor,
                    from = redoLegal.from,
                    to = redoLegal.to,
                    promotion = redoLegal.promotion,
                )
            ) {
                is DomainResult.Success -> moveRes.value
                is DomainResult.Failure -> return moveRes
            }
            val redoClock = try {
                entryDto.clockAfter?.toDomain()
            } catch (e: IllegalArgumentException) {
                return DomainResult.Failure(DomainError.Validation("Invalid redo clock: ${e.message}"))
            }
            reconstructedRedoReversed.add(
                GameRedoEntry(
                    move = annotatedRedoMove,
                    positionAfter = nextRedoPosition,
                    clockAfter = redoClock,
                ),
            )
            redoCursor = nextRedoPosition
        }
        val redoEntries = reconstructedRedoReversed.asReversed()

        val targetKey = ChessRulesEngine.positionKey(cursorPosition)
        val repetitionCount = positionHistory.count { ChessRulesEngine.positionKey(it) == targetKey }
        val evaluation = ChessRulesEngine.evaluatePosition(cursorPosition, repetitionCount)

        return try {
            DomainResult.Success(
                ChessGame(
                    id = gameEntity.id,
                    mode = gameEntity.mode,
                    whitePlayer = whitePlayer,
                    blackPlayer = blackPlayer,
                    initialPosition = initialPosition,
                    currentPosition = cursorPosition,
                    moveHistory = moveHistory,
                    positionHistory = positionHistory,
                    clockHistory = clockHistory,
                    redoEntries = redoEntries,
                    clock = currentClock,
                    status = evaluation.status,
                    result = evaluation.result,
                    drawAvailability = evaluation.drawAvailability,
                    createdAtEpochMillis = gameEntity.startedAtEpochMillis,
                    updatedAtEpochMillis = savedEntity.savedAtEpochMillis,
                ),
            )
        } catch (e: IllegalArgumentException) {
            DomainResult.Failure(
                DomainError.Validation("Failed to reconstruct saved game '${savedEntity.gameId}': ${e.message}"),
            )
        }
    }

    private fun ChessClock.toSerializable(): SerializableClock = SerializableClock(
        baseTimeMillis = baseTimeMillis,
        incrementMillis = incrementMillis,
        whiteRemainingMillis = whiteRemainingMillis,
        blackRemainingMillis = blackRemainingMillis,
        activeColor = activeColor?.name,
        isRunning = isRunning,
    )

    private fun SerializableClock.toDomain(): ChessClock = ChessClock(
        baseTimeMillis = baseTimeMillis,
        incrementMillis = incrementMillis,
        whiteRemainingMillis = whiteRemainingMillis,
        blackRemainingMillis = blackRemainingMillis,
        activeColor = activeColor?.let { raw ->
            PieceColor.entries.firstOrNull { it.name == raw }
                ?: throw IllegalArgumentException("Unknown PieceColor '$raw'")
        },
        isRunning = isRunning,
    )
}
