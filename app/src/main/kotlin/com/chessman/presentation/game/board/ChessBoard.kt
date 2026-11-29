package com.chessman.presentation.game.board

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chessman.R
import com.chessman.core.designsystem.chess.ChessPieceVectors
import com.chessman.core.designsystem.theme.ChessmanTheme
import com.chessman.domain.model.BoardTheme
import com.chessman.domain.model.ChessBoard
import com.chessman.domain.model.ChessPiece
import com.chessman.domain.model.PieceColor
import com.chessman.domain.model.PieceTheme
import com.chessman.domain.model.PieceType
import com.chessman.domain.model.Square

object ChessBoardSemantics {
    val IsSelected = SemanticsPropertyKey<Boolean>("BoardSquareIsSelected")
    val IsLegalDestination = SemanticsPropertyKey<Boolean>("BoardSquareIsLegalDestination")
    val IsCaptureDestination = SemanticsPropertyKey<Boolean>("BoardSquareIsCaptureDestination")
    val IsLastMove = SemanticsPropertyKey<Boolean>("BoardSquareIsLastMove")
    val IsInCheck = SemanticsPropertyKey<Boolean>("BoardSquareIsInCheck")
    val BoardFlipped = SemanticsPropertyKey<Boolean>("BoardIsFlipped")
    val DisplayedPiece = SemanticsPropertyKey<String?>("BoardSquarePiece")
}

private var SemanticsPropertyReceiver.isSelectedSquare by ChessBoardSemantics.IsSelected
private var SemanticsPropertyReceiver.isLegalDestination by ChessBoardSemantics.IsLegalDestination
private var SemanticsPropertyReceiver.isCaptureDestination by ChessBoardSemantics.IsCaptureDestination
private var SemanticsPropertyReceiver.isLastMoveSquare by ChessBoardSemantics.IsLastMove
private var SemanticsPropertyReceiver.isInCheckSquare by ChessBoardSemantics.IsInCheck
private var SemanticsPropertyReceiver.boardFlipped by ChessBoardSemantics.BoardFlipped
private var SemanticsPropertyReceiver.displayedPiece by ChessBoardSemantics.DisplayedPiece

@Immutable
data class InteractiveBoardState(
    val board: ChessBoard,
    val selectedSquare: Square? = null,
    val legalDestinations: Set<Square> = emptySet(),
    val captureDestinations: Set<Square> = emptySet(),
    val lastMoveFrom: Square? = null,
    val lastMoveTo: Square? = null,
    val checkSquare: Square? = null,
    val isFlipped: Boolean = false,
    val showCoordinates: Boolean = true,
    val showLegalHints: Boolean = true,
    val boardTheme: BoardTheme = BoardTheme.CLASSIC,
    val pieceTheme: PieceTheme = PieceTheme.STAUNTON,
    val isInteractive: Boolean = true,
)

/**
 * Reusable, responsive 8x8 interactive chessboard built on top of `:chess-domain` models
 * and the Chessman design system's 12 vector chess pieces.
 */
