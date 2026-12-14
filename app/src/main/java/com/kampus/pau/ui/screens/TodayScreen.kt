package com.kampus.pau.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kampus.pau.data.Announcement
import com.kampus.pau.data.Approval
import com.kampus.pau.data.Course
import com.kampus.pau.data.ExamGrade
import com.kampus.pau.data.Food
import com.kampus.pau.notify.PauNotificationListener
import com.kampus.pau.ui.AppViewModel
import com.kampus.pau.ui.HomeData
import com.kampus.pau.ui.Tab
import com.kampus.pau.ui.theme.numeral
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

val PAGE_PAD = 20.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(vm: AppViewModel, data: HomeData) {
    val ctx = LocalContext.current
    val tick = rememberResumeTick()
    val listenerOn = remember(tick) { PauNotificationListener.isEnabled(ctx) }
    val notifOn = remember(tick) { ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val hall by vm.preferredHall.collectAsStateWithLifecycle()

    // Saat değiştikçe "şimdi/sıradaki" kartı tazelensin.
    var nowMin by remember { mutableLongStateOf(nowMinutes()) }
    LaunchedEffect(Unit) { while (true) { delay(20_000); nowMin = nowMinutes() } }

    val todays = data.courses.filter { it.day.equals(todayTrName(), ignoreCase = true) }
    val name = data.profile?.name?.ifBlank { null } ?: vm.repo.displayName
    val fresh = data.grades?.exams.orEmpty().filter { it.isNew(3) }
    val nowDt = LocalDateTime.now()
    val nextExam = data.exams.firstOrNull { x -> x.start?.let { it.isAfter(nowDt) && it.isBefore(nowDt.plusDays(14)) } == true }
    val lunch = todaysLunch(data.food, hall)

    PullToRefreshBox(isRefreshing = data.refreshing, onRefresh = { vm.refreshAll() }, modifier = Modifier.fillMaxSize()) {
        LazyColumn(contentPadding = PaddingValues(start = PAGE_PAD, end = PAGE_PAD, bottom = 32.dp), modifier = Modifier.fillMaxSize()) {
            item { Greeting(name, data.profile?.photo) { vm.openTab(Tab.More) } }

            item {
                AnimatedVisibility(data.approval != null) {
                    data.approval?.let { ApprovalCard(it, data.approvalBusy, vm::respondApproval) }
                }
            }

            item {
                NowCard(todays, nowMin.toInt(), data.coursesLoading && data.courses.isEmpty(), data.coursesError.takeIf { data.courses.isEmpty() })
            }

            if (!notifOn || !listenerOn) item {
                SetupNotice(
                    notifOn, listenerOn,
                    onNotif = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                    onListener = { ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
                )
            }

            if (fresh.isNotEmpty()) {
                item {
                    SectionTitle(if (fresh.size == 1) "Yeni not" else "Yeni notlar", trailing = {
                        TextButton(onClick = { vm.openTab(Tab.Grades) }) { Text("Notlar") }
                    })
                }
                item { ListGroup { fresh.take(3).forEachIndexed { i, e -> if (i > 0) Hairline(18.dp); FreshGradeRow(e) } } }
            }

            val dueSoon = data.eds.data?.events.orEmpty().filter {
                !it.due.isBefore(nowDt.minusHours(12)) && it.due.isBefore(nowDt.plusDays(10))
            }
            if (dueSoon.isNotEmpty()) {
                item { SectionTitle("Yaklaşan ödevler", trailing = { TextButton(onClick = vm::openTabEds) { Text("EDS") } }) }
                item { ListGroup { dueSoon.take(4).forEachIndexed { i, e -> if (i > 0) Hairline(84.dp); EdsEventRow(e) { vm.openEdsUrl(e.url) } } } }
            }

            if (nextExam != null) {
                item { SectionTitle("Yaklaşan sınav", trailing = { TextButton(onClick = vm::openExams) { Text("Tüm sınavlar") } }) }
                item { ListGroup { ExamSlotRow(nextExam, past = false) } }
            }

            if (todays.isNotEmpty()) {
                item {
                    SectionTitle("Bugünkü dersler", trailing = {
                        Text("${todays.size} saat", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    })
                }
                itemsIndexed(todays, key = { _, c -> c.code + c.start }) { i, c ->
                    TimelineRow(c, nowMin.toInt(), isToday = true, isFirst = i == 0, isLast = i == todays.lastIndex)
                }
            }

            item {
                SectionTitle("Öğle yemeği", trailing = {
                    TextButton(onClick = { vm.openTab(Tab.Food) }) { Text(lunch.firstOrNull()?.hall ?: "Menü") }
                })
            }
            item { MenuList(lunch) }

            if (data.news.isNotEmpty()) {
                item { SectionTitle("Duyurular", trailing = { TextButton(onClick = { vm.openTab(Tab.News) }) { Text("Tümü") } }) }
                item {
                    ListGroup {
                        data.news.take(3).forEachIndexed { i, a ->
                            if (i > 0) Hairline(18.dp)
                            NewsRow(a) { vm.openWeb("/haberler/annoncement/${a.id}") }
                        }
                    }
                }
            }
        }
    }
}

private fun nowMinutes(): Long = LocalTime.now().let { it.hour * 60L + it.minute }

private fun todaysLunch(food: List<Food>, hall: String): List<Food> {
    val today = food.filter { it.date == LocalDate.now() }
    val pick = today.filter { it.hall == hall }.ifEmpty { today.filter { it.hall == "Yemekhane" } }
        .ifEmpty { today.groupBy { it.hall }.values.firstOrNull().orEmpty() }
    return pick.sortedBy { it.order }
}

@Composable
private fun Greeting(name: String, photo: String?, onProfile: () -> Unit) {
    val first = capitalizeTr(name.split(" ").firstOrNull().orEmpty())
    Row(Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                LocalDate.now().format(DateTimeFormatter.ofPattern("d MMMM EEEE", TR)),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(if (first.isNotBlank()) "Merhaba, $first" else "Merhaba", style = MaterialTheme.typography.headlineMedium)
        }
        Surface(onClick = onProfile, shape = CircleShape, color = Color.Transparent) { Avatar(name, photo, 44.dp) }
    }
}

// ---------------------------------------------------------------- Şu an / sıradaki

@Composable
private fun NowCard(todays: List<Course>, now: Int, loading: Boolean, error: String?) {
    val current = todays.firstOrNull { now in it.startMin until it.endMin }
    val next = todays.firstOrNull { it.startMin > now }
    val white = Color.White
    val soft = Color.White.copy(alpha = 0.75f)

    // Su seviyesi: ders sürerken dolar; ders yokken sakin bir orta seviye.
    val level = when {
        current != null -> (now - current.startMin).toFloat() / (current.endMin - current.startMin).coerceAtLeast(1)
        next != null -> 0.1f
        todays.isNotEmpty() -> 1f
        else -> 0.35f
    }

    WaterCard(level, Modifier.fillMaxWidth()) {
        when {
            loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(18.dp), color = white, strokeWidth = 2.dp)
                Spacer(Modifier.width(12.dp)); Text("Program yükleniyor", color = white)
            }
            error != null -> {
                Text("Ders programı alınamadı", style = MaterialTheme.typography.titleMedium, color = white)
                Text(error, style = MaterialTheme.typography.bodySmall, color = soft)
                Text("Yenilemek için ekranı aşağı çek.", style = MaterialTheme.typography.bodySmall, color = soft)
            }
            current != null -> CourseHero(
                label = "Şu an derstesin", course = current,
                range = "${current.start} – ${current.end}",
                big = minutesText((current.endMin - now).toLong()), bigLabel = "kaldı",
                after = next?.let { "Sonra ${it.start}, ${capitalizeTr(it.name)}" },
            )
            next != null -> CourseHero(
                label = if (todays.first() == next) "Günün ilk dersi" else "Sıradaki ders", course = next,
                range = "${next.start} – ${next.end}",
                big = minutesText((next.startMin - now).toLong()), bigLabel = "sonra",
            )
            todays.isNotEmpty() -> {
                Text("Bugünkü dersler bitti", style = MaterialTheme.typography.titleLarge, color = white)
                Text("Son ders ${todays.last().end}'te bitti.", style = MaterialTheme.typography.bodyMedium, color = soft)
            }
            else -> {
                Text("Bugün ders yok", style = MaterialTheme.typography.titleLarge, color = white)
                Text("Yemek menüsü ve duyurular aşağıda.", style = MaterialTheme.typography.bodyMedium, color = soft)
            }
        }
    }
}

