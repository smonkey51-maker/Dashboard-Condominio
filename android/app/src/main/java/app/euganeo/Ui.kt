package app.euganeo

import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.platform.LocalContext
import android.provider.Settings
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.material3.Surface
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import kotlin.math.floor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.remember
import androidx.compose.runtime.compositionLocalOf
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.getValue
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
            .heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        IconTile(kind)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                (if (unread) "● " else "") + title, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold,
                color = if (muted) Palette.Ink.copy(alpha = .72f) else Palette.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            if (!meta.isNullOrBlank()) Text(meta, fontSize = 13.5.sp, lineHeight = 18.sp, color = Palette.Muted)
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
            Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 12.dp, top = 14.dp, bottom = 28.dp),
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

/** I due capi di qualcosa che scorre tra caselle: quello davanti corre avanti, l'altro lo segue. */
@Composable
internal fun allungo(indice: Int): Pair<() -> Float, () -> Float> {
    val anima = animazioniAttive()
    val memoria = remember { intArrayOf(indice, indice) }
    if (memoria[1] != indice) {
        memoria[0] = memoria[1]
        memoria[1] = indice
    }
    val avanti = memoria[1] >= memoria[0]
    val davanti: AnimationSpec<Float> = if (anima) spring(dampingRatio = 0.78f, stiffness = 900f) else snap()
    val dietro: AnimationSpec<Float> = if (anima) spring(dampingRatio = 0.82f, stiffness = 340f) else snap()
    val inizio = animateFloatAsState(indice.toFloat(), if (avanti) dietro else davanti, label = "inizio-goccia")
    val fine = animateFloatAsState(indice + 1f, if (avanti) davanti else dietro, label = "fine-goccia")
    return Pair({ inizio.value }, { fine.value })
}

/** La voce scelta, disegnata dietro a caselle larghe uguali: scorre dall'una all'altra. */
internal fun Modifier.scorrevole(capi: Pair<() -> Float, () -> Float>, quante: Int, fessura: Dp, colore: Color): Modifier = drawBehind {
    val vuoto = fessura.toPx()
    val passo = (size.width + vuoto) / quante
    val sx = capi.first() * passo
    val dx = capi.second() * passo - vuoto
    drawRoundRect(colore, Offset(sx, 0f), Size((dx - sx).coerceAtLeast(size.height), size.height), CornerRadius(size.height / 2f))
}

@Composable
internal fun animazioniAttive(): Boolean {
    val risolutore = LocalContext.current.contentResolver
    return remember { Settings.Global.getFloat(risolutore, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f }
}

/** Quanto spazio copre la barra in basso: le pagine ci scorrono sotto e lo lasciano libero in fondo. */
internal val LocalSottoBarra = compositionLocalOf { 0.dp }

/** L'altezza della barra: le voci, il bordo della pillola e i margini. */
internal val AltezzaBarra = 76.dp

/** Barra a pillola come in App Turni: sotto la voce scelta c'è una goccia che scorre verso la successiva. */
@Composable
fun BottomBar(items: List<BarItem>, selected: Int, onSelect: (Int) -> Unit) {
    // Con le animazioni di Android spente la goccia salta direttamente sulla voce.
    val anima = animazioniAttive()
    // Dove comincia e finisce ogni voce: si scrive nel disporle e si legge nel disegnare la goccia.
    val sinistre = remember(items.size) { List(items.size) { mutableFloatStateOf(0f) } }
    val destre = remember(items.size) { List(items.size) { mutableFloatStateOf(0f) } }
    // Il capo davanti della goccia corre, quello dietro lo segue.
    val indice = (selected).coerceIn(0, items.size - 1)
    val (inizio, fine) = allungo(indice)
    fun tra(bordi: List<State<Float>>, a: Float): Float {
        val i = floor(a).toInt().coerceIn(0, bordi.lastIndex)
        val j = (i + 1).coerceAtMost(bordi.lastIndex)
        return bordi[i].value + (bordi[j].value - bordi[i].value) * (a - i).coerceIn(0f, 1f)
    }
    val colore = Palette.Primary
    val su = Palette.Card
    val spento = Palette.Muted
    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
        Surface(shape = CircleShape, color = Palette.Card, shadowElevation = 6.dp) {
            Layout(
                content = {
                    items.forEachIndexed { i, voce ->
                        val qui = i == selected
                        VoceGoccia(voce.label, if (qui && voce.activeIcon != null) voce.activeIcon else voce.icon, qui, anima, su, spento, Modifier) { onSelect(i) }
                    }
                },
                modifier = Modifier
                    .padding(6.dp)
                    .selectableGroup()
                    .drawBehind {
                        val sx = tra(sinistre, inizio())
                        val dx = tra(destre, fine() - 1f)
                        drawRoundRect(
                            colore, topLeft = Offset(sx, 0f), size = Size((dx - sx).coerceAtLeast(size.height), size.height),
                            cornerRadius = CornerRadius(size.height / 2f),
                        )
                    },
            ) { misurabili, vincoli ->
                val chiusa = (if (misurabili.size > 4) 48.dp else 54.dp).roundToPx()
                // Lo spazio che avanza va alla voce aperta: al peggio si accorcia il nome.
                val posto = (vincoli.maxWidth - chiusa * (misurabili.size - 1)).coerceAtLeast(chiusa)
                val misurate = misurabili.map { it.measure(Constraints(minWidth = chiusa, maxWidth = posto)) }
                layout(misurate.sumOf { it.width }, misurate.maxOf { it.height }) {
                    var x = 0
                    misurate.forEachIndexed { i, m ->
                        m.place(x, 0)
                        sinistre[i].floatValue = x.toFloat()
                        destre[i].floatValue = (x + m.width).toFloat()
                        x += m.width
                    }
                }
            }
        }
    }
}

