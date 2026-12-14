package com.kampus.pau.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kampus.pau.data.CourseGrade
import com.kampus.pau.data.ExamGrade
import com.kampus.pau.data.GradeSummary
import com.kampus.pau.ui.AppViewModel
import com.kampus.pau.ui.HomeData
import com.kampus.pau.ui.theme.numeral
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

fun ExamGrade.isNew(days: Long = 7) = announced?.isAfter(LocalDateTime.now().minusDays(days)) == true

fun fmtGrade(g: Double?, raw: String): String = when {
    g == null -> raw.ifBlank { "–" }
    g % 1.0 == 0.0 -> g.toInt().toString()
    else -> "%.1f".format(TR, g)
}

/** Harf notunun tonu, sayısal notla aynı eşiklerde. */
@Composable
private fun letterTone(l: String): Color = when (l.uppercase(TR).take(2)) {
    "AA", "BA" -> MaterialTheme.colorScheme.primary
    "BB", "CB" -> MaterialTheme.colorScheme.secondary
    "CC", "DC" -> MaterialTheme.colorScheme.tertiary
    "DD", "FD", "FF", "DZ", "YZ" -> MaterialTheme.colorScheme.error
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

private fun ganoValue(raw: String?): Double? = raw?.replace(',', '.')?.toDoubleOrNull()
private fun fmt2(v: Double) = "%.2f".format(TR, v)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GradesScreen(vm: AppViewModel, data: HomeData) {
    val g = data.grades
    var seg by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { if (g == null && !data.gradesLoading) vm.refreshGrades() }

    PullToRefreshBox(isRefreshing = data.gradesLoading, onRefresh = { vm.refreshGrades() }, modifier = Modifier.fillMaxSize()) {
        LazyColumn(contentPadding = PaddingValues(start = PAGE_PAD, end = PAGE_PAD, bottom = 32.dp), modifier = Modifier.fillMaxSize()) {
            item { ScreenHeader("Notlar") }
            item { Summary(g?.summary, g?.exams.orEmpty().count { it.isNew() }) }
            item {
                TextTabs(listOf("Sınavlar", "Dersler", "Dönemler"), seg, { seg = it }, Modifier.padding(top = 26.dp, bottom = 6.dp))
            }
            g?.errors?.takeIf { it.isNotEmpty() }?.let { errs ->
                item {
                    Text(
                        "Bazı bilgiler alınamadı: " + errs.joinToString("; "), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
            when {
                g == null -> item { EmptyNote(if (data.gradesLoading) "Notlar yükleniyor." else "Notlar alınamadı. Yenilemek için ekranı aşağı çek.") }
                seg == 0 -> examsSection(g.exams)
                seg == 1 -> coursesSection(g.courses)
                else -> semestersSection(g.summary)
            }
        }
    }
}

@Composable
private fun Summary(s: GradeSummary?, newCount: Int) {
    val gano = ganoValue(s?.gano)
    ListGroup {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 14.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    FieldLabel("Genel ortalama")
                    Text(gano?.let(::fmt2) ?: "–", style = numeral(60, FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
                }
                Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(bottom = 6.dp)) {
                    Text(s?.earnedAkts?.ifBlank { null } ?: "–", style = numeral(28), color = MaterialTheme.colorScheme.onSurface)
                    FieldLabel("AKTS kazanıldı")
                }
            }
            Spacer(Modifier.height(14.dp))
            GanoScale(gano)
            if (newCount > 0) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 10.dp)) {
                    Dot(MaterialTheme.colorScheme.secondary, 7.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (newCount == 1) "Son bir haftada 1 not açıklandı" else "Son bir haftada $newCount not açıklandı",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private val dayFmt = DateTimeFormatter.ofPattern("d MMM", TR)

private fun LazyListScope.examsSection(exams: List<ExamGrade>) {
    if (exams.isEmpty()) { item { EmptyNote("Henüz girilmiş sınav notu yok.") }; return }
    // Dersler en son açıklanan nota göre sıralı: yeni not gelen ders en üstte.
    val groups = exams.groupBy { it.course }.entries
        .sortedByDescending { e -> e.value.maxOfOrNull { it.announced ?: it.examDate ?: LocalDateTime.MIN } }
    groups.forEach { (course, list) ->
        item(key = "c-$course") {
            Column {
                SectionTitle(capitalizeTr(course))
                ListGroup {
                    list.forEachIndexed { i, e ->
                        if (i > 0) Hairline(18.dp)
                        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(capitalizeTr(e.exam), style = MaterialTheme.typography.bodyLarge)
                                    if (e.isNew()) {
                                        Spacer(Modifier.width(8.dp))
                                        Dot(MaterialTheme.colorScheme.secondary, 7.dp)
                                        Text(" yeni", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                                    }
                                }
                                val sub = e.announced?.let { "${it.format(dayFmt)} tarihinde açıklandı" }
                                    ?: e.examDate?.let { "Sınav ${it.format(dayFmt)}" }
                                sub?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            }
                            Spacer(Modifier.width(12.dp))
                            GradeFigure(e.grade, e.gradeText)
                        }
                    }
                }
            }
        }
    }
}

private fun LazyListScope.coursesSection(courses: List<CourseGrade>) {
    if (courses.isEmpty()) { item { EmptyNote("Ders notu bilgisi yok.") }; return }
    courses.groupBy { it.term }.forEach { (term, list) ->
        item(key = "t-$term") {
            Column {
                val akts = list.sumOf { it.akts.replace(',', '.').toDoubleOrNull() ?: 0.0 }
                SectionTitle(term.replace(" - ", "–"), trailing = {
                    if (akts > 0) Text(
                        "${fmtGrade(akts, "")} AKTS", style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                })
                ListGroup {
                    list.forEachIndexed { i, c ->
                        if (i > 0) Hairline(18.dp)
                        CourseRow(c)
                    }
                }
            }
        }
    }
}

@Composable
private fun CourseRow(c: CourseGrade) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(capitalizeTr(c.name), style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(c.code.ifBlank { null }, c.akts.ifBlank { null }?.let { "$it AKTS" }, c.instructor.ifBlank { null }?.let(::capitalizeTr))
                    .joinToString(", "),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(horizontalAlignment = Alignment.End) {
            when {
                c.letter.isNotBlank() -> {
                    Text(c.letter, style = numeral(26, FontWeight.Bold), color = letterTone(c.letter))
                    c.grade?.let { Text(fmtGrade(it, ""), style = numeral(14, FontWeight.Medium), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                c.grade != null -> GradeFigure(c.grade, "")
                else -> Text("Notu yok", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Dönem ortalamaları: 0–4 ölçeğinde yatay çubuklar; GANO çizgisiyle kıyas. */
private fun LazyListScope.semestersSection(s: GradeSummary?) {
    if (s == null || s.semesters.isEmpty()) { item { EmptyNote("Dönem ortalaması bilgisi yok.") }; return }
    item {
        val gano = ganoValue(s.gano)
        Column {
            SectionTitle("Dönem ortalamaları", trailing = {
                gano?.let { Text("GANO ${fmt2(it)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            })
            ListGroup {
                Column(Modifier.padding(vertical = 8.dp)) {
                    s.semesters.forEach { r ->
                        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("${r.no}. dönem", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(72.dp))
                            SemesterBar(r.grade, gano, Modifier.weight(1f))
                            Text(
                                r.grade?.let(::fmt2) ?: "–", style = numeral(19), textAlign = TextAlign.End,
                                color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.width(52.dp),
                            )
                            Text(
                                r.akts.ifBlank { "–" }, style = numeral(15, FontWeight.Medium), textAlign = TextAlign.End,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(34.dp),
                            )
                        }
                    }
                }
            }
            Text(
                "Sağdaki küçük sayı dönemde alınan AKTS. Dikey çizgi genel ortalaman.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp, start = 4.dp),
            )
        }
    }
}

@Composable
private fun SemesterBar(v: Double?, gano: Double?, modifier: Modifier) {
    val track = MaterialTheme.colorScheme.surfaceContainerHigh
    val fill = MaterialTheme.colorScheme.secondary
    val mark = MaterialTheme.colorScheme.primary
    Canvas(modifier.height(14.dp).padding(horizontal = 6.dp)) {
        val h = 8.dp.toPx(); val top = (size.height - h) / 2
        drawRoundRect(track, androidx.compose.ui.geometry.Offset(0f, top), Size(size.width, h), CornerRadius(h / 2))
        val f = ((v ?: 0.0) / 4.0).toFloat().coerceIn(0f, 1f)
        if (f > 0) drawRoundRect(fill, androidx.compose.ui.geometry.Offset(0f, top), Size(size.width * f, h), CornerRadius(h / 2))
        gano?.let {
            val x = size.width * (it / 4.0).toFloat()
            drawLine(mark, androidx.compose.ui.geometry.Offset(x, 0f), androidx.compose.ui.geometry.Offset(x, size.height), 2.dp.toPx())
        }
    }
}
