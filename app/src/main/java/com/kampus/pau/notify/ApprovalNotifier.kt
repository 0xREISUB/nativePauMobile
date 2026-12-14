package com.kampus.pau.notify

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.kampus.pau.MainActivity
import com.kampus.pau.R
import com.kampus.pau.data.Approval
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ApprovalNotifier {
    const val CHANNEL_APPROVAL = "approval"
    const val CHANNEL_STATUS = "status"
    const val NOTIF_ID = 7001

    const val EXTRA_OPEN = "open"
    const val OPEN_APPROVAL = "approval"

    fun createChannels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_APPROVAL, "Giriş onayları", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Mobil Onay istekleri, Onayla/Reddet butonlarıyla"
                enableVibration(true)
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_STATUS, "İşlem sonuçları", NotificationManager.IMPORTANCE_LOW),
        )
    }

    private fun openAppIntent(ctx: Context): PendingIntent {
        val i = Intent(ctx, MainActivity::class.java)
            .putExtra(EXTRA_OPEN, OPEN_APPROVAL)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(ctx, 1, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    private fun actionIntent(ctx: Context, approve: Boolean): PendingIntent {
        val i = Intent(ctx, ApprovalActionReceiver::class.java)
            .setAction(if (approve) ApprovalActionReceiver.ACTION_APPROVE else ApprovalActionReceiver.ACTION_REJECT)
        return PendingIntent.getBroadcast(ctx, if (approve) 11 else 12, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    fun showPending(ctx: Context, a: Approval): Boolean {
        if (!canNotify(ctx)) return false
        val time = a.requestMillis?.let { SimpleDateFormat("HH:mm", Locale.forLanguageTag("tr")).format(Date(it)) }
        val text = listOfNotNull(a.desc.takeIf { it.isNotBlank() }, a.type.takeIf { it.isNotBlank() }).joinToString(" · ")
            .ifBlank { "Bir giriş isteği onayını bekliyor" }

        val approve = NotificationCompat.Action.Builder(0, "Onayla", actionIntent(ctx, true))
            .setAuthenticationRequired(true) // kilit ekranında önce telefonu açmayı ister
            .build()
        val reject = NotificationCompat.Action.Builder(0, "Reddet", actionIntent(ctx, false))
            .setAuthenticationRequired(true)
            .build()

        val public = NotificationCompat.Builder(ctx, CHANNEL_APPROVAL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Giriş onayı bekliyor")
            .build()

        val n = NotificationCompat.Builder(ctx, CHANNEL_APPROVAL)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFF1A5075.toInt())
            .setContentTitle("Bu girişi sen mi yaptın?")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(if (time != null) "$text\nİstek saati: $time" else text))
            .setSubText("Mobil Onay")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(public)
            .setOnlyAlertOnce(true)
            .setAutoCancel(false)
            .setOngoing(true)
            .setContentIntent(openAppIntent(ctx))
            .addAction(reject)
            .addAction(approve)
            .apply {
                a.expireMillis?.let {
                    setWhen(it); setShowWhen(true); setUsesChronometer(true); setChronometerCountDown(true)
                    setTimeoutAfter((it - System.currentTimeMillis()).coerceAtLeast(1_000))
                }
            }
            .build()
        NotificationManagerCompat.from(ctx).notify(NOTIF_ID, n)
        return true
    }

    fun showResult(ctx: Context, title: String, text: String? = null, openApp: Boolean = false) {
        if (!canNotify(ctx)) return
        val n = NotificationCompat.Builder(ctx, CHANNEL_STATUS)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFF1A5075.toInt())
            .setContentTitle(title)
            .apply { if (text != null) setContentText(text) }
            .setAutoCancel(true)
            .apply {
                if (openApp) setContentIntent(openAppIntent(ctx)) else setTimeoutAfter(4_000)
            }
            .build()
        NotificationManagerCompat.from(ctx).notify(NOTIF_ID, n)
    }

    fun showNeedsLogin(ctx: Context) {
        if (!canNotify(ctx)) return
        val n = NotificationCompat.Builder(ctx, CHANNEL_APPROVAL)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFF1A5075.toInt())
            .setContentTitle("Giriş onayı bekliyor olabilir")
            .setContentText("Oturum yenilenmeli. Dokun, parmak iziyle açıp onayla.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setTimeoutAfter(3 * 60_000)
            .setContentIntent(openAppIntent(ctx))
            .build()
        NotificationManagerCompat.from(ctx).notify(NOTIF_ID, n)
    }

    fun cancel(ctx: Context) = NotificationManagerCompat.from(ctx).cancel(NOTIF_ID)

    private fun canNotify(ctx: Context) =
        ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
}
