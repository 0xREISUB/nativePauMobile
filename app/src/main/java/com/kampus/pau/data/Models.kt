package com.kampus.pau.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

data class PauUser(val id: Any, val branchName: String, val typeId: String, val subTypeId: String, val raw: JSONObject) {
    companion object {
        fun from(o: JSONObject) = PauUser(
            id = o.opt("id") ?: "",
            branchName = o.optString("branchName"),
            typeId = o.optString("typeId"),
            subTypeId = o.optString("subTypeId"),
            raw = o,
        )
    }
}

data class Course(
    val code: String,
    val name: String,
    val day: String,
    val start: String,
    val end: String,
    val instructor: String,
    val location: String,
) {
    val startMin get() = toMinutes(start)
    val endMin get() = toMinutes(end)

    companion object {
        fun from(o: JSONObject) = Course(
            code = o.optString("courseCode"),
            name = o.optString("courseName"),
            day = o.optString("dayName"),
            start = o.optString("startTime").take(5),
            end = o.optString("endTime").take(5),
            instructor = o.optString("instructerNameSurname"),
            location = o.optString("location"),
        )

        fun toMinutes(hm: String): Int {
            val p = hm.split(":")
            return (p.getOrNull(0)?.toIntOrNull() ?: 0) * 60 + (p.getOrNull(1)?.toIntOrNull() ?: 0)
        }
    }
}

data class Food(
    val date: LocalDate,
    val dayName: String,
    val meal: String,
    val hall: String,
    val order: Int,
    val name: String,
    val kcal: Int?,
) {
    companion object {
        private val calRegex = Regex("""\s*-\s*(\d+)\s*cal\s*$""", RegexOption.IGNORE_CASE)

        fun from(o: JSONObject): Food? {
            val date = runCatching { LocalDate.parse(o.optString("day").take(10)) }.getOrNull() ?: return null
            val raw = o.optString("foodName").trim()
            val m = calRegex.find(raw)
            return Food(
                date = date,
                dayName = o.optString("dayName"),
                meal = o.optString("mealName"),
                hall = o.optString("hallName"),
                order = o.optInt("order"),
                name = (if (m != null) raw.substring(0, m.range.first) else raw).trim().turkishTitle(),
                kcal = m?.groupValues?.get(1)?.toIntOrNull(),
            )
        }
    }
}

data class Announcement(val id: Long, val title: String, val source: String, val date: LocalDateTime?) {
    companion object {
        private val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
        fun from(o: JSONObject) = Announcement(
            id = o.optLong("id"),
            title = o.optString("title").trim().replace(Regex("\\s+"), " "),
            source = o.optString("sourceSite"),
            date = runCatching { LocalDateTime.parse(o.optString("updatedDate"), fmt) }.getOrNull(),
        )
    }
}

data class Approval(
    val id: Any,
    val desc: String,
    val type: String,
    val requestMillis: Long?,
    val expireMillis: Long?,
    /** Sunucunun girişi yapan cihaz/tarayıcı için hesapladığı özet. */
    val deviceHash: String = "",
) {
    val remainingSec: Long get() = expireMillis?.let { ((it - System.currentTimeMillis()) / 1000).coerceAtLeast(0) } ?: 0
    val totalSec: Long
        get() = if (requestMillis != null && expireMillis != null) ((expireMillis - requestMillis) / 1000).coerceAtLeast(1) else 180

    companion object {
        fun from(o: JSONObject) = Approval(
            id = o.opt("approvalId") ?: "",
            desc = o.optString("desc"),
            type = o.optString("approvalType"),
            requestMillis = parseMsDate(o.optString("requestDate")),
            expireMillis = parseMsDate(o.optString("expireDate")),
            deviceHash = o.optString("deviceHash").takeUnless { it == "null" }.orEmpty(),
        )
    }
}

data class Profile(val name: String, val branch: String, val photo: String?) {
    companion object {
        fun from(o: JSONObject): Profile {
            // Site, GetProfile yanıtını olduğu gibi saklayıp firstLastname/photo'yu üst seviyeden okuyor.
            val src = if (o.has("firstLastname")) o else (o.optJSONObject("result") ?: o)
            return Profile(
                name = src.optString("firstLastname"),
                branch = src.optString("branchName"),
                photo = src.optString("photo").takeIf { it.isNotBlank() && it != "null" },
            )
        }
    }
}

/** "/Date(1734170000000+0300)/" -> epoch ms */
fun parseMsDate(s: String?): Long? =
    s?.let { Regex("""/Date\((\d+)""").find(it)?.groupValues?.get(1)?.toLongOrNull() }

