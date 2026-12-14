package com.kampus.pau.notify

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.kampus.pau.BuildConfig
import com.kampus.pau.data.PauRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Resmi PauMobil uygulaması (tr.edu.pau) bir bildirim gösterdiğinde bekleyen
 * Mobil Onay var mı diye bakar; varsa Onayla/Reddet butonlu kendi bildirimini
 * gösterir ve resmi bildirimi kaldırır.
 */
class PauNotificationListener : NotificationListenerService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var checkJob: Job? = null

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName != OFFICIAL_PACKAGE) return
        if (BuildConfig.LOG_API) {
            val ex = sbn.notification.extras
            Log.d(TAG, "resmi bildirim: title=${ex.getCharSequence(Notification.EXTRA_TITLE)} text=${ex.getCharSequence(Notification.EXTRA_TEXT)} ch=${sbn.notification.channelId}")
        }
        // Grup özet bildirimlerini atla, aynı anda gelenleri tek kontrole indir.
        if (sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        checkJob?.cancel()
        checkJob = scope.launch { check(sbn.key) }
    }

    private suspend fun check(officialKey: String) {
        val repo = PauRepository.get(this)
        if (repo.authKey == null || repo.selectedUser == null) return
        // Bildirim sunucudan onay kaydından hemen sonra gelir; yine de kısa bir tekrar payı bırak.
        repeat(3) { attempt ->
            val approval = runCatching { repo.pendingApproval() }.getOrNull()
            if (approval != null) {
                val eds = com.kampus.pau.data.EdsClient.get(this)
                if (eds.shouldAutoApprove(approval)) {
                    // Kampüs'ün kendi EDS girişi: sormadan onayla, resmi bildirimi kaldır.
                    if (runCatching { repo.confirmApproval(approval.id, true) }.isSuccess) {
                        runCatching { cancelNotification(officialKey) }
                        return
                    }
                }
                if (ApprovalNotifier.showPending(this, approval)) {
                    runCatching { cancelNotification(officialKey) }
                }
                return
            }
            if (attempt == 0 && !repo.isAuthValid()) {
                ApprovalNotifier.showNeedsLogin(this)
                return
            }
            delay(1500)
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val OFFICIAL_PACKAGE = "tr.edu.pau"
        private const val TAG = "PauListener"

        fun isEnabled(ctx: Context): Boolean {
            val flat = Settings.Secure.getString(ctx.contentResolver, "enabled_notification_listeners") ?: return false
            val me = ComponentName(ctx, PauNotificationListener::class.java)
            return flat.split(":").any { ComponentName.unflattenFromString(it) == me }
        }
    }
}
