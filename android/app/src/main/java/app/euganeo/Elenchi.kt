package app.euganeo

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.CompositionLocalProvider
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.size
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Le quattro schede, con le stesse sezioni e gli stessi filtri delle pagine del sito.

/** Il selettore che prende il posto del titolo nelle sezioni raggruppate. */
val LocalScelta = staticCompositionLocalOf<(@Composable () -> Unit)?> { null }

/** Una pillola sola: la voce scelta scorre da una casella all'altra. I `capi` stanno fuori, perché ogni sezione ridisegna i suoi tasti. */
@Composable
fun SceltaBacheca(voci: List<String>, scelta: Int, capi: Pair<() -> Float, () -> Float>, onScegli: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(CircleShape).background(Palette.Card).padding(4.dp)
            .scorrevole(capi, voci.size, 0.dp, Palette.Primary).selectableGroup(),
    ) {
        voci.forEachIndexed { i, voce ->
            val qui = i == scelta
            val tinta by animateColorAsState(if (qui) Palette.Card else Palette.Ink, label = "tinta")
            Box(
                Modifier.weight(1f).height(48.dp).clip(CircleShape)
                    .selectable(qui, role = Role.Tab) { onScegli(i) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    voce, Modifier.padding(horizontal = 8.dp), fontWeight = FontWeight.Bold, color = tinta, maxLines = 1, softWrap = false,
                    autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = 12.sp, stepSize = 0.5.sp),
                )
            }
        }
    }
}

/**
 * Una sezione in una schermata sola: titolo, comandi e le voci che ci stanno. Le altre si aprono con
 * "Vedi tutto", in una pagina che scorre.
 */
@Composable
private fun Pagina(titolo: String, sottotitolo: String?, pezzi: List<Pezzo>, testa: @Composable () -> Unit = {}) {
    var tutto by rememberSaveable { mutableStateOf(false) }
    BackHandler(tutto) { tutto = false }
    val scelta = LocalScelta.current
    val intestazione: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(if (scelta != null) 12.dp else 4.dp)) {
            // In Bacheca i tasti fanno da titolo.
            if (scelta != null) scelta() else Text(titolo, fontSize = 36.sp, lineHeight = 40.sp, fontWeight = FontWeight.ExtraBold, color = Palette.Primary, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            if (sottotitolo != null) Text(sottotitolo, fontSize = 14.sp, lineHeight = 20.sp, color = Palette.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    Column(Modifier.fillMaxSize()) {
        StatusStrip()
        if (tutto) LazyColumn(Modifier.fillMaxSize().sfumaCima(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 24.dp + LocalSottoBarra.current), verticalArrangement = Arrangement.Top) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    TastoIndietro { tutto = false }
                    Box(Modifier.weight(1f)) { intestazione() }
                }
            }
            item { Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { testa() } }
            items(pezzi.size) { Column(Modifier.padding(top = if (it > 0) pezzi[it].stacco else if (pezzi[0].titolo) 12.dp else 0.dp)) { pezzi[it].contenuto() } }
        } else UnaSchermata {
            Column(Modifier.fillMaxSize().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                intestazione()
                testa()
                // Il primo titolo sta staccato dai comandi quanto gli altri dalle righe.
                QuantoBasta(pezzi, Modifier.weight(1f).fillMaxWidth().padding(top = if (pezzi.firstOrNull()?.titolo == true) 12.dp else 0.dp)) { VediTutto("Vedi tutto") { tutto = true } }
            }
        }
    }
}

/** Le righe che scorrono in alto svaniscono, invece di restare tagliate a metà. */
internal fun Modifier.sfumaCima(): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val alto = 24.dp.toPx()
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black), endY = alto), size = size.copy(height = alto), blendMode = BlendMode.DstIn)
    }

/** Titolo ed eventuale nota di un gruppo, poi una riga per voce; senza voci mostra `vuoto`, se c'è. */
private fun sezione(titolo: String?, voci: List<Entry>, vuoto: String? = null, nota: String? = null, riga: @Composable (Entry) -> Unit): List<Pezzo> {
    if (voci.isEmpty() && vuoto == null) return emptyList()
    val testa = if (titolo == null && nota == null) emptyList() else listOf(Pezzo(titolo = true, stacco = 24.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (titolo != null) Text(titolo, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Palette.Primary)
            if (nota != null) Text(nota, fontSize = 13.sp, lineHeight = 18.sp, color = Palette.Muted)
        }
    })
    val righe = if (voci.isEmpty()) listOf(Pezzo { Text(vuoto!!, color = Palette.Muted) }) else voci.mapIndexed { i, e ->
        Pezzo(stacco = if (i == 0) 8.dp else 2.dp) { CompositionLocalProvider(LocalGruppo provides Gruppo(i == 0, i == voci.lastIndex)) { riga(e) } }
    }
    return testa + righe
}

