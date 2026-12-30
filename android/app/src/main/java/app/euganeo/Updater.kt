package app.euganeo

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Una build pubblicata con la nota di cosa è cambiato. */
data class Novita(val build: Long, val data: String, val testo: String)

data class Update(val build: Long, val apk: String)

/**
 * Aggiornamento senza token: il sito pubblica `/app/version.json` con l'ultima build e l'APK accanto.
 * L'app confronta il numero con quello installato, scarica il file e lo passa all'installatore.
 */
object Updater {
    /** Il numero di build sta nel nome del file: `Euganeo-12.apk` è la build 12. */
    fun buildOf(apkName: String): Long? =
        Regex("^Euganeo-(\\d+)\\.apk$").find(apkName)?.groupValues?.get(1)?.toLongOrNull()

    fun installedBuild(context: Context): Long =
        context.packageManager.getPackageInfo(context.packageName, 0).let { if (android.os.Build.VERSION.SDK_INT >= 28) it.longVersionCode else @Suppress("DEPRECATION") it.versionCode.toLong() }

    fun installedName(context: Context): String =
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()

    private fun open(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 120_000
            useCaches = false
        }

    /** L'aggiornamento disponibile, o null se l'app è già l'ultima versione. */
    fun check(site: String, installed: Long): Update? {
        val conn = open("${site.trimEnd('/')}/app/version.json")
        if (conn.responseCode == 404) return null
        if (conn.responseCode != 200) throw IOException("Il sito ha risposto ${conn.responseCode}")
        val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
        val apk = json.getString("apk")
        val build = buildOf(apk) ?: return null
        return if (build > installed) Update(build, apk) else null
    }

    /** Legge `novita.json`: dalla build più recente. */
    fun parseNovita(json: String): List<Novita> {
        val arr = JSONArray(json)
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            Novita(o.getLong("build"), o.optString("data"), o.optString("testo"))
        }.sortedByDescending { it.build }
    }

    fun novita(site: String): List<Novita> {
        val conn = open("${site.trimEnd('/')}/app/novita.json")
        if (conn.responseCode == 404) return emptyList()
        if (conn.responseCode != 200) throw IOException("Il sito ha risposto ${conn.responseCode}")
        return parseNovita(conn.inputStream.bufferedReader().use { it.readText() })
    }

    fun download(site: String, update: Update, dest: File) {
        val conn = open("${site.trimEnd('/')}/app/${update.apk}")
        if (conn.responseCode != 200) throw IOException("Download non riuscito (${conn.responseCode})")
        dest.parentFile?.mkdirs()
        conn.inputStream.use { input -> dest.outputStream().use { input.copyTo(it) } }
    }

    fun canInstall(context: Context): Boolean = context.packageManager.canRequestPackageInstalls()

    /** Apre la schermata di Android dove si consente a quest'app di installare APK. */
    fun askInstallPermission(context: Context) {
        context.startActivity(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    fun install(context: Context, apk: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        // Da Android 12, se l'app ha installato lei stessa la versione precedente, l'aggiornamento
        // può avvenire senza conferma; altrimenti Android chiede un tocco.
        if (Build.VERSION.SDK_INT >= 31) params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            apk.inputStream().use { input ->
                session.openWrite("aggiornamento.apk", 0, apk.length()).use { out ->
                    input.copyTo(out)
                    session.fsync(out)
                }
            }
            val pending = PendingIntent.getBroadcast(
                context, id, Intent(context, InstallReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
            )
            session.commit(pending.intentSender)
        }
    }
}

/** Riceve l'esito dell'installazione: chiede conferma all'utente o mostra l'errore. */
class InstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -1)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                else @Suppress("DEPRECATION") intent.getParcelableExtra(Intent.EXTRA_INTENT)
                confirm?.let {
                    it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    // Da chiusa l'app non può aprire finestre.
                    if (Sottofondo.inPrimoPiano()) context.startActivity(it) else Sottofondo.chiediConferma(context, it)
                }
            }
            PackageInstaller.STATUS_SUCCESS -> Unit
            else -> Toast.makeText(
                context, intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "Installazione non riuscita", Toast.LENGTH_LONG
            ).show()
        }
    }
}
