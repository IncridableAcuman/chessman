package com.chessman.data.local.database

import androidx.room.TypeConverter
import com.chessman.data.local.entity.StoredGameResultType
import com.chessman.domain.model.ChessDifficulty
import com.chessman.domain.model.DrawReason
import com.chessman.domain.model.GameMode
import com.chessman.domain.model.GameStatus
import com.chessman.domain.model.PieceColor
import com.chessman.domain.model.WinReason

/**
 * Room [TypeConverter]s persisting domain enums by stable string name rather than ordinal.
 */
class ChessmanTypeConverters {

    @TypeConverter
    fun fromGameMode(value: GameMode?): String? = value?.name

    @TypeConverter
    fun toGameMode(value: String?): GameMode? =
        value?.let { raw -> enumValueOfOrNull<GameMode>(raw) }

    @TypeConverter
    fun fromGameStatus(value: GameStatus?): String? = value?.name

    @TypeConverter
    fun toGameStatus(value: String?): GameStatus? =
        value?.let { raw -> enumValueOfOrNull<GameStatus>(raw) }

    @TypeConverter
    fun fromStoredGameResultType(value: StoredGameResultType?): String? = value?.name

    @TypeConverter
    fun toStoredGameResultType(value: String?): StoredGameResultType? =
        value?.let { raw -> enumValueOfOrNull<StoredGameResultType>(raw) }

    @TypeConverter
    fun fromPieceColor(value: PieceColor?): String? = value?.name

    @TypeConverter
    fun toPieceColor(value: String?): PieceColor? =
        value?.let { raw -> enumValueOfOrNull<PieceColor>(raw) }

    @TypeConverter
    fun fromWinReason(value: WinReason?): String? = value?.name

    @TypeConverter
    fun toWinReason(value: String?): WinReason? =
        value?.let { raw -> enumValueOfOrNull<WinReason>(raw) }

    @TypeConverter
    fun fromDrawReason(value: DrawReason?): String? = value?.name

    @TypeConverter
    fun toDrawReason(value: String?): DrawReason? =
        value?.let { raw -> enumValueOfOrNull<DrawReason>(raw) }

    @TypeConverter
    fun fromChessDifficulty(value: ChessDifficulty?): String? = value?.name

    @TypeConverter
    fun toChessDifficulty(value: String?): ChessDifficulty? =
        value?.let { raw -> enumValueOfOrNull<ChessDifficulty>(raw) }

    private inline fun <reified T : Enum<T>> enumValueOfOrNull(raw: String): T? =
        enumValues<T>().firstOrNull { it.name == raw }
}
