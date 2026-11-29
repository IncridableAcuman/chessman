package com.chessman.core.designsystem.shape

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

/**
 * Named surface geometry tokens for cards, buttons, inputs, dialogs, and modal sheets.
 */
@Immutable
data class ChessmanShapeTokens(
    val button: CornerBasedShape = RoundedCornerShape(12.dp),
    val input: CornerBasedShape = RoundedCornerShape(12.dp),
    val card: CornerBasedShape = RoundedCornerShape(16.dp),
    val dialog: CornerBasedShape = RoundedCornerShape(24.dp),
    val bottomSheet: CornerBasedShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
)

val DefaultChessmanShapes = ChessmanShapeTokens()

val ChessmanMaterialShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = DefaultChessmanShapes.button,
    medium = DefaultChessmanShapes.card,
    large = DefaultChessmanShapes.dialog,
    extraLarge = RoundedCornerShape(28.dp),
)

val LocalChessmanShapes = staticCompositionLocalOf { DefaultChessmanShapes }
