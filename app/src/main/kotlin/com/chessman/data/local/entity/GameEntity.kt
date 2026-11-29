package com.chessman.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.chessman.domain.model.ChessDifficulty
import com.chessman.domain.model.DrawReason
import com.chessman.domain.model.GameMode
import com.chessman.domain.model.GameStatus
import com.chessman.domain.model.PieceColor
import com.chessman.domain.model.WinReason

/**
 * Discriminator for persisted game outcome queries and filtering.
 */
enum class StoredGameResultType {
    ONGOING,
    WIN,
    DRAW,
}

/**
 * Embedded snapshot of a match participant stored alongside [GameEntity].
 */
data class PlayerSnapshotEmbedded(
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "is_human")
    val isHuman: Boolean,
    @ColumnInfo(name = "rating")
    val rating: Int?,
    @ColumnInfo(name = "difficulty")
    val difficulty: ChessDifficulty?,
)

/**
 * Room entity representing completed or in-progress chess match metadata.
 */
@Entity(
    tableName = "games",
    foreignKeys = [
        ForeignKey(
            entity = LocalPlayerEntity::class,
            parentColumns = ["id"],
            childColumns = ["local_player_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["local_player_id"]),
        Index(value = ["started_at_epoch_millis"]),
        Index(value = ["status"]),
        Index(value = ["mode"]),
        Index(value = ["result_type"]),
    ],
)
data class GameEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "local_player_id")
    val localPlayerId: String?,
    @ColumnInfo(name = "mode")
    val mode: GameMode,
    @ColumnInfo(name = "status")
    val status: GameStatus,
    @ColumnInfo(name = "result_type")
    val resultType: StoredGameResultType,
    @ColumnInfo(name = "winner_color")
    val winnerColor: PieceColor?,
    @ColumnInfo(name = "win_reason")
    val winReason: WinReason?,
    @ColumnInfo(name = "draw_reason")
    val drawReason: DrawReason?,
    @ColumnInfo(name = "is_automatic_draw")
    val isAutomaticDraw: Boolean?,
    @Embedded(prefix = "white_")
    val whitePlayer: PlayerSnapshotEmbedded,
    @Embedded(prefix = "black_")
    val blackPlayer: PlayerSnapshotEmbedded,
    @ColumnInfo(name = "initial_fen")
    val initialFen: String,
    @ColumnInfo(name = "final_fen")
    val finalFen: String,
    @ColumnInfo(name = "move_count")
    val moveCount: Int,
    @ColumnInfo(name = "pgn")
    val pgn: String?,
    @ColumnInfo(name = "duration_millis")
    val durationMillis: Long?,
    @ColumnInfo(name = "started_at_epoch_millis")
    val startedAtEpochMillis: Long,
    @ColumnInfo(name = "ended_at_epoch_millis")
    val endedAtEpochMillis: Long?,
)
