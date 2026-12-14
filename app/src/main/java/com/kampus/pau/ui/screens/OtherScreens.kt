package com.kampus.pau.ui.screens

import android.content.Intent
import android.provider.Settings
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kampus.pau.data.ExamSlot
import com.kampus.pau.data.TR_DAYS
import com.kampus.pau.notify.PauNotificationListener
import com.kampus.pau.security.CredentialVault
import com.kampus.pau.ui.AppViewModel
import com.kampus.pau.ui.HomeData
import com.kampus.pau.ui.Tab
import com.kampus.pau.ui.theme.numeral
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

// ---------------------------------------------------------------- Program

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
    val monday = LocalDate.now().with(DayOfWeek.MONDAY)
    val hours = data.courses.size

    PullToRefreshBox(isRefreshing = data.refreshing, onRefresh = { vm.refreshAll() }, modifier = Modifier.fillMaxSize()) {
        LazyColumn(contentPadding = PaddingValues(start = PAGE_PAD, end = PAGE_PAD, bottom = 32.dp), modifier = Modifier.fillMaxSize()) {
            item {
                ScreenHeader(
                    "Program",
                    when {
                        seg == 0 -> if (hours > 0) "Haftada $hours ders saati" else null
                        dated > 0 -> "Tarihi belli $dated sınav"
                        else -> "Sınav tarihleri henüz ilan edilmedi"
                    },
                )
            }
            item {
                TextTabs(
                    listOf("Haftalık", if (upcoming.isNotEmpty()) "Sınavlar (${upcoming.size})" else "Sınavlar"),
                    seg, vm::setScheduleSeg, Modifier.padding(bottom = 14.dp),
                )
            }
            if (seg == 0) {
                item {
                    DayStrip(
                        cells = days.map { d ->
                            val date = monday.plusDays(TR_DAYS.indexOf(d).toLong())
                            DayCell(shortDay(d), date.dayOfMonth.toString(), data.courses.count { it.day.equals(d, true) }, muted = date.isBefore(LocalDate.now()))
                        },
                        selected = days.indexOf(day).coerceAtLeast(0),
                        onSelect = { day = days[it] },
                        modifier = Modifier.padding(bottom = 18.dp),
                    )
                }
                when {
                    data.coursesError != null && data.courses.isEmpty() -> item { EmptyNote("Program alınamadı: ${data.coursesError}") }
                    list.isEmpty() -> item { EmptyNote(if (data.coursesLoading) "Program yükleniyor." else "$day günü dersin yok.") }
                    else -> itemsIndexed(list, key = { _, c -> c.code + c.start }) { i, c ->
                        TimelineRow(c, now, isToday = day == today, isFirst = i == 0, isLast = i == list.lastIndex)
                    }
                }
            } else {
                when {
                    data.examsError != null && data.exams.isEmpty() -> item { EmptyNote("Sınav programı alınamadı: ${data.examsError}") }
                    data.exams.isEmpty() -> item { EmptyNote("İlan edilmiş sınav yok.") }
                    else -> {
                        item {
                            if (upcoming.isEmpty()) EmptyNote("Yaklaşan sınavın yok.")
                            else ListGroup {
                                upcoming.forEachIndexed { i, e -> if (i > 0) Hairline(84.dp); ExamSlotRow(e, past = false) }
                            }
                        }
                        if (past.isNotEmpty()) {
                            item { SectionTitle("Geçmiş sınavlar") }
                            item {
                                ListGroup {
                                    past.forEachIndexed { i, e -> if (i > 0) Hairline(84.dp); ExamSlotRow(e, past = true) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Takvim yaprağı gibi tarih sütunu; renk, sınava kalan süreye göre koyulaşır. */
@Composable
fun ExamSlotRow(e: ExamSlot, past: Boolean) {
    val start = e.start
    val days = start?.let { ChronoUnit.DAYS.between(LocalDate.now(), it.toLocalDate()) }
    val accent = when {
        past || start == null -> MaterialTheme.colorScheme.onSurfaceVariant
        days != null && days <= 2 -> MaterialTheme.colorScheme.error
        days != null && days <= 7 -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.primary
    }
    Row(
        Modifier.fillMaxWidth().alpha(if (past) 0.55f else 1f).padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Column(Modifier.width(50.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(start?.dayOfMonth?.toString() ?: "–", style = numeral(30), color = accent)
            Text(
                start?.let { "${it.format(DateTimeFormatter.ofPattern("MMM", TR))} ${TR_SHORT_DAYS[it.dayOfWeek.value - 1]}" } ?: "tarih yok",
                style = MaterialTheme.typography.labelMedium, color = accent,
            )
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(capitalizeTr(e.course.ifBlank { e.exam }), style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (e.exam.isNotBlank() && e.course.isNotBlank()) {
                Text(capitalizeTr(e.exam), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val hm = DateTimeFormatter.ofPattern("HH:mm")
            val time = start?.takeUnless { it.hour == 0 && it.minute == 0 }?.let { s -> s.format(hm) + (e.end?.let { " – " + it.format(hm) } ?: "") }
            when {
                start == null -> Text("Tarih henüz ilan edilmedi", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                else -> Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                    time?.let { Text(it, style = numeral(15, FontWeight.Medium), color = MaterialTheme.colorScheme.onSurface) }
                    if (e.location.isNotBlank()) {
                        if (time != null) Spacer(Modifier.width(10.dp))
                        Text(e.location, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        if (!past && days != null) {
            Spacer(Modifier.width(10.dp))
            Text(
                when (days) { 0L -> "Bugün"; 1L -> "Yarın"; else -> "$days gün" },
                style = MaterialTheme.typography.labelLarge, color = accent,
            )
        }
    }
}

// ---------------------------------------------------------------- Yemek

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoodScreen(vm: AppViewModel, data: HomeData) {
    val today = LocalDate.now()
    val monday = today.with(DayOfWeek.MONDAY)
    val dates = data.food.map { it.date }.distinct().filter { it >= monday }.sorted().take(7)
    var sel by remember(dates) { mutableStateOf(dates.firstOrNull { it >= today } ?: dates.lastOrNull()) }
    val preferred by vm.preferredHall.collectAsStateWithLifecycle()
    val ofDay = data.food.filter { it.date == sel }
    val halls = ofDay.map { it.hall }.distinct().sortedBy { if (it == "Yemekhane") "" else it }
    val hall = if (preferred in halls) preferred else halls.firstOrNull()
    val items = ofDay.filter { it.hall == hall }.sortedBy { it.order }

    PullToRefreshBox(isRefreshing = data.refreshing, onRefresh = { vm.refreshAll() }, modifier = Modifier.fillMaxSize()) {
        LazyColumn(contentPadding = PaddingValues(start = PAGE_PAD, end = PAGE_PAD, bottom = 32.dp), modifier = Modifier.fillMaxSize()) {
            item {
                ScreenHeader(
                    "Yemek",
                    sel?.let { if (it == today) "Bugünün öğle menüsü" else it.format(DateTimeFormatter.ofPattern("d MMMM EEEE", TR)) + " öğle menüsü" },
                )
            }
            if (dates.isEmpty()) {
                item { EmptyNote(if (data.refreshing) "Menü yükleniyor." else "Bu hafta için menü yayımlanmamış.") }
                return@LazyColumn
            }
            item {
                DayStrip(
                    cells = dates.map { DayCell(TR_SHORT_DAYS[it.dayOfWeek.value - 1], it.dayOfMonth.toString(), muted = it.isBefore(today)) },
                    selected = dates.indexOf(sel).coerceAtLeast(0),
                    onSelect = { sel = dates[it] },
                )
            }
            if (halls.size > 1) item { PillChoices(halls, hall, vm::setHall, Modifier.padding(top = 16.dp)) }
            item { Spacer(Modifier.height(16.dp)); MenuList(items) }
        }
    }
}

// ---------------------------------------------------------------- Duyurular

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewsScreen(vm: AppViewModel, data: HomeData) {
    PullToRefreshBox(isRefreshing = data.refreshing, onRefresh = { vm.refreshAll() }, modifier = Modifier.fillMaxSize()) {
        LazyColumn(contentPadding = PaddingValues(start = PAGE_PAD, end = PAGE_PAD, bottom = 32.dp), modifier = Modifier.fillMaxSize()) {
            item { ScreenHeader("Duyurular") }
            item {
                if (data.news.isEmpty()) EmptyNote("Şu an duyuru yok.")
                else ListGroup {
                    data.news.forEachIndexed { i, a ->
                        if (i > 0) Hairline(18.dp)
                        NewsRow(a) { vm.openWeb("/haberler/annoncement/${a.id}") }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Daha

@Composable
fun MoreScreen(vm: AppViewModel, data: HomeData) {
    val ctx = LocalContext.current
    val tick = rememberResumeTick()
    val listenerOn = remember(tick) { PauNotificationListener.isEnabled(ctx) }
    var bioSaved by remember(tick) { mutableStateOf(vm.vault.hasCredentials) }
    var confirmLogout by remember { mutableStateOf(false) }
    val name = data.profile?.name?.ifBlank { null } ?: vm.repo.displayName
    val user = vm.repo.selectedUser
    val inset = 56.dp

    LazyColumn(contentPadding = PaddingValues(start = PAGE_PAD, end = PAGE_PAD, bottom = 32.dp), modifier = Modifier.fillMaxSize()) {
        item {
            Row(Modifier.fillMaxWidth().padding(top = 28.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Avatar(name, data.profile?.photo, 64.dp)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(capitalizeTr(name), style = MaterialTheme.typography.titleLarge)
                    val branch = data.profile?.branch?.ifBlank { null } ?: user?.branchName.orEmpty()
                    if (branch.isNotBlank()) Text(capitalizeTr(branch), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (user != null) Text(roleName(user.subTypeId, user.typeId), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        item { SectionTitle("Pusula") }
        item {
            ListGroup {
                SettingRow(KIcons.Terrace, "Web sürümünü aç", "Burada olmayan her şey için") { vm.openWeb("/app") }
                Hairline(inset)
                SettingRow(KIcons.Campaign, "Duyurular", null) { vm.openTab(Tab.News) }
                Hairline(inset)
                SettingRow(Icons.Filled.Refresh, "Verileri yenile", null) { vm.refreshAll() }
                if (vm.repo.users.size > 1) {
                    Hairline(inset)
                    SettingRow(Icons.Filled.Face, "Profil değiştir", user?.branchName?.let(::capitalizeTr)) { vm.switchUser() }
                }
            }
        }

        if (vm.eds.site > 0) {
            item { SectionTitle("EDS") }
            item {
                ListGroup {
                    SettingRow(KIcons.Book, "EDS'yi web'de aç", "eds.pau.edu.tr/${vm.eds.site}") { vm.openEdsUrl("${vm.eds.base}/my/") }
                    Hairline(inset)
                    var auto by remember { mutableStateOf(vm.eds.autoApprove) }
                    SettingRow(
                        KIcons.Fingerprint, "EDS girişlerini otomatik onayla",
                        when {
                            !auto -> "Kapalı: her EDS girişinde Mobil Onay sorulur"
                            vm.eds.approvalHash == null -> "Açık: ilk EDS girişini elle onaylayınca devreye girer"
                            else -> "Açık: yalnızca bu telefondaki Kampüs girişleri"
                        },
                        chevron = false,
                        trailing = { androidx.compose.material3.Switch(checked = auto, onCheckedChange = { auto = it; vm.eds.autoApprove = it }) },
                    ) { auto = !auto; vm.eds.autoApprove = auto }
                    Hairline(inset)
                    SettingRow(Icons.AutoMirrored.Filled.ExitToApp, "EDS bağlantısını kaldır", "Kaydedilen oturum ve veriler silinir", chevron = false) { vm.disconnectEds() }
                }
            }
        }

        item { SectionTitle("Güvenlik ve bildirim") }
        item {
            ListGroup {
                SettingRow(
                    Icons.Filled.Notifications, "Bildirimden onay",
                    if (listenerOn) "Açık: onay bildirimleri yakalanıyor" else "Kapalı: erişim vermek için dokun",
                ) { ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                Hairline(inset)
                when {
                    bioSaved -> SettingRow(KIcons.Fingerprint, "Parmak izi kaydını sil", "Sonraki açılışta şifre sorulur") {
                        vm.forgetFingerprint(); bioSaved = false
                    }
                    CredentialVault.canUseBiometric(ctx) && vm.hasPasswordInMemory ->
                        SettingRow(KIcons.Fingerprint, "Parmak iziyle açmayı etkinleştir", null) { vm.saveFingerprintLater() }
                    else -> SettingRow(KIcons.Fingerprint, "Parmak izi kayıtlı değil", "Çıkış yapıp şifreyle girince kaydedebilirsin", chevron = false) {}
                }
                Hairline(inset)
                SettingRow(Icons.Filled.Info, "Cihaz kimliği", vm.repo.deviceId.take(8), chevron = false) {}
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
        item {
            ListGroup {
                SettingRow(Icons.AutoMirrored.Filled.ExitToApp, "Çıkış yap", null, danger = true, chevron = false) { confirmLogout = true }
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
private fun SettingRow(
    icon: ImageVector, title: String, sub: String?,
    danger: Boolean = false, chevron: Boolean = true,
    trailing: (@Composable () -> Unit)? = null, onClick: () -> Unit,
) {
    Surface(onClick = onClick, color = Color.Transparent) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            val tint = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                sub?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            trailing?.invoke()
            if (chevron) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.outline)
        }
    }
}

@Composable
fun EmptyNote(text: String) {
    Text(
        text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
    )
}
