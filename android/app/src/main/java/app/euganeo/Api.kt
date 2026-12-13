package app.euganeo

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Un blocco di testo di un'email: il corpo oppure un allegato PDF, già diviso in paragrafi. */
data class Sezione(val titolo: String, val paragrafi: List<String>)

data class Attachment(val index: Int, val filename: String, val mime: String, val size: Long)

/** Una riga di qualsiasi elenco: le quattro schede condividono i campi comuni. */
data class Entry(
    val ref: String,
    val title: String,
    val sender: String?,
    val summary: String?,
    val date: Instant?,
    val location: String?,
    val sourceUrl: String?,
    val attachments: List<Attachment>,
    val label: String,
    val amount: String? = null,
    val due: Instant? = null,
    val hasTime: Boolean = false,
    val past: Boolean = false,
    val whenKnown: Boolean = true,
    val section: String = "",
    val paid: Boolean = false,
    val dueManual: Boolean = false,
)

data class Next(val kind: String, val ref: String, val title: String, val amount: String?, val `when`: Instant?, val hasTime: Boolean, val location: String?, val progress: Int?)

data class Dashboard(
    val user: String,
    val connected: Boolean,
    val iban: String,
    val syncedAt: Instant?,
    val syncOk: Boolean,
    val syncError: String?,
    val needsReconnect: Boolean,
    val next: Next?,
    val payments: List<Entry>,
    val meetings: List<Entry>,
    val communications: List<Entry>,
    val documents: List<Entry>,
)

class AuthExpired : IOException("Sessione scaduta")

/** Date del server: istanti ISO oppure giorni interi (eventi di calendario senza orario). */
fun parseInstant(raw: String?): Instant? {
    if (raw.isNullOrBlank()) return null
    return runCatching { Instant.parse(raw) }.getOrNull()
        // Ore scritte nell'email, senza fuso: sono ore di Roma.
        ?: runCatching { java.time.LocalDateTime.parse(raw).atZone(ZoneId.of("Europe/Rome")).toInstant() }.getOrNull()
        ?: runCatching { LocalDate.parse(raw.take(10)).atStartOfDay(ZoneId.of("Europe/Rome")).toInstant() }.getOrNull()
}

private fun JSONObject.str(key: String): String? = if (isNull(key)) null else optString(key).takeIf { it.isNotBlank() }

private fun attachments(arr: JSONArray?): List<Attachment> =
    (0 until (arr?.length() ?: 0)).map {
        val a = arr!!.getJSONObject(it)
        Attachment(a.getInt("index"), a.getString("filename"), a.optString("mime"), a.optLong("size"))
    }

private fun entries(arr: JSONArray, label: (JSONObject) -> String): List<Entry> =
    (0 until arr.length()).map {
        val o = arr.getJSONObject(it)
        Entry(
            ref = o.getString("ref"), title = o.getString("title"), sender = o.str("sender"), summary = o.str("summary"),
            date = parseInstant(o.str("date")), location = o.str("location"), sourceUrl = o.str("sourceUrl"),
            attachments = attachments(o.optJSONArray("attachments")), label = label(o),
            amount = o.str("amount"), due = parseInstant(o.str("due") ?: o.str("when")),
            hasTime = o.optBoolean("hasTime"), past = o.optBoolean("past"), whenKnown = o.optBoolean("whenKnown", true),
            section = o.optString("section"), paid = o.optBoolean("paid"), dueManual = o.optBoolean("dueManual"),
        )
    }

fun parseDashboard(json: String): Dashboard {
    val o = JSONObject(json)
    val run = o.optJSONObject("lastRun")
    val next = o.optJSONObject("next")?.let {
        Next(it.getString("kind"), it.getString("ref"), it.getString("title"), it.str("amount"), parseInstant(it.str("when")),
            it.optBoolean("hasTime"), it.str("location"), if (it.isNull("progress")) null else it.optInt("progress"))
    }
    return Dashboard(
        user = o.optString("user"), connected = o.optBoolean("connected"), iban = o.optString("iban"),
        syncedAt = parseInstant(run?.str("syncedAt")), syncOk = run?.optBoolean("ok", true) ?: true,
        syncError = run?.str("error"), needsReconnect = run?.optBoolean("needsReconnect") ?: false,
        next = next,
        payments = entries(o.getJSONArray("payments")) { it.optString("statusLabel") },
        meetings = entries(o.getJSONArray("meetings")) { "Assemblea" },
        communications = entries(o.getJSONArray("communications")) { it.optString("type") },
        documents = entries(o.getJSONArray("documents")) { it.optString("type") },
    )
}