private fun plurale(n: Int, uno: String, tanti: String) = if (n == 1) "1 $uno" else "$n $tanti"

/** Tipo e data; il tipo si tace quando ripete il nome della sezione. */
internal fun nota(e: Entry) = listOfNotNull(e.label.takeIf { it.isNotBlank() && it != "Comunicazione" && it != "Documento" }, short(e.date)).joinToString(" · ")

private fun Entry.contiene(testo: String): Boolean {
    val t = testo.trim()
    return t.isEmpty() || listOfNotNull(title, subject, summary).any { it.contains(t, ignoreCase = true) }
}

/** La riga dei filtri esce dal margine della pagina, così le pillole scorrono fino al bordo dello schermo. */
private fun Modifier.finoAiBordi(): Modifier = layout { misurabile, vincoli ->
    val margine = 20.dp.roundToPx()
    val p = misurabile.measure(vincoli.copy(minWidth = vincoli.maxWidth + margine * 2, maxWidth = vincoli.maxWidth + margine * 2))
    layout(vincoli.maxWidth, p.height) { p.place(-margine, 0) }
}

/** Ai lati i filtri sfumano invece di tagliarsi di netto. */
private fun Modifier.sfumaLati(): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val l = 16.dp.toPx() / size.width
        drawRect(Brush.horizontalGradient(0f to Color.Transparent, l to Color.Black, 1f - l to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
    }

@Composable
private fun Cerca(testo: String, suggerimento: String, onCambia: (String) -> Unit) {
    OutlinedTextField(
        testo, onCambia, Modifier.fillMaxWidth(), singleLine = true, shape = CircleShape,
        placeholder = { Text(suggerimento, color = Palette.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Ico(R.drawable.ic_search, Palette.Primary, 20.dp) },
        trailingIcon = if (testo.isEmpty()) null else {
            { IconButton({ onCambia("") }) { Icon(painterResource(R.drawable.ic_close), "Cancella la ricerca", Modifier.size(18.dp), tint = Palette.Muted) } }
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = Palette.Card, unfocusedContainerColor = Palette.Card,
            focusedBorderColor = Palette.Primary, unfocusedBorderColor = Color.Transparent,
        ),
    )
}

private fun nascondi(iban: String): String {
    val tutto = iban.replace(" ", "")
    return if (tutto.length < 9) tutto else "${tutto.take(4)} •••• •••• ${tutto.takeLast(4)}"
}

/** Come sul sito: l'IBAN per intero si vede solo se lo si chiede. */
@Composable
private fun Bonifico(iban: String) {
    val context = LocalContext.current
    var mostrato by remember { mutableStateOf(false) }
    // Con l'IBAN in chiaro lo schermo non finisce in screenshot né nell'elenco delle app recenti.
    if (mostrato) androidx.compose.runtime.DisposableEffect(Unit) {
        val finestra = (context as? android.app.Activity)?.window
        finestra?.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { finestra?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE) }
    }
    Card {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("IBAN per il bonifico", Modifier.weight(1f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Palette.Muted)
                TastoTesto(if (mostrato) "Nascondi" else "Mostra") { mostrato = !mostrato }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (mostrato) iban.replace(" ", "").chunked(4).joinToString(" ") else nascondi(iban),
                    Modifier.weight(1f), style = Tabellari, lineHeight = 21.sp, fontWeight = FontWeight.Bold, color = Palette.Ink,
                    maxLines = 1, softWrap = false, autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = 16.sp, stepSize = 0.5.sp),
                )
                FilledTonalButton({
                    (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("IBAN", iban.replace(" ", "")))
                    toast(context, "IBAN completo copiato")
                }, Modifier.heightIn(min = 48.dp), shape = CircleShape) { Text("Copia", fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}

/** Una rata: titolo, scadenza e stato a sinistra, importo a destra. */
@Composable
private fun Rata(e: Entry, onClick: () -> Unit) {
    val pagata = e.paid || e.label == "Pagamento confermato"
    val (stato, fondo, tinta) = when {
        // Lo stato si tace quando ripete il titolo del gruppo.
        e.section == "arrivo" && daPagare(e) || e.section == "storico" && pagata || e.section == "superata" && e.label == "Scadenza superata" ->
            Triple("", Color.Transparent, Palette.Ink)
        pagata -> Triple("Pagato", Color(0xFFE6F4EA), Color(0xFF1E7E34))
        else -> Triple(e.label, Palette.ChipNeutral, Palette.Ink)
    }
    Row(
        Modifier.fillMaxWidth().premibile(onClick).clip(LocalGruppo.current.forma).background(Palette.Card).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(e.title, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold, color = Palette.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (stato.isNotBlank()) Text(
                    stato, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = tinta, maxLines = 1,
                    modifier = Modifier.clip(CircleShape).background(fondo).padding(horizontal = 10.dp, vertical = 3.dp),
                )
                e.due?.let { Text(short(it), fontSize = 13.sp, color = Palette.Muted, maxLines = 1) }
            }
        }
        e.amount?.let { Text(it, style = Tabellari, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Palette.Ink, maxLines = 1) }
    }
}

@Composable
fun Pagamenti(d: Dashboard, onOpen: (Entry) -> Unit) {
    var solo by rememberSaveable { mutableStateOf(false) }
    val tutti = d.payments
    val sottotitolo = if (tutti.isEmpty()) "Nessuna scadenza rilevata" else listOf(
        tutti.count { it.section == "arrivo" } to "in arrivo", tutti.count { it.section == "superata" } to "con data passata",
        tutti.count { it.section == "storico" } to "nello storico",
    ).filter { it.first > 0 }.joinToString(" · ") { "${it.first} ${it.second}" }
    // Il filtro serve solo se c'è anche altro da nascondere.
    val filtrabile = tutti.any(::daPagare) && !tutti.all(::daPagare)
    val visibili = if (solo && filtrabile) tutti.filter(::daPagare) else tutti
    val riga: @Composable (Entry) -> Unit = { e -> Rata(e) { onOpen(e) } }
    val pezzi = sezione("In arrivo", visibili.filter { it.section == "arrivo" }, if (tutti.isEmpty()) null else "Nessuna scadenza in arrivo.", riga = riga) +
        sezione("Scadenza superata", visibili.filter { it.section == "superata" }, nota = "Se hai già pagato, apri la voce e tocca «Segna come pagato».", riga = riga) +
        sezione("Storico", visibili.filter { it.section == "storico" }, riga = riga)
    Pagina("Pagamenti", sottotitolo, pezzi) {
        if (d.iban.isNotBlank()) Bonifico(d.iban)
        if (filtrabile) FilterChip(
            solo, { solo = !solo }, { Text("Solo da pagare") },
            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Palette.Primary, selectedLabelColor = Palette.Card),
        )
    }
}

@Composable
fun Assemblee(d: Dashboard, onOpen: (Entry) -> Unit) {
    val prossime = d.meetings.filter { !it.past }
    val storico = d.meetings.filter { it.past }.reversed()
    val verbali = d.documents.filter { it.subject.orEmpty().contains("verbale", true) || it.title.contains("verbale", true) }
    val quando = { e: Entry -> if (e.whenKnown) day(e.due, e.hasTime) else "Ricevuto il ${short(e.date)}" }
    val riga: @Composable (Entry) -> Unit = { e ->
        ListRow(Kind.Meeting, e.title, listOfNotNull(quando(e), e.location).joinToString(" · "), { onOpen(e) }, muted = e.past, chip = if (e.whenKnown) null else "Data da controllare")
    }
    val sottotitolo = (if (prossime.isEmpty()) "Nessuna assemblea in programma" else "${prossime.size} in programma") +
        if (storico.isEmpty()) "" else " · ${storico.size} nello storico"
    val inEvidenza = prossime.take(1).map { e ->
        Pezzo {
            Card(Modifier.rimbalzo().clickable { onOpen(e) }) {
                Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    IconTile(Kind.Meeting, 44.dp)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Prossima assemblea", fontSize = 13.5.sp, color = Palette.Muted)
                        Text(quando(e), fontSize = 20.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold, color = Palette.Ink)
                        Text(listOfNotNull(e.title, e.location).joinToString(" · "), fontSize = 14.sp, lineHeight = 20.sp, color = Palette.Muted)
                        if (!e.whenKnown) Chip("Data da controllare")
                    }
                }
            }
        }
    }
    val pezzi = inEvidenza + sezione("In programma", prossime.drop(1), riga = riga) +
        sezione("Storico", storico, "Nessuna assemblea passata rilevata.", riga = riga) +
        sezione("Verbali", verbali) { e -> ListRow(Kind.Document, e.title, nota(e), { onOpen(e) }) }
    Pagina("Assemblee", sottotitolo, pezzi)
}

