package app.euganeo

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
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
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val TZ = ZoneId.of("Europe/Rome")
private val DAY = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ITALIAN).withZone(TZ)
private val HOUR = DateTimeFormatter.ofPattern("HH:mm", Locale.ITALIAN).withZone(TZ)
private val STAMP = DateTimeFormatter.ofPattern("d MMM, HH:mm", Locale.ITALIAN).withZone(TZ)

fun day(i: Instant?, withTime: Boolean = false): String =
    if (i == null) "Data da verificare" else DAY.format(i) + if (withTime) " · ore ${HOUR.format(i)}" else ""

class MainActivity : ComponentActivity() {
    private var pendingCode by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingCode = codeOf(intent)
        setContent { EuganeoTheme { Surface(Modifier.fillMaxSize().safeDrawingPadding()) { Root(pendingCode) { pendingCode = null } } } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        pendingCode = codeOf(intent)
    }

    private fun codeOf(intent: Intent?): String? = intent?.data?.takeIf { it.scheme == "app.euganeo.casa" }?.getQueryParameter("code")
}

private const val DEFAULT_SITE = "https://dashboard-condominio.vercel.app"

private class Prefs(context: Context) {
    private val p = context.getSharedPreferences("euganeo", Context.MODE_PRIVATE)
    private val secret = Secret(context, "sessione")
    /** Parte dall'indirizzo della dashboard; "Cambia sito" permette di indicarne un altro. */
    var site: String?
        get() = if (p.contains("site")) p.getString("site", null) else DEFAULT_SITE
        set(v) = p.edit().putString("site", v).apply()
    var verifier: String?
        get() = p.getString("verifier", null)
        set(v) = p.edit().putString("verifier", v).apply()
    var session: String?
        get() = secret.get()
        set(v) = secret.set(v)
}

private fun toast(context: Context, text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()

@Composable
private fun Root(code: String?, consumeCode: () -> Unit) {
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
        else -> MainScreen(s, session, onLogout = { prefs.session = null; session = null }, scope = scope)
    }
}

@Composable
private fun SetupScreen(onDone: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    val parsed = Api.normalizeSite(text)
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
        Text("Euganeo Casa", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.padding(8.dp))
        Text("Scrivi l’indirizzo del sito della dashboard. Lo stesso indirizzo serve per accedere e per gli aggiornamenti.")
        Spacer(Modifier.padding(8.dp))
        OutlinedTextField(
            text, { text = it }, Modifier.fillMaxWidth(), label = { Text("Indirizzo del sito") },
            placeholder = { Text("il-tuo-progetto.vercel.app") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        )
        Spacer(Modifier.padding(8.dp))
        Button({ parsed?.let(onDone) }, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = parsed != null) { Text("Continua") }
    }
}

@Composable
private fun LoginScreen(site: String, busy: Boolean, onStart: () -> Unit, onChangeSite: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
        Text("Euganeo Casa", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.padding(8.dp))
        Text("Pagamenti, assemblee e documenti del condominio. L’accesso si fa con il tuo account Google, nel browser.")
        Spacer(Modifier.padding(8.dp))
        Button(onStart, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = !busy) { Text(if (busy) "Accesso in corso…" else "Accedi con Google") }
        TextButton(onChangeSite, Modifier.heightIn(min = 48.dp)) { Text("Cambia sito ($site)") }
    }
}

private enum class Tab(val label: String) { Home("Home"), Payments("Pagamenti"), Meetings("Assemblee"), Comms("Messaggi"), Docs("Documenti") }

