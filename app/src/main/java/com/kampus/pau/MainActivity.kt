package com.kampus.pau

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kampus.pau.notify.ApprovalNotifier
import com.kampus.pau.ui.AppViewModel
import com.kampus.pau.ui.Gate
import com.kampus.pau.ui.screens.EnrollBioScreen
import com.kampus.pau.ui.screens.LockScreen
import com.kampus.pau.ui.screens.LoginScreen
import com.kampus.pau.ui.screens.MainScreen
import com.kampus.pau.ui.screens.SelectUserScreen
import com.kampus.pau.ui.screens.SmsScreen
import com.kampus.pau.ui.theme.KampusTheme

// BiometricPrompt FragmentActivity istiyor.
class MainActivity : FragmentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        handleIntent(intent)
        setContent {
            KampusTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    val gate by vm.gate.collectAsStateWithLifecycle()
                    when (val g = gate) {
                        Gate.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                        is Gate.Locked -> LockScreen(vm, g)
                        is Gate.Login -> LoginScreen(vm, g)
                        is Gate.Sms -> SmsScreen(vm, g)
                        is Gate.EnrollBio -> EnrollBioScreen(vm, g)
                        is Gate.SelectUser -> SelectUserScreen(vm, g)
                        Gate.Ready -> MainScreen(vm)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(i: Intent?) {
        if (i?.getStringExtra(ApprovalNotifier.EXTRA_OPEN) == ApprovalNotifier.OPEN_APPROVAL) {
            vm.onNotificationOpened()
        } else if (i?.getStringExtra(ApprovalNotifier.EXTRA_OPEN) == com.kampus.pau.notify.EdsWorker.OPEN_EDS) {
            vm.openTabEds()
        }
    }
}
