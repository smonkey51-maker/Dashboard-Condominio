package app.euganeo

import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.EnterTransition
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.browser.customtabs.CustomTabsIntent
import androidx.glance.appwidget.updateAll
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.MutableState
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
        Sottofondo.pianifica(this)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        setContent { EuganeoTheme { Surface(Modifier.fillMaxSize()) { Root(pendingCode, pendingSezione, { pendingSezione = null }) { pendingCode = null } } } }
    }

    override fun onResume() {
        super.onResume()
        Sottofondo.chiedi(this)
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
    Home(BarItem("Home", R.drawable.ic_home, R.drawable.ic_home_filled)),
    Payments(BarItem("Pagamenti", R.drawable.ic_coin)),
    Meetings(BarItem("Assemblee", R.drawable.ic_users)),
    Docs(BarItem("Documenti", R.drawable.ic_file)),
    Comms(BarItem("Avvisi", R.drawable.ic_bell)),
}

/** Le tre voci della barra; Avvisi, Assemblee e Documenti stanno insieme in Bacheca. */
private val VOCI_BARRA = listOf(Tab.Home.bar, Tab.Payments.bar, BarItem("Bacheca", R.drawable.ic_bell))
private val BACHECA = listOf(Tab.Comms, Tab.Meetings, Tab.Docs)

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
    // Se Android chiude l'app in secondo piano, si riparte da dove si era.
    var tab by rememberSaveable { mutableStateOf(Tab.Home) }
    // La terza voce della barra riapre la parte della Bacheca vista per ultima.
    var ultimaBacheca by rememberSaveable { mutableStateOf(Tab.Comms) }
    if (tab in BACHECA) ultimaBacheca = tab
    val capiBacheca = allungo(BACHECA.indexOf(ultimaBacheca))
    var detail by rememberSaveable(
        saver = Saver<MutableState<Entry?>, String>(
            save = { it.value?.ref },
            restore = { ref -> mutableStateOf(data?.run { payments + meetings + documents + communications }?.firstOrNull { it.ref == ref }) },
        ),
    ) { mutableStateOf<Entry?>(null) }
    // Una comunicazione aperta nell'app non è più nuova, anche se l'email risulta ancora da leggere.
    val prefs = remember { Prefs(context) }
    var lette by remember { mutableStateOf(prefs.lette) }
    LaunchedEffect(detail) { detail?.let { if (it.ref !in lette) { lette = lette + it.ref; prefs.lette = lette } } }
    fun comunicazioni(d: Dashboard) = d.communications.map { if (it.ref in lette) it.copy(unread = false) else it }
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
    // Dalle altre sezioni Indietro porta alla Home, come in Atelier; dalla Home si esce.
    PredictiveBackHandler(detail == null && tab != Tab.Home) { gesto ->
        gesto.collect { }
        tab = Tab.Home
    }
    val aperte = rememberSaveableStateHolder()
    val sottoBarra = AltezzaBarra + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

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
        } else aperte.SaveableStateProvider("elenco") { Box(Modifier.fillMaxSize().background(Palette.Background)) {
        PullToRefreshBox(isRefreshing = trascinato, onRefresh = { trascinato = true; load(true) }, modifier = Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = tab,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = {
                // Dentro la Bacheca si muove solo la voce scelta: i tasti restano fermi.
                if (targetState in BACHECA && initialState in BACHECA) EnterTransition.None togetherWith ExitTransition.None else {
                val verso = if (targetState.ordinal > initialState.ordinal) 1 else -1
                val moto = tween<IntOffset>(220, easing = FastOutSlowInEasing)
                (slideInHorizontally(moto) { verso * it / 12 } + fadeIn(tween(180))) togetherWith fadeOut(tween(80))
                }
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
                else -> aperte.SaveableStateProvider(voce.name) { CompositionLocalProvider(
                    LocalScelta provides if (voce in BACHECA) {
                        { SceltaBacheca(BACHECA.map { it.bar.label }, BACHECA.indexOf(voce), capiBacheca) { tab = BACHECA[it] } }
                    } else null,
                    LocalSottoBarra provides sottoBarra,
                ) { when (voce) {
                    Tab.Home -> Panoramica(
                        dash, comunicazioni(dash).filter { it.unread }, site, loading, error, onOpen = { detail = it },
                        onPagamenti = { tab = Tab.Payments }, onComunicazioni = { tab = Tab.Comms },
                        onSync = { load(true) }, onLogout = onLogout,
                    )
                    Tab.Payments -> Pagamenti(dash) { detail = it }
                    Tab.Meetings -> Assemblee(dash) { detail = it }
                    Tab.Docs -> Documenti(dash.documents) { detail = it }
                    Tab.Comms -> Comunicazioni(comunicazioni(dash)) { detail = it }
                } } }
            }
        } }
        }
        Column(Modifier.align(Alignment.BottomCenter)) {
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
        BottomBar(VOCI_BARRA, minOf(tab.ordinal, 2)) { tab = if (it < 2) Tab.entries[it] else ultimaBacheca }
        }
        } }
    }
    Coriandoli(festa, listOf(Palette.Primary, Palette.Accent, Palette.Terracotta))
    }
}

