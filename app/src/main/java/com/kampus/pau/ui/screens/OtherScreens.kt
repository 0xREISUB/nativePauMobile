package com.kampus.pau.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.background
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kampus.pau.data.Announcement
import com.kampus.pau.data.TR_DAYS
import com.kampus.pau.notify.PauNotificationListener
import com.kampus.pau.security.CredentialVault
import com.kampus.pau.ui.AppViewModel
import com.kampus.pau.ui.HomeData
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
private fun ScreenTitle(text: String, sub: String? = null) {
    Column(Modifier.padding(top = 18.dp, bottom = 8.dp)) {
        Text(text, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        sub?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp) }
    }
}

// ---------------- Program ----------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen(vm: AppViewModel, data: HomeData) {
    val today = todayTrName()
    val days = (TR_DAYS.take(5) + data.courses.map { it.day }.filter { it in TR_DAYS }).distinct().sortedBy { TR_DAYS.indexOf(it) }
    var day by rememberSaveable { mutableStateOf(if (today in days) today else days.first()) }
    val seg by vm.scheduleSeg.collectAsStateWithLifecycle()
    val list = data.courses.filter { it.day.equals(day, true) }
    val now = LocalTime.now().let { it.hour * 60 + it.minute }
    val nowDt = LocalDateTime.now()
    val upcoming = data.exams.filter { (it.end ?: it.start)?.isAfter(nowDt) != false }
    val dated = upcoming.count { it.start != null }
    val past = data.exams.filter { (it.end ?: it.start)?.isAfter(nowDt) == false }.reversed()

    PullToRefreshBox(isRefreshing = data.refreshing, onRefresh = { vm.refreshAll() }, modifier = Modifier.fillMaxSize()) {
        LazyColumn(contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 24.dp), modifier = Modifier.fillMaxSize()) {
            item { ScreenTitle("Program", if (seg == 0) "${data.courses.size} ders saati / hafta" else if (dated > 0) "$dated yaklaşan sınav" else "Yaklaşan sınavların tarihi henüz ilan edilmedi") }
            item {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                    listOf("Haftalık", "Sınavlar").forEachIndexed { i, label ->
                        SegmentedButton(selected = seg == i, onClick = { vm.setScheduleSeg(i) }, shape = SegmentedButtonDefaults.itemShape(i, 2)) {
                            Text(if (i == 1 && upcoming.isNotEmpty()) "$label · ${upcoming.size}" else label)
                        }
                    }
                }
            }
            if (seg == 0) {
                item {
                    Row(Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        days.forEach { d ->
                            val count = data.courses.count { it.day.equals(d, true) }
                            FilterChip(
                                selected = d == day, onClick = { day = d },
                                label = { Text(if (count > 0) "${shortDay(d)} · $count" else shortDay(d)) },
                            )
                        }
                    }
                }
                when {
                    data.coursesError != null && data.courses.isEmpty() -> item { EmptyNote("Program alınamadı: ${data.coursesError}") }
                    list.isEmpty() -> item { EmptyNote(if (data.coursesLoading) "Yükleniyor…" else "$day günü ders yok.") }
                    else -> items(list, key = { it.code + it.start }) { c -> TimelineRow(c, now, isToday = day == today) }
                }
            } else {
                when {
                    data.examsError != null && data.exams.isEmpty() -> item { EmptyNote("Sınav programı alınamadı: ${data.examsError}") }
                    data.exams.isEmpty() -> item { EmptyNote("İlan edilmiş sınav yok.") }
                    else -> {
                        if (upcoming.isEmpty()) item { EmptyNote("Yaklaşan sınav yok.") }
                        items(upcoming, key = { "u-" + it.course + it.exam + it.start }) { ExamSlotRow(it, past = false) }
                        if (past.isNotEmpty()) {
                            item { SectionTitle("Geçmiş sınavlar") }
                            items(past, key = { "p-" + it.course + it.exam + it.start }) { ExamSlotRow(it, past = true) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ExamSlotRow(e: com.kampus.pau.data.ExamSlot, past: Boolean) {
    val start = e.start
    val days = start?.let { java.time.temporal.ChronoUnit.DAYS.between(LocalDate.now(), it.toLocalDate()) }
    val accent = when {
        past -> MaterialTheme.colorScheme.onSurfaceVariant
        days != null && days <= 2 -> MaterialTheme.colorScheme.error
        days != null && days <= 7 -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.primary
    }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest, shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).alpha(if (past) 0.55f else 1f),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(
                Modifier.width(56.dp).clip(MaterialTheme.shapes.small).background(accent.copy(alpha = 0.12f)).padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(start?.dayOfMonth?.toString() ?: "—", color = accent, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                Text(start?.format(DateTimeFormatter.ofPattern("MMM", TR))?.uppercase(TR) ?: "", color = accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Text(start?.let { TR_SHORT_DAYS[it.dayOfWeek.value - 1] } ?: "", color = accent, fontSize = 11.sp)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(capitalizeTr(e.course.ifBlank { e.exam }), fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (e.exam.isNotBlank() && e.course.isNotBlank()) Text(capitalizeTr(e.exam), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                val time = start?.let { s ->
                    val hm = DateTimeFormatter.ofPattern("HH:mm")
                    if (s.hour == 0 && s.minute == 0) null else s.format(hm) + (e.end?.let { " – " + it.format(hm) } ?: "")
                }
                val line = if (start == null) "Tarih henüz ilan edilmedi"
                else listOfNotNull(time, e.location.ifBlank { null }).joinToString(" · ")
                if (line.isNotEmpty()) Text(line, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (!past && days != null) {
                Spacer(Modifier.width(8.dp))
                Text(
                    when (days) { 0L -> "Bugün"; 1L -> "Yarın"; else -> "$days gün" },
                    color = accent, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                )
            }
        }
    }
}

// ---------------- Yemek ----------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoodScreen(vm: AppViewModel, data: HomeData) {
    val today = LocalDate.now()
    val monday = today.with(DayOfWeek.MONDAY)
    val dates = data.food.map { it.date }.distinct().filter { it >= monday }.sorted()
    var sel by remember(dates) { mutableStateOf(dates.firstOrNull { it >= today } ?: dates.lastOrNull()) }
    val preferred by vm.preferredHall.collectAsStateWithLifecycle()
    val ofDay = data.food.filter { it.date == sel }
    val halls = ofDay.map { it.hall }.distinct().sortedBy { if (it == "Yemekhane") "" else it }
    val hall = if (preferred in halls) preferred else halls.firstOrNull()
    val items = ofDay.filter { it.hall == hall }.sortedBy { it.order }
    val fmt = DateTimeFormatter.ofPattern("d MMM", TR)

    PullToRefreshBox(isRefreshing = data.refreshing, onRefresh = { vm.refreshAll() }, modifier = Modifier.fillMaxSize()) {
        LazyColumn(contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 24.dp), modifier = Modifier.fillMaxSize()) {
            item { ScreenTitle("Yemek listesi", "Öğle menüsü") }
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    dates.forEach { d ->
                        FilterChip(
                            selected = d == sel, onClick = { sel = d },
                            label = { Text(if (d == today) "Bugün" else "${TR_SHORT_DAYS[d.dayOfWeek.value - 1]} ${d.format(fmt)}") },
                        )
                    }
                }
            }
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    halls.forEach { h -> FilterChip(selected = h == hall, onClick = { vm.setHall(h) }, label = { Text(h) }) }
                }
            }
            item {
                if (dates.isEmpty()) EmptyNote("Menü yüklenmedi.") else LunchCard(items)
            }
        }
    }
}

// ---------------- Duyurular ----------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewsScreen(vm: AppViewModel, data: HomeData) {
    PullToRefreshBox(isRefreshing = data.refreshing, onRefresh = { vm.refreshAll() }, modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item { ScreenTitle("Duyurular") }
            if (data.news.isEmpty()) item { EmptyNote("Duyuru yok.") }
            items(data.news, key = { it.id }) { a -> NewsRow(a) { vm.openWeb("/haberler/annoncement/${a.id}") } }
        }
    }
}

