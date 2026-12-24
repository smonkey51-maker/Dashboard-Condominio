package app.euganeo

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.remember
import androidx.compose.runtime.compositionLocalOf
import androidx.annotation.DrawableRes
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Icon

/** Fascia verde sotto la barra di stato, come nelle pagine interne del sito. */
@Composable
fun StatusStrip() {
    Spacer(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(Palette.Band))
}

@Composable
fun Ico(@DrawableRes id: Int, tint: Color, size: Dp = 24.dp, modifier: Modifier = Modifier) {
    Icon(painterResource(id), null, modifier.size(size), tint = tint)
}

enum class Kind(@DrawableRes val icon: Int, val attention: Boolean = false) {
    Payment(R.drawable.ic_coin, true), PaymentSend(R.drawable.ic_send, true), Meeting(R.drawable.ic_users),
    Document(R.drawable.ic_file), Notice(R.drawable.ic_bell), Maintenance(R.drawable.ic_wrench),
}

@Composable
fun IconTile(kind: Kind, size: Dp = 40.dp) {
    val bg = if (kind.attention) Palette.TerracottaContainer else Palette.SageContainer
    val fg = if (kind.attention) Palette.Terracotta else Palette.Primary
    Box(Modifier.size(size).clip(RoundedCornerShape(16.dp)).background(bg), contentAlignment = Alignment.Center) {
        Ico(kind.icon, fg, 20.dp)
    }
}

@Composable
fun Chip(text: String) {
    val (bg, fg, border) = when (text) {
        "Scadenza futura" -> Triple(Palette.TerracottaContainer, Palette.OnTerracottaContainer, null)
        "Da verificare" -> Triple(Palette.ChipNeutral, Palette.Ink, Palette.Outline)
        "Scadenza superata" -> Triple(Palette.ChipNeutral, Palette.Terracotta, null)
        "Pagamento confermato" -> Triple(Palette.ChipDone, Palette.Primary, null)
        else -> Triple(Palette.SageContainer, Palette.Ink, null)
    }
    Text(
        if (text == "Pagamento confermato") "Pagato" else text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = Modifier.clip(CircleShape).background(bg).let { if (border != null) it.border(1.dp, border, CircleShape) else it }
            .padding(horizontal = 10.dp, vertical = 3.dp),
    )
}

@Composable
fun Card(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Palette.Card),
    ) { content() }
}

/** Dove sta una voce nel suo gruppo: angoli larghi fuori, stretti fra una voce e l'altra. */
class Gruppo(val primo: Boolean = true, val ultimo: Boolean = true) {
    val forma: RoundedCornerShape
        get() {
            val alto = if (primo) 24.dp else 6.dp
            val basso = if (ultimo) 24.dp else 6.dp
            return RoundedCornerShape(alto, alto, basso, basso)
        }
}

val LocalGruppo = compositionLocalOf { Gruppo() }

/** Premendo, la scheda si stringe un poco e torna con una molla. */
@Composable
fun Modifier.premibile(onClick: () -> Unit): Modifier {
    val tocco = remember { MutableInteractionSource() }
    val premuto by tocco.collectIsPressedAsState()
    val scala by animateFloatAsState(if (premuto) 0.97f else 1f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium), label = "premuto")
    return graphicsLayer { scaleX = scala; scaleY = scala }.clickable(tocco, LocalIndication.current, onClick = onClick)
}

/** Una riga con icona, titolo, dettagli e freccia, come nell'elenco del sito. */
@Composable
fun ListRow(
    kind: Kind, title: String, meta: String?, onClick: () -> Unit, modifier: Modifier = Modifier,
    chip: String? = null, side: String? = null, muted: Boolean = false, unread: Boolean = false,
) {
    Row(
        modifier.fillMaxWidth().premibile(onClick).clip(LocalGruppo.current.forma).background(Palette.Card)
            .heightIn(min = 64.dp).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        IconTile(kind)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                (if (unread) "● " else "") + title, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold,
                color = if (muted) Palette.Ink.copy(alpha = .72f) else Palette.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            if (!meta.isNullOrBlank()) Text(meta, fontSize = 13.5.sp, color = Palette.Muted)
            if (chip != null) Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                // L'importo si misura per primo: l'etichetta si accorcia se lo spazio non basta.
                Box(Modifier.weight(1f).padding(end = 8.dp)) { Chip(chip) }
                if (side != null) Text(side, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Palette.Primary, maxLines = 1, style = Tabellari)
            }
        }
        // Senza etichetta di stato il dettaglio a lato resta accanto alla freccia.
        if (chip == null && side != null) Text(side, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Palette.Primary, maxLines = 1)
        Ico(R.drawable.ic_chevron, Palette.Sage, 20.dp)
    }
}

