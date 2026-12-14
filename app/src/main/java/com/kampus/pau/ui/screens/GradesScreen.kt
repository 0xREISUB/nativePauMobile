package com.kampus.pau.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kampus.pau.data.CourseGrade
import com.kampus.pau.data.ExamGrade
import com.kampus.pau.data.GradeSummary
import com.kampus.pau.ui.AppViewModel
import com.kampus.pau.ui.HomeData
import com.kampus.pau.ui.theme.Brand
import com.kampus.pau.ui.theme.BrandLight
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** Sitenin eşikleriyle aynı: 85+ yeşil, 60+ mavi, 50+ turuncu, altı kırmızı. */
fun gradeColor(g: Double?): Color = when {
    g == null -> Color(0xFF7A8794)
    g >= 85 -> Color(0xFF1E9E5A)
    g >= 60 -> Color(0xFF2B7FD0)
    g >= 50 -> Color(0xFFE07A1F)
    else -> Color(0xFFD64545)
}

private fun letterColor(l: String): Color = when (l.uppercase(TR).take(2)) {
    "AA", "BA" -> Color(0xFF1E9E5A)
    "BB", "CB" -> Color(0xFF2B7FD0)
    "CC", "DC" -> Color(0xFFE07A1F)
    "DD", "FD", "FF", "DZ", "YZ" -> Color(0xFFD64545)
    else -> Color(0xFF7A8794)
}

fun ExamGrade.isNew(days: Long = 7) = announced?.isAfter(LocalDateTime.now().minusDays(days)) == true

fun fmtGrade(g: Double?, raw: String): String = when {
    g == null -> raw.ifBlank { "–" }
    g % 1.0 == 0.0 -> g.toInt().toString()
    else -> "%.1f".format(g)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GradesScreen(vm: AppViewModel, data: HomeData) {
    val g = data.grades
    var seg by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { if (g == null && !data.gradesLoading) vm.refreshGrades() }

    PullToRefreshBox(isRefreshing = data.gradesLoading, onRefresh = { vm.refreshGrades() }, modifier = Modifier.fillMaxSize()) {
        LazyColumn(contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 24.dp), modifier = Modifier.fillMaxSize()) {
            item {
                Column(Modifier.padding(top = 18.dp, bottom = 10.dp)) {
                    Text("Notlar", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                }
            }
            item { SummaryCard(g?.summary, g?.exams.orEmpty()) }
            item {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 4.dp)) {
                    listOf("Sınavlar", "Dersler", "Dönemler").forEachIndexed { i, label ->
                        SegmentedButton(
                            selected = seg == i, onClick = { seg = i },
                            shape = SegmentedButtonDefaults.itemShape(i, 3),
                        ) { Text(label) }
                    }
                }
            }
            g?.errors?.takeIf { it.isNotEmpty() }?.let { errs ->
                item { Text(errs.joinToString("\n"), color = MaterialTheme.colorScheme.error, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)) }
            }
            when {
                g == null -> item { EmptyNote(if (data.gradesLoading) "Notlar yükleniyor…" else "Notlar alınamadı. Aşağı çekip yenile.") }
                seg == 0 -> examsSection(g.exams)
                seg == 1 -> coursesSection(g.courses)
                else -> semestersSection(g.summary)
            }
        }
    }
}

@Composable
private fun SummaryCard(s: GradeSummary?, exams: List<ExamGrade>) {
    val newCount = exams.count { it.isNew() }
    Surface(shape = MaterialTheme.shapes.large, color = Color.Transparent, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(BrandLight, Brand)))
                .padding(vertical = 18.dp, horizontal = 8.dp),
        ) {
            Stat("GANO", s?.gano?.let { formatGano(it) } ?: "–", Modifier.weight(1f))
            Stat("Kazanılan AKTS", s?.earnedAkts?.ifBlank { null } ?: "–", Modifier.weight(1f))
            Stat("Yeni not", if (newCount > 0) "$newCount" else "–", Modifier.weight(1f))
        }
    }
}

private fun formatGano(raw: String): String =
    raw.replace(',', '.').toDoubleOrNull()?.let { "%.2f".format(it) } ?: raw