/** Un filtro a pillola: bianco senza bordo, verde pieno quando è scelto. */
@Composable
private fun Pillolina(scelto: Boolean, testo: String, onClick: () -> Unit) {
    FilterChip(
        scelto, onClick, { Text(testo, fontWeight = if (scelto) FontWeight.SemiBold else FontWeight.Normal) },
        shape = if (scelto) CircleShape else RoundedCornerShape(12.dp), border = null,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = Palette.Card, labelColor = Palette.Ink, selectedContainerColor = Palette.Primary, selectedLabelColor = Palette.Card,
        ),
    )
}

/** Un filtro a tendina: il chip mostra la scelta, `null` è "tutti". */
@Composable
private fun Tendina(tutti: String, scelta: String?, voci: List<String>, onScegli: (String?) -> Unit) {
    var aperta by remember { mutableStateOf(false) }
    Column {
        Pillolina(scelta != null, (scelta ?: tutti) + "  ▾") { aperta = true }
        DropdownMenu(aperta, { aperta = false }) {
            DropdownMenuItem({ Text(tutti) }, { onScegli(null); aperta = false })
            voci.forEach { v -> DropdownMenuItem({ Text(v) }, { onScegli(v); aperta = false }) }
        }
    }
}

@Composable
fun Documenti(tutti: List<Entry>, onOpen: (Entry) -> Unit) {
    var testo by rememberSaveable { mutableStateOf("") }
    var anno by rememberSaveable { mutableStateOf<String?>(null) }
    var tipo by rememberSaveable { mutableStateOf<String?>(null) }
    var ordine by rememberSaveable { mutableStateOf<String?>(null) }
    val filtrati = tutti.filter { it.contiene(testo) && (anno == null || it.year.toString() == anno) && (tipo == null || it.label == tipo) }
    val visibili = when (ordine) {
        "Meno recenti" -> filtrati.reversed()
        "Titolo A–Z" -> filtrati.sortedBy { it.title.lowercase() }
        else -> filtrati
    }
    val filtrando = testo.isNotBlank() || anno != null || tipo != null
    val pezzi = sezione(null, visibili, if (tutti.isEmpty()) "Ancora nessun documento. Arrivano da soli con l’aggiornamento." else "Nessun documento corrisponde alla ricerca.") { e ->
        val n = e.attachments.size
        ListRow(Kind.Document, e.title, nota(e), { onOpen(e) }, side = if (n > 0) "$n allegat${if (n == 1) "o" else "i"}" else null)
    }
    Pagina("Documenti", if (visibili.isEmpty()) null else plurale(visibili.size, "documento", "documenti") + if (filtrando) " con questi filtri" else "", pezzi) {
        Cerca(testo, "Cerca per titolo o contenuto") { testo = it }
        LazyRow(Modifier.finoAiBordi().sfumaLati(), horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 20.dp)) {
            item { Tendina("Tutti gli anni", anno, tutti.map { it.year }.filter { it > 0 }.distinct().sortedDescending().map { it.toString() }) { anno = it } }
            item { Tendina("Tutte le tipologie", tipo, tutti.map { it.label }.distinct().sorted()) { tipo = it } }
            item { Tendina("Più recenti", ordine, listOf("Meno recenti", "Titolo A–Z")) { ordine = it } }
            if (filtrando) item { TextButton({ testo = ""; anno = null; tipo = null }) { Text("Azzera filtri") } }
        }
    }
}