@Composable
fun InteractiveChessBoard(
    state: InteractiveBoardState,
    onSquareClick: (Square) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ChessmanTheme.colors
    val palette = remember(state.boardTheme) { BoardThemeResolver.paletteFor(state.boardTheme) }
    val pieceStyle = remember(state.pieceTheme) { BoardThemeResolver.pieceStyleFor(state.pieceTheme) }
    val boardDescription = stringResource(R.string.cd_chessboard)

    val ranks = remember(state.isFlipped) {
        if (state.isFlipped) (0..7).toList() else (7 downTo 0).toList()
    }
    val files = remember(state.isFlipped) {
        if (state.isFlipped) (7 downTo 0).toList() else (0..7).toList()
    }

    Surface(
        modifier = modifier
            .aspectRatio(1f)
            .testTag("chessboard")
            .semantics {
                contentDescription = boardDescription
                boardFlipped = state.isFlipped
            },
        shape = RoundedCornerShape(14.dp),
        color = colors.surface,
        border = BorderStroke(1.5.dp, colors.outline),
        shadowElevation = 6.dp,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
                .clip(RoundedCornerShape(10.dp)),
        ) {
            val coordFontSize = (maxWidth.value / 34f).coerceIn(8.5f, 11.5f).sp

            Column(modifier = Modifier.fillMaxSize()) {
                ranks.forEachIndexed { visualRow, rank ->
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    ) {
                        files.forEachIndexed { visualCol, file ->
                            val square = Square.of(file, rank)
                            val piece = state.board[square]
                            val isSelected = square == state.selectedSquare
                            val isLegalMove = square in state.legalDestinations
                            val isCapture = square in state.captureDestinations
                            val isLastMove = square == state.lastMoveFrom || square == state.lastMoveTo
                            val isCheck = square == state.checkSquare

                            BoardSquareCell(
                                square = square,
                                piece = piece,
                                palette = palette,
                                pieceStyle = pieceStyle,
                                isSelected = isSelected,
                                isLegalMove = isLegalMove,
                                isCapture = isCapture,
                                isLastMove = isLastMove,
                                isCheck = isCheck,
                                showLegalHints = state.showLegalHints,
                                showRankLabel = state.showCoordinates && visualCol == 0,
                                showFileLabel = state.showCoordinates && visualRow == 7,
                                coordFontSize = coordFontSize,
                                isInteractive = state.isInteractive,
                                onClick = { onSquareClick(square) },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BoardSquareCell(
    square: Square,
    piece: ChessPiece?,
    palette: BoardPalette,
    pieceStyle: PieceVisualStyle,
    isSelected: Boolean,
    isLegalMove: Boolean,
    isCapture: Boolean,
    isLastMove: Boolean,
    isCheck: Boolean,
    showLegalHints: Boolean,
    showRankLabel: Boolean,
    showFileLabel: Boolean,
    coordFontSize: TextUnit,
    isInteractive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val baseColor = if (square.isLightSquare) palette.lightSquare else palette.darkSquare
    val coordColor = if (square.isLightSquare) palette.darkSquare else palette.lightSquare
    val squareDescription = buildSquareContentDescription(
        square = square,
        piece = piece,
        isSelected = isSelected,
        isLegalMove = isLegalMove,
        isCapture = isCapture,
        isCheck = isCheck,
    )
    val pieceCode = piece?.fenChar?.toString()

    Box(
        modifier = modifier
            .background(baseColor)
            .then(
                if (isLastMove) Modifier.background(palette.lastMoveOverlay) else Modifier,
            )
            .then(
                if (isSelected) Modifier.background(palette.selectedOverlay) else Modifier,
            )
            .testTag("board_square_${square.algebraic}")
            .semantics(mergeDescendants = true) {
                contentDescription = squareDescription
                isSelectedSquare = isSelected
                isLegalDestination = isLegalMove
                isCaptureDestination = isCapture
                isLastMoveSquare = isLastMove
                isInCheckSquare = isCheck
                displayedPiece = pieceCode
            }
            .clickable(enabled = isInteractive, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (isCheck) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            palette.checkOverlay,
                            palette.checkOverlay.copy(alpha = 0.25f),
                            Color.Transparent,
                        ),
                    ),
                )
            }
        }

        if (showRankLabel) {
            Text(
                text = square.rankNumber.toString(),
                fontSize = coordFontSize,
                fontWeight = FontWeight.SemiBold,
                color = coordColor,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 2.dp, top = 1.dp),
            )
        }

        if (showFileLabel) {
            Text(
                text = square.fileChar.toString(),
                fontSize = coordFontSize,
                fontWeight = FontWeight.SemiBold,
                color = coordColor,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 2.dp, bottom = 1.dp),
            )
        }

        if (piece != null) {
            Image(
                imageVector = ChessPieceVectors.forPiece(piece),
                contentDescription = null,
                alpha = pieceStyle.alpha,
                modifier = Modifier.fillMaxSize(pieceStyle.sizeFraction),
            )
        }

        if (showLegalHints && isCapture) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("capture_indicator_${square.algebraic}"),
            ) {
                val strokeWidth = size.minDimension * 0.085f
                drawCircle(
                    color = palette.legalHintColor,
                    radius = (size.minDimension - strokeWidth) * 0.44f,
                    style = Stroke(width = strokeWidth),
                )
            }
        } else if (showLegalHints && isLegalMove) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("legal_indicator_${square.algebraic}"),
            ) {
                drawCircle(
                    color = palette.legalHintColor,
                    radius = size.minDimension * 0.16f,
                )
            }
        }
    }
}

@Composable
private fun buildSquareContentDescription(
    square: Square,
    piece: ChessPiece?,
    isSelected: Boolean,
    isLegalMove: Boolean,
    isCapture: Boolean,
    isCheck: Boolean,
): String {
    val base = if (piece != null) {
        val colorName = when (piece.color) {
            PieceColor.WHITE -> stringResource(R.string.piece_color_white)
            PieceColor.BLACK -> stringResource(R.string.piece_color_black)
        }
        val typeName = when (piece.type) {
            PieceType.KING -> stringResource(R.string.piece_type_king)
            PieceType.QUEEN -> stringResource(R.string.piece_type_queen)
            PieceType.ROOK -> stringResource(R.string.piece_type_rook)
            PieceType.BISHOP -> stringResource(R.string.piece_type_bishop)
            PieceType.KNIGHT -> stringResource(R.string.piece_type_knight)
            PieceType.PAWN -> stringResource(R.string.piece_type_pawn)
        }
        stringResource(R.string.cd_chess_piece_on_square, colorName, typeName, square.algebraic)
    } else {
        stringResource(R.string.cd_empty_square, square.algebraic)
    }

    val qualifiers = buildList {
        if (isSelected) add(stringResource(R.string.cd_square_selected))
        if (isCapture) {
            add(stringResource(R.string.cd_square_capture_destination))
        } else if (isLegalMove) {
            add(stringResource(R.string.cd_square_legal_destination))
        }
        if (isCheck) add(stringResource(R.string.cd_square_in_check))
    }

    return if (qualifiers.isEmpty()) base else "$base, ${qualifiers.joinToString(", ")}"
}
