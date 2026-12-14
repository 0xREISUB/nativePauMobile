package com.kampus.pau.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kampus.pau.data.Approval
import com.kampus.pau.data.Course
import com.kampus.pau.data.Food
import com.kampus.pau.notify.PauNotificationListener
import com.kampus.pau.ui.AppViewModel
import com.kampus.pau.ui.HomeData
import com.kampus.pau.ui.theme.Brand
import com.kampus.pau.ui.theme.BrandLight
import com.kampus.pau.ui.theme.Success
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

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

    val today = todayTrName()
    val todays = data.courses.filter { it.day.equals(today, ignoreCase = true) }
    val name = data.profile?.name?.ifBlank { null } ?: vm.repo.displayName

    PullToRefreshBox(isRefreshing = data.refreshing, onRefresh = { vm.refreshAll() }, modifier = Modifier.fillMaxSize()) {
        LazyColumn(contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 24.dp), modifier = Modifier.fillMaxSize()) {
            item { Header(name, data.profile?.branch ?: vm.repo.selectedUser?.branchName.orEmpty(), data.profile?.photo) }

            item {
                AnimatedVisibility(data.approval != null) {
                    data.approval?.let { ApprovalCard(it, data.approvalBusy, vm::respondApproval) }
                }
            }

            if (!notifOn || !listenerOn) item {
                SetupCard(
                    notifOn = notifOn, listenerOn = listenerOn,
                    onNotif = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                    onListener = { ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
                )
            }

            val fresh = data.grades?.exams.orEmpty().filter { it.isNew(3) }
            if (fresh.isNotEmpty()) item { NewGradesCard(fresh) { vm.openTab(com.kampus.pau.ui.Tab.Grades) } }

            val nextExam = data.exams.firstOrNull { x ->
                x.start?.let { it.isAfter(java.time.LocalDateTime.now()) && it.isBefore(java.time.LocalDateTime.now().plusDays(14)) } == true
            }
            if (nextExam != null) item {
                Column(Modifier.padding(top = 14.dp)) {
                    Text("Yaklaşan sınav", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 2.dp))
                    Surface(onClick = vm::openExams, color = Color.Transparent, shape = MaterialTheme.shapes.medium) {
                        ExamSlotRow(nextExam, past = false)
                    }
                }
            }

            item { NowCard(todays, nowMin.toInt(), data.coursesLoading, data.coursesError, data.courses.isEmpty()) }

            if (todays.isNotEmpty()) {
                item { SectionTitle("Bugünkü dersler", trailing = { Text("${todays.size} ders", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp) }) }
                items(todays, key = { it.code + it.start }) { c -> TimelineRow(c, nowMin.toInt()) }
            }

            val lunch = todaysLunch(data.food, hall)
            item {
                SectionTitle("Öğle yemeği", trailing = {
                    TextButton(onClick = { vm.openTab(com.kampus.pau.ui.Tab.Food) }) { Text(lunch.firstOrNull()?.hall ?: "Menü") }
                })
            }
            item { LunchCard(lunch) }

            if (data.news.isNotEmpty()) {
                item {
                    SectionTitle("Son duyurular", trailing = {
                        TextButton(onClick = { vm.openTab(com.kampus.pau.ui.Tab.News) }) { Text("Tümü") }
                    })
                }
                items(data.news.take(3), key = { it.id }) { a -> NewsRow(a) { vm.openWeb("/haberler/annoncement/${a.id}") } }
            }
        }
    }
}

private fun nowMinutes(): Long = LocalTime.now().let { it.hour * 60L + it.minute }

private fun todaysLunch(food: List<Food>, hall: String): List<Food> {
    val today = food.filter { it.date == LocalDate.now() }
    val pick = today.filter { it.hall == hall }.ifEmpty { today.filter { it.hall == "Yemekhane" } }.ifEmpty {
        today.groupBy { it.hall }.values.firstOrNull().orEmpty()
    }
    return pick.sortedBy { it.order }
}

