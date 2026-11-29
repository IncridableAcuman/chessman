package com.chessman.presentation.game.board

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.chessman.domain.model.BoardTheme
import com.chessman.domain.model.PieceTheme

@Immutable
data class BoardPalette(
    val lightSquare: Color,
    val darkSquare: Color,
    val lastMoveOverlay: Color,
    val selectedOverlay: Color,
    val legalHintColor: Color,
    val checkOverlay: Color,
)

@Immutable
data class PieceVisualStyle(
    val sizeFraction: Float,
    val alpha: Float,
)

object BoardThemeResolver {

    fun paletteFor(theme: BoardTheme): BoardPalette = when (theme) {
        BoardTheme.CLASSIC -> BoardPalette(
            lightSquare = Color(0xFFEDE2CE),
            darkSquare = Color(0xFF8C6D4E),
            lastMoveOverlay = Color(0x55D6A85F),
            selectedOverlay = Color(0x78D6A85F),
            legalHintColor = Color(0x58141A20),
            checkOverlay = Color(0xAAE05C5C),
        )
        BoardTheme.WALNUT -> BoardPalette(
            lightSquare = Color(0xFFE5CFAF),
            darkSquare = Color(0xFF6F482D),
            lastMoveOverlay = Color(0x55E2B76B),
            selectedOverlay = Color(0x7AE2B76B),
            legalHintColor = Color(0x5C1B120B),
            checkOverlay = Color(0xAAE05C5C),
        )
        BoardTheme.TOURNAMENT_GREEN -> BoardPalette(
            lightSquare = Color(0xFFEEEED2),
            darkSquare = Color(0xFF5D8A57),
            lastMoveOverlay = Color(0x66D6B85A),
            selectedOverlay = Color(0x80D6A85F),
            legalHintColor = Color(0x55162415),
            checkOverlay = Color(0xAAE05C5C),
        )
        BoardTheme.SLATE -> BoardPalette(
            lightSquare = Color(0xFFD8D0C2),
            darkSquare = Color(0xFF5A6D7E),
            lastMoveOverlay = Color(0x5CD6A85F),
            selectedOverlay = Color(0x7FD6A85F),
            legalHintColor = Color(0x5A101418),
            checkOverlay = Color(0xAAE05C5C),
        )
        BoardTheme.OCEAN -> BoardPalette(
            lightSquare = Color(0xFFDCE8EE),
            darkSquare = Color(0xFF476F8B),
            lastMoveOverlay = Color(0x5CD6A85F),
            selectedOverlay = Color(0x7FD6A85F),
            legalHintColor = Color(0x5A0F1F2A),
            checkOverlay = Color(0xAAE05C5C),
        )
    }

    fun pieceStyleFor(theme: PieceTheme): PieceVisualStyle = when (theme) {
        PieceTheme.STAUNTON -> PieceVisualStyle(sizeFraction = 0.84f, alpha = 1f)
        PieceTheme.NEO -> PieceVisualStyle(sizeFraction = 0.89f, alpha = 1f)
        PieceTheme.MINIMAL -> PieceVisualStyle(sizeFraction = 0.77f, alpha = 0.94f)
    }
}
