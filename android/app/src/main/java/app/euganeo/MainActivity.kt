package app.euganeo

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.clickable
import androidx.glance.appwidget.updateAll
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.runtime.mutableIntStateOf
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

internal val TZ = ZoneId.of("Europe/Rome")
private val DAY = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ITALIAN).withZone(TZ)
private val HOUR = DateTimeFormatter.ofPattern("HH:mm", Locale.ITALIAN).withZone(TZ)
private val STAMP = DateTimeFormatter.ofPattern("d MMM, HH:mm", Locale.ITALIAN).withZone(TZ)
private val SHORT = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ITALIAN).withZone(TZ)

fun short(i: Instant?): String = if (i == null) "" else SHORT.format(i)

/** Come sul sito: "oggi, 21:33", "ieri, 18:02", altrimenti giorno e ora. */
fun syncLabel(i: Instant?): String {
    if (i == null) return "mai"
    val d = i.atZone(TZ).toLocalDate()
    val today = java.time.LocalDate.now(TZ)
    return when (d) {
        today -> "oggi, ${HOUR.format(i)}"
        today.minusDays(1) -> "ieri, ${HOUR.format(i)}"
        else -> STAMP.format(i)
    }
}

fun day(i: Instant?, withTime: Boolean = false): String =
    if (i == null) "Data da verificare" else DAY.format(i) + if (withTime) " · ore ${HOUR.format(i)}" else ""

class MainActivity : ComponentActivity() {
    private var pendingCode by mutableStateOf<String?>(null)
    private var pendingSezione by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        pendingCode = codeOf(intent)
        if (savedInstanceState == null) pendingSezione = intent?.getStringExtra("sezione")
        Avvisi.pianifica(this)
        AvvisoAggiornamento.pianifica(this)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        setContent { EuganeoTheme { Surface(Modifier.fillMaxSize()) { Root(pendingCode, pendingSezione, { pendingSezione = null }) { pendingCode = null } } } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        pendingCode = codeOf(intent)
        pendingSezione = intent.getStringExtra("sezione")
    }

    private fun codeOf(intent: Intent?): String? = intent?.data?.takeIf { it.scheme == "app.euganeo.casa" }?.getQueryParameter("code")
}

