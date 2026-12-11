package me.momonong.archduel

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

internal val Ink = Color(0xFFF4E8CC)
internal val Panel = Color(0xFFFFF9E8)
internal val PanelRaised = Color(0xFFEAD9AA)
internal val Line = Color(0xFFAC9877)
internal val Paper = Color(0xFF243431)
internal val Muted = Color(0xFF515D53)
internal val Mint = Color(0xFF126754)
internal val Amber = Color(0xFF855011)
internal val Coral = Color(0xFFA03946)

private val colors = lightColorScheme(
    primary = Mint, onPrimary = Color.White, primaryContainer = Color(0xFFB8E3C4), onPrimaryContainer = Paper,
    secondary = Amber, onSecondary = Color.White, secondaryContainer = PanelRaised, onSecondaryContainer = Paper,
    tertiary = Coral, onTertiary = Color.White, background = Ink, onBackground = Paper,
    surface = Panel, onSurface = Paper, surfaceContainer = Panel, surfaceContainerHigh = PanelRaised,
    surfaceContainerHighest = PanelRaised, surfaceVariant = PanelRaised, onSurfaceVariant = Muted,
    outline = Line, outlineVariant = Line.copy(alpha = .55f), error = Coral
)

private val gameShapes = Shapes(
    small = CutCornerShape(4.dp), medium = CutCornerShape(7.dp), large = CutCornerShape(12.dp)
)

@Composable
internal fun ArchDuelTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, shapes = gameShapes, content = content)
}
