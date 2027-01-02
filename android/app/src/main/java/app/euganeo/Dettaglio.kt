package app.euganeo

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

/** Le altre voci con lo stesso titolo (risposte, evento in calendario, verbale). */
fun collegate(e: Entry, d: Dashboard?): List<Entry> {
    if (d == null) return emptyList()
    return (d.communications + d.meetings + d.documents + d.payments)
        .filter { it.ref != e.ref && it.title.equals(e.title, ignoreCase = true) }
        .distinctBy { it.ref }.take(5)
}

private fun peso(byte: Long) =
    if (byte >= 1_048_576) String.format(Locale.ITALY, "%.1f MB", byte / 1_048_576.0) else "${maxOf(1, (byte + 512) / 1024)} KB"

/** La scheda dei fatti, come nella pagina di dettaglio del sito. */
@Composable
fun Scheda(e: Entry, d: Dashboard?) {
    val context = LocalContext.current
    val calendario = e.ref.startsWith("calendar~")
    val pagamento = e.section.isNotEmpty()
    val assemblea = d?.meetings?.any { it.ref == e.ref } == true
    val categoria = when {
        pagamento -> "Pagamento"
        assemblea -> "Assemblea"
        else -> d?.communications?.firstOrNull { it.ref == e.ref }?.label ?: "Documento"
    }
    val righe = buildList {
        add("Categoria" to categoria)
        add("Provenienza" to if (calendario) "Calendario Google" else "Email (Gmail)")
        e.date?.let { add((if (calendario) "Data" else "Email ricevuta il") to day(it)) }
        if (pagamento) {
            add("Stato" to e.label)
            add("Scadenza" to (e.due?.let { day(it) + if (e.dueManual) " (scelta da te)" else "" } ?: "Non c’è nel testo: tocca «Imposta la scadenza»"))
            val da = when (e.amountSource) { "allegato" -> "dall’allegato"; "testo email" -> "dal testo dell’email"; else -> "dall’oggetto o dall’anteprima" }
            add("Importo" to (e.amount?.let { "$it (letto $da, da confermare)" }
                ?: if (e.amountAmbiguous) "Più importi nel testo: controlla l’originale" else "Non indicato"))
        }
        if (assemblea) add("Data assemblea" to if (e.whenKnown) day(e.due, e.hasTime) else "Non c’è nel testo: leggi l’originale")
        e.sender?.let { add("Mittente" to it) }
        if (e.attachments.isNotEmpty()) add("Allegati" to "${e.attachments.size}")
    }
    val luogo = e.location
    val oggetto = e.subject?.takeIf { it.isNotBlank() && it != e.title }
    val quante = righe.size + (if (luogo != null) 1 else 0) + (if (oggetto != null) 1 else 0)
    Gruppetto(quante) { i ->
        when {
            i < righe.size -> Fatto(righe[i].first, righe[i].second)
            i == righe.size && luogo != null -> Fatto("Luogo", luogo) {
                val mappa = Uri.parse("https://www.google.com/maps/search/?api=1&query=${Uri.encode(luogo)}")
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, mappa)) }.onFailure { toast(context, "Nessuna app per le mappe") }
            }
            else -> Fatto("Oggetto originale", oggetto.orEmpty())
        }
    }
}

/** Voci in gruppo: angoli larghi fuori, stretti dentro e due punti di stacco. */
@Composable
fun Gruppetto(quante: Int, voce: @Composable (Int) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        repeat(quante) { i -> CompositionLocalProvider(LocalGruppo provides Gruppo(i == 0, i == quante - 1)) { voce(i) } }
    }
}

/** Il tasto tondo per tornare indietro. */
@Composable
fun TastoIndietro(onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(CircleShape).background(Palette.Card).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = "Indietro" },
        contentAlignment = Alignment.Center,
    ) { Ico(R.drawable.ic_back, Palette.Primary, 22.dp) }
}

/** Azioni secondarie a due a due, tutte alte uguali. */
@Composable
fun Azioni(azioni: List<Pair<String, () -> Unit>>, attive: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        azioni.chunked(2).forEach { coppia ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                coppia.forEach { (nome, fai) ->
                    FilledTonalButton(
                        fai, Modifier.weight(1f).fillMaxHeight().heightIn(min = 56.dp), enabled = attive, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(containerColor = Palette.Card, contentColor = Palette.Primary),
                    ) { Text(nome, textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold, maxLines = 2) }
                }
            }
        }
    }
}

@Composable
private fun Fatto(nome: String, valore: String, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().clip(LocalGruppo.current.forma).background(Palette.Card).let { if (onClick != null) it.rimbalzo().clickable(onClick = onClick) else it }.padding(horizontal = 18.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(nome, Modifier.weight(0.4f), fontSize = 13.5.sp, color = Palette.Muted)
        Text(valore, Modifier.weight(0.6f), fontSize = 14.5.sp, lineHeight = 20.sp, color = Palette.Ink, textDecoration = if (onClick != null) TextDecoration.Underline else null)
    }
}

@Composable
fun Allegato(a: Attachment, occupato: Boolean, onApri: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().rimbalzo().clip(LocalGruppo.current.forma).background(Palette.Card).clickable(enabled = !occupato, role = Role.Button, onClick = onApri)
            .heightIn(min = 64.dp).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        IconTile(kindOf("Documento"))
        Column(Modifier.weight(1f)) {
            Text(a.filename, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Palette.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (a.size > 0) Text(peso(a.size), fontSize = 13.sp, color = Palette.Muted)
        }
        Text(if (occupato) "Scarico…" else "Apri", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Palette.Primary)
    }
}
