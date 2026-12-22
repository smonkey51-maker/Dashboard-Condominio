package app.euganeo

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.ripple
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
    Box(Modifier.size(size).clip(RoundedCornerShape(12.dp)).background(bg), contentAlignment = Alignment.Center) {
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
        text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = fg, maxLines = 1,
        modifier = Modifier.clip(CircleShape).background(bg).let { if (border != null) it.border(1.dp, border, CircleShape) else it }
            .padding(horizontal = 10.dp, vertical = 3.dp),
    )
}

@Composable
fun Card(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Palette.Card)
            .border(BorderStroke(1.dp, Palette.Rule), RoundedCornerShape(20.dp)),
    ) { content() }
}

/** Una riga con icona, titolo, dettagli e freccia, come nell'elenco del sito. */
@Composable
fun ListRow(
    kind: Kind, title: String, meta: String?, onClick: () -> Unit, modifier: Modifier = Modifier,
    chip: String? = null, side: String? = null, muted: Boolean = false, unread: Boolean = false,
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 64.dp).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        IconTile(kind)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold,
                color = if (muted) Palette.Ink.copy(alpha = .72f) else Palette.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            if (!meta.isNullOrBlank()) Text(meta, fontSize = 13.5.sp, color = Palette.Muted)
            if (chip != null) Box(Modifier.padding(top = 4.dp)) { Chip(chip) }
        }
        if (side != null) Text(side, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Palette.Primary, maxLines = 1)
        Ico(R.drawable.ic_chevron, Palette.Sage, 20.dp)
    }
}

@Composable
fun RowsCard(content: @Composable () -> Unit) {
    Card { Column { content() } }
}

@Composable
fun RowDivider() {
    Box(Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(1.dp).background(Palette.Rule))
}

@Composable
fun BlockHead(title: String, action: String? = null, onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(title, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Palette.Primary, modifier = Modifier.weight(1f))
        if (action != null) Text(
            action, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Palette.Primary,
            modifier = Modifier.heightIn(min = 44.dp).clickable(onClick = onAction).padding(start = 12.dp, top = 10.dp),
        )
    }
}

@Composable
fun Tile(@DrawableRes icon: Int, count: Int, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(20.dp)).background(Palette.Card).border(1.dp, Palette.Rule, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick).heightIn(min = 84.dp).padding(horizontal = 4.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Ico(icon, Palette.Primary, 24.dp)
        Text(count.toString(), fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Palette.Primary)
        Text(label, fontSize = 12.sp, lineHeight = 16.sp, color = Palette.Muted, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

/** Intestazione verde con la foto del palazzo, come nella Panoramica del sito. */
@Composable
fun HomeBand(syncText: String, problem: Boolean, onSync: () -> Unit, onLogout: () -> Unit) {
    Box(Modifier.fillMaxWidth().background(Palette.Band)) {
        Image(
            painterResource(R.drawable.header), null, Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth, alignment = Alignment.TopEnd,
        )
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(start = 24.dp, end = 12.dp, top = 14.dp),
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
            Box(Modifier.size(44.dp).clickable(onClick = onLogout), contentAlignment = Alignment.Center) {
                Box(Modifier.size(32.dp).border(2.dp, Color.White, CircleShape), contentAlignment = Alignment.Center) {
                    Ico(R.drawable.ic_user, Color.White, 22.dp)
                }
            }
        }
    }
}

/**
 * Barra di navigazione flottante (Android 16): la voce attiva si allarga a molla in una pillola
 * con icona ed etichetta, le altre restano solo icone. Un tocco leggero conferma il cambio.
 */
@Composable
fun BottomBar(items: List<BarItem>, selected: Int, onSelect: (Int) -> Unit) {
    val tocco = LocalHapticFeedback.current
    Box(Modifier.fillMaxWidth().background(Palette.Background).navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp)) {
        Row(
            Modifier.fillMaxWidth().shadow(10.dp, CircleShape).clip(CircleShape).background(Palette.Card)
                .border(1.dp, Palette.Rule, CircleShape).padding(7.dp).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { i, voce ->
                val attiva = i == selected
                val peso by animateFloatAsState(if (attiva) 3f else 1f, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow), label = "peso")
                val fondo by animateColorAsState(if (attiva) Palette.Primary else Color.Transparent, label = "fondo")
                val tinta by animateColorAsState(if (attiva) Palette.Card else Palette.Muted, label = "tinta")
                val interazione = remember { MutableInteractionSource() }
                val premuta by interazione.collectIsPressedAsState()
                val scala by animateFloatAsState(if (premuta) 0.9f else 1f, spring(dampingRatio = 0.5f), label = "scala")
                Row(
                    Modifier.weight(peso).height(50.dp).graphicsLayer { scaleX = scala; scaleY = scala }.clip(CircleShape).background(fondo)
                        .selectable(selected = attiva, interactionSource = interazione, indication = ripple(), role = Role.Tab) {
                            if (!attiva) tocco.performHapticFeedback(HapticFeedbackType.ContextClick)
                            onSelect(i)
                        }
                        .semantics { contentDescription = voce.label },
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                ) {
                    Ico(if (attiva && voce.activeIcon != null) voce.activeIcon else voce.icon, tinta, 22.dp)
                    AnimatedVisibility(attiva, enter = fadeIn() + expandHorizontally(), exit = fadeOut() + shrinkHorizontally()) {
                        Text(voce.label, Modifier.padding(start = 8.dp).clearAndSetSemantics { }, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = tinta, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

data class BarItem(val label: String, @DrawableRes val icon: Int, @DrawableRes val activeIcon: Int? = null)
