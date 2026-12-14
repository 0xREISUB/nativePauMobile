package com.kampus.pau.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.kampus.pau.ui.AppViewModel
import org.json.JSONArray
import org.json.JSONObject

/**
 * Henüz yerel ekranı olmayan her şey için resmi site. Oturum bilgisi sayfa
 * yüklenmeden localStorage'a yazılır, böylece tekrar giriş istemez.
 */
@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WebScreen(vm: AppViewModel, url: String, onClose: () -> Unit) {
    var web by remember { mutableStateOf<WebView?>(null) }
    var progress by remember { mutableIntStateOf(0) }
    var title by remember { mutableStateOf(if (url.contains("eds.pau.edu.tr")) "EDS" else "Pusula") }

    BackHandler {
        val w = web
        if (w != null && w.canGoBack()) w.goBack() else onClose()
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            TopAppBar(
                title = { Text(title, maxLines = 1) },
                navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Kapat") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                windowInsets = androidx.compose.foundation.layout.WindowInsets(0),
            )
            if (progress in 1..99) LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth())
            Box(Modifier.fillMaxSize()) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.databaseEnabled = true
                            if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                                WebViewCompat.addDocumentStartJavaScript(this, sessionScript(vm), setOf("https://mobil.pau.edu.tr"))
                            }
                            webChromeClient = object : android.webkit.WebChromeClient() {
                                override fun onProgressChanged(view: WebView, newProgress: Int) { progress = newProgress }
                                override fun onReceivedTitle(view: WebView, t: String?) { if (!t.isNullOrBlank()) title = t }
                            }
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                                    val u = request.url
                                    if (u.host in IN_APP_HOSTS) return false
                                    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, u).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                                    return true
                                }
                            }
                            setDownloadListener { dl, _, disposition, mime, _ ->
                                val name = android.webkit.URLUtil.guessFileName(dl, disposition, mime)
                                val cookie = android.webkit.CookieManager.getInstance().getCookie(dl)
                                com.kampus.pau.notify.Downloads.enqueue(ctx, dl, name, cookie, mime)
                                android.widget.Toast.makeText(ctx, "$name indiriliyor", android.widget.Toast.LENGTH_SHORT).show()
                            }
                            loadUrl(url)
                            web = this
                        }
                    },
                    onRelease = { it.destroy() },
                )
            }
        }
    }
}

private val IN_APP_HOSTS = setOf("mobil.pau.edu.tr", "eds.pau.edu.tr", "pusula.pau.edu.tr")

private fun sessionScript(vm: AppViewModel): String {
    val r = vm.repo
    val items = JSONObject().apply {
        r.authKey?.let { put("AuthKey", it) }
        r.username?.let { put("username", it) }
        put("device_id", r.deviceId)
        put("Name", r.displayName)
        put("Email", r.email)
        put("Users", JSONArray(r.users.map { it.raw }).toString())
        r.selectedUser?.let { put("selectedUser", it.raw.toString()) }
        r.profileJson?.let { put("Profile", it) }
    }
    return "(function(){try{var s=$items;for(var k in s){localStorage.setItem(k,s[k]);}}catch(e){}})();"
}