private val GRUPPI = listOf(
    "Pagamenti" to setOf("payment"), "Assemblee" to setOf("assembly"), "Manutenzione" to setOf("maintenance"), "Generale" to setOf("update", "document"),
)

@Composable
fun Comunicazioni(tutte: List<Entry>, onOpen: (Entry) -> Unit) {
    var testo by rememberSaveable { mutableStateOf("") }
    var gruppo by rememberSaveable { mutableStateOf<String?>(null) }
    val kinds = GRUPPI.firstOrNull { it.first == gruppo }?.second
    val visibili = tutte.filter { it.contiene(testo) && (kinds == null || it.kind in kinds) }
    val pezzi = sezione(null, visibili, if (tutte.isEmpty()) "Ancora nessuna comunicazione. Arrivano da sole con l’aggiornamento." else "Nessuna comunicazione corrisponde alla ricerca.") { e ->
        ListRow(kindOf(e.label), e.title, nota(e), { onOpen(e) }, unread = e.unread)
    }
    Pagina("Comunicazioni", if (visibili.isEmpty()) null else plurale(visibili.size, "comunicazione", "comunicazioni"), pezzi) {
        Cerca(testo, "Cerca nelle comunicazioni") { testo = it }
        LazyRow(Modifier.finoAiBordi().sfumaLati(), horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 20.dp)) {
            item { Pillolina(gruppo == null, "Tutte") { gruppo = null } }
            items(GRUPPI.map { it.first }) { g -> Pillolina(gruppo == g, g) { gruppo = g } }
        }
    }
}
