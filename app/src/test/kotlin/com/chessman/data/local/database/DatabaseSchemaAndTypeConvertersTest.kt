package com.chessman.data.local.database

import com.chessman.data.local.entity.StoredGameResultType
import com.chessman.domain.model.ChessDifficulty
import com.chessman.domain.model.DrawReason
import com.chessman.domain.model.GameMode
import com.chessman.domain.model.GameStatus
import com.chessman.domain.model.PieceColor
import com.chessman.domain.model.WinReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DatabaseSchemaAndTypeConvertersTest {

    private val converters = ChessmanTypeConverters()

    @Test
    fun `type converters roundtrip all domain enums and ignore unknown stored strings`() {
        for (mode in GameMode.entries) {
            assertEquals(mode, converters.toGameMode(converters.fromGameMode(mode)))
        }
        assertNull(converters.toGameMode("UNKNOWN"))

        for (status in GameStatus.entries) {
            assertEquals(status, converters.toGameStatus(converters.fromGameStatus(status)))
        }
        assertNull(converters.toGameStatus("UNKNOWN"))

        for (type in StoredGameResultType.entries) {
            assertEquals(type, converters.toStoredGameResultType(converters.fromStoredGameResultType(type)))
        }
        assertNull(converters.toStoredGameResultType("UNKNOWN"))

        for (color in PieceColor.entries) {
            assertEquals(color, converters.toPieceColor(converters.fromPieceColor(color)))
        }
        assertNull(converters.toPieceColor("UNKNOWN"))

        for (reason in WinReason.entries) {
            assertEquals(reason, converters.toWinReason(converters.fromWinReason(reason)))
        }
        assertNull(converters.toWinReason("UNKNOWN"))

        for (reason in DrawReason.entries) {
            assertEquals(reason, converters.toDrawReason(converters.fromDrawReason(reason)))
        }
        assertNull(converters.toDrawReason("UNKNOWN"))

        for (difficulty in ChessDifficulty.entries) {
            assertEquals(difficulty, converters.toChessDifficulty(converters.fromChessDifficulty(difficulty)))
        }
        assertNull(converters.toChessDifficulty("UNKNOWN"))
    }

    @Test
    fun `exported Room schema v1 exists and defines all expected tables`() {
        assertEquals(1, ChessmanDatabase.VERSION)
        assertEquals(0, ChessmanDatabaseMigrations.ALL_MIGRATIONS.size)

        val candidates = listOf(
            File("schemas/com.chessman.data.local.database.ChessmanDatabase/1.json"),
            File("app/schemas/com.chessman.data.local.database.ChessmanDatabase/1.json"),
        )
        val schemaFile = candidates.firstOrNull { it.exists() }
        assertTrue("Expected exported Room schema 1.json to exist", schemaFile != null && schemaFile.exists())

        val content = schemaFile!!.readText()
        assertTrue(content.contains("\"tableName\": \"players\""))
        assertTrue(content.contains("\"tableName\": \"games\""))
        assertTrue(content.contains("\"tableName\": \"saved_games\""))
        assertTrue(content.contains("\"tableName\": \"player_statistics\""))
    }
}