/** Parla con il sito: stesso server e stessa sessione della dashboard web. */
class Api(private val site: String, private val session: String?) {
    private fun open(path: String, method: String = "GET"): HttpURLConnection =
        (URL(site.trimEnd('/') + path).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15_000
            readTimeout = 60_000
            if (session != null) setRequestProperty("Cookie", "euganeo_session=$session")
        }

    private fun check(conn: HttpURLConnection) {
        when (conn.responseCode) {
            200 -> Unit
            401 -> throw AuthExpired()
            else -> throw IOException("Il sito ha risposto ${conn.responseCode}")
        }
    }

    fun dashboard(): Dashboard {
        val conn = open("/api/mobile/dashboard")
        check(conn)
        return parseDashboard(conn.inputStream.bufferedReader().use { it.readText() })
    }

    /** Testo dell'email e dei PDF allegati a paragrafi; il server lo legge da Gmail e non lo salva. */
    fun testo(ref: String): List<Sezione> {
        val conn = open("/api/mobile/testo?ref=${java.net.URLEncoder.encode(ref, "UTF-8")}")
        check(conn)
        val arr = JSONObject(conn.inputStream.bufferedReader().use { it.readText() }).getJSONArray("sections")
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val p = o.getJSONArray("paragraphs")
            Sezione(o.getString("title"), (0 until p.length()).map { p.getString(it) })
        }
    }

    /** Chiede al server di rileggere Gmail e Calendar. */
    fun sync() {
        val conn = open("/api/sync?json=1", "POST")
        check(conn)
    }

    /** Annotazioni sulla scadenza: pagata o no, data scelta a mano (`clearDue` torna a quella dell'email). */
    fun note(ref: String, paid: Boolean? = null, due: String? = null, clearDue: Boolean = false) {
        val conn = open("/api/nota", "POST").apply {
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
        }
        val body = JSONObject().put("ref", ref)
        if (paid != null) body.put("paid", paid)
        if (due != null) body.put("due", due) else if (clearDue) body.put("due", JSONObject.NULL)
        conn.outputStream.use { it.write(body.toString().toByteArray()) }
        check(conn)
    }

    /** Scarica l'allegato nella cache dell'app e restituisce il file. */
    fun attachment(context: Context, ref: String, a: Attachment): File {
        val conn = open("/api/allegato?ref=${java.net.URLEncoder.encode(ref, "UTF-8")}&i=${a.index}&dl=1")
        if (conn.responseCode == 413) throw IOException("File troppo grande: aprilo da Gmail")
        check(conn)
        val dir = File(context.cacheDir, "allegati").apply { mkdirs() }
        val file = File(dir, a.filename.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "allegato" })
        conn.inputStream.use { input -> file.outputStream().use { input.copyTo(it) } }
        return file
    }

    /** Scambia il codice ricevuto dal browser con il valore di sessione. */
    fun exchange(code: String, verifier: String): String {
        val conn = open("/api/mobile/session", "POST").apply {
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
        }
        conn.outputStream.use { it.write(JSONObject().put("code", code).put("verifier", verifier).toString().toByteArray()) }
        if (conn.responseCode != 200) throw IOException("Accesso non riuscito: riprova")
        return JSONObject(conn.inputStream.bufferedReader().use { it.readText() }).getString("session")
    }

    companion object {
        /** Sfida casuale (PKCE): il browser riceve l'impronta, solo l'app conosce l'originale. */
        fun newVerifier(): String = ByteArray(32).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }

        fun challengeOf(verifier: String): String =
            MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray()).joinToString("") { "%02x".format(it) }

        /** Accetta anche "mio-sito.vercel.app" senza https. */
        fun normalizeSite(raw: String): String? {
            val t = raw.trim().trimEnd('/')
            if (t.isBlank()) return null
            val url = if (t.startsWith("http://") || t.startsWith("https://")) t else "https://$t"
            return runCatching { URL(url).takeIf { it.host.contains('.') }?.let { "${it.protocol}://${it.authority}" } }.getOrNull()
        }
    }
}