/** Una voce della barra: l'icona fa un piccolo rimbalzo e il nome si apre accanto quando è scelta. */
@Composable
private fun VoceGoccia(nome: String, icona: Int, scelta: Boolean, anima: Boolean, su: Color, spento: Color, modifier: Modifier, onClick: () -> Unit) {
    val tinta by animateColorAsState(if (scelta) su else spento, label = "tinta")
    val apertura = animateFloatAsState(if (scelta) 1f else 0f, if (anima) spring(dampingRatio = 0.8f, stiffness = 420f) else snap(), label = "apertura")
    val scala = remember { Animatable(1f) }
    val tocco = LocalHapticFeedback.current
    LaunchedEffect(scelta) {
        if (scelta && anima) {
            scala.animateTo(0.82f, spring(stiffness = 1600f))
            scala.animateTo(1f, spring(dampingRatio = 0.36f, stiffness = 460f))
        }
    }
    Layout(
        content = {
            Icon(painterResource(icona), null, Modifier.size(24.dp).graphicsLayer { scaleX = scala.value; scaleY = scala.value }, tint = tinta)
            Text(
                nome, color = tinta, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clearAndSetSemantics { },
            )
        },
        modifier = modifier
            .clip(CircleShape)
            .selectable(selected = scelta, role = Role.Tab) {
                if (!scelta) tocco.performHapticFeedback(HapticFeedbackType.ContextClick)
                onClick()
            }
            .semantics { contentDescription = nome },
    ) { (immagine, scritta), vincoli ->
        val chiusa = vincoli.minWidth
        val i = immagine.measure(Constraints())
        val lato = (chiusa - i.width) / 2
        val spazio = 7.dp.roundToPx()
        val dopo = lato + 3.dp.roundToPx()
        val n = scritta.measure(Constraints(maxWidth = (vincoli.maxWidth - lato - i.width - spazio - dopo).coerceAtLeast(0)))
        val piena = lato + i.width + spazio + n.width + dopo
        val larghezza = (chiusa + (piena - chiusa) * apertura.value).toInt().coerceAtLeast(chiusa)
        val altezza = 48.dp.roundToPx()
        layout(larghezza, altezza) {
            i.place(lato, (altezza - i.height) / 2)
            n.placeWithLayer(lato + i.width + spazio, (altezza - n.height) / 2) {
                alpha = ((apertura.value - 0.35f) / 0.65f).coerceIn(0f, 1f)
            }
        }
    }
}

/** Un tasto di solo testo che parte dal margine, in riga con quello che ha sopra. */
@Composable
fun TastoTesto(testo: String, modifier: Modifier = Modifier, colore: Color = Color.Unspecified, onClick: () -> Unit) =
    TextButton(onClick, modifier.widthIn(min = 1.dp).heightIn(min = 48.dp), contentPadding = PaddingValues(0.dp)) { Text(testo, color = colore) }

data class BarItem(val label: String, @DrawableRes val icon: Int, @DrawableRes val activeIcon: Int? = null)
