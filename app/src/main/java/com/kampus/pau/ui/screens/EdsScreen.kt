package com.kampus.pau.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kampus.pau.data.EdsCourse
import com.kampus.pau.data.EdsEvent
import com.kampus.pau.data.EdsItem
import com.kampus.pau.ui.AppViewModel
import com.kampus.pau.ui.EdsCourseUi
import com.kampus.pau.ui.EdsStatus
import com.kampus.pau.ui.EdsUi
import com.kampus.pau.ui.HomeData
import com.kampus.pau.ui.theme.numeral
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EdsScreen(vm: AppViewModel, data: HomeData) {
    val ui = data.eds
    val d = ui.data
    LaunchedEffect(Unit) { if (ui.status == EdsStatus.Idle || ui.status == EdsStatus.Expired) vm.refreshEds() }

    PullToRefreshBox(
        isRefreshing = ui.status == EdsStatus.Loading && d != null,
        onRefresh = { vm.refreshEds() },
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(contentPadding = PaddingValues(start = PAGE_PAD, end = PAGE_PAD, bottom = 32.dp), modifier = Modifier.fillMaxSize()) {
            item { ScreenHeader("EDS", subtitleFor(ui, vm.eds.site)) }

            if (ui.status == EdsStatus.NotConnected) {
                item { ConnectIntro(vm) }
                return@LazyColumn
            }
            statusBanner(ui)?.let { (text, button) ->
                item { StatusBanner(text, button, ui.status == EdsStatus.Connecting) { vm.connectEds(visible = ui.status != EdsStatus.Expired) } }
            }
            if (d == null) {
                item { EmptyNote(if (ui.status == EdsStatus.Loading) "EDS yükleniyor." else "Henüz EDS verisi yok.") }
                return@LazyColumn
            }

            if (d.unread > 0) item {
                Surface(
                    onClick = { vm.openEdsUrl("${vm.eds.base}/message/output/popup/notifications.php") },
                    color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Notifications, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            "${d.unread} okunmamış EDS bildirimi", style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.weight(1f),
                        )
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                }
            }

            val upcoming = d.events.filter { !it.due.isBefore(LocalDateTime.now().minusDays(1)) }
            item {
                SectionTitle("Yaklaşan", trailing = {
                    if (upcoming.isNotEmpty()) Text("${upcoming.size}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                })
            }
            item {
                if (upcoming.isEmpty()) Text(
                    "Teslim tarihi yaklaşan ödev ya da etkinlik yok.", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp),
                ) else ListGroup {
                    upcoming.forEachIndexed { i, e -> if (i > 0) Hairline(84.dp); EdsEventRow(e) { vm.openEdsUrl(e.url) } }
                }
            }

            val byTerm = d.courses.groupBy { it.term }.toList().sortedByDescending { EdsCourse.termKey(it.first) }
            byTerm.firstOrNull()?.let { (term, list) ->
                item { SectionTitle(term.ifBlank { "Dersler" }) }
                item { CourseList(list) { vm.openEdsCourse(it) } }
            }
            val older = byTerm.drop(1)
            if (older.isNotEmpty()) {
                item {
                    var open by rememberSaveable { mutableStateOf(false) }
                    Column {
                        Surface(onClick = { open = !open }, color = Color.Transparent, modifier = Modifier.padding(top = 22.dp)) {
                            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("Önceki dönemler", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                Text("${older.sumOf { it.second.size }} ders", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Icon(if (open) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (open) older.forEach { (term, list) ->
                            Text(term, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
                            CourseList(list) { vm.openEdsCourse(it) }
                        }
                    }
                }
            }
        }
    }
}

private fun subtitleFor(ui: EdsUi, site: Int): String? = when (ui.status) {
    EdsStatus.NotConnected -> "Moodle derslerin, ödevlerin ve dosyaların"
    EdsStatus.Connecting -> "Pusula üzerinden bağlanıyor"
    EdsStatus.Loading -> "Güncelleniyor"
    else -> ui.data?.fetchedAt?.takeIf { it > 0 }?.let {
        val t = LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(it), java.time.ZoneId.systemDefault())
        "EDS $site, " + (if (t.toLocalDate() == LocalDate.now()) "bugün " + t.format(DateTimeFormatter.ofPattern("HH:mm")) else t.format(DateTimeFormatter.ofPattern("d MMM HH:mm", TR))) + " güncellendi"
    }
}

private fun statusBanner(ui: EdsUi): Pair<String, String?>? = when (ui.status) {
    EdsStatus.Connecting -> "EDS oturumu yenileniyor. Pusula Mobil Onay isterse bildirimden onayla." to null
    EdsStatus.Expired -> "EDS oturumu sona erdi. Gösterilenler son kaydedilen bilgiler." to "Yeniden bağlan"
    EdsStatus.NeedsUser -> "Otomatik giriş tamamlanamadı. Cloudflare doğrulaması ya da Mobil Onay bekliyor olabilir." to "Girişi göster"
    EdsStatus.Error -> (ui.error ?: "EDS'ye ulaşılamadı.") to "Tekrar dene"
    else -> null
}

@Composable
private fun StatusBanner(text: String, button: String?, busy: Boolean, onClick: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (busy) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onTertiaryContainer)
                Spacer(Modifier.width(12.dp))
            }
            Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.weight(1f).padding(vertical = 4.dp))
            button?.let { TextButton(onClick = onClick) { Text(it, color = MaterialTheme.colorScheme.onTertiaryContainer) } }
        }
    }
}

