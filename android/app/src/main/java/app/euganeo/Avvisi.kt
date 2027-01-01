package app.euganeo

import android.annotation.SuppressLint
import android.app.Activity
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.glance.appwidget.updateAll
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit

data class Promemoria(val chiave: String, val titolo: String, val testo: String)

/** Che cosa vale un avviso: nuove comunicazioni o documenti, scadenze vicine, assemblee del giorno dopo. */
object Avvisi {
    private val TZ = ZoneId.of("Europe/Rome")
    private const val CANALE = "euganeo"
    private const val CANALE_COMUNICAZIONI = "euganeo_comunicazioni"

    /** Voci che prima non c'erano. Il primo controllo (nessuna voce nota) non avvisa di nulla. */
    fun nuovi(visti: Set<String>, d: Dashboard): List<Entry> =
        (d.communications + d.documents).distinctBy { it.ref }.filter { it.ref !in visti }

    /**
     * Promemoria delle scadenze non pagate a 7 e 2 giorni, delle assemblee a 1 giorno.
     * `fatti` tiene le chiavi già avvisate, così ognuna arriva una volta sola.
     */
    fun scadenze(d: Dashboard, oggi: LocalDate, fatti: Set<String>): List<Promemoria> = buildList {
        d.payments.forEach { p ->
            val due = p.due?.atZone(TZ)?.toLocalDate() ?: return@forEach
            if (p.paid || p.label == "Pagamento confermato") return@forEach
            val giorni = ChronoUnit.DAYS.between(oggi, due)
            val soglia = when {
                giorni in 0..2 -> 2
                giorni in 3..7 -> 7
                else -> return@forEach
            }
            val chiave = "${p.ref}|$soglia"
            if (chiave in fatti || (soglia == 7 && "${p.ref}|2" in fatti)) return@forEach
            val quando = when (giorni) { 0L -> "oggi"; 1L -> "domani"; else -> "tra $giorni giorni" }
            add(Promemoria(chiave, "Scadenza $quando", listOfNotNull(p.title, p.amount).joinToString(" · ")))
        }
        d.meetings.forEach { m ->
            if (m.past || !m.whenKnown) return@forEach
            val data = m.due?.atZone(TZ)?.toLocalDate() ?: return@forEach
            if (ChronoUnit.DAYS.between(oggi, data) != 1L) return@forEach
            val chiave = "${m.ref}|1"
            if (chiave in fatti) return@forEach
            add(Promemoria(chiave, "Assemblea domani", listOfNotNull(m.title, day(m.due, m.hasTime), m.location).joinToString(" · ")))
        }
    }

    fun abilitati(ctx: Context): Boolean = ctx.getSharedPreferences("euganeo_avvisi", Context.MODE_PRIVATE).getBoolean("attivi", true)
    fun abilita(ctx: Context, on: Boolean) = ctx.getSharedPreferences("euganeo_avvisi", Context.MODE_PRIVATE).edit().putBoolean("attivi", on).apply()

    fun permesso(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /**
     * Da chiamare in `onResume`: chiede una volta sola di poter avvisare e poi di non essere limitata in
     * background. Una finestra per volta: chiusa la prima, `onResume` torna e arriva la seconda.
     */
    @SuppressLint("BatteryLife")
    fun chiedi(activity: Activity) {
        val memoria = activity.getSharedPreferences("sottofondo", Context.MODE_PRIVATE)
        if (!permesso(activity) && !memoria.getBoolean("notifiche", false)) {
            memoria.edit().putBoolean("notifiche", true).apply()
            activity.requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 71)
            return
        }
        if (memoria.getBoolean("batteria", false)) return
        if (activity.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(activity.packageName)) return
        memoria.edit().putBoolean("batteria", true).apply()
        runCatching {
            activity.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${activity.packageName}")))
        }
    }