@Composable
private fun Stat(label: String, value: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text(label, color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
    }
}

@Composable
fun GradePill(text: String, color: Color, big: Boolean = false) {
    Box(
        Modifier
            .widthIn(min = if (big) 56.dp else 46.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 10.dp, vertical = if (big) 8.dp else 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = color, fontWeight = FontWeight.Bold, fontSize = if (big) 18.sp else 15.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun NewBadge() {
    Box(Modifier.clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.tertiary).padding(horizontal = 6.dp, vertical = 1.dp)) {
        Text("YENİ", color = MaterialTheme.colorScheme.onTertiary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
    }
}

private val dayFmt = DateTimeFormatter.ofPattern("d MMM", TR)

private fun androidx.compose.foundation.lazy.LazyListScope.examsSection(exams: List<ExamGrade>) {
    if (exams.isEmpty()) { item { EmptyNote("Şimdilik girilmiş sınav notu yok.") }; return }
    // Dersleri en son not açıklanma tarihine göre sırala.
    val groups = exams.groupBy { it.course }.entries
        .sortedByDescending { e -> e.value.maxOfOrNull { it.announced ?: it.examDate ?: LocalDateTime.MIN } }
    groups.forEach { (course, list) ->
        item(key = "c-$course") {
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLowest, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
                Column(Modifier.padding(vertical = 6.dp)) {
                    Text(
                        capitalizeTr(course), fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                    list.forEachIndexed { i, e ->
                        if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(capitalizeTr(e.exam), fontWeight = FontWeight.Medium)
                                    if (e.isNew()) { Spacer(Modifier.width(6.dp)); NewBadge() }
                                }
                                val sub = listOfNotNull(
                                    e.announced?.let { "Açıklandı ${it.format(dayFmt)}" },
                                    e.examDate?.let { "Sınav ${it.format(dayFmt)}" },
                                ).joinToString(" · ")
                                if (sub.isNotEmpty()) Text(sub, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                            }
                            GradePill(fmtGrade(e.grade, e.gradeText), gradeColor(e.grade))
                        }
                    }
                }
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.coursesSection(courses: List<CourseGrade>) {
    if (courses.isEmpty()) { item { EmptyNote("Ders notu bilgisi yok.") }; return }
    courses.groupBy { it.term }.forEach { (term, list) ->
        item(key = "t-$term") {
            Text(term, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 18.dp, bottom = 6.dp))
        }
        items(list, key = { "t-$term-${it.code}-${it.name}" }) { c ->
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLowest, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            listOf(c.code, c.akts.takeIf { it.isNotBlank() }?.let { "$it AKTS" }).filterNotNull().filter { it.isNotBlank() }.joinToString(" · "),
                            color = MaterialTheme.colorScheme.primary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                        )
                        Text(capitalizeTr(c.name), fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (c.instructor.isNotBlank()) Text(capitalizeTr(c.instructor), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        when {
                            c.letter.isNotBlank() -> GradePill(c.letter, letterColor(c.letter), big = true)
                            c.grade != null -> GradePill(fmtGrade(c.grade, ""), gradeColor(c.grade), big = true)
                            else -> Text("–", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (c.letter.isNotBlank() && c.grade != null) {
                            Text(fmtGrade(c.grade, ""), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
                        }
                    }
                }
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.semestersSection(s: GradeSummary?) {
    if (s == null || s.semesters.isEmpty()) { item { EmptyNote("Dönem ortalaması bilgisi yok.") }; return }
    item {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLowest, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
            Column(Modifier.padding(vertical = 6.dp)) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text("Dönem", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    Text("Ortalama", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.width(80.dp), textAlign = TextAlign.End)
                    Text("AKTS", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.width(56.dp), textAlign = TextAlign.End)
                }
                s.semesters.forEach { r ->
                    HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${r.no}. dönem", fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                        Text(r.grade?.let { "%.2f".format(it) } ?: "–", fontWeight = FontWeight.Bold, modifier = Modifier.width(80.dp), textAlign = TextAlign.End)
                        Text(r.akts.ifBlank { "–" }, modifier = Modifier.width(56.dp), textAlign = TextAlign.End)
                    }
                }
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}
