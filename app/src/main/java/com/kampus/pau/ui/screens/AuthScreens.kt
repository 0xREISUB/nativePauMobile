package com.kampus.pau.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import com.kampus.pau.data.PauUser
import com.kampus.pau.security.BioResult
import com.kampus.pau.security.authenticate
import com.kampus.pau.ui.AppViewModel
import com.kampus.pau.ui.Gate
import com.kampus.pau.ui.theme.numeral
import kotlinx.coroutines.launch

private val OnPool = Color.White
private val OnPoolSoft = Color.White.copy(alpha = 0.72f)

@Composable
private fun Wordmark(large: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(KIcons.Terrace, null, tint = OnPool, modifier = Modifier.size(if (large) 46.dp else 34.dp))
        Spacer(Modifier.width(10.dp))
        Text(
            "Kampüs",
            style = MaterialTheme.typography.headlineLarge.copy(fontSize = if (large) 38.sp else 28.sp, letterSpacing = (-0.03).em),
            color = OnPool,
        )
    }
    Text("Pamukkale Üniversitesi", style = MaterialTheme.typography.bodyMedium, color = OnPoolSoft, modifier = Modifier.padding(top = 2.dp))
}

/** Teras zemini üstünde, alttan yükselen form yaprağı. */
@Composable
private fun AuthSheet(content: @Composable ColumnScope.() -> Unit) {
    TerraceBackdrop(Modifier.fillMaxSize(), startFraction = 0.3f) {
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.statusBarsPadding().padding(horizontal = 28.dp, vertical = 36.dp)) { Wordmark(large = false) }
            Spacer(Modifier.weight(1f))
            Surface(
                color = MaterialTheme.colorScheme.background,
                shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    Modifier
                        .navigationBarsPadding()
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 26.dp, vertical = 30.dp),
                    content = content,
                )
            }
        }
    }
}

@Composable
private fun SheetTitle(title: String, body: String? = null) {
    Text(title, style = MaterialTheme.typography.headlineSmall)
    body?.let {
        Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
    }
    Spacer(Modifier.height(22.dp))
}

@Composable
private fun PrimaryButton(text: String, busy: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick, enabled = enabled && !busy,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().height(54.dp),
    ) {
        if (busy) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
        else Text(text, style = MaterialTheme.typography.labelLarge.copy(fontSize = 16.sp))
    }
}

@Composable
private fun ErrorLine(text: String?) {
    AnimatedVisibility(text != null) {
        Text(text.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 10.dp))
    }
}

// ---------------------------------------------------------------- Kilit

@Composable
fun LockScreen(vm: AppViewModel, g: Gate.Locked) {
    val activity = LocalContext.current as FragmentActivity
    val scope = rememberCoroutineScope()
    val busy = g.status != null
    val first = capitalizeTr(vm.repo.displayName.split(" ").firstOrNull().orEmpty())

    fun prompt() = scope.launch {
        val cipher = vm.vault.decryptCipher()
        if (cipher == null) { vm.onUnlocked(null); return@launch }
        when (val r = activity.authenticate(cipher, "Kampüs'ü aç", vm.vault.username)) {
            is BioResult.Ok -> vm.onUnlocked(vm.vault.decrypt(r.cipher))
            is BioResult.Cancelled -> vm.unlockFailed(null)
            is BioResult.Failed -> vm.unlockFailed(r.message)
        }
    }

    var asked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (!asked) { asked = true; prompt() } }

    TerraceBackdrop(Modifier.fillMaxSize(), startFraction = 0.8f) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 28.dp)) {
            Spacer(Modifier.height(56.dp))
            Wordmark(large = true)
            Spacer(Modifier.weight(1f))
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    if (first.isNotBlank()) "Merhaba, $first" else "Tekrar hoş geldin",
                    style = MaterialTheme.typography.headlineSmall, color = OnPool,
                )
                Spacer(Modifier.height(28.dp))
                FingerprintButton(busy = busy, error = g.error != null && !busy, onClick = { if (!busy) prompt() })
                Spacer(Modifier.height(18.dp))
                Text(
                    g.status ?: g.error ?: "Açmak için parmak izini okut",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (g.error != null && !busy) Color(0xFFFFD2C9) else OnPoolSoft,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(10.dp))
                TextButton(onClick = vm::usePasswordInstead, enabled = !busy) {
                    Text("Şifreyle giriş yap", color = OnPool, style = MaterialTheme.typography.labelLarge)
                }
            }
            Spacer(Modifier.weight(0.55f))
            // Alttaki teras bandı boş kalsın.
            Spacer(Modifier.fillMaxHeight(0.2f))
        }
    }
}

@Composable
private fun FingerprintButton(busy: Boolean, error: Boolean, onClick: () -> Unit) {
    Box(contentAlignment = Alignment.Center) {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = Color.White.copy(alpha = 0.12f),
            border = BorderStroke(1.5.dp, if (error) Color(0xFFFFB4A8) else Color.White.copy(alpha = 0.45f)),
            modifier = Modifier.size(104.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(KIcons.Fingerprint, "Parmak izi", tint = OnPool, modifier = Modifier.size(50.dp))
            }
        }
        if (busy) CircularProgressIndicator(Modifier.size(104.dp), color = OnPool, strokeWidth = 2.dp, trackColor = Color.Transparent)
    }
}

// ---------------------------------------------------------------- Giriş