    fun pianifica(ctx: Context) {
        val req = PeriodicWorkRequestBuilder<AvvisiWorker>(30, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("avvisi", ExistingPeriodicWorkPolicy.KEEP, req)
    }

    private const val CANALE_SCADENZE = "euganeo_scadenze"
    private const val GRUPPO = "euganeo-avvisi"

    private fun canali(nm: NotificationManager) {
        nm.deleteNotificationChannel(CANALE)
        nm.deleteNotificationChannel("aggiornamenti")
        nm.createNotificationChannel(NotificationChannel(CANALE_COMUNICAZIONI, "Comunicazioni e documenti", NotificationManager.IMPORTANCE_DEFAULT))
        nm.createNotificationChannel(NotificationChannel(CANALE_SCADENZE, "Scadenze e assemblee", NotificationManager.IMPORTANCE_HIGH))
    }

    /** Una notifica per tipo e un riepilogo che le raggruppa; le scadenze di oggi sono "Live Update" su Android 16. */
    private fun invia(ctx: Context, id: Int, titolo: String, testo: String, scadenza: Boolean = false, oggi: Boolean = false) {
        if (!permesso(ctx)) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        canali(nm)
        val canale = if (scadenza) CANALE_SCADENZE else CANALE_COMUNICAZIONI
        val apri = PendingIntent.getActivity(
            ctx, id, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val b = NotificationCompat.Builder(ctx, canale)
            .setSmallIcon(R.drawable.ic_launcher_foreground).setContentTitle(titolo).setContentText(testo.lineSequence().first())
            .setStyle(NotificationCompat.BigTextStyle().bigText(testo)).setContentIntent(apri).setAutoCancel(true)
            .setCategory(if (scadenza) NotificationCompat.CATEGORY_REMINDER else NotificationCompat.CATEGORY_MESSAGE)
            .setGroup(GRUPPO)
        if (scadenza && oggi) {
            b.setOngoing(true).setShortCriticalText("Oggi").setRequestPromotedOngoing(true).setTimeoutAfter(TimeUnit.HOURS.toMillis(14))
        }
        val riepilogo = NotificationCompat.Builder(ctx, canale)
            .setSmallIcon(R.drawable.ic_launcher_foreground).setContentTitle("Euganeo Casa").setGroup(GRUPPO).setGroupSummary(true)
            .setAutoCancel(true).setContentIntent(apri).build()
        runCatching {
            nm.notify(id, b.build())
            nm.notify(9, riepilogo)
        }
    }

    class AvvisiWorker(private val ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
        override suspend fun doWork(): Result {
            if (!abilitati(ctx)) return Result.success()
            val prefs = Prefs(ctx)
            val site = prefs.site ?: return Result.success()
            val session = prefs.session ?: return Result.success()
            val d = try {
                Api(site, session).dashboard()
            } catch (e: AuthExpired) {
                return Result.success() // sarà l'app a chiedere di nuovo l'accesso
            } catch (e: Exception) {
                return Result.retry()
            }
            Prossima.salva(ctx, d)
            EuganeoWidget().updateAll(ctx)
            val sp = ctx.getSharedPreferences("euganeo_avvisi", Context.MODE_PRIVATE)
            val visti = sp.getStringSet("visti", null)
            val fatti = sp.getStringSet("fatti", emptySet())!!.toSet()
            val tutti = (d.communications + d.documents).map { it.ref }.toSet()

            if (visti != null) {
                val nuovi = nuovi(visti, d)
                if (nuovi.isNotEmpty()) {
                    val titolo = if (nuovi.size == 1) "Nuovo: ${nuovi[0].label.lowercase().ifBlank { "messaggio" }}" else "${nuovi.size} novità nel condominio"
                    invia(ctx, 10, titolo, nuovi.joinToString("\n") { it.title })
                }
            }
            val promemoria = scadenze(d, LocalDate.now(TZ), fatti)
            promemoria.forEachIndexed { i, p -> invia(ctx, 20 + i, p.titolo, p.testo, scadenza = true, oggi = p.titolo.endsWith("oggi")) }

            sp.edit().putStringSet("visti", tutti).putStringSet("fatti", fatti + promemoria.map { it.chiave }).apply()
            return Result.success()
        }
    }
}
