package com.kampus.pau.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.kampus.pau.MainActivity
import com.kampus.pau.R
import com.kampus.pau.data.EdsClient
import com.kampus.pau.data.EdsData
import com.kampus.pau.data.EdsExpired
import java.io.IOException
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

/**
 * EDS oturumunu canlı tutar (Moodle 2 saat hareketsizlikte düşürüyor; her düşüş yeni bir
 * Pusula girişi ve Mobil Onay demek) ve teslim tarihi yaklaşan ödevleri hatırlatır.
 */
class EdsWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val eds = EdsClient.get(applicationContext)
        if (!eds.connected) return Result.success()
        return try {
            val data = if (eds.cacheAgeMs > 90 * 60_000L) eds.load() else { eds.touch(); eds.cached() }
            data?.let { remind(applicationContext, it) }
            Result.success()
        } catch (_: EdsExpired) {
            // Arka planda yeniden giriş yapılamaz (şifre yalnızca parmak iziyle açılıyor); uygulama açılınca yenilenir.
            Result.success()
        } catch (_: IOException) {
            Result.retry()
        }
    }

    companion object {
        private const val WORK = "eds-keepalive"
        const val CHANNEL = "deadlines"
        const val OPEN_EDS = "eds"

        fun schedule(ctx: Context) {
            val req = PeriodicWorkRequestBuilder<EdsWorker>(20, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, req)
        }

        fun cancel(ctx: Context) = WorkManager.getInstance(ctx).cancelUniqueWork(WORK)

        fun createChannel(ctx: Context) {
            ctx.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL, "Ödev hatırlatmaları", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "EDS'de teslim tarihi yaklaşan ödevler"
                },
            )
        }

        /** Teslim edilmemiş ödevler için 24 saat ve 3 saat kala birer bildirim. */
        fun remind(ctx: Context, d: EdsData) {
            if (ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
            val prefs = ctx.getSharedPreferences("eds_reminders", Context.MODE_PRIVATE)
            val done = prefs.getStringSet("sent", emptySet())!!.toMutableSet()
            val now = LocalDateTime.now()
            d.events.filter { it.action != null && it.due.isAfter(now) }.forEach { e ->
                val left = Duration.between(now, e.due)
                val stage = when {
                    left <= Duration.ofHours(3) -> "3"
                    left <= Duration.ofHours(24) -> "24"
                    else -> return@forEach
                }
                val key = "${e.id}:$stage"
                if (key in done || (stage == "24" && "${e.id}:3" in done)) return@forEach
                done += key
                val whenText = when (e.due.toLocalDate()) {
                    LocalDate.now() -> "Bugün"
                    LocalDate.now().plusDays(1) -> "Yarın"
                    else -> e.due.format(DateTimeFormatter.ofPattern("d MMMM", java.util.Locale.forLanguageTag("tr-TR")))
                } + " " + e.due.format(DateTimeFormatter.ofPattern("HH:mm"))
                val open = PendingIntent.getActivity(
                    ctx, e.id.toInt(),
                    Intent(ctx, MainActivity::class.java).putExtra(ApprovalNotifier.EXTRA_OPEN, OPEN_EDS)
                        .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                val n = NotificationCompat.Builder(ctx, CHANNEL)
                    .setSmallIcon(R.drawable.ic_notification)
                    .setContentTitle("$whenText: ${e.name}")
                    .setContentText(e.course.ifBlank { "EDS" })
                    .setContentIntent(open)
                    .setAutoCancel(true)
                    .setCategory(NotificationCompat.CATEGORY_REMINDER)
                    .build()
                runCatching { NotificationManagerCompat.from(ctx).notify(9000 + (e.id % 1000).toInt(), n) }
            }
            // Geçmiş etkinliklerin anahtarlarını sakla ama kümeyi şişirme.
            prefs.edit().putStringSet("sent", done.toList().takeLast(200).toSet()).apply()
        }
    }
}