/** Cifre tutte della stessa larghezza, così gli importi si incolonnano. */
val Tabellari @Composable get() = androidx.compose.material3.LocalTextStyle.current.copy(fontFeatureSettings = "tnum")

@Composable
fun RowsCard(content: @Composable () -> Unit) {
    // Niente riquadro attorno agli elenchi: ogni riga è la sua scheda, staccata di poco dalle altre.
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
}

@Composable
fun RowDivider() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(Palette.Rule))
}

/** Intestazione verde con la foto del palazzo, come nella Panoramica del sito. */
@Composable
fun HomeBand(syncText: String, problem: Boolean, onSync: () -> Unit, onProfilo: () -> Unit) {
    Box(Modifier.fillMaxWidth().background(Palette.Band)) {
        Image(
            painterResource(R.drawable.header), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop, alignment = Alignment.TopEnd,
        )
        // Velo scuro dalla parte delle scritte: il palazzo resta a destra senza passarci dietro.
        val banda = Palette.Band
        Box(Modifier.matchParentSize().background(androidx.compose.ui.graphics.Brush.horizontalGradient(0f to banda, 0.5f to banda.copy(alpha = 0.85f), 0.85f to Color.Transparent)))
        Row(
            // Il margine in basso tiene le scritte sopra il foglio chiaro, che copre gli ultimi 28 dp.
            Modifier.fillMaxWidth().statusBarsPadding().padding(start = 24.dp, end = 12.dp, top = 14.dp, bottom = 28.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text("Euganeo Casa", fontSize = 26.sp, color = Color.White, fontWeight = FontWeight.Normal)
                Text("Condominio Euganeo", fontSize = 14.sp, color = Color(0xFFCEE3DF))
                Row(
                    Modifier.heightIn(min = 44.dp).clickable(onClick = onSync), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(if (problem) Palette.Accent else Palette.Dot))
                    Text(syncText, fontSize = 13.sp, color = Color(0xFFE7F5F3))
                }
            }
            Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onProfilo).semantics { contentDescription = "Profilo e impostazioni" }, contentAlignment = Alignment.Center) {
                Box(Modifier.size(32.dp).border(2.dp, Color.White, CircleShape), contentAlignment = Alignment.Center) {
                    Ico(R.drawable.ic_user, Color.White, 22.dp)
                }
            }
        }
    }
}

/**
 * Barra di navigazione flottante (Android 16): una pillola scorre sotto la voce attiva. Le voci non cambiano
 * misura e la pillola si legge solo in fase di disegno, quindi il movimento non ridisegna la schermata.
 */
@Composable
fun BottomBar(items: List<BarItem>, selected: Int, onSelect: (Int) -> Unit) {
    val tocco = LocalHapticFeedback.current
    val posizione = animateFloatAsState(selected.toFloat(), spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow), label = "pillola")
    val pillola = Palette.SageContainer
    Box(Modifier.fillMaxWidth().background(Palette.Background).navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp)) {
        Row(
            Modifier.fillMaxWidth().shadow(6.dp, CircleShape).clip(CircleShape).background(Palette.Card.copy(alpha = 0.92f))
                .border(1.dp, Palette.Card, CircleShape).padding(6.dp)
                .drawBehind {
                    val larghezza = size.width / items.size
                    drawRoundRect(pillola, Offset(posizione.value * larghezza, 0f), Size(larghezza, size.height), CornerRadius(size.height / 2f))
                }
                .selectableGroup(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { i, voce ->
                val attiva = i == selected
                val tinta by animateColorAsState(if (attiva) Palette.Primary else Palette.Muted, tween(200), label = "tinta")
                Column(
                    Modifier.weight(1f).height(54.dp).clip(CircleShape)
                        .selectable(selected = attiva, role = Role.Tab) {
                            if (!attiva) tocco.performHapticFeedback(HapticFeedbackType.ContextClick)
                            onSelect(i)
                        },
                    verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Ico(if (attiva && voce.activeIcon != null) voce.activeIcon else voce.icon, tinta, 22.dp)
                    Text(voce.label, Modifier.padding(top = 3.dp), fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = tinta, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

data class BarItem(val label: String, @DrawableRes val icon: Int, @DrawableRes val activeIcon: Int? = null)
