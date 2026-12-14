package com.kampus.pau.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kampus.pau.ui.theme.Pal
import com.kampus.pau.ui.theme.hairline
import com.kampus.pau.ui.theme.numeral
import kotlin.math.PI
import kotlin.math.sin

// ---------------------------------------------------------------- Teras zemini

/** Kilit/giriş ekranlarının zemini: havuz gradyanı üzerinde aşağı doğru beyazlaşan traverten basamakları. */
@Composable
fun TerraceBackdrop(modifier: Modifier = Modifier, startFraction: Float = 0.52f, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier.background(Brush.verticalGradient(listOf(Color(0xFF1E9AA6), Pal.DeepPool, Color(0xFF07363C)))),
    ) {
        Canvas(Modifier.fillMaxSize()) { drawTerraces(startFraction) }
        content()
    }
}

private fun DrawScope.drawTerraces(start: Float) {
    val w = size.width
    val bands = 4
    val span = (1f - start) * size.height
    val bandH = span / bands
    for (i in 0 until bands) {
        val top = size.height * start + bandH * i
        val face = bandH * 0.5f
        // Önde (aşağıda) olan basamak daha beyaz: traverten aşağı doğru parlar.
        val white = Color(0xFFF2FAFA).copy(alpha = (0.28f + i * 0.24f).coerceAtMost(0.96f))
        val tilt = (if (i % 2 == 0) 1 else -1) * 7.dp.toPx()
        val rim = Path().apply {
            moveTo(0f, top + tilt)
            cubicTo(w * 0.3f, top - 5.dp.toPx(), w * 0.7f, top + 5.dp.toPx(), w, top - tilt)
        }
        val body = Path().apply {
            addPath(rim)
            lineTo(w, top - tilt + face)
            var x = w
            var k = 0
            while (x > 0f) {
                val dw = w / 8f * (0.7f + 0.6f * frac(sin((i * 7 + k) * 12.9898f) * 43758.547f))
                val nx = (x - dw).coerceAtLeast(0f)
                val yEdge = top + face + tilt * (1f - 2f * x / w)
                val depth = face * (0.3f + 0.5f * frac(sin((i * 3 + k) * 78.233f) * 12543.31f))
                quadraticTo((x + nx) / 2f, yEdge + depth, nx, yEdge)
                x = nx; k++
            }
            lineTo(0f, top + tilt)
            close()
        }
        // Basamağın üstündeki havuz: kenarın hemen üstünde açık turkuaz şerit.
        val pool = Path().apply {
            addPath(rim)
            lineTo(w, top - tilt - bandH * 0.22f)
            cubicTo(w * 0.7f, top - bandH * 0.18f, w * 0.3f, top - bandH * 0.28f, 0f, top + tilt - bandH * 0.22f)
            close()
        }
        drawPath(pool, Color(0xFF8FDDE3).copy(alpha = 0.16f + i * 0.06f))
        drawPath(body, white)
    }
}

private fun frac(v: Float) = v - kotlin.math.floor(v)

// ---------------------------------------------------------------- Su kartı

/**
 * Uygulamanın imza öğesi: oran, kartın içinde yükselen (ya da çekilen) su olarak çizilir.
 * Ders ilerlemesi, onay süresi gibi "zaman" bilgileri bununla gösterilir.
 */
@Composable
fun WaterCard(
    level: Float,
    modifier: Modifier = Modifier,
    base: Color = Pal.DeepPool,
    water: Color = Pal.Pool,
    content: @Composable ColumnScope.() -> Unit,
) {
    val anim by animateFloatAsState(level.coerceIn(0f, 1f), tween(900), label = "water")
    Box(
        modifier
            .clip(MaterialTheme.shapes.extraLarge)
            .background(base)
            .drawBehind { drawWater(anim, water) },
    ) {
        Column(Modifier.fillMaxWidth().padding(22.dp), content = content)
    }
}

private fun DrawScope.drawWater(level: Float, water: Color) {
    if (level <= 0.001f) return
    val amp = 5.dp.toPx()
    val y = size.height * (1f - level) + if (level >= 0.999f) -amp * 2 else 0f
    fun wave(offset: Float, a: Float, color: Color) {
        val p = Path().apply {
            moveTo(0f, y)
            val steps = 48
            for (s in 0..steps) {
                val x = size.width * s / steps
                lineTo(x, y + a * sin((x / size.width * 2.2f + offset) * 2 * PI).toFloat())
            }
            lineTo(size.width, size.height); lineTo(0f, size.height); close()
        }
        drawPath(p, color)
    }
    wave(0.15f, amp * 0.8f, water.copy(alpha = 0.35f))
    wave(0f, amp, water.copy(alpha = 0.55f))
}

// ---------------------------------------------------------------- Başlıklar ve gruplar

@Composable
fun ScreenHeader(title: String, subtitle: String? = null) {
    Column(Modifier.padding(top = 22.dp, bottom = 14.dp)) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        subtitle?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: @Composable (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(top = 30.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        trailing?.invoke()
    }
}

@Composable
fun ListGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLowest, shape = MaterialTheme.shapes.large, modifier = modifier.fillMaxWidth()) {
        Column(content = content)
    }
}

@Composable
fun Hairline(start: Dp = 0.dp) {
    HorizontalDivider(Modifier.padding(start = start), thickness = 1.dp, color = MaterialTheme.colorScheme.hairline)
}

// ---------------------------------------------------------------- Seçiciler

data class DayCell(val top: String, val main: String, val marks: Int = 0, val muted: Boolean = false)

