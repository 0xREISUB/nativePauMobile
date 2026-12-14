package com.kampus.pau.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import com.kampus.pau.data.PauUser
import com.kampus.pau.security.BioResult
import com.kampus.pau.security.authenticate
import com.kampus.pau.ui.AppViewModel
import com.kampus.pau.ui.Gate
import com.kampus.pau.ui.theme.Brand
import com.kampus.pau.ui.theme.BrandLight
import kotlinx.coroutines.launch

@Composable
private fun AuthScaffold(content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(BrandLight, Brand, Color(0xFF0B2A40))))
            .safeDrawingPadding()
            .imePadding(),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(56.dp))
            Box(
                Modifier.size(84.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) { Text("🎓", fontSize = 40.sp) }
            Spacer(Modifier.height(16.dp))
            Text("Kampüs", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text("PAÜ, hızlı ve sade", color = Color.White.copy(alpha = 0.75f), fontSize = 14.sp)
            Spacer(Modifier.height(36.dp))
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLowest, tonalElevation = 2.dp) {
                Column(Modifier.fillMaxWidth().padding(22.dp)) { content() }
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
fun LockScreen(vm: AppViewModel, g: Gate.Locked) {
    val activity = LocalContext.current as FragmentActivity
    val scope = rememberCoroutineScope()
    val busy = g.status != null

    fun prompt() = scope.launch {
        val cipher = vm.vault.decryptCipher()
        if (cipher == null) { vm.onUnlocked(null); return@launch }
        when (val r = activity.authenticate(cipher, "Kampüs'ü aç", vm.vault.username)) {
            is BioResult.Ok -> vm.onUnlocked(vm.vault.decrypt(r.cipher))
            is BioResult.Cancelled -> vm.unlockFailed(null)
            is BioResult.Failed -> vm.unlockFailed(r.message)
        }
    }

    // İlk açılışta parmak izini kendiliğinden sor.
    var asked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (!asked) { asked = true; prompt() } }

    AuthScaffold {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                vm.vault.username?.let { "Tekrar hoş geldin" } ?: "Kilitli",
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold,
            )
            vm.vault.username?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            Spacer(Modifier.height(24.dp))
            Box(
                Modifier
                    .size(88.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .clickable(enabled = !busy) { prompt() },
                contentAlignment = Alignment.Center,
            ) {
                if (busy) CircularProgressIndicator(Modifier.size(36.dp), strokeWidth = 3.dp)
                else Text("☝", fontSize = 40.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Spacer(Modifier.height(16.dp))
            Text(
                g.status ?: g.error ?: "Parmak izinle aç",
                color = if (g.error != null && g.status == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
            TextButton(onClick = vm::usePasswordInstead, enabled = !busy) { Text("Şifreyle giriş yap") }
        }
    }
}

@Composable
fun LoginScreen(vm: AppViewModel, g: Gate.Login) {
    var user by rememberSaveable(g.user) { mutableStateOf(g.user) }
    var pass by remember { mutableStateOf("") }
    AuthScaffold {
        Text("Giriş yap", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Text("Pusula kullanıcı adın ve şifrenle", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
        Spacer(Modifier.height(20.dp))
        OutlinedTextField(
            value = user, onValueChange = { user = it }, singleLine = true,
            label = { Text("Kullanıcı adı / öğrenci no") },
            leadingIcon = { Icon(Icons.Filled.Person, null) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = pass, onValueChange = { pass = it }, singleLine = true,
            label = { Text("Şifre") },
            leadingIcon = { Icon(Icons.Filled.Lock, null) },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { vm.submitLogin(user, pass) }),
            modifier = Modifier.fillMaxWidth(),
        )
        AnimatedVisibility(g.error != null) {
            Text(g.error.orEmpty(), color = MaterialTheme.colorScheme.error, fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp))
        }
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = { vm.submitLogin(user, pass) },
            enabled = !g.busy && user.isNotBlank() && pass.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) {
            if (g.busy) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
            else Text("Giriş yap", fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "Şifren sadece bu telefonda, parmak izinle kilitli olarak saklanır.",
            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
fun SmsScreen(vm: AppViewModel, g: Gate.Sms) {
    var code by rememberSaveable { mutableStateOf("") }
    AuthScaffold {
        Text("Cihaz doğrulama", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Text(
            "Bu uygulama yeni bir cihaz olarak görünüyor. Bir kereye mahsus SMS ile doğrulaman gerekiyor.",
            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp,
        )
        g.info?.let {
            Spacer(Modifier.height(10.dp))
            Text(it, color = MaterialTheme.colorScheme.primary, fontSize = 13.sp)
        }
        Spacer(Modifier.height(18.dp))
        if (!g.codeSent) {
            Button(onClick = vm::requestSms, enabled = !g.busy, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                if (g.busy) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                else Text("Doğrulama kodu gönder")
            }
        } else {
            OutlinedTextField(
                value = code,
                onValueChange = { v -> code = v.filter(Char::isDigit).take(6); if (code.length == 6) vm.submitSms(code) },
                singleLine = true, label = { Text("6 haneli kod") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { vm.submitSms(code) }),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(14.dp))
            Button(onClick = { vm.submitSms(code) }, enabled = !g.busy && code.length >= 4, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                if (g.busy) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                else Text("Doğrula")
            }
            TextButton(onClick = vm::requestSms, enabled = !g.busy) { Text("Kodu tekrar gönder") }
        }
        TextButton(onClick = vm::cancelSms) { Text("Geri dön") }
    }
}

@Composable
fun EnrollBioScreen(vm: AppViewModel, g: Gate.EnrollBio) {
    val activity = LocalContext.current as FragmentActivity
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf<String?>(null) }

    fun enroll() = scope.launch {
        val cipher = vm.vault.encryptCipher() ?: run { error = "Anahtar oluşturulamadı"; return@launch }
        when (val r = activity.authenticate(cipher, "Parmak izini kaydet", "Sonraki açılışlarda şifre sorulmayacak")) {
            is BioResult.Ok -> { vm.vault.save(r.cipher, g.user, g.pass); vm.enrollFinished() }
            is BioResult.Cancelled -> error = null
            is BioResult.Failed -> error = r.message
        }
    }
    LaunchedEffect(Unit) { enroll() }

    AuthScaffold {
        Text("Parmak iziyle aç", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Text(
            "Şifreni parmak izine bağlı şifrelenmiş olarak saklayalım. Oturum düştüğünde uygulama kendiliğinden yeniden giriş yapar.",
            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp,
        )
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp)) }
        Spacer(Modifier.height(20.dp))
        Button(onClick = { enroll() }, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Parmak izini kaydet") }
        TextButton(onClick = vm::enrollFinished, modifier = Modifier.fillMaxWidth()) { Text("Şimdi değil") }
    }
}

@Composable
fun SelectUserScreen(vm: AppViewModel, g: Gate.SelectUser) {
    AuthScaffold {
        Text("Profil seç", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Text("Seçimin hatırlanır, Daha sekmesinden değiştirebilirsin.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        Spacer(Modifier.height(16.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            g.users.forEach { u -> UserRow(u) { vm.selectUser(u) } }
        }
    }
}

@Composable
private fun UserRow(u: PauUser, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(u.branchName.ifBlank { "Profil ${u.id}" }, fontWeight = FontWeight.SemiBold)
                Text(roleName(u.subTypeId, u.typeId), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
            }
            Spacer(Modifier.width(8.dp))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
        }
    }
}

/** Sitedeki B7/Ah eşlemesiyle aynı. */
fun roleName(subTypeId: String, typeId: String): String {
    val type = when (typeId) { "1" -> "Öğrenci"; "2" -> "Personel"; else -> null }
    val sub = when (subTypeId) {
        "1" -> "Akademik Personel"
        "2" -> "İdari Personel"
        "3" -> "Lisansüstü Öğretim Elemanı"
        "4" -> "Normal Öğrenci"
        "5" -> "Lisansüstü Öğrenci"
        "6" -> "Hazırlık Sınıfı Öğrencisi"
        "7" -> "Çift Anadal, Öğrenci Aktif"
        "8" -> "Çift Anadal, Öğrenci Mezun"
        "9" -> "Diş Hekimliği Öğrencisi"
        "10" -> "Tıp Öğrencisi"
        else -> null
    }
    return listOfNotNull(type, sub).joinToString(" · ").ifBlank { "Profil" }
}
