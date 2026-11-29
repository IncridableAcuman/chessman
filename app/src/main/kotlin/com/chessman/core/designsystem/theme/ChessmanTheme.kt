package com.chessman.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.chessman.core.designsystem.color.ChessmanColorTokens
import com.chessman.core.designsystem.color.DarkChessmanColors
import com.chessman.core.designsystem.color.LightChessmanColors
import com.chessman.core.designsystem.color.LocalChessmanColors
import com.chessman.core.designsystem.color.toMaterialColorScheme
import com.chessman.core.designsystem.shape.ChessmanMaterialShapes
import com.chessman.core.designsystem.shape.ChessmanShapeTokens
import com.chessman.core.designsystem.shape.DefaultChessmanShapes
import com.chessman.core.designsystem.shape.LocalChessmanShapes
import com.chessman.core.designsystem.typography.ChessmanTypography

@Immutable
data class ChessmanSpacingTokens(
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 12.dp,
    val lg: Dp = 16.dp,
    val xl: Dp = 24.dp,
    val xxl: Dp = 32.dp,
)

val DefaultChessmanSpacing = ChessmanSpacingTokens()
val LocalChessmanSpacing = staticCompositionLocalOf { DefaultChessmanSpacing }

/**
 * Convenience accessor for Chessman design tokens inside Composables.
 */
object ChessmanTheme {
    val colors: ChessmanColorTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalChessmanColors.current

    val shapes: ChessmanShapeTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalChessmanShapes.current

    val spacing: ChessmanSpacingTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalChessmanSpacing.current
}

/**
 * Root theme provider for Chessman supporting Dark (default) and Light palettes.
 */
@Composable
fun ChessmanTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorTokens = if (darkTheme) DarkChessmanColors else LightChessmanColors
    CompositionLocalProvider(
        LocalChessmanColors provides colorTokens,
        LocalChessmanShapes provides DefaultChessmanShapes,
        LocalChessmanSpacing provides DefaultChessmanSpacing,
    ) {
        MaterialTheme(
            colorScheme = colorTokens.toMaterialColorScheme(),
            typography = ChessmanTypography,
            shapes = ChessmanMaterialShapes,
            content = content,
        )
    }
}