@Composable
private fun CourseHero(label: String, course: Course, range: String, big: String, bigLabel: String, after: String? = null) {
    val white = Color.White
    val soft = Color.White.copy(alpha = 0.78f)
    Text(label, style = MaterialTheme.typography.labelLarge, color = soft)
    Spacer(Modifier.height(6.dp))
    Text(capitalizeTr(course.name), style = MaterialTheme.typography.headlineSmall, color = white, maxLines = 2, overflow = TextOverflow.Ellipsis)
    if (course.location.isNotBlank()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
            Icon(Icons.Filled.LocationOn, null, tint = soft, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(course.location, style = MaterialTheme.typography.bodyMedium, color = soft)
        }
    }
    Spacer(Modifier.height(28.dp))
    Row(verticalAlignment = Alignment.Bottom) {
        Text(range, style = numeral(18, FontWeight.Medium), color = soft, modifier = Modifier.weight(1f).padding(bottom = 4.dp))
        Text(big, style = numeral(34), color = white)
        Spacer(Modifier.width(6.dp))
        Text(bigLabel, style = MaterialTheme.typography.bodyMedium, color = soft, modifier = Modifier.padding(bottom = 5.dp))
    }
    after?.let {
        Text(it, style = MaterialTheme.typography.bodySmall, color = soft, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 10.dp))
    }
}

