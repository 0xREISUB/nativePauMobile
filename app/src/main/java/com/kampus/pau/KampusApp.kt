package com.kampus.pau

import android.app.Application
import com.kampus.pau.notify.ApprovalNotifier

class KampusApp : Application() {
    override fun onCreate() {
        super.onCreate()
        ApprovalNotifier.createChannels(this)
    }
}