fun JSONArray?.objects(): List<JSONObject> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

private val trLocale = java.util.Locale.forLanguageTag("tr-TR")

/** "MERCİMEK ÇORBASI" -> "Mercimek Çorbası" (Türkçe i/İ kurallarıyla) */
fun String.turkishTitle(): String =
    lowercase(trLocale).split(" ").joinToString(" ") { w ->
        w.replaceFirstChar { if (it.isLowerCase()) it.titlecase(trLocale) else it.toString() }
    }

val TR_DAYS = listOf("Pazartesi", "Salı", "Çarşamba", "Perşembe", "Cuma", "Cumartesi", "Pazar")

// ---------------- Notlar ----------------

data class ExamGrade(
    val course: String,
    val exam: String,
    val grade: Double?,
    val gradeText: String,
    val announced: LocalDateTime?,
    val examDate: LocalDateTime?,
) {
    companion object {
        fun from(o: JSONObject) = ExamGrade(
            course = o.optString("courseName").trim(),
            exam = o.optString("examName").trim(),
            grade = o.optString("grade100").toGrade(),
            gradeText = o.optString("grade100").let { if (it == "null") "" else it.trim() },
            announced = parseAnyDate(o.optString("announceDate")),
            examDate = parseAnyDate(o.optString("examDate").ifBlank { o.optString("examStartDate") }),
        )
    }
}

data class CourseGrade(
    val code: String,
    val name: String,
    val term: String,
    val akts: String,
    val instructor: String,
    val letter: String,
    val grade: Double?,
) {
    companion object {
        fun from(o: JSONObject) = CourseGrade(
            code = o.optString("courseCode").trim(),
            name = o.optString("courseName").trim(),
            term = o.optString("term").trim().ifBlank { "Dönem bilgisi yok" },
            akts = o.optString("akts").let { if (it == "null") "" else it },
            instructor = o.optString("instructerNameSurname").trim(),
            letter = o.optString("gradeStr").let { if (it == "null") "" else it.trim() },
            // Sunucu notu girilmemiş dersler için 0 döndürüyor.
            grade = o.optString("grade100").toGrade()?.takeUnless { it == 0.0 && o.optString("gradeStr").let { l -> l.isBlank() || l == "null" } },
        )
    }
}

data class SemesterAvg(val no: String, val grade: Double?, val akts: String)

data class GradeSummary(val gano: String, val earnedAkts: String, val semesters: List<SemesterAvg>) {
    companion object {
        fun from(o: JSONObject) = GradeSummary(
            gano = o.optString("academicGrade").let { if (it == "null") "" else it },
            earnedAkts = o.optString("earnedAKTS").let { if (it == "null") "" else it },
            semesters = o.optJSONArray("semesterGrade").objects().map {
                SemesterAvg(
                    no = it.optString("semesterNo"),
                    grade = it.optString("grade").toGrade()?.takeIf { g -> g != 0.0 },
                    akts = it.optString("akts").takeIf { a -> a != "0" && a != "null" }.orEmpty(),
                )
            }.filter { it.grade != null || it.akts.isNotBlank() },
        )
    }
}

data class Grades(
    val exams: List<ExamGrade> = emptyList(),
    val courses: List<CourseGrade> = emptyList(),
    val summary: GradeSummary? = null,
    val errors: List<String> = emptyList(),
)

private fun String?.toGrade(): Double? = this?.trim()?.replace(',', '.')?.toDoubleOrNull()

fun parseAnyDate(s: String?): LocalDateTime? {
    if (s.isNullOrBlank() || s == "null") return null
    parseMsDate(s)?.let {
        return LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(it), java.time.ZoneId.systemDefault())
    }
    runCatching { return LocalDateTime.parse(s.take(19).replace(' ', 'T')) }
    runCatching { return LocalDate.parse(s.take(10)).atStartOfDay() }
    runCatching { return LocalDateTime.parse(s.take(16), DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")) }
    runCatching { return LocalDate.parse(s.take(10), DateTimeFormatter.ofPattern("dd.MM.yyyy")).atStartOfDay() }
    return null
}

// ---------------- Sınav programı ----------------

data class ExamSlot(
    val course: String,
    val exam: String,
    val start: LocalDateTime?,
    val end: LocalDateTime?,
    val location: String,
) {
    companion object {
        fun from(o: JSONObject) = ExamSlot(
            course = o.optString("courseName").trim(),
            exam = o.optString("examName").trim(),
            start = parseAnyDate(o.optString("examStartDate")),
            end = parseAnyDate(o.optString("examEndDate")),
            location = o.optString("examLocation").let { if (it == "null") "" else it.trim() },
        )
    }
}
