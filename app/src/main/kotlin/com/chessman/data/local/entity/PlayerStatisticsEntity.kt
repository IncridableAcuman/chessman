package com.chessman.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey
import androidx.room.Relation

/**
 * Room entity storing non-derivable local progression metrics (rating and puzzle streaks).
 * Total games, wins, losses, and draws are derived from completed [GameEntity] rows.
 */
@Entity(
    tableName = "player_statistics",
    foreignKeys = [
        ForeignKey(
            entity = LocalPlayerEntity::class,
            parentColumns = ["id"],
            childColumns = ["player_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class PlayerStatisticsEntity(
    @PrimaryKey
    @ColumnInfo(name = "player_id")
    val playerId: String,
    @ColumnInfo(name = "current_rating")
    val currentRating: Int?,
    @ColumnInfo(name = "best_rating")
    val bestRating: Int?,
    @ColumnInfo(name = "puzzles_solved")
    val puzzlesSolved: Int,
    @ColumnInfo(name = "current_puzzle_streak")
    val currentPuzzleStreak: Int,
    @ColumnInfo(name = "best_puzzle_streak")
    val bestPuzzleStreak: Int,
    @ColumnInfo(name = "updated_at_epoch_millis")
    val updatedAtEpochMillis: Long,
)

/**
 * Joined relation pairing [LocalPlayerEntity] with optional [PlayerStatisticsEntity].
 */
data class LocalPlayerWithStatsEntity(
    @Embedded
    val player: LocalPlayerEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "player_id",
    )
    val statistics: PlayerStatisticsEntity?,
)