internal fun toast(context: Context, text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()

@Composable
private fun Root(code: String?, sezione: String?, consumaSezione: () -> Unit, consumeCode: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { Prefs(context) }
    val scope = rememberCoroutineScope()
    var site by remember { mutableStateOf(prefs.site) }
    var session by remember { mutableStateOf(prefs.session) }
    var busy by remember { mutableStateOf(false) }

    // Ritorno dal browser: il sito ha aperto l'app con un codice da scambiare con la sessione.
    LaunchedEffect(code) {
        val s = site
        val verifier = prefs.verifier
        if (code != null && s != null && verifier != null) {
            busy = true
            runCatching { withContext(Dispatchers.IO) { Api(s, null).exchange(code, verifier) } }
                .onSuccess { prefs.session = it; prefs.verifier = null; session = it }
                .onFailure { toast(context, it.message ?: "Accesso non riuscito") }
            busy = false
        }
        if (code != null) consumeCode()
    }

    val s = site
    when {
        s == null -> SetupScreen { prefs.site = it; site = it }
        session == null -> LoginScreen(s, busy, onStart = {
            val verifier = Api.newVerifier()
            prefs.verifier = verifier
            CustomTabsIntent.Builder().build().launchUrl(context, Uri.parse("$s/api/mobile/link?c=${Api.challengeOf(verifier)}"))
        }, onChangeSite = { prefs.site = null; site = null })
        else -> MainScreen(s, session, sezione, consumaSezione, onLogout = {
            File(context.filesDir, COPIA).delete()
            prefs.session = null; session = null
        }, scope = scope)
    }
}

@Composable
private fun SetupScreen(onDone: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    val parsed = Api.normalizeSite(text)
    Benvenuto("Scrivi l’indirizzo del sito della dashboard: serve per accedere e per gli aggiornamenti.") {
        OutlinedTextField(
            text, { text = it }, Modifier.fillMaxWidth(), label = { Text("Indirizzo del sito") },
            placeholder = { Text("il-tuo-progetto.vercel.app") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        )
        Button({ parsed?.let(onDone) }, Modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = parsed != null) { Text("Continua") }
    }
}

@Composable
private fun LoginScreen(site: String, busy: Boolean, onStart: () -> Unit, onChangeSite: () -> Unit) {
    Benvenuto("Pagamenti, assemblee e documenti del condominio, sempre a portata di mano.") {
        Button(onStart, Modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = !busy) { Text(if (busy) "Accesso in corso…" else "Accedi con Google") }
        Text("L’accesso si apre nel browser e torna da solo all’app.", fontSize = 13.sp, color = Palette.Muted)
        TextButton(onChangeSite, Modifier.heightIn(min = 48.dp)) { Text("Cambia sito") }
    }
}

private enum class Tab(val bar: BarItem) {
    Home(BarItem("Panoramica", R.drawable.ic_home, R.drawable.ic_home_filled)),
    Payments(BarItem("Pagamenti", R.drawable.ic_coin)),
    Meetings(BarItem("Assemblee", R.drawable.ic_users)),
    Docs(BarItem("Documenti", R.drawable.ic_file)),
    Comms(BarItem("Avvisi", R.drawable.ic_bell)),
}

internal fun kindOf(label: String) = when (label) {
    "Pagamento" -> Kind.PaymentSend
    "Assemblea", "Evento" -> Kind.Meeting
    "Documento" -> Kind.Document
    "Manutenzione" -> Kind.Maintenance
    else -> Kind.Notice
}

private const val COPIA = "dashboard.json"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainScreen(site: String, session: String?, sezione: String?, consumaSezione: () -> Unit, onLogout: () -> Unit, scope: kotlinx.coroutines.CoroutineScope) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val api = remember(site, session) { Api(site, session) }
    val copia = remember { File(context.filesDir, COPIA) }
    // Si parte dagli ultimi dati ricevuti: l'app si apre piena anche senza rete, poi si aggiorna.
    var data by remember { mutableStateOf(runCatching { parseDashboard(copia.readText()) }.getOrNull()) }
    var trascinato by remember { mutableStateOf(false) }
    // Dopo un'annotazione resta per qualche secondo il tasto per tornare indietro.
    var fatto by remember { mutableStateOf<Fatta?>(null) }
    var festa by remember { mutableIntStateOf(0) }
    LaunchedEffect(fatto) { if (fatto != null) { delay(7000); fatto = null } }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var tab by remember { mutableStateOf(Tab.Home) }
    var detail by remember { mutableStateOf<Entry?>(null) }
    var update by remember { mutableStateOf<Update?>(null) }

    fun load(sync: Boolean = false) {
        scope.launch {
            loading = true
            error = null
            runCatching {
                withContext(Dispatchers.IO) {
                    if (sync) api.sync()
                    api.dashboard(copia)
                }
            }.onSuccess {
                data = it
                Prossima.salva(context, it)
                EuganeoWidget().updateAll(context)
            }.onFailure {
                val motivo = it.message ?: "Impossibile caricare i dati"
                if (it is AuthExpired) onLogout() else error = if (data == null) motivo else "Stai vedendo gli ultimi dati salvati. $motivo"
            }
            loading = false
            trascinato = false
        }
    }

    LaunchedEffect(api) { load() }
    // Scorciatoie dell'icona: si apre direttamente la sezione scelta.
    LaunchedEffect(sezione) {
        Tab.entries.firstOrNull { it.name == sezione }?.let { tab = it; detail = null }
        if (sezione != null) consumaSezione()
    }
    // Controllo a ogni apertura: se Android ha già il permesso di installare, l'aggiornamento parte da solo.
    LaunchedEffect(site) {
        runCatching { withContext(Dispatchers.IO) { Updater.check(site, Updater.installedBuild(context)) } }.onSuccess { update = it }
    }
    update?.let { u ->
        AggiornamentoAutomatico(u.build) { c ->
            val file = File(c.cacheDir, "aggiornamenti/${u.apk}")
            Updater.download(site, u, file)
            Updater.install(c, file)
        }
    }

    // Gesto Indietro predittivo: la pagina segue il dito e si chiude solo se il gesto viene completato.
    var indietro by remember { mutableFloatStateOf(0f) }
    PredictiveBackHandler(detail != null) { gesto ->
        try {
            gesto.collect { indietro = it.progress }
            detail = null
        } finally {
            if (detail != null) indietro = 0f
        }
    }
    LaunchedEffect(detail) { if (detail != null) indietro = 0f }
    val aperte = rememberSaveableStateHolder()

    Box(Modifier.fillMaxSize()) {
    AnimatedContent(
        targetState = detail,
        transitionSpec = {
            val moto = tween<IntOffset>(260, easing = FastOutSlowInEasing)
            if (targetState != null) (slideInHorizontally(moto) { it / 4 } + fadeIn(tween(180))) togetherWith fadeOut(tween(120))
            else (fadeIn(tween(180)) togetherWith (slideOutHorizontally(moto) { it / 4 } + fadeOut(tween(160)))).apply { targetContentZIndex = -1f }
        },
        label = "dettaglio",
    ) { d ->
        if (d != null) {
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    val p = indietro
                    scaleX = 1f - 0.08f * p
                    scaleY = 1f - 0.08f * p
                    translationX = 24.dp.toPx() * p
                    shape = RoundedCornerShape((32 * p).dp)
                    clip = p > 0f
                },
            ) { DetailScreen(d, api, data, onBack = { detail = null }, onOpen = { detail = it }, onChanged = { f ->
                detail = null
                fatto = f
                if (f.festa) festa++
                load()
            }) }
        } else aperte.SaveableStateProvider("elenco") { Column(Modifier.fillMaxSize().background(Palette.Background)) {
        PullToRefreshBox(isRefreshing = trascinato, onRefresh = { trascinato = true; load(true) }, modifier = Modifier.weight(1f)) {
        AnimatedContent(
            targetState = tab,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = {
                val verso = if (targetState.ordinal > initialState.ordinal) 1 else -1
                val moto = tween<IntOffset>(220, easing = FastOutSlowInEasing)
                (slideInHorizontally(moto) { verso * it / 12 } + fadeIn(tween(180))) togetherWith fadeOut(tween(80))
            },
            label = "sezione",
        ) { voce -> Column(Modifier.fillMaxSize()) {
            val dash = data
            when {
                dash == null && loading -> { StatusStrip(); Text("Caricamento…", Modifier.padding(24.dp), color = Palette.Muted) }
                dash == null -> Column {
                    StatusStrip()
                    Column(Modifier.padding(24.dp)) {
                        Text(error ?: "Nessun dato", color = Palette.Ink)
                        TextButton({ load() }, Modifier.heightIn(min = 48.dp)) { Text("Riprova") }
                        TextButton(onLogout, Modifier.heightIn(min = 48.dp)) { Text("Esci") }
                    }
                }
                else -> aperte.SaveableStateProvider(voce.name) { when (voce) {
                    Tab.Home -> HomeTab(dash, site, loading, error, onOpen = { detail = it }, onGo = { tab = it }, onSync = { load(true) }, onLogout = onLogout, onNext = { ref ->
                        (dash.payments + dash.meetings).firstOrNull { it.ref == ref }?.let { detail = it }
                    })
                    Tab.Payments -> Pagamenti(dash) { detail = it }
                    Tab.Meetings -> Assemblee(dash) { detail = it }
                    Tab.Docs -> Documenti(dash.documents) { detail = it }
                    Tab.Comms -> Comunicazioni(dash.communications) { detail = it }
                } }
            }
        } }
        }
        fatto?.let { f ->
            Row(
                Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Palette.Primary).padding(start = 16.dp, end = 4.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(f.testo, Modifier.weight(1f), color = Palette.Card, fontSize = 14.sp)
                TextButton({
                    fatto = null
                    scope.launch {
                        runCatching { withContext(Dispatchers.IO) { f.annulla() } }.onFailure { toast(context, it.message ?: "Non sono riuscito ad annullare") }
                        load()
                    }
                }, Modifier.heightIn(min = 48.dp)) { Text("Annulla", color = Palette.Card, fontWeight = FontWeight.Bold) }
            }
        }
        BottomBar(Tab.entries.map { it.bar }, tab.ordinal) { tab = Tab.entries[it] }
        } }
    }
    Coriandoli(festa, listOf(Palette.Primary, Palette.Accent, Palette.Terracotta))
    }
}