/** Una modifica appena salvata: cosa dire, come annullarla e se è da festeggiare. */
private class Fatta(val testo: String, val festa: Boolean, val annulla: () -> Unit)

@Composable
internal fun Notice(text: String, error: Boolean = false, action: (@Composable () -> Unit)? = null) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(if (error) Palette.TerracottaContainer else Palette.ChipDone).padding(16.dp),
    ) {
        Text(text, fontSize = 14.sp, color = if (error) Palette.OnTerracottaContainer else Palette.Primary)
        action?.invoke()
    }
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
        LazyColumn(Modifier.weight(1f).sfumaCima(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    TastoIndietro(onBack)
                    Text(e.title, fontSize = 22.sp, lineHeight = 27.sp, fontWeight = FontWeight.Bold, color = Palette.Primary, modifier = Modifier.weight(1f))
                }
            }
            val lette = sezioni
            // Prima il messaggio, che è quello che si vuole leggere, poi i dati della scheda.
            if (lette == null) e.summary?.let { s -> item { Card { Text(s, Modifier.padding(20.dp), color = Palette.Ink, fontSize = 16.sp, lineHeight = 24.sp) } } }
            else items(lette) { sez ->
                Card {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(sez.titolo, color = Palette.Primary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        sez.paragrafi.forEach { p -> Text(p, color = Palette.Ink, fontSize = 16.sp, lineHeight = 24.sp) }
                    }
                }
            }
            fun copia(cosa: String, testo: String) {
                (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText(cosa, testo))
                toast(context, if (cosa == "IBAN") "IBAN copiato" else "Causale copiata")
            }
            val azioni = buildList<Pair<String, () -> Unit>> {
                if (e.amount != null) {
                    iban?.let { add("Copia l’IBAN" to { copia("IBAN", it) }) }
                    causale?.let { add("Copia la causale" to { copia("Causale", it) }) }
                }
                if (e.section.isNotEmpty()) add((if (e.due == null) "Imposta la scadenza" else "Cambia la scadenza") to { scegliData() })
                if (e.dueManual) add("Usa la data dell’email" to { salva(clearDue = true) })
                if (e.due != null && (e.section.isNotEmpty() || e.whenKnown) && e.label != "Pagamento confermato" && !e.paid) add("Aggiungi al calendario" to { aggiungiAlCalendario(context, e) })
                e.sourceUrl?.let { url -> add("Apri l’originale" to { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } ; Unit }) }
            }
            // Prima quello che si può fare, poi i dati.
            if (azioni.isNotEmpty()) item { Azioni(azioni, !busy) }
            if (e.attachments.isNotEmpty()) {
                item { Text("Allegati", color = Palette.Primary, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
                item { Gruppetto(e.attachments.size) { i -> val a = e.attachments[i]; Allegato(a, busy) { open(a) } } }
            }
            item { Scheda(e, dash) }
            if (collegate.isNotEmpty()) {
                item { Text("Collegati", color = Palette.Primary, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
                item { Gruppetto(collegate.size) { i -> val c = collegate[i]; ListRow(kindOf(c.label), c.title, short(c.date), { onOpen(c) }) } }
            }
        }
        // L'azione principale resta sempre a portata di dito.
        if (e.section.isNotEmpty()) Button(
            { salva(paid = !e.paid) }, Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp).heightIn(min = 56.dp), enabled = !busy,
        ) { Text(if (e.paid) "Non è pagato" else "Segna come pagato", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
        else Spacer(Modifier.navigationBarsPadding())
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
internal fun AvvisiRiga() {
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
