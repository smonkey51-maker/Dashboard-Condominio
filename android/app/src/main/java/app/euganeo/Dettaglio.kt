package app.euganeo

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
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
            add("Scadenza" to (e.due?.let { day(it) + if (e.dueManual) " (scelta da te)" else "" } ?: "Da verificare: nessuna data nel testo"))
            val da = when (e.amountSource) { "allegato" -> "dall’allegato"; "testo email" -> "dal testo dell’email"; else -> "dall’oggetto o dall’anteprima" }
            add("Importo" to (e.amount?.let { "$it (letto $da, da confermare)" }
                ?: if (e.amountAmbiguous) "Più importi nel testo: controlla l’originale" else "Non indicato"))
        }
        if (assemblea) add("Data assemblea" to if (e.whenKnown) day(e.due, e.hasTime) else "Da verificare: nessuna data nel testo")
        e.sender?.let { add("Mittente" to it) }
        if (e.attachments.isNotEmpty()) add("Allegati" to "${e.attachments.size}")
    }
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Card {
            Column {
                righe.forEachIndexed { i, (nome, valore) ->
                    if (i > 0) RowDivider()
                    Fatto(nome, valore)
                }
                e.location?.let { luogo ->
                    RowDivider()
                    Fatto("Luogo", luogo) {
                        val mappa = Uri.parse("https://www.google.com/maps/search/?api=1&query=${Uri.encode(luogo)}")
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, mappa)) }.onFailure { toast(context, "Nessuna app per le mappe") }
                    }
                }
            }
        }
        e.subject?.takeIf { it.isNotBlank() && it != e.title }?.let {
            Card {
                Column(Modifier.padding(16.dp)) {
                    Text("Oggetto originale", fontSize = 13.sp, color = Palette.Muted)
                    Text(it, fontSize = 15.sp, lineHeight = 22.sp, color = Palette.Ink)
                }
            }
        }
    }
}

@Composable
private fun Fatto(nome: String, valore: String, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().let { if (onClick != null) it.clickable(onClick = onClick) else it }.padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(nome, Modifier.weight(0.4f), fontSize = 13.5.sp, color = Palette.Muted)
        Text(valore, Modifier.weight(0.6f), fontSize = 14.5.sp, lineHeight = 20.sp, color = Palette.Ink, textDecoration = if (onClick != null) TextDecoration.Underline else null)
    }
}

@Composable
fun Allegato(a: Attachment, occupato: Boolean, onApri: () -> Unit) {
    Card {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text(a.filename, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Palette.Ink)
                if (a.size > 0) Text(peso(a.size), fontSize = 13.sp, color = Palette.Muted)
            }
            Button(onApri, Modifier.heightIn(min = 44.dp), enabled = !occupato) { Text(if (occupato) "Scarico…" else "Apri") }
        }
    }
}
