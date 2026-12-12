package app.euganeo

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Stessa palette del sito: avorio, verde bosco, salvia e terracotta. */
object Palette {
    val Background = Color(0xFFF5F2EC)
    val Ink = Color(0xFF1E2B26)
    val Muted = Color(0xFF5B6F66)
    val Primary = Color(0xFF18372F)
    val Band = Color(0xFF0F3D34)
    val Card = Color(0xFFFFFCF8)
    val Rule = Color(0xFFDDD7CC)
    val Outline = Color(0xFFBDB6A8)
    val Sage = Color(0xFF73877D)
    val SageContainer = Color(0xFFE8EDE9)
    val Terracotta = Color(0xFF8F4F34)
    val TerracottaContainer = Color(0xFFF4E3DA)
    val OnTerracottaContainer = Color(0xFF5E331F)
    val Accent = Color(0xFFC48C70)
    val ChipNeutral = Color(0xFFE9E3D8)
    val ChipDone = Color(0xFFE1E9E4)
    val Error = Color(0xFFA63A2B)
    val Dot = Color(0xFF28B382)
}

private val Light = lightColorScheme(
    background = Palette.Background, onBackground = Palette.Ink,
    surface = Palette.Background, onSurface = Palette.Ink,
    surfaceVariant = Palette.SageContainer, onSurfaceVariant = Palette.Muted,
    primary = Palette.Primary, onPrimary = Palette.Card,
    outline = Palette.Outline, error = Palette.Error,
)

@Composable
fun EuganeoTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Light, content = content)
}
