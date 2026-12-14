package com.kampus.pau.ui.screens

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import com.kampus.pau.data.EdsClient
import com.kampus.pau.ui.AppViewModel
import kotlinx.coroutines.delay
import org.json.JSONObject

private val EDS_PATH = Regex("""^/(\d+)(/|$)""")

/**
 * Pusula üzerinden EDS'ye giriş yapan WebView. [silent] iken ekranın arkasında
 * çalışır; bir süre içinde EDS'ye ulaşamazsa vm görünür moda geçmeyi önerir.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun EdsConnectView(vm: AppViewModel, silent: Boolean, modifier: Modifier = Modifier, onStatus: (String) -> Unit = {}) {
    var done by remember { mutableStateOf(false) }
    // Şifreyi bir bağlanma denemesinde en fazla bir kez doldur: yanlışsa döngüye girmesin.
    var filled by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf(false) }
    val creds = remember { vm.pusulaCredentials() }
    val site = vm.eds.site.takeIf { it > 0 }

    if (silent) {
        LaunchedEffect(Unit) {
            delay(40_000)
            if (!done) vm.onEdsSilentTimeout()
        }
    }
    DisposableEffect(Unit) { onDispose { if (!done) vm.onEdsConnectAborted() } }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            CookieManager.getInstance().setAcceptCookie(true)
            WebView(ctx).apply {
                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView, url: String) {
                        if (done) return
                        val u = url.toUri()
                        when (u.host) {
                            "eds.pau.edu.tr" -> {
                                val m = EDS_PATH.find(u.path.orEmpty())
                                if (m != null && !u.path.orEmpty().contains("/login/")) {
                                    CookieManager.getInstance().flush()
                                    done = true
                                    vm.onEdsConnected(m.groupValues[1].toInt())
                                }
                            }
                            "pusula.pau.edu.tr" -> {
                                val path = u.path.orEmpty()
                                if (path.startsWith("/eds")) {
                                    if (site != null && !picked) {
                                        picked = true
                                        onStatus("EDS açılıyor")
                                        view.evaluateJavascript(
                                            "(function(){var a=document.querySelector('a[href*=\"LinkButton$site\\'\"]');" +
                                                "if(a&&typeof __doPostBack==='function'){__doPostBack('LinkButton$site','');}})();",
                                            null,
                                        )
                                    } else onStatus("Fakültenin EDS bağlantısına dokun")
                                } else if (creds != null && !filled) {
                                    view.evaluateJavascript(
                                        "(function(){return !!document.getElementById('lvPusula_txtKullanici');})();",
                                    ) { hasForm ->
                                        if (hasForm == "true" && !filled) {
                                            filled = true
                                            onStatus("Pusula'ya giriş yapılıyor")
                                            view.evaluateJavascript(fillScript(creds.first, creds.second), null)
                                        }
                                    }
                                } else if (creds == null) onStatus("Pusula'ya giriş yap")
                            }
                        }
                    }
                }
                loadUrl(EdsClient.CONNECT_URL)
            }
        },
        onRelease = { it.stopLoading(); it.destroy() },
    )
}

/** Alanları doldurur; Cloudflare doğrulaması tamamlanınca Giriş'e basar (en fazla 30 sn bekler). */
private fun fillScript(user: String, pass: String): String {
    val u = JSONObject.quote(user)
    val p = JSONObject.quote(pass)
    return """
        (function(u,p){
          var a=document.getElementById('lvPusula_txtKullanici'), b=document.getElementById('lvPusula_txtSifre'),
              btn=document.getElementById('lvPusula_btnGiris');
          if(!a||!b||!btn) return;
          a.value=u; b.value=p;
          var n=0, t=setInterval(function(){
            n++;
            var r=document.querySelector('[name="cf-turnstile-response"]');
            if(!r || r.value){ clearInterval(t); btn.click(); }
            else if(n>60){ clearInterval(t); }
          },500);
        })($u,$p);
    """.trimIndent()
}

/** Görünür bağlanma ekranı: Cloudflare ya da Mobil Onay takılırsa kullanıcı burada tamamlar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EdsConnectScreen(vm: AppViewModel) {
    var status by remember { mutableStateOf("Pusula açılıyor") }
    BackHandler { vm.closeEdsConnect() }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            TopAppBar(
                title = { Text("EDS'yi bağla") },
                navigationIcon = { IconButton(onClick = vm::closeEdsConnect) { Icon(Icons.Filled.Close, "Kapat") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                windowInsets = androidx.compose.foundation.layout.WindowInsets(0),
            )
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 10.dp)) {
                Text(status, style = MaterialTheme.typography.titleSmall)
                Text(
                    "Pusula Mobil Onay isterse bildirimden ya da Bugün ekranından onayla. EDS açılınca bu ekran kendiliğinden kapanır.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Box(Modifier.fillMaxSize()) {
                EdsConnectView(vm, silent = false, modifier = Modifier.fillMaxSize(), onStatus = { status = it })
            }
        }
    }
}