/** Una modifica appena salvata: cosa dire, come annullarla e se è da festeggiare. */
private class Fatta(val testo: String, val festa: Boolean, val annulla: () -> Unit)

@Composable
private fun Notice(text: String, error: Boolean = false, action: (@Composable () -> Unit)? = null) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(if (error) Palette.TerracottaContainer else Palette.ChipDone).padding(16.dp),
    ) {
        Text(text, fontSize = 14.sp, color = if (error) Palette.OnTerracottaContainer else Palette.Primary)
        action?.invoke()
    }
}

@Composable
private fun HomeTab(
    d: Dashboard, site: String, loading: Boolean, error: String?, onOpen: (Entry) -> Unit, onGo: (Tab) -> Unit,
    onSync: () -> Unit, onLogout: () -> Unit, onNext: (String) -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var esco by remember { mutableStateOf(false) }
    if (esco) androidx.compose.material3.AlertDialog(
        onDismissRequest = { esco = false },
        title = { Text("Uscire dall’account?") },
        text = { Text("Per rientrare dovrai accedere di nuovo con Google.") },
        confirmButton = { TextButton({ esco = false; onLogout() }) { Text("Esci") } },
        dismissButton = { TextButton({ esco = false }) { Text("Annulla") } },
    )
    val elenco = androidx.compose.foundation.lazy.rememberLazyListState()
    // Scorrendo oltre la testata, una fascia verde tiene leggibile la barra di stato.
    val coperta by remember { androidx.compose.runtime.derivedStateOf { elenco.firstVisibleItemIndex > 0 || elenco.firstVisibleItemScrollOffset > 120 } }
    Box(Modifier.fillMaxSize()) {
    LazyColumn(Modifier.fillMaxSize().background(Palette.Background), state = elenco) {
        item {
            HomeBand(
                if (loading) "Aggiorno…" else "Ultimo aggiornamento: ${syncLabel(d.syncedAt)}", problem = !d.syncOk, onSync = onSync, onLogout = { esco = true },
            )
        }
        item {
            Column(
                Modifier.fillParentMaxWidth().offset(y = (-28).dp).clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(Palette.Background)
                    .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (d.needsReconnect || !d.syncOk || !d.connected) {
                    Notice(
                        when {
                            !d.connected -> "Gmail e Calendar non sono ancora collegati."
                            d.needsReconnect -> "L’autorizzazione Google è scaduta: ricollega l’account."
                            else -> "Ultima sincronizzazione non riuscita${d.syncError?.let { " ($it)" } ?: ""}."
                        }, error = true,
                    ) {
                        TextButton({ context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("$site/api/google/connect"))) }, Modifier.heightIn(min = 48.dp)) { Text("Collega Google dal sito") }
                    }
                }
                error?.let { Notice(it, error = true) }
                Box(Modifier.entra(0)) { PriorityCard(d, onNext) }
                Row(Modifier.entra(1).fillMaxWidth().height(IntrinsicSize.Min).padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Tile(R.drawable.ic_file, d.documents.size, "Documenti", { onGo(Tab.Docs) }, Modifier.weight(1f).fillMaxHeight())
                    Tile(R.drawable.ic_bell, d.communications.size, "Comunicazioni", { onGo(Tab.Comms) }, Modifier.weight(1f).fillMaxHeight())
                    Tile(R.drawable.ic_users, d.meetings.count { !it.past }, "Assemblee in programma", { onGo(Tab.Meetings) }, Modifier.weight(1f).fillMaxHeight())
                }
                Spacer(Modifier.height(10.dp))
                Box(Modifier.entra(2)) { BlockHead("Ultime comunicazioni", "Tutte →") { onGo(Tab.Comms) } }
                if (d.communications.isEmpty()) Text("Nessuna comunicazione ricevuta.", color = Palette.Muted)
                else Box(Modifier.entra(3)) { RowsCard {
                    d.communications.take(3).forEachIndexed { i, e ->
                        if (i > 0) RowDivider()
                        ListRow(kindOf(e.label), e.title, "${e.label} · ${short(e.date)}", { onOpen(e) })
                    }
                } }
                AvvisiRiga()
                Text("Versione ${Updater.installedName(context)}", color = Palette.Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp))
                NovitaSection(site)
            }
        }
    }
    if (coperta) StatusStrip()
    }
}

