package com.kampus.pau

import android.app.Application
import com.kampus.pau.notify.ApprovalNotifier

class KampusApp : Application() {
    override fun onCreate() {
        super.onCreate()
        ApprovalNotifier.createChannels(this)
        com.kampus.pau.notify.EdsWorker.createChannel(this)
        if (com.kampus.pau.data.EdsClient.get(this).connected) com.kampus.pau.notify.EdsWorker.schedule(this)
    }
}