@Composable
private fun MainScreen(site: String, session: String?, onLogout: () -> Unit, scope: kotlinx.coroutines.CoroutineScope) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val api = remember(site, session) { Api(site, session) }
    var data by remember { mutableStateOf<Dashboard?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var tab by remember { mutableStateOf(Tab.Home) }
    var detail by remember { mutableStateOf<Entry?>(null) }
    var update by remember { mutableStateOf<Update?>(null) }
    var updating by remember { mutableStateOf(false) }

    fun load(sync: Boolean = false) {
        scope.launch {
            loading = true
            error = null
            runCatching {
                withContext(Dispatchers.IO) {
                    if (sync) api.sync()
                    api.dashboard()
                }
            }.onSuccess { data = it }.onFailure {
                if (it is AuthExpired) onLogout() else error = it.message ?: "Impossibile caricare i dati"
            }
            loading = false
        }
    }

    fun install(u: Update) {
        scope.launch {
            updating = true
            runCatching {
                withContext(Dispatchers.IO) {
                    val file = File(context.cacheDir, "aggiornamenti/${u.apk}")
                    Updater.download(site, u, file)
                    Updater.install(context, file)
                }
            }.onFailure { toast(context, it.message ?: "Aggiornamento non riuscito") }
            updating = false
        }
    }

    LaunchedEffect(api) { load() }
    // Controllo a ogni apertura: se Android ha già il permesso di installare, l'aggiornamento parte da solo.
    LaunchedEffect(site) {
        runCatching { withContext(Dispatchers.IO) { Updater.check(site, Updater.installedBuild(context)) } }.onSuccess {
            update = it
            if (it != null && Updater.canInstall(context)) install(it)
        }
    }

    BackHandler(detail != null) { detail = null }

    val d = detail
    if (d != null) {
        DetailScreen(d, api, data?.iban, onBack = { detail = null })
        return
    }

    Column(Modifier.fillMaxSize()) {
        update?.let { u ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Disponibile la build ${u.build}", Modifier.padding(top = 12.dp))
                TextButton({ if (Updater.canInstall(context)) install(u) else Updater.askInstallPermission(context) }, Modifier.heightIn(min = 48.dp), enabled = !updating) {
                    Text(if (updating) "Scarico…" else if (Updater.canInstall(context)) "Aggiorna" else "Consenti e aggiorna")
                }
            }
        }
        Column(Modifier.weight(1f)) {
            val dash = data
            when {
                dash == null && loading -> Text("Caricamento…", Modifier.padding(24.dp))
                dash == null -> Column(Modifier.padding(24.dp)) {
                    Text(error ?: "Nessun dato")
                    TextButton({ load() }, Modifier.heightIn(min = 48.dp)) { Text("Riprova") }
                    TextButton(onLogout, Modifier.heightIn(min = 48.dp)) { Text("Esci") }
                }
                else -> when (tab) {
                    Tab.Home -> HomeTab(dash, site, loading, error, onOpen = { detail = it }, onGo = { tab = it }, onSync = { load(true) }, onLogout = onLogout, onNext = { ref ->
                        (dash.payments + dash.meetings).firstOrNull { it.ref == ref }?.let { detail = it }
                    })
                    Tab.Payments -> ListTab("Pagamenti", dash.payments, "Nessun pagamento trovato.", { detail = it }) { e -> listOfNotNull(e.amount, e.due?.let { "scade il ${day(it)}" }, e.label).joinToString(" · ") }
                    Tab.Meetings -> ListTab("Assemblee", dash.meetings, "Nessuna assemblea trovata.", { detail = it }) { e ->
                        listOfNotNull(if (e.whenKnown) day(e.due, e.hasTime) else "Data da verificare", e.location).joinToString(" · ")
                    }
                    Tab.Comms -> ListTab("Comunicazioni", dash.communications, "Nessuna comunicazione ricevuta.", { detail = it }) { e -> listOfNotNull(e.label, e.date?.let { day(it) }).joinToString(" · ") }
                    Tab.Docs -> ListTab("Documenti", dash.documents, "Nessun documento trovato.", { detail = it }) { e -> listOfNotNull(e.label, e.date?.let { day(it) }).joinToString(" · ") }
                }
            }
        }
        NavigationBar {
            Tab.entries.forEach { t ->
                NavigationBarItem(selected = tab == t, onClick = { tab = t }, icon = {}, label = { Text(t.label, maxLines = 1) }, alwaysShowLabel = true)
            }
        }
    }
}

