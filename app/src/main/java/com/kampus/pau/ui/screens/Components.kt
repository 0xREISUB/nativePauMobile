package com.kampus.pau.ui.screens

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.kampus.pau.data.TR_DAYS
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URL
import java.time.LocalDate
import java.util.Locale

val TR: Locale = Locale.forLanguageTag("tr-TR")

fun todayTrName(date: LocalDate = LocalDate.now()) = TR_DAYS[date.dayOfWeek.value - 1]

private fun icon(name: String, path: String) = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
    .addPath(pathData = addPathNodes(path), fill = SolidColor(androidx.compose.ui.graphics.Color.Black))
    .build()

object KIcons {
    val File = icon("file", "M6,2c-1.1,0 -1.99,0.9 -1.99,2L4,20c0,1.1 0.89,2 1.99,2H18c1.1,0 2,-0.9 2,-2V8l-6,-6H6zM13,9V3.5L18.5,9H13z")
    val Folder = icon("folder", "M10,4H4c-1.1,0 -1.99,0.9 -1.99,2L2,18c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2V8c0,-1.1 -0.9,-2 -2,-2h-8l-2,-2z")
    val Link = icon("link", "M3.9,12c0,-1.71 1.39,-3.1 3.1,-3.1h4V7H7c-2.76,0 -5,2.24 -5,5s2.24,5 5,5h4v-1.9H7c-1.71,0 -3.1,-1.39 -3.1,-3.1zM8,13h8v-2H8v2zM17,7h-4v1.9h4c1.71,0 3.1,1.39 3.1,3.1s-1.39,3.1 -3.1,3.1h-4V17h4c2.76,0 5,-2.24 5,-5s-2.24,-5 -5,-5z")
    /** EDS sekmesi (menu_book) */
    val Book = icon("book", "M21,5c-1.11,-0.35 -2.33,-0.5 -3.5,-0.5c-1.95,0 -4.05,0.4 -5.5,1.5c-1.45,-1.1 -3.55,-1.5 -5.5,-1.5S2.45,4.9 1,6v14.65c0,0.25 0.25,0.5 0.5,0.5c0.1,0 0.15,-0.05 0.25,-0.05C3.1,20.45 5.05,20 6.5,20c1.95,0 4.05,0.4 5.5,1.5c1.35,-0.85 3.8,-1.5 5.5,-1.5c1.65,0 3.35,0.3 4.75,1.05c0.1,0.05 0.15,0.05 0.25,0.05c0.25,0 0.5,-0.25 0.5,-0.5V6C22.4,5.55 21.75,5.25 21,5zM21,18.5c-1.1,-0.35 -2.3,-0.5 -3.5,-0.5c-1.7,0 -4.15,0.65 -5.5,1.5V8c1.35,-0.85 3.8,-1.5 5.5,-1.5c1.2,0 2.4,0.15 3.5,0.5V18.5z")
    /** Uygulama simgesindeki traverten havuzları */
    val Terrace = icon("terrace", "M7.79,7.50 A4.21,1.15 0 0 1 16.21,7.50 A4.21,2.68 0 0 1 7.79,7.50 Z M8.48,7.62 A3.52,0.75 0 1 0 15.52,7.62 A3.52,0.75 0 1 0 8.48,7.62 Z M4.52,11.24 A4.21,1.15 0 0 1 12.93,11.24 A4.21,2.68 0 0 1 4.52,11.24 Z M5.21,11.36 A3.52,0.75 0 1 0 12.25,11.36 A3.52,0.75 0 1 0 5.21,11.36 Z M11.07,11.24 A4.21,1.15 0 0 1 19.48,11.24 A4.21,2.68 0 0 1 11.07,11.24 Z M11.75,11.36 A3.52,0.75 0 1 0 18.79,11.36 A3.52,0.75 0 1 0 11.75,11.36 Z M1.25,14.98 A4.21,1.15 0 0 1 9.66,14.98 A4.21,2.68 0 0 1 1.25,14.98 Z M1.94,15.10 A3.52,0.75 0 1 0 8.98,15.10 A3.52,0.75 0 1 0 1.94,15.10 Z M7.79,14.98 A4.21,1.15 0 0 1 16.21,14.98 A4.21,2.68 0 0 1 7.79,14.98 Z M8.48,15.10 A3.52,0.75 0 1 0 15.52,15.10 A3.52,0.75 0 1 0 8.48,15.10 Z M14.34,14.98 A4.21,1.15 0 0 1 22.75,14.98 A4.21,2.68 0 0 1 14.34,14.98 Z M15.02,15.10 A3.52,0.75 0 1 0 22.06,15.10 A3.52,0.75 0 1 0 15.02,15.10 Z")
    val Restaurant = icon(
        "restaurant",
        "M11,9H9V2H7v7H5V2H3v7c0,2.12 1.66,3.84 3.75,3.97V22h2.5v-9.03C11.34,12.84 13,11.12 13,9V2h-2V9zM16,6v8h2.5v8H21V2C18.24,2 16,4.24 16,6z",
    )
    val School = icon(
        "school",
        "M5,13.18v4L12,21l7,-3.82v-4L12,17L5,13.18zM12,3L1,9l11,6 9,-4.91V17h2V9L12,3z",
    )
    val Today = icon(
        "today",
        "M19,3h-1V1h-2v2H8V1H6v2H5C3.89,3 3.01,3.9 3.01,5L3,19c0,1.1 0.89,2 2,2h14c1.1,0 2,-0.9 2,-2V5C21,3.9 20.1,3 19,3zM19,19H5V8h14V19zM7,10h5v5H7V10z",
    )
    /** Haftalık takvim (Program sekmesi) */
    val Today2 = icon(
        "calendar_view_week",
        "M13,7h-2C10.45,7 10,7.45 10,8v8c0,0.55 0.45,1 1,1h2c0.55,0 1,-0.45 1,-1V8C14,7.45 13.55,7 13,7zM6,7H4C3.45,7 3,7.45 3,8v8c0,0.55 0.45,1 1,1h2c0.55,0 1,-0.45 1,-1V8C7,7.45 6.55,7 6,7zM20,7h-2c-0.55,0 -1,0.45 -1,1v8c0,0.55 0.45,1 1,1h2c0.55,0 1,-0.45 1,-1V8C21,7.45 20.55,7 20,7z",
    )
    val Campaign = icon(
        "campaign",
        "M18,11v2h4v-2H18zM16,17.61c0.96,0.71 2.21,1.65 3.2,2.39c0.4,-0.53 0.8,-1.07 1.2,-1.6c-0.99,-0.74 -2.24,-1.68 -3.2,-2.4C16.8,16.54 16.4,17.08 16,17.61zM20.4,5.6C20,5.07 19.6,4.53 19.2,4c-0.99,0.74 -2.24,1.68 -3.2,2.4c0.4,0.53 0.8,1.07 1.2,1.6C18.16,7.28 19.41,6.35 20.4,5.6zM4,9c-1.1,0 -2,0.9 -2,2v2c0,1.1 0.9,2 2,2h1v4h2v-4h1l5,3V6L8,9H4zM15.5,12c0,-1.33 -0.58,-2.53 -1.5,-3.35v6.69C14.92,14.53 15.5,13.33 15.5,12z",
    )
    val Fingerprint = icon(
        "fingerprint",
        "M17.81,4.47c-0.08,0 -0.16,-0.02 -0.23,-0.06C15.66,3.42 14,3 12.01,3c-1.98,0 -3.86,0.47 -5.57,1.41c-0.24,0.13 -0.54,0.04 -0.68,-0.2c-0.13,-0.24 -0.04,-0.55 0.2,-0.68C7.82,2.52 9.86,2 12.01,2c2.13,0 3.99,0.47 6.03,1.52c0.25,0.13 0.34,0.43 0.21,0.67c-0.09,0.18 -0.26,0.28 -0.44,0.28zM3.5,9.72c-0.1,0 -0.2,-0.03 -0.29,-0.09c-0.23,-0.16 -0.28,-0.47 -0.12,-0.7c0.99,-1.4 2.25,-2.5 3.75,-3.27C9.98,4.04 14,4.03 17.15,5.65c1.5,0.77 2.76,1.86 3.75,3.25c0.16,0.22 0.11,0.54 -0.12,0.7c-0.23,0.16 -0.54,0.11 -0.7,-0.12c-0.9,-1.26 -2.04,-2.25 -3.39,-2.94c-2.87,-1.47 -6.54,-1.47 -9.4,0.01c-1.36,0.7 -2.5,1.7 -3.4,2.96c-0.08,0.14 -0.23,0.21 -0.39,0.21zM9.75,21.79c-0.13,0 -0.26,-0.05 -0.35,-0.15c-0.87,-0.87 -1.34,-1.43 -2.01,-2.64c-0.69,-1.23 -1.05,-2.73 -1.05,-4.34c0,-2.97 2.54,-5.39 5.66,-5.39s5.66,2.42 5.66,5.39c0,0.28 -0.22,0.5 -0.5,0.5s-0.5,-0.22 -0.5,-0.5c0,-2.42 -2.09,-4.39 -4.66,-4.39c-2.57,0 -4.66,1.97 -4.66,4.39c0,1.44 0.32,2.77 0.93,3.85c0.64,1.15 1.08,1.64 1.85,2.42c0.19,0.2 0.19,0.51 0,0.71c-0.11,0.1 -0.24,0.15 -0.37,0.15zM16.92,19.94c-1.19,0 -2.24,-0.3 -3.1,-0.89c-1.49,-1.01 -2.38,-2.65 -2.38,-4.39c0,-0.28 0.22,-0.5 0.5,-0.5s0.5,0.22 0.5,0.5c0,1.41 0.72,2.74 1.94,3.56c0.71,0.48 1.54,0.71 2.54,0.71c0.24,0 0.64,-0.03 1.04,-0.1c0.27,-0.05 0.53,0.13 0.58,0.41c0.05,0.27 -0.13,0.53 -0.41,0.58c-0.57,0.11 -1.07,0.12 -1.21,0.12zM14.91,22c-0.04,0 -0.09,-0.01 -0.13,-0.02c-1.59,-0.44 -2.63,-1.03 -3.72,-2.1c-1.4,-1.39 -2.17,-3.24 -2.17,-5.22c0,-1.62 1.38,-2.94 3.08,-2.94c1.7,0 3.08,1.32 3.08,2.94c0,1.07 0.93,1.94 2.08,1.94s2.08,-0.87 2.08,-1.94c0,-3.77 -3.25,-6.83 -7.25,-6.83c-2.84,0 -5.44,1.58 -6.61,4.03c-0.39,0.81 -0.59,1.76 -0.59,2.8c0,0.78 0.07,2.01 0.67,3.61c0.1,0.26 -0.03,0.55 -0.29,0.64c-0.26,0.1 -0.55,-0.04 -0.64,-0.29c-0.49,-1.31 -0.73,-2.61 -0.73,-3.96c0,-1.2 0.23,-2.29 0.68,-3.24c1.33,-2.79 4.28,-4.6 7.51,-4.6c4.55,0 8.25,3.51 8.25,7.83c0,1.62 -1.38,2.94 -3.08,2.94s-3.08,-1.32 -3.08,-2.94c0,-1.07 -0.93,-1.94 -2.08,-1.94s-2.08,0.87 -2.08,1.94c0,1.71 0.66,3.31 1.87,4.51c0.95,0.94 1.86,1.46 3.27,1.85c0.27,0.07 0.42,0.35 0.35,0.61c-0.05,0.23 -0.26,0.38 -0.47,0.38z",
    )
}

