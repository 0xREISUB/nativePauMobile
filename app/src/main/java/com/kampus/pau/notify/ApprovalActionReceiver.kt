package com.kampus.pau.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.kampus.pau.data.PauRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

/** Bildirimdeki Onayla / Reddet butonları. */
class ApprovalActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val approve = when (intent.action) {
            ACTION_APPROVE -> true
            ACTION_REJECT -> false
            else -> return
        }
        val ctx = context.applicationContext
        val pending = goAsync()
        ApprovalNotifier.showResult(ctx, if (approve) "Onaylanıyor…" else "Reddediliyor…")
        CoroutineScope(Dispatchers.Main).launch {
            try {
                withTimeout(9_000) {
                    val repo = PauRepository.get(ctx)
                    // Sunucudan güncel isteği al: süresi dolmuş ya da başka cihazdan cevaplanmış olabilir.
                    val current = repo.pendingApproval()
                    if (current == null) {
                        ApprovalNotifier.showResult(ctx, "Bekleyen onay kalmamış", "Süresi dolmuş ya da zaten yanıtlanmış.")
                    } else {
                        repo.confirmApproval(current.id, approve)
                        if (approve) com.kampus.pau.data.EdsClient.get(ctx).learn(current)
                        ApprovalNotifier.showResult(ctx, if (approve) "Giriş onaylandı ✓" else "Giriş reddedildi")
                    }
                }
            } catch (e: Exception) {
                ApprovalNotifier.showResult(ctx, "İşlem yapılamadı", (e.message ?: "Bağlantı hatası") + " · Dokun, uygulamada dene.", openApp = true)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_APPROVE = "com.kampus.pau.APPROVE"
        const val ACTION_REJECT = "com.kampus.pau.REJECT"
    }
}
