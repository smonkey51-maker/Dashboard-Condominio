package app.euganeo

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Le tinte del sito, in due versioni: avorio, verde bosco, salvia e terracotta di giorno; bosco profondo di notte. */
class Tinte(
    val background: Color, val ink: Color, val muted: Color, val primary: Color, val band: Color, val card: Color,
    val rule: Color, val outline: Color, val sage: Color, val sageContainer: Color, val terracotta: Color,
    val terracottaContainer: Color, val onTerracottaContainer: Color, val accent: Color, val chipNeutral: Color,
    val chipDone: Color, val error: Color, val dot: Color,
)

private val Giorno = Tinte(
    background = Color(0xFFF5F2EC), ink = Color(0xFF1E2B26), muted = Color(0xFF5B6F66), primary = Color(0xFF18372F),
    band = Color(0xFF0F3D34), card = Color(0xFFFFFCF8), rule = Color(0xFFDDD7CC), outline = Color(0xFFBDB6A8),
    sage = Color(0xFF73877D), sageContainer = Color(0xFFE8EDE9), terracotta = Color(0xFF8F4F34),
    terracottaContainer = Color(0xFFF4E3DA), onTerracottaContainer = Color(0xFF5E331F), accent = Color(0xFFC48C70),
    chipNeutral = Color(0xFFE9E3D8), chipDone = Color(0xFFE1E9E4), error = Color(0xFFA63A2B), dot = Color(0xFF28B382),
)

private val Notte = Tinte(
    background = Color(0xFF0D1512), ink = Color(0xFFE6ECE8), muted = Color(0xFF9DB0A6), primary = Color(0xFFA9D3BF),
    band = Color(0xFF0F3D34), card = Color(0xFF15201C), rule = Color(0xFF273630), outline = Color(0xFF4A5C53),
    sage = Color(0xFF8FA89B), sageContainer = Color(0xFF1E2D27), terracotta = Color(0xFFE2A184),
    terracottaContainer = Color(0xFF3A2218), onTerracottaContainer = Color(0xFFF4D5C6), accent = Color(0xFFC48C70),
    chipNeutral = Color(0xFF24312B), chipDone = Color(0xFF1E2D27), error = Color(0xFFFF8A7A), dot = Color(0xFF28B382),
)

private val LocalTinte = staticCompositionLocalOf { Giorno }

/** Stesso nome di prima: i colori seguono ora il tema chiaro o scuro. */
object Palette {
    val Background: Color @Composable @ReadOnlyComposable get() = LocalTinte.current.background
    val Ink: Color @Composable @ReadOnlyComposable get() = LocalTinte.current.ink
    val Muted: Color @Composable @ReadOnlyComposable get() = LocalTinte.current.muted
    val Primary: Color @Composable @ReadOnlyComposable get() = LocalTinte.current.primary
    val Band: Color @Composable @ReadOnlyComposable get() = LocalTinte.current.band
    val Card: Color @Composable @ReadOnlyComposable get() = LocalTinte.current.card
    val Rule: Color @Composable @ReadOnlyComposable get() = LocalTinte.current.rule
    val Outline: Color @Composable @ReadOnlyComposable get() = LocalTinte.current.outline
    val Sage: Color @Composable @ReadOnlyComposable get() = LocalTinte.current.sage
    val SageContainer: Color @Composable @ReadOnlyComposable get() = LocalTinte.current.sageContainer
    val Terracotta: Color @Composable @ReadOnlyComposable get() = LocalTinte.current.terracotta
    val TerracottaContainer: Color @Composable @ReadOnlyComposable get() = LocalTinte.current.terracottaContainer
    val OnTerracottaContainer: Color @Composable @ReadOnlyComposable get() = LocalTinte.current.onTerracottaContainer
    val Accent: Color @Composable @ReadOnlyComposable get() = LocalTinte.current.accent
    val ChipNeutral: Color @Composable @ReadOnlyComposable get() = LocalTinte.current.chipNeutral
    val ChipDone: Color @Composable @ReadOnlyComposable get() = LocalTinte.current.chipDone
    val Error: Color @Composable @ReadOnlyComposable get() = LocalTinte.current.error
    val Dot: Color @Composable @ReadOnlyComposable get() = LocalTinte.current.dot
}

private fun schema(t: Tinte, scuro: Boolean) = if (scuro) darkColorScheme(
    background = t.background, onBackground = t.ink, surface = t.background, onSurface = t.ink,
    surfaceVariant = t.sageContainer, onSurfaceVariant = t.muted, primary = t.primary, onPrimary = t.background,
    outline = t.outline, error = t.error,
    surfaceContainerLow = t.card, surfaceContainer = t.card, surfaceContainerHigh = t.card, surfaceContainerHighest = t.sageContainer, secondaryContainer = t.sageContainer, onSecondaryContainer = t.ink,
) else lightColorScheme(
    background = t.background, onBackground = t.ink, surface = t.background, onSurface = t.ink,
    surfaceVariant = t.sageContainer, onSurfaceVariant = t.muted, primary = t.primary, onPrimary = t.card,
    outline = t.outline, error = t.error,
    surfaceContainerLow = t.card, surfaceContainer = t.card, surfaceContainerHigh = t.card, surfaceContainerHighest = t.sageContainer, secondaryContainer = t.sageContainer, onSecondaryContainer = t.ink,
)

/** Angoli morbidi su tutti i componenti, come nelle schede. */
private val Forme = Shapes(
    extraSmall = RoundedCornerShape(14.dp), small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(20.dp), large = RoundedCornerShape(24.dp), extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun EuganeoTheme(content: @Composable () -> Unit) {
    val scuro = isSystemInDarkTheme()
    val t = if (scuro) Notte else Giorno
    CompositionLocalProvider(LocalTinte provides t) {
        MaterialTheme(colorScheme = schema(t, scuro), shapes = Forme, content = content)
    }
}