@Composable
private fun PriorityCard(d: Dashboard, onNext: (String) -> Unit) {
    val n = d.next
    if (n == null) {
        Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            Text("Prossima azione", fontSize = 13.5.sp, color = Palette.Muted)
            Text("Nessuna azione in sospeso", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Palette.Ink)
            Text("Quando arriva una scadenza o una convocazione la trovi qui.", fontSize = 14.sp, color = Palette.Ink)
        }
        return
    }
    val payment = n.kind == "payment"
    val chip = if (payment) (if (d.payments.firstOrNull { it.ref == n.ref }?.label == "Da verificare") "Da verificare" else "In arrivo") else "In programma"
    val giorni = n.`when`?.let { java.time.temporal.ChronoUnit.DAYS.between(java.time.LocalDate.now(TZ), it.atZone(TZ).toLocalDate()) }
    val tocco = androidx.compose.ui.platform.LocalHapticFeedback.current
    Card(Modifier.clickable { tocco.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.ContextClick); onNext(n.ref) }) {
        Column(Modifier.padding(start = 20.dp, top = 18.dp, bottom = 20.dp, end = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconTile(if (payment) Kind.Payment else Kind.Meeting, 40.dp)
                Text(if (payment) "Prossima scadenza" else "Prossima assemblea", fontSize = 13.5.sp, color = Palette.Muted, modifier = Modifier.weight(1f))
                Chip(chip)
            }
            Text(n.title, fontSize = 20.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold, color = Palette.Ink)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                if (payment && n.amount != null) Text(n.amount, fontSize = 36.sp, fontWeight = FontWeight.Black, color = Palette.Primary, maxLines = 1)
                else Text(n.location ?: "", fontSize = 15.sp, color = Palette.Ink, modifier = Modifier.weight(1f))
                if (giorni != null) AnelloScadenza(
                    (n.progress ?: 0) / 100f, giorni, if (giorni <= 2) Palette.Terracotta else Palette.Accent, Palette.ChipNeutral, Palette.Ink,
                    Modifier.padding(start = 12.dp),
                )
            }
            Text(
                if (payment) (n.`when`?.let { "Scade il ${day(it)}" } ?: "Scadenza da verificare") else day(n.`when`, n.hasTime),
                fontSize = 14.sp, color = Palette.Muted,
            )
        }
    }
}

