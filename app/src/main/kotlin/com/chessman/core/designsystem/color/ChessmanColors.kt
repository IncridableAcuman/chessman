package com.chessman.core.designsystem.color

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Semantic color palette extending Material 3 [ColorScheme] with Chessman-specific
 * surface, status, and chessboard tokens.
 */
@Immutable
data class ChessmanColorTokens(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val primary: Color,
    val onPrimary: Color,
    val secondary: Color,
    val onSecondary: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val success: Color,
    val onSuccess: Color,
    val error: Color,
    val onError: Color,
    val outline: Color,
    val outlineVariant: Color,
    val boardLightSquare: Color,
    val boardDarkSquare: Color,
    val boardHighlight: Color,
    val boardCheckHighlight: Color,
)

val DarkChessmanColors = ChessmanColorTokens(
    isDark = true,
    background = Color(0xFF101418),
    surface = Color(0xFF1B2229),
    surfaceVariant = Color(0xFF252E37),
    primary = Color(0xFFD6A85F),
    onPrimary = Color(0xFF101418),
    secondary = Color(0xFF8FA3B8),
    onSecondary = Color(0xFF101418),
    textPrimary = Color(0xFFF5F5F5),
    textSecondary = Color(0xFFA0AAB4),
    success = Color(0xFF4CAF85),
    onSuccess = Color(0xFF0A1F15),
    error = Color(0xFFE05C5C),
    onError = Color(0xFF260A0A),
    outline = Color(0xFF394552),
    outlineVariant = Color(0xFF2B3540),
    boardLightSquare = Color(0xFFD8D0C2),
    boardDarkSquare = Color(0xFF5A6D7E),
    boardHighlight = Color(0x66D6A85F),
    boardCheckHighlight = Color(0x99E05C5C),
)

val LightChessmanColors = ChessmanColorTokens(
    isDark = false,
    background = Color(0xFFF6F4EF),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFEAE5DC),
    primary = Color(0xFF9E6F23),
    onPrimary = Color(0xFFFFFFFF),
    secondary = Color(0xFF4C6278),
    onSecondary = Color(0xFFFFFFFF),
    textPrimary = Color(0xFF161B21),
    textSecondary = Color(0xFF54606D),
    success = Color(0xFF2F855A),
    onSuccess = Color(0xFFFFFFFF),
    error = Color(0xFFC53030),
    onError = Color(0xFFFFFFFF),
    outline = Color(0xFFC8C1B4),
    outlineVariant = Color(0xFFE1DCD1),
    boardLightSquare = Color(0xFFEDE6D6),
    boardDarkSquare = Color(0xFF6B8194),
    boardHighlight = Color(0x669E6F23),
    boardCheckHighlight = Color(0x88C53030),
)

internal fun ChessmanColorTokens.toMaterialColorScheme(): ColorScheme = if (isDark) {
    darkColorScheme(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = surfaceVariant,
        onPrimaryContainer = primary,
        secondary = secondary,
        onSecondary = onSecondary,
        secondaryContainer = surfaceVariant,
        onSecondaryContainer = textPrimary,
        background = background,
        onBackground = textPrimary,
        surface = surface,
        onSurface = textPrimary,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = textSecondary,
        outline = outline,
        outlineVariant = outlineVariant,
        error = error,
        onError = onError,
        errorContainer = Color(0xFF4A1D1D),
        onErrorContainer = Color(0xFFFFDAD6),
    )
} else {
    lightColorScheme(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = Color(0xFFF3E4C6),
        onPrimaryContainer = Color(0xFF3E2905),
        secondary = secondary,
        onSecondary = onSecondary,
        secondaryContainer = Color(0xFFDCE4EC),
        onSecondaryContainer = Color(0xFF1E2D3B),
        background = background,
        onBackground = textPrimary,
        surface = surface,
        onSurface = textPrimary,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = textSecondary,
        outline = outline,
        outlineVariant = outlineVariant,
        error = error,
        onError = onError,
        errorContainer = Color(0xFFFDE8E8),
        onErrorContainer = Color(0xFF63171B),
    )
}

val LocalChessmanColors = staticCompositionLocalOf { DarkChessmanColors }