/** Haftanın günleri / yemek tarihleri için eşit kolonlu şerit. */
@Composable
fun DayStrip(cells: List<DayCell>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        cells.forEachIndexed { i, c ->
            val sel = i == selected
            Surface(
                onClick = { onSelect(i) },
                shape = MaterialTheme.shapes.medium,
                color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLowest,
                modifier = Modifier.weight(1f),
            ) {
                val fg = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                Column(Modifier.padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(c.top, style = MaterialTheme.typography.labelMedium, color = fg.copy(alpha = if (sel) 0.85f else 0.6f))
                    Text(c.main, style = numeral(22), color = if (c.muted && !sel) fg.copy(alpha = 0.4f) else fg)
                    Row(Modifier.height(8.dp).padding(top = 3.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        repeat(c.marks.coerceAtMost(4)) {
                            Box(Modifier.size(4.dp).clip(CircleShape).background(if (sel) fg else MaterialTheme.colorScheme.secondary))
                        }
                    }
                }
            }
        }
    }
}

/** Alt çizgili metin sekmeleri (segment kutusundan daha sakin). */
@Composable
fun TextTabs(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(22.dp)) {
        options.forEachIndexed { i, o ->
            val sel = i == selected
            val accent = MaterialTheme.colorScheme.secondary
            Text(
                o,
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 16.sp),
                color = if (sel) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(vertical = 8.dp)
                    .drawBehind {
                        if (sel) drawRoundRect(accent, Offset(0f, size.height + 2.dp.toPx()), Size(size.width, 3.dp.toPx()), CornerRadius(2.dp.toPx()))
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { onSelect(i) },
            )
        }
    }
}

@Composable
fun PillChoices(options: List<String>, selected: String?, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { o ->
            val sel = o == selected
            Surface(
                onClick = { onSelect(o) },
                shape = CircleShape,
                color = if (sel) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                border = if (sel) null else androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Text(
                    o, style = MaterialTheme.typography.labelLarge,
                    color = if (sel) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }
}

// ---------------------------------------------------------------- Notlar

/** Notun rengi palete bağlı: düşük notlar okra/pas, yüksekler havuz tonları. */
@Composable
fun gradeTone(g: Double?): Color = when {
    g == null -> MaterialTheme.colorScheme.onSurfaceVariant
    g >= 85 -> MaterialTheme.colorScheme.primary
    g >= 60 -> MaterialTheme.colorScheme.secondary
    g >= 50 -> MaterialTheme.colorScheme.tertiary
    else -> MaterialTheme.colorScheme.error
}

/** 100 üzerinden notun küçük çubuğu. */
@Composable
fun GradeMeter(g: Double?, width: Dp = 56.dp) {
    val tone = gradeTone(g)
    val track = MaterialTheme.colorScheme.surfaceContainerHigh
    Canvas(Modifier.width(width).height(4.dp)) {
        drawRoundRect(track, cornerRadius = CornerRadius(size.height / 2))
        val f = ((g ?: 0.0) / 100.0).toFloat().coerceIn(0f, 1f)
        if (f > 0f) drawRoundRect(tone, size = Size(size.width * f, size.height), cornerRadius = CornerRadius(size.height / 2))
    }
}

/**
 * GANO ölçeği: 0–4 arası çizgi; mezuniyet (2,00), onur (3,00) ve yüksek onur (3,50)
 * eşikleri işaretli. Öğrencinin konumu ve sonraki eşiğe uzaklığı tek bakışta görünür.
 */
@Composable
fun GanoScale(gano: Double?, modifier: Modifier = Modifier) {
    val ticks = listOf(2.0 to "Mezuniyet", 3.0 to "Onur", 3.5 to "Yüksek onur")
    val track = MaterialTheme.colorScheme.surfaceContainerHigh
    val fill = MaterialTheme.colorScheme.secondary
    val tick = MaterialTheme.colorScheme.onSurfaceVariant
    val marker = MaterialTheme.colorScheme.primary
    val ring = MaterialTheme.colorScheme.surfaceContainerLowest
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = tick)
    Canvas(modifier.fillMaxWidth().height(40.dp)) {
        val h = 6.dp.toPx(); val cy = 10.dp.toPx()
        drawRoundRect(track, Offset(0f, cy - h / 2), Size(size.width, h), CornerRadius(h / 2))
        val f = ((gano ?: 0.0) / 4.0).toFloat().coerceIn(0f, 1f)
        if (f > 0) drawRoundRect(fill, Offset(0f, cy - h / 2), Size(size.width * f, h), CornerRadius(h / 2))
        ticks.forEachIndexed { i, (v, label) ->
            val x = size.width * (v / 4.0).toFloat()
            drawLine(tick.copy(alpha = 0.6f), Offset(x, cy - 7.dp.toPx()), Offset(x, cy + 7.dp.toPx()), 1.5.dp.toPx())
            val m = measurer.measure(label, labelStyle)
            // Son etiket sağa taşmasın; ilk ikisi çizginin ortasına hizalı.
            val lx = (x - m.size.width / 2f).coerceIn(0f, size.width - m.size.width)
            drawText(m, topLeft = Offset(lx, cy + 11.dp.toPx()))
        }
        if (gano != null) {
            drawCircle(ring, 9.dp.toPx(), Offset(size.width * f, cy))
            drawCircle(marker, 6.dp.toPx(), Offset(size.width * f, cy))
        }
    }
}

@Composable
fun Dot(color: Color, size: Dp = 8.dp) = Box(Modifier.size(size).clip(CircleShape).background(color))

@Composable
fun Gap(h: Dp) = Spacer(Modifier.height(h))

@Composable
fun FieldLabel(text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) =
    Text(text, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium), color = color)
