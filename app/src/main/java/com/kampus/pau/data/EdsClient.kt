package com.kampus.pau.data

import android.content.Context
import android.util.Log
import android.webkit.CookieManager
import com.kampus.pau.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/** EDS oturumu düştü; Pusula üzerinden yeniden bağlanmak gerekiyor. */
class EdsExpired : IOException("EDS oturumu sona erdi")

data class EdsEvent(
    val id: Long,
    val name: String,
    val course: String,
    val module: String,
    val due: LocalDateTime,
    val url: String,
    val action: String?,
    val overdue: Boolean,
) {
    companion object {
        private val suffix = Regex("""\s+(süresi doluyor|açılıyor|kapanıyor|bitiyor|is due|opens|closes)\s*$""", RegexOption.IGNORE_CASE)
        fun from(o: JSONObject): EdsEvent {
            val c = o.optJSONObject("course")
            return EdsEvent(
                id = o.optLong("id"),
                name = o.optString("name").replace(suffix, "").trim(),
                course = c?.optString("fullname")?.let { EdsCourse.split(it).second }.orEmpty(),
                module = o.optString("modulename"),
                due = LocalDateTime.ofInstant(Instant.ofEpochSecond(o.optLong("timesort")), ZoneId.systemDefault()),
                url = o.optJSONObject("action")?.optString("url")?.takeIf { it.startsWith("http") } ?: o.optString("url"),
                action = o.optJSONObject("action")?.takeIf { it.optBoolean("actionable", true) }?.optString("name")?.ifBlank { null },
                overdue = o.optBoolean("overdue"),
            )
        }
    }
}

data class EdsCourse(val id: Long, val term: String, val name: String, val url: String) {
    companion object {
        private val termRe = Regex("""^\s*\(([^)]*)\)\s*""")

        /** "(2026-2027 Güz) İŞARET İŞLEME " -> ("2026-2027 Güz", "İŞARET İŞLEME") */
        fun split(full: String): Pair<String, String> {
            val m = termRe.find(full) ?: return "" to full.trim()
            return m.groupValues[1].trim() to full.substring(m.range.last + 1).trim()
        }

        fun from(o: JSONObject): EdsCourse {
            val (term, name) = split(o.optString("fullname"))
            return EdsCourse(o.optLong("id"), term, name, o.optString("viewurl"))
        }

        /** "2026-2027 Güz" sıralaması: yıl, sonra Güz < Bahar < Yaz */
        fun termKey(t: String): Int {
            val year = Regex("""(\d{4})""").find(t)?.value?.toIntOrNull() ?: 0
            val part = when {
                t.contains("Bahar", true) -> 1
                t.contains("Yaz", true) -> 2
                else -> 0
            }
            return year * 10 + part
        }
    }
}

data class EdsItem(val name: String, val type: String, val url: String?, val note: String)
data class EdsSection(val title: String, val summary: String, val items: List<EdsItem>)

data class EdsData(
    val events: List<EdsEvent> = emptyList(),
    val courses: List<EdsCourse> = emptyList(),
    val unread: Int = 0,
    val fetchedAt: Long = 0,
)

/**
 * PAÜ EDS (Moodle 3.x). Mobil web servisi kapalı olduğu için sitenin kendi
 * AJAX uç noktası oturum çereziyle kullanılır; oturum Pusula girişiyle açılır.
 */