// ---------------------------------------------------------------- Mobil Onay

@Composable
private fun ApprovalCard(a: Approval, busy: Boolean, onRespond: (Boolean) -> Unit) {
    var remaining by remember(a) { mutableLongStateOf(a.remainingSec) }
    LaunchedEffect(a) { while (remaining > 0) { delay(1000); remaining = a.remainingSec } }
    val white = Color.White
    val soft = Color.White.copy(alpha = 0.82f)
    val deep = Color(0xFF4A2E08)
    // Okra kart: süre azaldıkça su çekilir.
    WaterCard(
        level = remaining.toFloat() / a.totalSec,
        base = Color(0xFF7A4E17), water = Color(0xFFE0A85E),
        modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text("Giriş onayı", style = MaterialTheme.typography.labelLarge, color = soft)
                Text("Bu girişi sen mi yaptın?", style = MaterialTheme.typography.titleLarge, color = white)
                listOf(a.desc, a.type).filter { it.isNotBlank() }.forEach {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = soft)
                }
            }
            Spacer(Modifier.width(12.dp))
            Text("%d:%02d".format(remaining / 60, remaining % 60), style = numeral(34), color = white)
        }
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = { onRespond(false) }, enabled = !busy,
                border = BorderStroke(1.dp, white.copy(alpha = 0.6f)),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.weight(1f).height(50.dp),
            ) { Text("Reddet", color = white, style = MaterialTheme.typography.labelLarge) }
            Button(
                onClick = { onRespond(true) }, enabled = !busy,
                colors = ButtonDefaults.buttonColors(containerColor = white, contentColor = deep),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.weight(1f).height(50.dp),
            ) {
                if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = deep)
                else Text("Onayla", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun SetupNotice(notifOn: Boolean, listenerOn: Boolean, onNotif: () -> Unit, onListener: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
    ) {
        Column(Modifier.padding(18.dp)) {
            Text("Girişleri bildirimden onayla", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
            Text(
                "Resmi uygulamanın onay bildirimi gelince yerine Onayla ve Reddet butonlu bir bildirim gösterilir. Resmi uygulama telefonda kurulu kalmalı.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!notifOn) Button(onClick = onNotif, shape = MaterialTheme.shapes.medium) { Text("Bildirimlere izin ver") }
                if (!listenerOn) Button(onClick = onListener, shape = MaterialTheme.shapes.medium) { Text("Bildirim erişimi ver") }
            }
        }
    }
}

// ---------------------------------------------------------------- Satırlar (diğer ekranlarla ortak)

/** Saat sütunu, düğümlü ray ve ders bilgisi. Kart yok: zamanı ray taşır. */
@Composable
fun TimelineRow(c: Course, now: Int, isToday: Boolean = true, isFirst: Boolean = false, isLast: Boolean = false) {
    val past = isToday && c.endMin <= now
    val live = isToday && now in c.startMin until c.endMin
    val rail = MaterialTheme.colorScheme.outlineVariant
    val accent = MaterialTheme.colorScheme.secondary
    val dotY = 21.dp
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Column(Modifier.width(48.dp).padding(top = 10.dp).alpha(if (past) 0.45f else 1f), horizontalAlignment = Alignment.End) {
            Text(c.start, style = numeral(20), color = if (live) accent else MaterialTheme.colorScheme.onSurface)
            Text(c.end, style = numeral(15, FontWeight.Medium), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Box(
            Modifier.width(32.dp).fillMaxHeight().drawBehind {
                val x = size.width / 2
                val y = dotY.toPx()
                val w = 2.dp.toPx()
                if (!isFirst) drawLine(rail, Offset(x, 0f), Offset(x, y), w)
                if (!isLast) drawLine(rail, Offset(x, y), Offset(x, size.height), w)
            },
            contentAlignment = Alignment.TopCenter,
        ) {
            val d = if (live) 13.dp else 9.dp
            Box(
                Modifier.padding(top = dotY - d / 2).size(d).clip(CircleShape)
                    .background(if (live) accent else MaterialTheme.colorScheme.background)
                    .border(2.dp, if (live) accent else if (past) rail else MaterialTheme.colorScheme.outline, CircleShape),
            )
        }
        Column(Modifier.weight(1f).padding(top = 10.dp, bottom = 18.dp).alpha(if (past) 0.45f else 1f)) {
            Text(
                capitalizeTr(c.name), style = MaterialTheme.typography.titleSmall.copy(fontSize = 16.sp),
                color = if (live) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            if (c.location.isNotBlank()) Text(c.location, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (c.instructor.isNotBlank()) Text(
                capitalizeTr(c.instructor), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun MenuList(items: List<Food>) {
    ListGroup {
        if (items.isEmpty()) {
            Text(
                "Bu gün için menü yayımlanmamış.", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(18.dp),
            )
            return@ListGroup
        }
        items.forEachIndexed { i, f ->
            if (i > 0) Hairline(18.dp)
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(f.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                f.kcal?.let { Kcal(it, MaterialTheme.colorScheme.onSurfaceVariant, 17) }
            }
        }
        val total = items.mapNotNull { it.kcal }.sum()
        if (total > 0) {
            Hairline()
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Toplam", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Kcal(total, MaterialTheme.colorScheme.primary, 20)
            }
        }
    }
}

@Composable
private fun Kcal(v: Int, color: Color, size: Int) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text("$v", style = numeral(size), color = color)
        Text(" kcal", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 1.dp))
    }
}

@Composable
fun NewsRow(a: Announcement, onClick: () -> Unit) {
    Surface(onClick = onClick, color = Color.Transparent) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    a.source, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                )
                a.date?.let { Text(relative(it), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            Text(a.title, style = MaterialTheme.typography.bodyLarge, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp))
        }
    }
}

fun relative(t: LocalDateTime): String {
    val d = Duration.between(t, LocalDateTime.now())
    return when {
        d.toMinutes() < 60 -> "${d.toMinutes().coerceAtLeast(1)} dk önce"
        d.toHours() < 24 -> "${d.toHours()} saat önce"
        d.toDays() < 7 -> "${d.toDays()} gün önce"
        else -> t.format(DateTimeFormatter.ofPattern("d MMM", TR))
    }
}

@Composable
private fun FreshGradeRow(e: ExamGrade) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(capitalizeTr(e.course), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(capitalizeTr(e.exam), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        GradeFigure(e.grade, e.gradeText)
    }
}

/** Büyük not rakamı ve altında 100'lük çubuk. */
@Composable
fun GradeFigure(g: Double?, raw: String, size: Int = 26) {
    Column(horizontalAlignment = Alignment.End) {
        Text(fmtGrade(g, raw), style = numeral(size), color = gradeTone(g))
        Spacer(Modifier.height(3.dp))
        GradeMeter(g, 40.dp)
    }
}
