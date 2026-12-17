package dev.scoutcode.android.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** The desktop app's dark palette: warm ink, off-white text. */
object ScoutColors {
    val Ink = Color(0xFF14120B)
    val Card = Color(0xFF1D1B14)
    val Raised = Color(0xFF28251C)
    val Line = Color(0xFF38352B)
    val Paper = Color(0xFFEDECEC)
    val Muted = Color(0xFFA09E97)
    val Error = Color(0xFFFF8A7A)
}

private val Scheme = darkColorScheme(
    primary = ScoutColors.Paper,
    onPrimary = ScoutColors.Ink,
    background = ScoutColors.Ink,
    onBackground = ScoutColors.Paper,
    surface = ScoutColors.Ink,
    onSurface = ScoutColors.Paper,
    surfaceVariant = ScoutColors.Card,
    onSurfaceVariant = ScoutColors.Muted,
    surfaceContainer = ScoutColors.Card,
    surfaceContainerLow = ScoutColors.Card,
    surfaceContainerHigh = ScoutColors.Raised,
    surfaceContainerHighest = ScoutColors.Raised,
    outline = ScoutColors.Line,
    outlineVariant = ScoutColors.Line,
    error = ScoutColors.Error,
    onError = ScoutColors.Ink,
)

/** Round edges everywhere: menus, dialogs, sheets and cards take their corners from here. */
private val Round = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun ScoutTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme, shapes = Round, content = content)
}
