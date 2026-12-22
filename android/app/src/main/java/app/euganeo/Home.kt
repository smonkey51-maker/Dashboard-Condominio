package app.euganeo

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

// La Panoramica risponde a due domande sole: devo pagare, e quanto? C'è qualcosa di nuovo?

private val OGGI = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ITALIAN)

/** Quello che c'è da pagare: somma delle voci non ancora scadute, più quelle da controllare. */
internal data class DaPagare(val voci: List<Entry>, val totale: Double, val senzaImporto: Int, val superate: Int)

internal fun daPagareOra(pagamenti: List<Entry>): DaPagare {
    val inArrivo = pagamenti.filter { it.section == "arrivo" && !it.paid && it.label != "Pagamento confermato" }
    val voci = inArrivo.filter(::daPagare).sortedBy { it.due ?: java.time.Instant.MAX }
    return DaPagare(
        voci, voci.sumOf { importoDi(it.amount) ?: 0.0 },
        senzaImporto = inArrivo.count { it.amount == null },
        superate = pagamenti.count { it.section == "superata" && daPagare(it) },
    )
}

private fun euro(v: Double) = "€ " + String.format(Locale.ITALY, "%,.2f", v)

@Composable
internal fun Panoramica(
    d: Dashboard, nuove: List<Entry>, site: String, loading: Boolean, error: String?,
    onOpen: (Entry) -> Unit, onPagamenti: () -> Unit, onComunicazioni: () -> Unit,
    onSync: () -> Unit, onLogout: () -> Unit,
) {
    var profilo by remember { mutableStateOf(false) }
    if (profilo) Profilo(d, site, loading, onSync, onLogout) { profilo = false }
    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(0f to Palette.SageContainer, 0.5f to Palette.Background))
            .verticalScroll(rememberScrollState()).statusBarsPadding().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (loading) "Aggiorno…" else LocalDate.now(TZ).format(OGGI).replaceFirstChar { it.uppercase() }, fontSize = 14.sp, color = Palette.Muted)
                Text("Euganeo Casa", fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold, color = Palette.Ink)
            }
            Box(
                Modifier.size(48.dp).clip(CircleShape).background(Palette.Card).clickable(onClickLabel = "Profilo e impostazioni", role = Role.Button) { profilo = true },
                contentAlignment = Alignment.Center,
            ) { Ico(R.drawable.ic_user, Palette.Primary, 24.dp) }
        }
        if (d.needsReconnect || !d.syncOk || !d.connected) {
            val context = LocalContext.current
            Notice(
                when {
                    !d.connected -> "Gmail e Calendar non sono ancora collegati."
                    d.needsReconnect -> "L’autorizzazione Google è scaduta: ricollega l’account."
                    else -> "Dati fermi a ${syncLabel(d.syncedAt)}: l’ultima lettura non è riuscita."
                }, error = true,
            ) {
                TextButton({ context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("$site/api/google/connect"))) }, Modifier.heightIn(min = 48.dp)) { Text("Collega Google dal sito") }
            }
        }
        error?.let { Notice(it, error = true) }
        Box(Modifier.entra(0)) { SchedaPagare(d, onOpen, onPagamenti) }
        Box(Modifier.entra(1)) { SchedaNuove(nuove, onOpen, onComunicazioni) }
    }
}

@Composable
private fun Riquadro(onClick: () -> Unit, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Palette.Card).clickable(onClick = onClick).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) { content() }
}