@Composable
fun Avatar(name: String, photo: String?, size: Dp = 48.dp) {
    val bmp by produceState<ImageBitmap?>(null, photo) {
        value = withContext(Dispatchers.IO) { runCatching { loadImage(photo) }.getOrNull() }
    }
    Box(
        Modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        val b = bmp
        if (b != null) {
            Image(b, null, contentScale = ContentScale.Crop, modifier = Modifier.size(size))
        } else {
            val initials = name.split(" ").filter { it.isNotBlank() }.let { p ->
                ((p.firstOrNull()?.take(1) ?: "") + (if (p.size > 1) p.last().take(1) else "")).uppercase(TR)
            }
            Text(initials.ifBlank { "?" }, color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.36f).sp)
        }
    }
}

private fun loadImage(photo: String?): ImageBitmap? {
    if (photo.isNullOrBlank()) return null
    val bytes = when {
        photo.startsWith("data:") -> Base64.decode(photo.substringAfter(","), Base64.DEFAULT)
        photo.startsWith("http") -> URL(photo).openStream().use { it.readBytes() }
        photo.length > 200 -> Base64.decode(photo, Base64.DEFAULT) // çıplak base64
        else -> return null
    }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
}

/** Ekran her öne geldiğinde artan sayaç (izin/ayar durumlarını tazelemek için). */
@Composable
fun rememberResumeTick(): Int {
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }
    return tick
}

/** "CENG 309 İŞARET İŞLEME" -> "CENG 309 İşaret İşleme": ders kodu ve Roma rakamları büyük kalır. */
fun capitalizeTr(s: String): String {
    val words = s.trim().split(Regex("\\s+"))
    return words.mapIndexed { i, w ->
        val next = words.getOrNull(i + 1)
        val isCode = w.length in 2..5 && w.all { it.isLetter() } && next != null && next.firstOrNull()?.isDigit() == true
        val isRoman = w.isNotEmpty() && w.all { it in "IVX" } && w.length <= 4 && i > 0
        when {
            isCode || isRoman || w.any { it.isDigit() } -> w
            else -> w.lowercase(TR).replaceFirstChar { it.titlecase(TR) }
        }
    }.joinToString(" ")
}

val TR_SHORT_DAYS = listOf("Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz")
fun shortDay(trName: String) = TR_SHORT_DAYS.getOrElse(TR_DAYS.indexOf(trName)) { trName.take(3) }

fun minutesText(min: Long): String = when {
    min < 1 -> "az kaldı"
    min < 60 -> "$min dk"
    else -> "${min / 60} sa ${min % 60} dk"
}
