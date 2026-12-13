package app.euganeo

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

/** Ogni poche ore controlla se il sito offre una build nuova e avvisa una volta sola per ogni build. */
object AvvisoAggiornamento {
    private const val CANALE = "aggiornamenti"

    fun pianifica(ctx: Context) {
        val req = PeriodicWorkRequestBuilder<Controllo>(6, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("avviso-aggiornamenti", ExistingPeriodicWorkPolicy.KEEP, req)
    }

    class Controllo(private val ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
        override suspend fun doWork(): Result {
            val site = Prefs(ctx).site ?: return Result.success()
            val nuova = runCatching { Updater.check(site, Updater.installedBuild(ctx)) }.getOrNull() ?: return Result.success()
            val sp = ctx.getSharedPreferences("euganeo_aggiornamenti", Context.MODE_PRIVATE)
            if (sp.getLong("avvisata", 0) >= nuova.build) return Result.success()
            if (avvisa(nuova.build)) sp.edit().putLong("avvisata", nuova.build).apply()
            return Result.success()
        }

        private fun avvisa(build: Long): Boolean {
            if (!Avvisi.permesso(ctx)) return false
            val nm = ctx.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(CANALE, "Aggiornamenti dell’app", NotificationManager.IMPORTANCE_LOW))
            val apri = PendingIntent.getActivity(
                ctx, 30, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val n = android.app.Notification.Builder(ctx, CANALE)
                .setSmallIcon(R.drawable.ic_launcher_foreground).setContentTitle("Nuova versione di Euganeo")
                .setContentText("Build $build disponibile: apri l’app per aggiornare.")
                .setContentIntent(apri).setAutoCancel(true).build()
            return runCatching { nm.notify(30, n) }.isSuccess
        }
    }
}