@Composable
private fun SchedaPagare(d: Dashboard, onOpen: (Entry) -> Unit, onTutti: () -> Unit) {
    val p = daPagareOra(d.payments)
    val prima = p.voci.firstOrNull()
    val tocco = androidx.compose.ui.platform.LocalHapticFeedback.current
    Riquadro({
        tocco.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.ContextClick)
        if (p.voci.size == 1 && prima != null) onOpen(prima) else onTutti()
    }) {
        if (prima == null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(56.dp).clip(CircleShape).background(Palette.ChipDone), contentAlignment = Alignment.Center) {
                    Text("✓", fontSize = 28.sp, fontWeight = FontWeight.Black, color = Palette.Primary)
                }
                Spacer(Modifier.width(16.dp))
                Text(if (p.senzaImporto > 0) "Importo da controllare" else "Niente da pagare", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Palette.Ink)
            }
        } else {
            val giorni = prima.due?.atZone(TZ)?.toLocalDate()?.let { ChronoUnit.DAYS.between(LocalDate.now(TZ), it) }
            Text("Da pagare", fontSize = 15.sp, color = Palette.Muted)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(euro(p.totale), fontSize = 40.sp, lineHeight = 46.sp, fontWeight = FontWeight.Black, color = Palette.Primary, maxLines = 1)
                    Text(
                        (prima.due?.let { "entro il ${day(it)}" } ?: "scadenza da verificare") + if (p.voci.size > 1) " · ${p.voci.size} voci" else "",
                        fontSize = 15.sp, color = Palette.Ink,
                    )
                }
                if (giorni != null) {
                    val percorso = d.next?.takeIf { it.ref == prima.ref }?.progress?.let { it / 100f } ?: (1f - giorni / 90f)
                    AnelloScadenza(percorso, giorni, if (giorni <= 2) Palette.Terracotta else Palette.Accent, Palette.ChipNeutral, Palette.Ink, Modifier.padding(start = 12.dp))
                }
            }
        }
        if (p.superate > 0) Text(
            if (p.superate == 1) "1 scadenza passata da controllare" else "${p.superate} scadenze passate da controllare",
            fontSize = 14.sp, color = Palette.Terracotta, modifier = Modifier.clickable(onClick = onTutti).heightIn(min = 32.dp).padding(top = 6.dp),
        )
    }
}

@Composable
private fun SchedaNuove(nuove: List<Entry>, onOpen: (Entry) -> Unit, onTutte: () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Palette.Card).padding(vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth().clickable(onClick = onTutte).heightIn(min = 56.dp).padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                when (nuove.size) { 0 -> "Nessuna nuova comunicazione"; 1 -> "1 nuova comunicazione"; else -> "${nuove.size} nuove comunicazioni" },
                Modifier.weight(1f), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Palette.Ink,
            )
            Ico(R.drawable.ic_chevron, Palette.Sage, 20.dp)
        }
        nuove.take(3).forEach { e ->
            RowDivider()
            ListRow(kindOf(e.label), e.title, "${e.label} · ${short(e.date)}", { onOpen(e) })
        }
    }
}

/** Tutto quello che non serve a colpo d'occhio: aggiornamento dei dati, avvisi, versione, uscita. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Profilo(d: Dashboard, site: String, loading: Boolean, onSync: () -> Unit, onLogout: () -> Unit, onChiudi: () -> Unit) {
    val context = LocalContext.current
    var esco by remember { mutableStateOf(false) }
    if (esco) androidx.compose.material3.AlertDialog(
        onDismissRequest = { esco = false },
        title = { Text("Uscire dall’account?") },
        text = { Text("Per rientrare dovrai accedere di nuovo con Google.") },
        confirmButton = { TextButton({ esco = false; onLogout() }) { Text("Esci") } },
        dismissButton = { TextButton({ esco = false }) { Text("Annulla") } },
    )
    ModalBottomSheet(onDismissRequest = onChiudi) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Aggiornato: ${syncLabel(d.syncedAt)}", Modifier.weight(1f), color = Palette.Ink)
                TextButton({ onSync() }, Modifier.heightIn(min = 48.dp), enabled = !loading) { Text(if (loading) "Aggiorno…" else "Aggiorna") }
            }
            AvvisiRiga()
            NovitaSection(site)
            Text("Versione ${Updater.installedName(context)}", color = Palette.Muted, fontSize = 13.sp)
            TextButton({ esco = true }, Modifier.heightIn(min = 48.dp)) { Text("Esci dall’account", color = Palette.Error) }
        }
    }
}