@Composable
fun NewsRow(a: Announcement, onClick: () -> Unit) {
    Surface(onClick = onClick, color = MaterialTheme.colorScheme.surfaceContainerLowest, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(a.source, color = MaterialTheme.colorScheme.primary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                a.date?.let { Text(relative(it), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp) }
            }
            Spacer(Modifier.height(4.dp))
            Text(a.title, maxLines = 3, overflow = TextOverflow.Ellipsis, fontSize = 15.sp)
        }
    }
}

private fun relative(t: LocalDateTime): String {
    val d = Duration.between(t, LocalDateTime.now())
    return when {
        d.toMinutes() < 60 -> "${d.toMinutes().coerceAtLeast(1)} dk önce"
        d.toHours() < 24 -> "${d.toHours()} sa önce"
        d.toDays() < 7 -> "${d.toDays()} gün önce"
        else -> t.format(DateTimeFormatter.ofPattern("d MMM", TR))
    }
}

// ---------------- Daha ----------------

@Composable
fun MoreScreen(vm: AppViewModel, data: HomeData) {
    val ctx = LocalContext.current
    val tick = rememberResumeTick()
    val listenerOn = remember(tick) { PauNotificationListener.isEnabled(ctx) }
    var bioSaved by remember(tick) { mutableStateOf(vm.vault.hasCredentials) }
    var confirmLogout by remember { mutableStateOf(false) }
    val name = data.profile?.name?.ifBlank { null } ?: vm.repo.displayName
    val user = vm.repo.selectedUser

    LazyColumn(contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 24.dp), modifier = Modifier.fillMaxSize()) {
        item {
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLowest, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth().padding(top = 18.dp)) {
                Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Avatar(name, data.profile?.photo, 60.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(capitalizeTr(name), fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text(capitalizeTr(data.profile?.branch?.ifBlank { null } ?: user?.branchName.orEmpty()), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                        if (user != null) Text(roleName(user.subTypeId, user.typeId), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        if (vm.repo.email.isNotBlank()) Text(vm.repo.email, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    }
                }
            }
        }

        item { SectionTitle("Pusula") }
        item {
            Group {
                SettingRow(KIcons.School, "Web sürümünü aç", "Notlar, sınavlar ve diğer her şey") { vm.openWeb("/app") }
                HorizontalDivider()
                SettingRow(KIcons.Campaign, "Duyurular", null) { vm.openTab(com.kampus.pau.ui.Tab.News) }
                HorizontalDivider()
                SettingRow(Icons.Filled.Refresh, "Verileri yenile", null) { vm.refreshAll() }
                if (vm.repo.users.size > 1) {
                    HorizontalDivider()
                    SettingRow(Icons.Filled.Face, "Profil değiştir", user?.branchName) { vm.switchUser() }
                }
            }
        }

        item { SectionTitle("Güvenlik ve bildirim") }
        item {
            Group {
                SettingRow(
                    Icons.Filled.Notifications, "Bildirimden onay",
                    if (listenerOn) "Açık · resmi uygulamanın bildirimleri yakalanıyor" else "Kapalı · erişim vermek için dokun",
                ) { ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                HorizontalDivider()
                if (bioSaved) {
                    SettingRow(KIcons.Fingerprint, "Parmak izi kaydını sil", "Bir sonraki açılışta şifre sorulur") {
                        vm.forgetFingerprint(); bioSaved = false
                    }
                } else if (CredentialVault.canUseBiometric(ctx) && vm.hasPasswordInMemory) {
                    SettingRow(KIcons.Fingerprint, "Parmak iziyle açmayı etkinleştir", null) { vm.saveFingerprintLater() }
                } else {
                    SettingRow(KIcons.Fingerprint, "Parmak izi kayıtlı değil", "Çıkış yapıp şifreyle girince kaydedebilirsin") {}
                }
                HorizontalDivider()
                SettingRow(Icons.Filled.Info, "Cihaz kimliği", vm.repo.deviceId.take(8) + "…") {}
            }
        }

        item { SectionTitle("Hesap") }
        item {
            Group {
                SettingRow(Icons.AutoMirrored.Filled.ExitToApp, "Çıkış yap", null, danger = true) { confirmLogout = true }
            }
        }
    }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text("Çıkış yapılsın mı?") },
            text = { Text("Oturum kapanır ve kayıtlı parmak izi girişi silinir.") },
            confirmButton = { TextButton(onClick = { confirmLogout = false; vm.logout(forgetFingerprint = true) }) { Text("Çıkış yap") } },
            dismissButton = { TextButton(onClick = { confirmLogout = false }) { Text("Vazgeç") } },
        )
    }
}

@Composable
private fun Group(content: @Composable () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLowest, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
        Column { content() }
    }
}

@Composable
private fun SettingRow(icon: ImageVector, title: String, sub: String?, danger: Boolean = false, onClick: () -> Unit) {
    Surface(onClick = onClick, color = MaterialTheme.colorScheme.surfaceContainerLowest) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            val tint = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium)
                sub?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp) }
            }
            if (!danger) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun EmptyNote(text: String) {
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp))
}
