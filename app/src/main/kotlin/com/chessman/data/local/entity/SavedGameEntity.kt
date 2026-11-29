package com.chessman.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.chessman.domain.model.PieceColor

/**
 * Room entity holding full continuation state for an unfinished chess game.
 * Linked 1-to-1 to [GameEntity] via [gameId] with cascading deletion.
 */
@Entity(
    tableName = "saved_games",
    foreignKeys = [
        ForeignKey(
            entity = GameEntity::class,
            parentColumns = ["id"],
            childColumns = ["game_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class SavedGameEntity(
    @PrimaryKey
    @ColumnInfo(name = "game_id")
    val gameId: String,
    @ColumnInfo(name = "current_fen")
    val currentFen: String,
    @ColumnInfo(name = "active_color")
    val activeColor: PieceColor,
    @ColumnInfo(name = "halfmove_clock")
    val halfmoveClock: Int,
    @ColumnInfo(name = "fullmove_number")
    val fullmoveNumber: Int,
    @ColumnInfo(name = "move_uci_history_json")
    val moveUciHistoryJson: String,
    @ColumnInfo(name = "clock_history_json")
    val clockHistoryJson: String,
    @ColumnInfo(name = "redo_entries_json")
    val redoEntriesJson: String,
    @ColumnInfo(name = "current_clock_json")
    val currentClockJson: String?,
    @ColumnInfo(name = "saved_at_epoch_millis")
    val savedAtEpochMillis: Long,
)

/**
 * Joined relation pairing a [SavedGameEntity] with its parent [GameEntity] metadata.
 */
data class SavedGameWithGameEntity(
    @Embedded
    val savedGame: SavedGameEntity,
    @Relation(
        parentColumn = "game_id",
        entityColumn = "id",
    )
    val game: GameEntity,
)