@Composable
fun LoginScreen(vm: AppViewModel, g: Gate.Login) {
    var user by rememberSaveable(g.user) { mutableStateOf(g.user) }
    var pass by remember { mutableStateOf("") }
    AuthSheet {
        SheetTitle("Giriş yap", "Pusula kullanıcı adın ve şifrenle.")
        OutlinedTextField(
            value = user, onValueChange = { user = it }, singleLine = true,
            label = { Text("Kullanıcı adı veya öğrenci numarası") },
            shape = MaterialTheme.shapes.medium,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = pass, onValueChange = { pass = it }, singleLine = true,
            label = { Text("Şifre") },
            shape = MaterialTheme.shapes.medium,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { vm.submitLogin(user, pass) }),
            modifier = Modifier.fillMaxWidth(),
        )
        ErrorLine(g.error)
        Spacer(Modifier.height(22.dp))
        PrimaryButton("Giriş yap", busy = g.busy, enabled = user.isNotBlank() && pass.isNotEmpty()) { vm.submitLogin(user, pass) }
        Text(
            "Şifren yalnızca bu telefonda, parmak izine bağlı olarak saklanır.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 14.dp),
        )
    }
}

@Composable
fun SmsScreen(vm: AppViewModel, g: Gate.Sms) {
    var code by rememberSaveable { mutableStateOf("") }
    AuthSheet {
        SheetTitle(
            "Bu telefonu doğrula",
            "Kampüs hesabına yeni bir cihaz olarak bağlanıyor. Kayıtlı telefonuna gelecek kodla bir kez doğrulaman yeterli.",
        )
        g.info?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(bottom = 14.dp)) }
        if (!g.codeSent) {
            PrimaryButton("Kodu gönder", busy = g.busy, onClick = vm::requestSms)
        } else {
            OutlinedTextField(
                value = code,
                onValueChange = { v -> code = v.filter(Char::isDigit).take(6); if (code.length == 6) vm.submitSms(code) },
                singleLine = true,
                textStyle = numeral(30).copy(letterSpacing = 0.3.em, textAlign = TextAlign.Center),
                placeholder = { Text("000000", style = numeral(30).copy(letterSpacing = 0.3.em, textAlign = TextAlign.Center), modifier = Modifier.fillMaxWidth()) },
                shape = MaterialTheme.shapes.medium,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { vm.submitSms(code) }),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(16.dp))
            PrimaryButton("Doğrula", busy = g.busy, enabled = code.length >= 4) { vm.submitSms(code) }
            TextButton(onClick = vm::requestSms, enabled = !g.busy) { Text("Kodu yeniden gönder") }
        }
        TextButton(onClick = vm::cancelSms) { Text("Giriş ekranına dön") }
    }
}

@Composable
fun EnrollBioScreen(vm: AppViewModel, g: Gate.EnrollBio) {
    val activity = LocalContext.current as FragmentActivity
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf<String?>(null) }

    fun enroll() = scope.launch {
        val cipher = vm.vault.encryptCipher() ?: run { error = "Güvenli anahtar oluşturulamadı."; return@launch }
        when (val r = activity.authenticate(cipher, "Parmak izini kaydet", "Sonraki açılışlarda şifre sorulmaz")) {
            is BioResult.Ok -> { vm.vault.save(r.cipher, g.user, g.pass); vm.enrollFinished() }
            is BioResult.Cancelled -> error = null
            is BioResult.Failed -> error = r.message
        }
    }
    LaunchedEffect(Unit) { enroll() }

    AuthSheet {
        SheetTitle(
            "Parmak iziyle açılsın mı?",
            "Şifren bu telefonda parmak izine bağlı olarak şifrelenir. Oturum düştüğünde uygulama kendiliğinden yeniden giriş yapar.",
        )
        ErrorLine(error)
        Spacer(Modifier.height(8.dp))
        PrimaryButton("Parmak izini kaydet") { enroll() }
        TextButton(onClick = vm::enrollFinished, modifier = Modifier.fillMaxWidth()) { Text("Şimdi değil") }
    }
}

@Composable
fun SelectUserScreen(vm: AppViewModel, g: Gate.SelectUser) {
    AuthSheet {
        SheetTitle("Hangi profille devam edelim?", "Seçimin hatırlanır; Daha sekmesinden değiştirebilirsin.")
        ListGroup {
            g.users.forEachIndexed { i, u ->
                if (i > 0) Hairline(start = 18.dp)
                UserRow(u) { vm.selectUser(u) }
            }
        }
    }
}

@Composable
private fun UserRow(u: PauUser, onClick: () -> Unit) {
    Surface(onClick = onClick, color = Color.Transparent) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(capitalizeTr(u.branchName.ifBlank { "Profil ${u.id}" }), style = MaterialTheme.typography.titleSmall)
                Text(roleName(u.subTypeId, u.typeId), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Sitedeki B7/Ah eşlemesiyle aynı. */
fun roleName(subTypeId: String, typeId: String): String {
    val sub = when (subTypeId) {
        "1" -> "Akademik personel"
        "2" -> "İdari personel"
        "3" -> "Lisansüstü öğretim elemanı"
        "4" -> "Öğrenci"
        "5" -> "Lisansüstü öğrenci"
        "6" -> "Hazırlık sınıfı öğrencisi"
        "7" -> "Çift anadal öğrencisi"
        "8" -> "Çift anadal mezunu"
        "9" -> "Diş hekimliği öğrencisi"
        "10" -> "Tıp öğrencisi"
        else -> null
    }
    return sub ?: when (typeId) { "1" -> "Öğrenci"; "2" -> "Personel"; else -> "Profil" }
}