/** "Nei prossimi tre mesi da pagare € 570,39 (2 voci)", o null se non c'è niente da sommare. */
internal fun riepilogoPagamenti(pagamenti: List<Entry>): String? {
    val (somma, voci, senza) = totaleTreMesi(pagamenti, java.time.LocalDate.now(TZ))
    if (voci == 0 && senza == 0) return null
    val euro = String.format(Locale.ITALY, "%,.2f", somma)
    val base = if (voci == 0) "Nei prossimi tre mesi non c’è niente da pagare." else "Nei prossimi tre mesi da pagare € $euro (${if (voci == 1) "1 voce" else "$voci voci"})."
    return if (senza > 0) "$base ${if (senza == 1) "Una voce senza scadenza non è inclusa." else "$senza voci senza scadenza non sono incluse."}" else base
}

@Composable
private fun DetailScreen(e: Entry, api: Api, dash: Dashboard?, onBack: () -> Unit, onOpen: (Entry) -> Unit, onChanged: (Fatta) -> Unit) {
    val iban = dash?.iban
    val collegate = remember(e, dash) { collegate(e, dash) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    // null: ancora in lettura o non riuscita; resta l'anteprima breve.
    var sezioni by remember(e.ref) { mutableStateOf<List<Sezione>?>(null) }
    var causale by remember(e.ref) { mutableStateOf<String?>(null) }
    LaunchedEffect(e.ref) {
        if (e.ref.startsWith("gmail~")) {
            val t = runCatching { withContext(Dispatchers.IO) { api.testo(e.ref) } }.getOrNull()
            sezioni = t?.sezioni?.takeIf { it.isNotEmpty() }
            causale = t?.causale
        }
    }

    fun open(a: Attachment) {
        scope.launch {
            busy = true
            runCatching { withContext(Dispatchers.IO) { api.attachment(context, e.ref, a) } }.onSuccess { file ->
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
                val view = Intent(Intent.ACTION_VIEW).setDataAndType(uri, a.mime.ifBlank { "*/*" }).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                runCatching { context.startActivity(view) }.onFailure { toast(context, "Nessuna app per aprire ${a.filename}") }
            }.onFailure { toast(context, it.message ?: "Impossibile aprire l’allegato") }
            busy = false
        }
    }

    fun salva(paid: Boolean? = null, due: String? = null, clearDue: Boolean = false) {
        scope.launch {
            busy = true
            runCatching { withContext(Dispatchers.IO) { api.note(e.ref, paid, due, clearDue) } }
                .onSuccess {
                    // Per annullare si rimette quello che c'era: pagato o no, e la data scelta a mano se c'era.
                    val prima = e.due?.takeIf { e.dueManual }?.atZone(TZ)?.toLocalDate()?.toString()
                    val testo = when (paid) { true -> "Segnato come pagato"; false -> "Segnato come non pagato"; null -> "Scadenza aggiornata" }
                    onChanged(Fatta(testo, paid == true) {
                        if (paid != null) api.note(e.ref, paid = e.paid) else api.note(e.ref, due = prima, clearDue = prima == null)
                    })
                }
                .onFailure { toast(context, it.message ?: "Non sono riuscito a salvare") }
            busy = false
        }
    }

    fun scegliData() {
        val base = (e.due ?: java.time.Instant.now()).atZone(TZ).toLocalDate()
        android.app.DatePickerDialog(context, { _, y, m, d -> salva(due = "%04d-%02d-%02d".format(y, m + 1, d)) }, base.year, base.monthValue - 1, base.dayOfMonth).show()
    }

    Column(Modifier.fillMaxSize().background(Palette.Background)) {
        StatusStrip()
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            item {
                Row(Modifier.heightIn(min = 44.dp).clickable(onClick = onBack), verticalAlignment = Alignment.CenterVertically) {
                    Ico(R.drawable.ic_back, Palette.Primary, 20.dp)
                    Text("Indietro", color = Palette.Primary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Top) {
                    IconTile(if (e.amount != null || e.section.isNotEmpty()) Kind.Payment else kindOf(e.label), 44.dp)
                    Text(e.title, fontSize = 26.sp, lineHeight = 30.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Medium, color = Palette.Primary, modifier = Modifier.weight(1f))
                }
            }
            item { Scheda(e, dash) }
            val lette = sezioni
            if (lette == null) {
                e.summary?.let { s -> item { Card { Text(s, Modifier.padding(16.dp), color = Palette.Muted, fontSize = 15.sp, lineHeight = 22.sp) } } }
            } else lette.forEach { sez ->
                item { Text(sez.titolo, color = Palette.Primary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold) }
                items(sez.paragrafi) { p -> Card { Text(p, Modifier.padding(16.dp), color = Palette.Ink, fontSize = 15.sp, lineHeight = 22.sp) } }
            }
            if (e.amount != null && iban != null) item {
                OutlinedButton({
                    (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("IBAN", iban))
                    toast(context, "IBAN copiato")
                }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Copia l’IBAN del condominio") }
            }
            if (e.amount != null) causale?.let { c ->
                item {
                    OutlinedButton({
                        (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Causale", c))
                        toast(context, "Causale copiata")
                    }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Copia la causale") }
                }
            }
            if (e.section.isNotEmpty()) item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button({ salva(paid = !e.paid) }, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = !busy) { Text(if (e.paid) "Non è pagato" else "Segna come pagato") }
                    OutlinedButton({ scegliData() }, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = !busy) { Text(if (e.due == null) "Imposta la scadenza" else "Cambia la scadenza") }
                    if (e.dueManual) TextButton({ salva(clearDue = true) }, Modifier.heightIn(min = 48.dp), enabled = !busy) { Text("Usa la data letta dall’email") }
                }
            }
            if (e.due != null && (e.section.isNotEmpty() || e.whenKnown) && e.label != "Pagamento confermato" && !e.paid) item {
                OutlinedButton({ aggiungiAlCalendario(context, e) }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Aggiungi al calendario") }
            }
            if (e.attachments.isNotEmpty()) {
                item { Text("Allegati", color = Palette.Primary, fontSize = 20.sp, fontWeight = FontWeight.Bold) }
                items(e.attachments) { a -> Allegato(a, busy) { open(a) } }
            }
            if (collegate.isNotEmpty()) {
                item { Text("Collegati", color = Palette.Primary, fontSize = 20.sp, fontWeight = FontWeight.Bold) }
                item { RowsCard { collegate.forEachIndexed { i, c ->
                    if (i > 0) RowDivider()
                    ListRow(kindOf(c.label), c.title, short(c.date), { onOpen(c) })
                } } }
            }
            e.sourceUrl?.let { url ->
                item {
                    TextButton({ runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } }, Modifier.heightIn(min = 48.dp)) { Text("Apri l’originale") }
                }
            }
        }
    }
}

private fun aggiungiAlCalendario(context: Context, e: Entry) {
    val inizio = e.due ?: return
    val intent = Intent(Intent.ACTION_INSERT).setData(android.provider.CalendarContract.Events.CONTENT_URI)
        .putExtra(android.provider.CalendarContract.Events.TITLE, e.title)
        .putExtra(android.provider.CalendarContract.EXTRA_EVENT_BEGIN_TIME, if (e.hasTime) inizio.toEpochMilli() else inizio.atZone(TZ).toLocalDate().atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli())
        .putExtra(android.provider.CalendarContract.EXTRA_EVENT_ALL_DAY, !e.hasTime)
    e.location?.let { intent.putExtra(android.provider.CalendarContract.Events.EVENT_LOCATION, it) }
    runCatching { context.startActivity(intent) }.onFailure { toast(context, "Nessuna app calendario trovata") }
}

@Composable
private fun AvvisiRiga() {
    val context = androidx.compose.ui.platform.LocalContext.current
    var on by remember { mutableStateOf(Avvisi.abilitati(context)) }
    var ok by remember { mutableStateOf(Avvisi.permesso(context)) }
    val chiedi = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { ok = it }
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Avvisi di novità e scadenze", Modifier.weight(1f), color = Palette.Ink)
        androidx.compose.material3.Switch(checked = on, onCheckedChange = {
            on = it; Avvisi.abilita(context, it)
            if (it && !ok && android.os.Build.VERSION.SDK_INT >= 33) chiedi.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        })
    }
    if (on && !ok) Text("Android non ha ancora consentito le notifiche.", color = Palette.Error, fontSize = 13.sp)
}
