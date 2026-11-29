package com.chessman.core.designsystem

import androidx.compose.ui.graphics.Color
import com.chessman.core.designsystem.chess.ChessPieceVectors
import com.chessman.core.designsystem.color.DarkChessmanColors
import com.chessman.core.designsystem.color.LightChessmanColors
import com.chessman.core.designsystem.color.toMaterialColorScheme
import com.chessman.core.designsystem.shape.DefaultChessmanShapes
import com.chessman.core.designsystem.typography.ChessmanTypography
import com.chessman.domain.model.ChessPiece
import com.chessman.domain.model.PieceColor
import com.chessman.domain.model.PieceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeConfigurationTest {

    @Test
    fun `dark theme matches exact approved palette hex values`() {
        assertTrue(DarkChessmanColors.isDark)
        assertEquals(Color(0xFF101418), DarkChessmanColors.background)
        assertEquals(Color(0xFF1B2229), DarkChessmanColors.surface)
        assertEquals(Color(0xFF252E37), DarkChessmanColors.surfaceVariant)
        assertEquals(Color(0xFFD6A85F), DarkChessmanColors.primary)
        assertEquals(Color(0xFF8FA3B8), DarkChessmanColors.secondary)
        assertEquals(Color(0xFFF5F5F5), DarkChessmanColors.textPrimary)
        assertEquals(Color(0xFFA0AAB4), DarkChessmanColors.textSecondary)
        assertEquals(Color(0xFF4CAF85), DarkChessmanColors.success)
        assertEquals(Color(0xFFE05C5C), DarkChessmanColors.error)

        val materialScheme = DarkChessmanColors.toMaterialColorScheme()
        assertEquals(DarkChessmanColors.background, materialScheme.background)
        assertEquals(DarkChessmanColors.surface, materialScheme.surface)
        assertEquals(DarkChessmanColors.primary, materialScheme.primary)
        assertEquals(DarkChessmanColors.error, materialScheme.error)
    }

    @Test
    fun `light theme defines distinct readable palette and not a dark inversion`() {
        assertFalse(LightChessmanColors.isDark)
        assertNotEquals(DarkChessmanColors.background, LightChessmanColors.background)
        assertNotEquals(DarkChessmanColors.surface, LightChessmanColors.surface)
        assertNotEquals(DarkChessmanColors.primary, LightChessmanColors.primary)

        val lightScheme = LightChessmanColors.toMaterialColorScheme()
        assertEquals(LightChessmanColors.background, lightScheme.background)
        assertEquals(LightChessmanColors.surface, lightScheme.surface)
        assertEquals(LightChessmanColors.textPrimary, lightScheme.onBackground)
    }

    @Test
    fun `typography and shapes define complete scale`() {
        assertTrue(ChessmanTypography.displayLarge.fontSize > ChessmanTypography.displayMedium.fontSize)
        assertTrue(ChessmanTypography.displayMedium.fontSize > ChessmanTypography.displaySmall.fontSize)
        assertTrue(ChessmanTypography.displaySmall.fontSize > ChessmanTypography.headlineLarge.fontSize)
        assertTrue(ChessmanTypography.headlineMedium.fontSize > ChessmanTypography.titleMedium.fontSize)
        assertTrue(ChessmanTypography.bodyLarge.fontSize > ChessmanTypography.bodySmall.fontSize)
        assertEquals("tnum", ChessmanTypography.displayMedium.fontFeatureSettings)
        assertEquals("tnum", ChessmanTypography.labelLarge.fontFeatureSettings)

        assertNotEquals(DefaultChessmanShapes.button, DefaultChessmanShapes.card)
        assertNotEquals(DefaultChessmanShapes.card, DefaultChessmanShapes.dialog)
        assertNotEquals(DefaultChessmanShapes.dialog, DefaultChessmanShapes.bottomSheet)
    }

    @Test
    fun `all twelve vector chess pieces map uniquely`() {
        val vectors = PieceColor.entries.flatMap { color ->
            PieceType.entries.map { type ->
                ChessPieceVectors.forPiece(ChessPiece(type, color))
            }
        }
        assertEquals(12, vectors.size)
        assertEquals(12, vectors.map { it.name }.toSet().size)
    }
}