@Composable
private fun HomeTab(
    d: Dashboard, site: String, loading: Boolean, error: String?, onOpen: (Entry) -> Unit, onGo: (Tab) -> Unit,
    onSync: () -> Unit, onLogout: () -> Unit, onNext: (String) -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    LazyColumn(contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Text("Euganeo Casa", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
            Text("Condominio Euganeo", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (d.needsReconnect || !d.syncOk || !d.connected) item {
            Column {
                Text(
                    when {
                        !d.connected -> "Gmail e Calendar non sono ancora collegati."
                        d.needsReconnect -> "L’autorizzazione Google è scaduta: ricollega l’account."
                        else -> "Ultima sincronizzazione non riuscita${d.syncError?.let { " ($it)" } ?: ""}."
                    }, color = MaterialTheme.colorScheme.error,
                )
                TextButton({ context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("$site/api/google/connect"))) }, Modifier.heightIn(min = 48.dp)) { Text("Collega Google dal sito") }
            }
        }
        item {
            val n = d.next
            if (n == null) Text("Nessuna azione in sospeso.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            else Column(Modifier.fillMaxWidth().clickable { onNext(n.ref) }.padding(vertical = 4.dp)) {
                Text(if (n.kind == "payment") "Prossima scadenza" else "Prossima assemblea", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(n.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                n.amount?.let { Text("Importo: $it") }
                Text(if (n.kind == "payment" && n.`when` == null) "Scadenza da verificare" else day(n.`when`, n.hasTime))
                n.location?.let { Text(it) }
            }
        }
        item { HorizontalDivider() }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                CountRow("Documenti", d.documents.size) { onGo(Tab.Docs) }
                CountRow("Comunicazioni", d.communications.size) { onGo(Tab.Comms) }
                CountRow("Assemblee in programma", d.meetings.count { !it.past }) { onGo(Tab.Meetings) }
            }
        }
        item { HorizontalDivider() }
        item { Text("Ultime comunicazioni", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) }
        items(d.communications.take(3)) { Row(it, { onOpen(it) }) { listOfNotNull(it.label, it.date?.let { x -> day(x) }).joinToString(" · ") } }
        if (d.communications.isEmpty()) item { Text("Nessuna comunicazione ricevuta.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        item {
            Column {
                Text("Ultimo aggiornamento: ${d.syncedAt?.let { STAMP.format(it) } ?: "mai"}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                OutlinedButton(onSync, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = !loading) { Text(if (loading) "Aggiorno…" else "Aggiorna ora") }
                TextButton(onLogout, Modifier.heightIn(min = 48.dp)) { Text("Esci") }
                Text("Versione ${Updater.installedName(context)}", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun CountRow(label: String, count: Int, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClick = onClick), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, Modifier.padding(vertical = 12.dp))
        Text(count.toString(), Modifier.padding(vertical = 12.dp), fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun Row(e: Entry, onClick: () -> Unit, meta: () -> String) {
    Column(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClick = onClick).padding(vertical = 6.dp)) {
        Text(e.title, fontWeight = FontWeight.SemiBold)
        Text(meta(), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun ListTab(title: String, list: List<Entry>, empty: String, onOpen: (Entry) -> Unit, meta: (Entry) -> String) {
    LazyColumn(contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold) }
        if (list.isEmpty()) item { Text(empty, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(list, key = { it.ref }) { Row(it, { onOpen(it) }) { meta(it) } }
    }
}

@Composable
private fun DetailScreen(e: Entry, api: Api, iban: String?, onBack: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }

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

    LazyColumn(contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { TextButton(onBack, Modifier.heightIn(min = 48.dp)) { Text("Indietro") } }
        item { Text(e.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(e.label, color = MaterialTheme.colorScheme.onSurfaceVariant)
                e.amount?.let { Text("Importo: $it") }
                if (e.section.isNotEmpty()) Text(if (e.due == null) "Scadenza da verificare" else "Scade il ${day(e.due)}")
                else e.date?.let { Text("Ricevuta il ${day(it)}") }
                e.location?.let { Text(it) }
                e.sender?.let { Text("Da: $it", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
        e.summary?.let { item { Text(it) } }
        if (e.amount != null && iban != null) item {
            OutlinedButton({
                (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("IBAN", iban))
                toast(context, "IBAN copiato")
            }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Copia l’IBAN del condominio") }
        }
        items(e.attachments) { a ->
            OutlinedButton({ open(a) }, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = !busy) { Text(if (busy) "Scarico…" else "Apri ${a.filename}") }
        }
        e.sourceUrl?.let { url ->
            item {
                TextButton({ runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } }, Modifier.heightIn(min = 48.dp)) { Text("Apri l’originale") }
            }
        }
    }
}