@Composable
private fun Header(name: String, branch: String, photo: String?) {
    val hour = LocalTime.now().hour
    val greet = when (hour) { in 5..11 -> "Günaydın"; in 12..17 -> "İyi günler"; else -> "İyi akşamlar" }
    val first = capitalizeTr(name.split(" ").firstOrNull().orEmpty())
    Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(LocalDate.now().format(DateTimeFormatter.ofPattern("d MMMM EEEE", TR)), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
            Text(if (first.isNotBlank()) "$greet, $first" else greet, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            if (branch.isNotBlank()) Text(capitalizeTr(branch), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Avatar(name, photo, 46.dp)
    }
}

@Composable
private fun ApprovalCard(a: Approval, busy: Boolean, onRespond: (Boolean) -> Unit) {
    var remaining by remember(a) { mutableLongStateOf(a.remainingSec) }
    LaunchedEffect(a) { while (remaining > 0) { delay(1000); remaining = a.remainingSec } }
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.tertiary), contentAlignment = Alignment.Center) {
                    Icon(KIcons.Fingerprint, null, tint = MaterialTheme.colorScheme.onTertiary, modifier = Modifier.size(24.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Bu girişi sen mi yaptın?", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onTertiaryContainer)
                    Text(
                        listOf(a.desc, a.type).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "Mobil Onay isteği" },
                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f), fontSize = 13.sp,
                    )
                }
                Text(
                    "%d:%02d".format(remaining / 60, remaining % 60),
                    fontWeight = FontWeight.Bold, fontSize = 18.sp,
                    color = if (remaining <= 30) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onTertiaryContainer,
                )
            }
            Spacer(Modifier.height(12.dp))
            LinearProgressIndicator(
                progress = { (remaining.toFloat() / a.totalSec).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                color = MaterialTheme.colorScheme.tertiary,
                trackColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.2f),
                drawStopIndicator = {},
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { onRespond(false) }, enabled = !busy, modifier = Modifier.weight(1f).height(48.dp)) { Text("Reddet") }
                Button(
                    onClick = { onRespond(true) }, enabled = !busy, modifier = Modifier.weight(1f).height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Success, contentColor = Color.White),
                ) {
                    if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White) else Text("Onayla", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun SetupCard(notifOn: Boolean, listenerOn: Boolean, onNotif: () -> Unit, onListener: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth().padding(top = 14.dp)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Notifications, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                Spacer(Modifier.width(10.dp))
                Text("Bildirimden onayla", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Resmi uygulama giriş bildirimi gönderdiğinde, uygulamaya girmeden Onayla/Reddet diyebilmen için iki izin gerekiyor. Resmi uygulama telefonda kurulu kalmalı.",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!notifOn) Button(onClick = onNotif) { Text("Bildirim izni") }
                if (!listenerOn) Button(onClick = onListener) { Text("Bildirim erişimi") }
            }
        }
    }
}