@Composable
private fun ConnectIntro(vm: AppViewModel) {
    ListGroup {
        Column(Modifier.padding(20.dp)) {
            Text("EDS'yi Kampüs'e bağla", style = MaterialTheme.typography.titleMedium)
            Text(
                "Derslerin, teslim tarihleri ve ders dosyaları burada görünür; dosyalar doğrudan indirilir. " +
                    "Bağlanmak için Pusula'ya bir kez giriş yapılır. Parmak iziyle açtıysan şifren otomatik doldurulur.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp, bottom = 16.dp),
            )
            Text(
                "Not: Pusula girişi, açık olan diğer Pusula oturumlarını kapatabilir. Oturum yaklaşık 2 saat hareketsiz kalınca düşer ve EDS sekmesine girdiğinde yeniden açılır.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 16.dp),
            )
            Button(onClick = { vm.connectEds(visible = true) }, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth().height(50.dp)) {
                Text("EDS'yi bağla")
            }
        }
    }
}

@Composable
private fun CourseList(list: List<EdsCourse>, onOpen: (EdsCourse) -> Unit) {
    ListGroup {
        list.forEachIndexed { i, c ->
            if (i > 0) Hairline(18.dp)
            Surface(onClick = { onOpen(c) }, color = Color.Transparent) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 15.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(capitalizeTr(c.name), style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.outline)
                }
            }
        }
    }
}

/** Teslim tarihi satırı: sınav satırıyla aynı takvim yaprağı dili. */
@Composable
fun EdsEventRow(e: EdsEvent, onClick: () -> Unit) {
    val days = ChronoUnit.DAYS.between(LocalDate.now(), e.due.toLocalDate())
    val late = e.overdue || e.due.isBefore(LocalDateTime.now())
    val accent = when {
        late -> MaterialTheme.colorScheme.error
        days <= 1 -> MaterialTheme.colorScheme.error
        days <= 4 -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.primary
    }
    Surface(onClick = onClick, color = Color.Transparent) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.width(50.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(e.due.dayOfMonth.toString(), style = numeral(30), color = accent)
                Text(
                    "${e.due.format(DateTimeFormatter.ofPattern("MMM", TR))} ${TR_SHORT_DAYS[e.due.dayOfWeek.value - 1]}",
                    style = MaterialTheme.typography.labelMedium, color = accent,
                )
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(capitalizeTr(e.name), style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (e.course.isNotBlank()) Text(capitalizeTr(e.course), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                    Text(e.due.format(DateTimeFormatter.ofPattern("HH:mm")), style = numeral(15, FontWeight.Medium))
                    e.action?.let {
                        Spacer(Modifier.width(10.dp))
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            Spacer(Modifier.width(10.dp))
            Text(
                when {
                    late -> "Gecikti"
                    days == 0L -> "Bugün"
                    days == 1L -> "Yarın"
                    else -> "$days gün"
                },
                style = MaterialTheme.typography.labelLarge, color = accent,
            )
        }
    }
}

// ---------------------------------------------------------------- Ders içeriği

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EdsCourseScreen(vm: AppViewModel, ui: EdsCourseUi) {
    BackHandler { vm.closeEdsCourse() }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            TopAppBar(
                title = { Text(capitalizeTr(ui.course.name), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = vm::closeEdsCourse) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri") } },
                actions = { TextButton(onClick = { vm.openEdsUrl(ui.course.url) }) { Text("Web'de aç") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                windowInsets = androidx.compose.foundation.layout.WindowInsets(0),
            )
            LazyColumn(contentPadding = PaddingValues(start = PAGE_PAD, end = PAGE_PAD, bottom = 32.dp), modifier = Modifier.fillMaxSize()) {
                if (ui.course.term.isNotBlank()) item {
                    Text(ui.course.term, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                when {
                    ui.loading -> item {
                        Row(Modifier.padding(vertical = 28.dp), verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(12.dp))
                            Text("Ders içeriği yükleniyor", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    ui.error != null -> item { EmptyNote(ui.error) }
                    ui.sections.isNullOrEmpty() -> item { EmptyNote("Bu derse henüz içerik eklenmemiş.") }
                    else -> ui.sections.forEach { s ->
                        item {
                            Column {
                                SectionTitle(s.title.ifBlank { "Bölüm" })
                                if (s.summary.isNotBlank()) Text(
                                    s.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 4, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(bottom = 8.dp),
                                )
                                if (s.items.isNotEmpty()) ListGroup {
                                    s.items.forEachIndexed { i, it -> if (i > 0) Hairline(56.dp); ItemRow(it) { vm.openEdsItem(it) } }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun iconFor(type: String): ImageVector = when (type) {
    "resource" -> KIcons.File
    "folder" -> KIcons.Folder
    "url" -> KIcons.Link
    "assign" -> Icons.Filled.Create
    "quiz" -> Icons.Filled.CheckCircle
    "forum" -> KIcons.Campaign
    "page", "book" -> Icons.AutoMirrored.Filled.List
    else -> Icons.Filled.Info
}

private fun typeName(type: String): String? = when (type) {
    "resource" -> "Dosya"
    "folder" -> "Klasör"
    "url" -> "Bağlantı"
    "assign" -> "Ödev"
    "quiz" -> "Sınav"
    "forum" -> "Forum"
    "page" -> "Sayfa"
    "book" -> "Kitap"
    else -> null
}

@Composable
private fun ItemRow(item: EdsItem, onClick: () -> Unit) {
    Surface(onClick = onClick, enabled = item.url != null, color = Color.Transparent) {
        Row(
            Modifier.fillMaxWidth().alpha(if (item.url != null) 1f else 0.5f).padding(horizontal = 18.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(iconFor(item.type), null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(item.name, style = MaterialTheme.typography.bodyLarge, maxLines = 3, overflow = TextOverflow.Ellipsis)
                val sub = listOfNotNull(typeName(item.type), item.note.ifBlank { null }).joinToString(", ")
                if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
