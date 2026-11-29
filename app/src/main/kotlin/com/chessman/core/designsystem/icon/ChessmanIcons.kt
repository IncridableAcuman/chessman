package com.chessman.core.designsystem.icon

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * Centralized icon tokens and custom Chessman brand vector mark.
 */
object ChessmanIcons {
    val Back = Icons.AutoMirrored.Rounded.ArrowBack
    val Forward = Icons.AutoMirrored.Rounded.ArrowForward
    val Login = Icons.AutoMirrored.Rounded.Login
    val Logout = Icons.AutoMirrored.Rounded.Logout
    val Email = Icons.Rounded.Email
    val Person = Icons.Rounded.Person
    val Account = Icons.Rounded.AccountCircle
    val Lock = Icons.Rounded.Lock
    val Visibility = Icons.Rounded.Visibility
    val VisibilityOff = Icons.Rounded.VisibilityOff
    val Success = Icons.Rounded.CheckCircle
    val Error = Icons.Rounded.ErrorOutline
    val Info = Icons.Rounded.Info
    val Refresh = Icons.Rounded.Refresh
    val DarkMode = Icons.Rounded.DarkMode
    val LightMode = Icons.Rounded.LightMode
    val Undo = Icons.AutoMirrored.Rounded.Undo
    val Redo = Icons.AutoMirrored.Rounded.Redo
    val FlipBoard = Icons.Rounded.SwapVert
    val Restart = Icons.Rounded.Replay
    val Save = Icons.Rounded.Bookmark
    val Pause = Icons.Rounded.Pause
    val Play = Icons.Rounded.PlayArrow
    val Resign = Icons.Rounded.Flag
    val DrawAgreement = Icons.Rounded.Handshake
    val History = Icons.Rounded.History
    val Timer = Icons.Rounded.Timer
    val More = Icons.Rounded.MoreVert
    val Close = Icons.Rounded.Close
    val TwoPlayer = Icons.Rounded.Group
    val Practice = Icons.Rounded.School
    val Delete = Icons.Rounded.DeleteOutline
    val Trophy = Icons.Rounded.EmojiEvents
    val Settings = Icons.Rounded.Settings
    val Puzzle = Icons.Rounded.Extension
    val Hint = Icons.Rounded.Lightbulb
    val Ai = Icons.Rounded.SmartToy

    /**
     * Minimal geometric crown-and-king emblem representing the Chessman brand.
     */
    val BrandCrown: ImageVector by lazy {
        ImageVector.Builder(
            name = "ChessmanBrandCrown",
            defaultWidth = 48.dp,
            defaultHeight = 48.dp,
            viewportWidth = 48f,
            viewportHeight = 48f,
        ).apply {
            // Cross finial
            addPath(
                pathData = PathParser().parsePathString(
                    "M24,4 L24,11 M20.5,7.5 L27.5,7.5",
                ).toNodes(),
                stroke = SolidColor(Color(0xFFD6A85F)),
                strokeLineWidth = 2.6f,
                strokeLineCap = StrokeCap.Round,
            )
            // Crown silhouette
            addPath(
                pathData = PathParser().parsePathString(
                    "M11,33 L8,17 L17,23 L24,13 L31,23 L40,17 L37,33 Z",
                ).toNodes(),
                fill = SolidColor(Color(0xFFD6A85F)),
                stroke = SolidColor(Color(0xFFD6A85F)),
                strokeLineWidth = 1.8f,
                strokeLineJoin = StrokeJoin.Round,
            )
            // Base plinth
            addPath(
                pathData = PathParser().parsePathString(
                    "M10,37 L38,37 L39.5,41 L8.5,41 Z",
                ).toNodes(),
                fill = SolidColor(Color(0xFFD6A85F)),
            )
        }.build()
    }
}