@Composable
private fun NowCard(todays: List<Course>, now: Int, loading: Boolean, error: String?, noData: Boolean) {
    val current = todays.firstOrNull { now in it.startMin until it.endMin }
    val next = todays.firstOrNull { it.startMin > now }
    Surface(
        shape = MaterialTheme.shapes.large,
        color = Color.Transparent,
        modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
    ) {
        Box(Modifier.background(Brush.linearGradient(listOf(BrandLight, Brand))).padding(20.dp)) {
            val white = Color.White
            when {
                loading && noData -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(20.dp), color = white, strokeWidth = 2.dp)
                    Spacer(Modifier.width(12.dp)); Text("Program yükleniyor…", color = white)
                }
                error != null && noData -> Column {
                    Text("Ders programı alınamadı", color = white, fontWeight = FontWeight.Bold)
                    Text(error, color = white.copy(alpha = 0.8f), fontSize = 13.sp)
                }
                current != null -> Column {
                    Text("ŞU AN DERSTESİN", color = white.copy(alpha = 0.75f), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(capitalizeTr(current.name), color = white, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    PlaceLine(current, white)
                    Spacer(Modifier.height(12.dp))
                    val p = (now - current.startMin).toFloat() / (current.endMin - current.startMin).coerceAtLeast(1)
                    LinearProgressIndicator(
                        progress = { p.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                        color = white, trackColor = white.copy(alpha = 0.25f), drawStopIndicator = {},
                    )
                    Spacer(Modifier.height(6.dp))
                    Row {
                        Text("${current.start} – ${current.end}", color = white.copy(alpha = 0.85f), fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Text("bitmesine ${minutesText((current.endMin - now).toLong())}", color = white, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    next?.let {
                        Spacer(Modifier.height(10.dp))
                        Text("Sonra: ${it.start} · ${capitalizeTr(it.name)}", color = white.copy(alpha = 0.8f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                next != null -> Column {
                    Text("SIRADAKİ DERS · ${minutesText((next.startMin - now).toLong()).uppercase(TR)} SONRA", color = white.copy(alpha = 0.75f), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(capitalizeTr(next.name), color = white, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    PlaceLine(next, white)
                    Spacer(Modifier.height(6.dp))
                    Text("${next.start} – ${next.end}", color = white.copy(alpha = 0.85f), fontSize = 13.sp)
                }
                todays.isNotEmpty() -> Column {
                    Text("Bugünkü dersler bitti 🎉", color = white, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("Son ders ${todays.last().end}'te bitti.", color = white.copy(alpha = 0.8f), fontSize = 13.sp)
                }
                else -> Column {
                    Text("Bugün ders yok", color = white, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("Tadını çıkar.", color = white.copy(alpha = 0.8f), fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun PlaceLine(c: Course, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
        Icon(Icons.Filled.LocationOn, null, tint = color.copy(alpha = 0.85f), modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(4.dp))
        Text(
            listOf(c.location.ifBlank { "Yer belirtilmemiş" }, capitalizeTr(c.instructor)).filter { it.isNotBlank() }.joinToString(" · "),
            color = color.copy(alpha = 0.85f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun TimelineRow(c: Course, now: Int, isToday: Boolean = true) {
    val past = isToday && c.endMin <= now
    val live = isToday && now in c.startMin until c.endMin
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).alpha(if (past) 0.5f else 1f), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.width(52.dp), horizontalAlignment = Alignment.End) {
            Text(c.start, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(c.end, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        }
        Spacer(Modifier.width(12.dp))
        Box(
            Modifier.width(4.dp).height(52.dp).clip(RoundedCornerShape(2.dp))
                .background(if (live) Success else MaterialTheme.colorScheme.primary.copy(alpha = if (past) 0.3f else 0.6f)),
        )
        Spacer(Modifier.width(12.dp))
        Surface(
            color = if (live) Success.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceContainerLowest,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.weight(1f),
        ) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Text(capitalizeTr(c.name), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    listOf(c.location, capitalizeTr(c.instructor)).filter { it.isNotBlank() }.joinToString(" · "),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun LunchCard(items: List<Food>) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLowest, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
        if (items.isEmpty()) {
            Text("Bugün için menü yok.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(18.dp))
        } else {
            Column(Modifier.padding(vertical = 8.dp)) {
                items.forEach { f -> FoodLine(f) }
                val total = items.mapNotNull { it.kcal }.sum()
                if (total > 0) Text(
                    "Toplam ≈ $total kcal", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
fun FoodLine(f: Food) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondary))
        Spacer(Modifier.width(12.dp))
        Text(f.name, modifier = Modifier.weight(1f))
        f.kcal?.let { Text("$it kcal", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp) }
    }
}

@Composable
private fun NewGradesCard(fresh: List<com.kampus.pau.data.ExamGrade>, onOpen: () -> Unit) {
    Surface(
        onClick = onOpen,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
    ) {
        Column(Modifier.padding(vertical = 10.dp)) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(KIcons.School, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    if (fresh.size == 1) "Yeni not açıklandı" else "${fresh.size} yeni not açıklandı",
                    fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f),
                )
                Icon(androidx.compose.material.icons.Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            fresh.take(3).forEach { e ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(capitalizeTr(e.course), fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(capitalizeTr(e.exam), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    }
                    GradePill(fmtGrade(e.grade, e.gradeText), gradeColor(e.grade))
                }
            }
        }
    }
}