class EdsClient private constructor(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("eds", Context.MODE_PRIVATE)

    /** eds.pau.edu.tr/<site>/ ; 0 = hiç bağlanılmadı */
    var site: Int
        get() = prefs.getInt("site", 0)
        private set(v) = prefs.edit().putInt("site", v).apply()

    val connected get() = site > 0 && cookie != null
    val base get() = "https://eds.pau.edu.tr/$site"

    private var cookie: String?
        get() = prefs.getString("cookie", null)
        set(v) = prefs.edit().putString("cookie", v).apply()
    private var sesskey: String?
        get() = prefs.getString("sesskey", null)
        set(v) = prefs.edit().putString("sesskey", v).apply()
    private var userId: Long
        get() = prefs.getLong("userId", 0)
        set(v) = prefs.edit().putLong("userId", v).apply()

    // ---------------------------------------------------------------- Kendi girişimizin onayı

    /** Kampüs'ün Pusula girişi başlattığı an (0: bağlanma yok). Süreç içinde tutulur. */
    @Volatile var connectingSince: Long = 0

    /** Kendi EDS girişlerimizin Mobil Onayını otomatik ver (öğrenilmiş cihaz özetiyle sınırlı). */
    var autoApprove: Boolean
        get() = prefs.getBoolean("autoApprove", true)
        set(v) = prefs.edit().putBoolean("autoApprove", v).apply()

    /** Kullanıcının elle onayladığı Kampüs girişinin cihaz özeti. */
    var approvalHash: String?
        get() = prefs.getString("approvalHash", null)
        private set(v) = prefs.edit().putString("approvalHash", v).apply()

    /** Onay isteği, şu an Kampüs'ün yaptığı Pusula girişine mi ait? */
    fun isOurLogin(a: Approval): Boolean {
        val since = connectingSince
        if (since == 0L || System.currentTimeMillis() - since > 120_000) return false
        if (!a.desc.contains("Pusula", ignoreCase = true)) return false
        return (a.requestMillis ?: 0L) >= since - 5_000
    }

    fun shouldAutoApprove(a: Approval): Boolean =
        autoApprove && isOurLogin(a) && a.deviceHash.isNotBlank() && a.deviceHash == approvalHash

    /** Kullanıcı kendi girişimizi elle onayladığında cihaz özetini öğren. */
    fun learn(a: Approval) {
        if (isOurLogin(a) && a.deviceHash.isNotBlank()) approvalHash = a.deviceHash
    }

    /** Onay sorulmadan arka planda yeniden bağlanılabilir mi? */
    val canReconnectQuietly get() = autoApprove && approvalHash != null

    /** Oturumu canlı tutar (Moodle hareketsizlikte 2 saatte düşürüyor). */
    suspend fun touch() { call("core_session_touch") }

    val cacheAgeMs get() = System.currentTimeMillis() - (cached()?.fetchedAt ?: 0L)

    /** Bağlanma ekranı EDS'ye ulaştığında: WebView çerezlerini sakla. */
    fun onConnected(newSite: Int): Boolean {
        site = newSite
        val all = CookieManager.getInstance().getCookie("https://eds.pau.edu.tr/$newSite/") ?: return false
        val moodle = all.split(";").map { it.trim() }.filter { it.startsWith("MoodleSession") }
        if (moodle.isEmpty()) return false
        cookie = moodle.joinToString("; ")
        sesskey = null
        return true
    }

    /** Uygulama yeniden açıldığında WebView'in çerez deposu boş olabilir; saklananı geri koy. */
    fun restoreWebCookie() {
        val c = cookie ?: return
        val cm = CookieManager.getInstance()
        c.split(";").map { it.trim() }.filter { it.isNotEmpty() }.forEach {
            cm.setCookie("$base/", "$it; path=/$site/; Secure; HttpOnly")
        }
        cm.flush()
    }

    fun disconnect() {
        prefs.edit().clear().apply()
        CookieManager.getInstance().removeSessionCookies(null)
    }

    // ---------------------------------------------------------------- HTTP

    private fun open(url: String, post: String? = null, follow: Boolean = false): HttpURLConnection {
        val c = URL(url).openConnection() as HttpURLConnection
        c.instanceFollowRedirects = follow
        c.connectTimeout = 15_000
        c.readTimeout = 20_000
        c.setRequestProperty("Cookie", cookie ?: throw EdsExpired())
        c.setRequestProperty("User-Agent", UA)
        if (post != null) {
            c.requestMethod = "POST"
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            c.setRequestProperty("X-Requested-With", "XMLHttpRequest")
            c.outputStream.use { it.write(post.toByteArray()) }
        }
        return c
    }

    private suspend fun fetchSesskey(): String = withContext(Dispatchers.IO) {
        val c = open("$base/my/")
        try {
            if (c.responseCode in 300..399) throw EdsExpired()
            val html = c.inputStream.bufferedReader().readText()
            val key = Regex(""""sesskey":"([A-Za-z0-9]+)"""").find(html)?.groupValues?.get(1) ?: throw EdsExpired()
            sesskey = key
            key
        } finally { c.disconnect() }
    }

    /** Tek bir Moodle AJAX çağrısı; sesskey eskiyse bir kez yenileyip tekrar dener. */
    suspend fun call(method: String, args: JSONObject = JSONObject()): Any? {
        repeat(2) { attempt ->
            val key = sesskey ?: fetchSesskey()
            val body = JSONArray().put(JSONObject().put("index", 0).put("methodname", method).put("args", args)).toString()
            val text = withContext(Dispatchers.IO) {
                val c = open("$base/lib/ajax/service.php?sesskey=$key&info=$method", body)
                try {
                    if (c.responseCode in 300..399) throw EdsExpired()
                    (if (c.responseCode >= 400) c.errorStream else c.inputStream)?.bufferedReader()?.readText().orEmpty()
                } finally { c.disconnect() }
            }
            if (BuildConfig.LOG_API) Log.d("PauApi", "EDS $method -> ${text.take(400)}")
            val parsed = runCatching { org.json.JSONTokener(text).nextValue() }.getOrNull()
            val r = when (parsed) {
                is JSONArray -> parsed.optJSONObject(0)
                is JSONObject -> parsed
                else -> null
            } ?: throw IOException("EDS beklenmeyen yanıt verdi")
            if (!r.optBoolean("error")) return r.opt("data")
            val code = r.optJSONObject("exception")?.optString("errorcode") ?: r.optString("errorcode")
            when (code) {
                "invalidsesskey" -> if (attempt == 0) { sesskey = null; return@repeat }
                "servicerequireslogin", "requireloginerror", "sessiontimedout" -> throw EdsExpired()
            }
            val msg = r.optJSONObject("exception")?.optString("message") ?: r.optString("error")
            throw IOException(msg.ifBlank { "EDS hatası: $code" })
        }
        throw EdsExpired()
    }

    // ---------------------------------------------------------------- Veri

    suspend fun load(): EdsData {
        val t = call("core_session_time_remaining") as? JSONObject
        t?.optLong("userid")?.takeIf { it > 0 }?.let { userId = it }
        val now = System.currentTimeMillis() / 1000
        val ev = call(
            "core_calendar_get_action_events_by_timesort",
            JSONObject().put("limitnum", 30).put("timesortfrom", now - 2 * 86400).put("limittononsuspendedevents", true),
        ) as? JSONObject
        val cr = call(
            "core_course_get_enrolled_courses_by_timeline_classification",
            JSONObject().put("offset", 0).put("limit", 0).put("classification", "inprogress").put("sort", "fullname"),
        ) as? JSONObject
        val unread = if (userId > 0) runCatching {
            (call("message_popup_get_popup_notifications", JSONObject().put("useridto", userId).put("newestfirst", 1).put("limit", 1).put("offset", 0)) as? JSONObject)
                ?.optInt("unreadcount") ?: 0
        }.getOrDefault(0) else 0
        return EdsData(
            events = ev?.optJSONArray("events").objects().map(EdsEvent::from).sortedBy { it.due },
            courses = cr?.optJSONArray("courses").objects().map(EdsCourse::from),
            unread = unread,
            fetchedAt = System.currentTimeMillis(),
        ).also { cache(it) }
    }

    /** Ders içeriği: Moodle 3.x'te AJAX'a açık değil, ders sayfası okunur. */
    suspend fun courseContents(id: Long): List<EdsSection> = withContext(Dispatchers.IO) {
        val c = open("$base/course/view.php?id=$id")
        val html = try {
            if (c.responseCode in 300..399) throw EdsExpired()
            c.inputStream.bufferedReader().readText()
        } finally { c.disconnect() }
        val doc = Jsoup.parse(html, "$base/")
        if (doc.selectFirst("li.section") == null && doc.selectFirst("#login, form#login") != null) throw EdsExpired()
        doc.select("li.section").mapNotNull { s ->
            val items = s.select("li.activity").mapNotNull { a ->
                val nameEl = a.selectFirst(".instancename") ?: return@mapNotNull null
                nameEl.select(".accesshide").remove()
                val type = a.classNames().firstOrNull { it.startsWith("modtype_") }?.removePrefix("modtype_").orEmpty()
                if (type == "label") return@mapNotNull null
                val link = a.selectFirst("a.aalink, .activityinstance a")?.absUrl("href")?.ifBlank { null }
                val note = a.select(".resourcelinkdetails, .contentafterlink").text().trim()
                EdsItem(nameEl.text().trim(), type, link, note.take(140))
            }
            val title = s.selectFirst(".sectionname")?.text()?.trim().orEmpty()
            val summary = s.selectFirst(".summary")?.text()?.trim().orEmpty()
            if (items.isEmpty() && summary.isBlank()) null else EdsSection(title, summary.take(300), items)
        }
    }

    /** Dosya bağlantısını izleyip gerçek dosya adresini ve adını bulur (sayfa ise null). */
    suspend fun resolveFile(url: String): Pair<String, String?>? = withContext(Dispatchers.IO) {
        var target = url
        repeat(5) {
            val c = open(target)
            try {
                when (c.responseCode) {
                    in 300..399 -> {
                        val loc = c.getHeaderField("Location") ?: return@withContext null
                        if (loc.contains("/login/")) throw EdsExpired()
                        target = URL(URL(target), loc).toString()
                    }
                    else -> {
                        val type = c.contentType.orEmpty()
                        if (type.startsWith("text/html")) return@withContext null
                        val name = c.getHeaderField("Content-Disposition")
                            ?.let { Regex("""filename\*?=(?:UTF-8'')?"?([^";]+)""").find(it)?.groupValues?.get(1) }
                            ?.let { java.net.URLDecoder.decode(it, "UTF-8") }
                        return@withContext target to name
                    }
                }
            } finally { c.disconnect() }
        }
        null
    }

    val cookieHeader: String? get() = cookie

    // ---------------------------------------------------------------- Önbellek

    private fun cache(d: EdsData) {
        val o = JSONObject().put("fetchedAt", d.fetchedAt).put("unread", d.unread)
            .put("events", JSONArray(d.events.map {
                JSONObject().put("id", it.id).put("name", it.name).put("course", it.course).put("module", it.module)
                    .put("due", it.due.atZone(ZoneId.systemDefault()).toEpochSecond()).put("url", it.url)
                    .put("action", it.action).put("overdue", it.overdue)
            }))
            .put("courses", JSONArray(d.courses.map {
                JSONObject().put("id", it.id).put("term", it.term).put("name", it.name).put("url", it.url)
            }))
        prefs.edit().putString("cache", o.toString()).apply()
    }

    fun cached(): EdsData? = runCatching {
        val o = JSONObject(prefs.getString("cache", null) ?: return null)
        EdsData(
            events = o.optJSONArray("events").objects().map {
                EdsEvent(
                    it.optLong("id"), it.optString("name"), it.optString("course"), it.optString("module"),
                    LocalDateTime.ofInstant(Instant.ofEpochSecond(it.optLong("due")), ZoneId.systemDefault()),
                    it.optString("url"), it.optString("action").takeIf { a -> a.isNotBlank() && a != "null" }, it.optBoolean("overdue"),
                )
            },
            courses = o.optJSONArray("courses").objects().map { EdsCourse(it.optLong("id"), it.optString("term"), it.optString("name"), it.optString("url")) },
            unread = o.optInt("unread"),
            fetchedAt = o.optLong("fetchedAt"),
        )
    }.getOrNull()

    companion object {
        const val UA = "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Mobile Safari/537.36"
        const val CONNECT_URL = "https://pusula.pau.edu.tr/?backurl=https://pusula.pau.edu.tr/eds"

        @Volatile private var instance: EdsClient? = null
        fun get(ctx: Context) = instance ?: synchronized(this) { instance ?: EdsClient(ctx.applicationContext).also { instance = it } }
    }
}
