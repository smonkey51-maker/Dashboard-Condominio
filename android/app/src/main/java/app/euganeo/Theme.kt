package app.euganeo

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.material3.Typography
import androidx.compose.ui.unit.dp

/** Le tinte del sito: di giorno bianco sporco, verde bosco, salvia e terracotta. */
class Tinte(
    val background: Color, val ink: Color, val muted: Color, val primary: Color, val band: Color, val card: Color,
    val rule: Color, val outline: Color, val sage: Color, val sageContainer: Color, val terracotta: Color,
    val terracottaContainer: Color, val onTerracottaContainer: Color, val accent: Color, val chipNeutral: Color,
    val chipDone: Color, val error: Color, val dot: Color,
)

private val Giorno = Tinte(
    background = Color(0xFFECF2EF), ink = Color(0xFF1A211E), muted = Color(0xFF63706A), primary = Color(0xFF2B5B44),
    band = Color(0xFF0F3D34), card = Color(0xFFFFFFFF), rule = Color(0xFFE6E8E6), outline = Color(0xFFBDB6A8),
    sage = Color(0xFF73877D), sageContainer = Color(0xFFE6EFEA), terracotta = Color(0xFF8F4F34),
    terracottaContainer = Color(0xFFF4E3DA), onTerracottaContainer = Color(0xFF5E331F), accent = Color(0xFFC48C70),
    chipNeutral = Color(0xFFE9E3D8), chipDone = Color(0xFFE6EFEA), error = Color(0xFFA63A2B), dot = Color(0xFF28B382),
)

private val Notte = Tinte(
    background = Color(0xFF000000), ink = Color(0xFFF2F3F5), muted = Color(0xFFA8ACB6), primary = Color(0xFFF2F3F5),
    band = Color(0xFF0F3D34), card = Color(0xFF141519), rule = Color(0xFF2A2C33), outline = Color(0xFF5B5E68),
    sage = Color(0xFF9DB0A6), sageContainer = Color(0xFF24262D), terracotta = Color(0xFFE2A184),
    terracottaContainer = Color(0xFF4A2A1C), onTerracottaContainer = Color(0xFFF4E3DA), accent = Color(0xFFC48C70),
    chipNeutral = Color(0xFF2B2D34), chipDone = Color(0xFF1D3A2C), error = Color(0xFFFF9D8F), dot = Color(0xFF28B382),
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

private fun schema(t: Tinte) = (if (t === Notte) darkColorScheme() else lightColorScheme()).copy(
    background = t.background, onBackground = t.ink, surface = t.background, onSurface = t.ink,
    surfaceVariant = t.sageContainer, onSurfaceVariant = t.muted, primary = t.primary, onPrimary = t.card,
    outline = t.outline, error = t.error,
    surfaceContainerLow = t.card, surfaceContainer = t.card, surfaceContainerHigh = t.card, surfaceContainerHighest = t.sageContainer, secondaryContainer = t.sageContainer, onSecondaryContainer = t.ink,
)

/** Un solo carattere in tutta l'app: Plus Jakarta Sans (OFL), incorporato come font variabile. */
@OptIn(ExperimentalTextApi::class)
private val Jakarta = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold, FontWeight.ExtraBold).map {
        Font(R.font.jakarta, it, variationSettings = FontVariation.Settings(FontVariation.weight(it.weight)))
    },
)

private val Caratteri = Typography().run {
    fun TextStyle.j() = copy(fontFamily = Jakarta)
    Typography(
        displayLarge.j(), displayMedium.j(), displaySmall.j(), headlineLarge.j(), headlineMedium.j(), headlineSmall.j(),
        titleLarge.j(), titleMedium.j(), titleSmall.j(), bodyLarge.j(), bodyMedium.j(), bodySmall.j(), labelLarge.j(), labelMedium.j(), labelSmall.j(),
    )
}

/** Angoli morbidi su tutti i componenti, come nelle schede. */
private val Forme = Shapes(
    extraSmall = RoundedCornerShape(14.dp), small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(20.dp), large = RoundedCornerShape(24.dp), extraLarge = RoundedCornerShape(28.dp),
)

/** Di giorno chiaro; di notte fondo nero e schede antracite, come nelle altre app. */
@Composable
fun EuganeoTheme(content: @Composable () -> Unit) {
    val tinte = if (isSystemInDarkTheme()) Notte else Giorno
    CompositionLocalProvider(LocalTinte provides tinte) {
        MaterialTheme(colorScheme = schema(tinte), shapes = Forme, typography = Caratteri, content = content)
    }
}

/** Le scritte sopra la scheda in evidenza di notte: chiare sul verde. */
private val Eroe = Tinte(
    background = Color(0xFF0F3D34), ink = Color(0xFFE7F5F3), muted = Color(0xFFCEE3DF), primary = Color.White,
    band = Color(0xFF0F3D34), card = Color(0xFF0F3D34), rule = Color(0x33FFFFFF), outline = Color(0x66FFFFFF),
    sage = Color(0xFFCEE3DF), sageContainer = Color(0x26FFFFFF), terracotta = Color(0xFFF2BBA2),
    terracottaContainer = Color(0xFF4A2A1C), onTerracottaContainer = Color(0xFFF4E3DA), accent = Color(0xFFE2A184),
    chipNeutral = Color(0x2EFFFFFF), chipDone = Color(0xFF1D3A2C), error = Color(0xFFFFB4A8), dot = Color(0xFF28B382),
)

@Composable
fun SopraEroe(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalTinte provides Eroe, content = content)
}
