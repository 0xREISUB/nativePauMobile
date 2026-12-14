package com.kampus.pau.data

import android.content.Context
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlinx.coroutines.async

sealed interface LoginResult {
    data class Success(val users: List<PauUser>) : LoginResult
    data class NeedDeviceVerification(val message: String) : LoginResult
    data class SmsSent(val message: String) : LoginResult
    data class Error(val message: String) : LoginResult
}

/**
 * Oturum bilgisi (uygulamaya özel SharedPreferences) + API çağrıları.
 * Şifre burada TUTULMAZ; parmak iziyle korunan CredentialVault'ta durur.
 */
class PauRepository private constructor(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("session", Context.MODE_PRIVATE)

    val deviceId: String = prefs.getString("deviceId", null) ?: UUID.randomUUID().toString().also {
        prefs.edit().putString("deviceId", it).apply()
    }

    var authKey: String?
        get() = prefs.getString("authKey", null)
        private set(v) = prefs.edit().putString("authKey", v).apply()

    var username: String?
        get() = prefs.getString("username", null)
        private set(v) = prefs.edit().putString("username", v).apply()

    val displayName: String get() = prefs.getString("name", null).orEmpty()
    val email: String get() = prefs.getString("email", null).orEmpty()

    val users: List<PauUser>
        get() = runCatching { JSONArray(prefs.getString("users", "[]")).objects().map(PauUser::from) }.getOrDefault(emptyList())

    val selectedUser: PauUser?
        get() = prefs.getString("selectedUser", null)?.let { runCatching { PauUser.from(JSONObject(it)) }.getOrNull() }

    val profileJson: String? get() = prefs.getString("profile", null)
    val profile: Profile? get() = profileJson?.let { runCatching { Profile.from(JSONObject(it)) }.getOrNull() }

    fun selectUser(u: PauUser) = prefs.edit().putString("selectedUser", u.raw.toString()).apply()

    fun clearSession() {
        prefs.edit().remove("authKey").remove("users").remove("selectedUser").remove("profile")
            .remove("name").remove("email").apply()
    }

    // ---------- Kimlik ----------

    /** smsauth: "" normal giriş, "1" SMS kodu iste, "123456" kodla doğrula */
    suspend fun login(user: String, password: String, smsauth: String = ""): LoginResult {
        val r = try {
            PauApi.call(
                "Mapi/Login",
                mapOf(
                    "username" to user,
                    "password" to Base64.encodeToString(password.toByteArray(Charsets.UTF_8), Base64.NO_WRAP),
                    "deviceId" to deviceId,
                    "smsauth" to smsauth,
                    "lang" to "tr",
                ),
            )
        } catch (e: Exception) {
            return LoginResult.Error(e.message ?: "Bağlantı hatası")
        }
        return when (r.errorCode) {
            "00" -> {
                if (smsauth == "1") return LoginResult.SmsSent(r.message.ifBlank { "Doğrulama kodu gönderildi." })
                val key = r.optString("authKey")
                if (key.isBlank()) return LoginResult.Error("Sunucu oturum anahtarı döndürmedi.")
                prefs.edit()
                    .putString("authKey", key)
                    .putString("username", user)
                    .putString("name", r.optString("firstLastname"))
                    .putString("email", r.optString("email"))
                    .putString("users", (r.optJSONArray("users") ?: JSONArray()).toString())
                    .apply()
                LoginResult.Success(users)
            }
            "AE01" -> LoginResult.NeedDeviceVerification(r.message.ifBlank { "Bu cihazın SMS ile doğrulanması gerekiyor." })
            else -> LoginResult.Error("${r.message.ifBlank { "Giriş başarısız" }} (${r.errorCode})")
        }
    }

    suspend fun isAuthValid(): Boolean {
        val key = authKey ?: return false
        return try {
            PauApi.call("/Mapi/IsAuthKeyValid", authKey = key).optBoolean("isSuccess")
        } catch (e: ApiException) {
            false
        }
    }

    suspend fun loadProfile(u: PauUser): Profile? {
        val r = authed("Mapi/GetProfile", mapOf("userId" to u.id))
        if (!r.ok) return null
        prefs.edit().putString("profile", r.toString()).apply()
        return Profile.from(r)
    }

    suspend fun logout() {
        val u = selectedUser
        runCatching { if (u != null) authed("Mapi/Logout", mapOf("deviceId" to "", "userId" to u.id)) }
        clearSession()
    }

    // ---------- Veri ----------

    suspend fun courseProgram(): List<Course> {
        val u = selectedUser ?: return emptyList()
        val r = authed("Mapi/GetCourseProgram", mapOf("userId" to u.id))
        if (!r.ok) throw ApiException(r.message.ifBlank { "Ders programı alınamadı" }, r.errorCode)
        return r.optJSONArray("result").objects().map(Course::from).sortedBy { it.startMin }
    }

    suspend fun foodMenu(): List<Food> {
        val r = PauApi.call("Mapi/GetFoodMenu")
        return r.optJSONArray("result").objects().mapNotNull(Food::from)
    }

    suspend fun announcements(size: Int = 30): List<Announcement> {
        val r = PauApi.call("Mapi/GetAnnoncements", mapOf("pageNo" to 1, "pageSize" to size, "lang" to "tr"))
        return r.optJSONArray("result").objects().map(Announcement::from)
    }

    suspend fun examProgram(): List<ExamSlot> {
        val u = selectedUser ?: return emptyList()
        val r = authed("Mapi/GetStudentExamProgram", mapOf("userId" to u.id))
        if (!r.ok) throw ApiException(r.message.ifBlank { "Sınav programı alınamadı" }, r.errorCode)
        return r.optJSONArray("result").objects().map(ExamSlot::from)
            .filter { it.course.isNotBlank() || it.exam.isNotBlank() }
            .sortedBy { it.start ?: java.time.LocalDateTime.MAX }
    }

    /** Üç not ucunu paralel çağırır; biri patlarsa diğerleri yine gösterilir. */
    suspend fun grades(): Grades = kotlinx.coroutines.coroutineScope {
        val u = selectedUser ?: return@coroutineScope Grades()
        val p = mapOf("userId" to u.id)
        val ex = async { runCatching { authed("Mapi/GetStudentExamGrades", p) } }
        val cs = async { runCatching { authed("Mapi/GetStudentCourseDetails", p) } }
        val sm = async { runCatching { authed("Mapi/GetSemesterGrade", p) } }
        val errors = mutableListOf<String>()

        fun JSONObject?.okOrNote(what: String): JSONObject? {
            if (this == null) { errors += "$what alınamadı"; return null }
            if (!optBoolean("isSuccess") && !ok) { errors += message.ifBlank { "$what alınamadı" }; return null }
            return this
        }

        val exams = ex.await().getOrNull().okOrNote("Sınav notları")
            ?.optJSONArray("result").objects().map(ExamGrade::from)
            .sortedByDescending { it.announced ?: it.examDate }
        val courses = cs.await().getOrNull().okOrNote("Ders notları")
            ?.optJSONArray("result").objects().map(CourseGrade::from)
        val summary = sm.await().getOrNull().okOrNote("Ortalama")
            ?.optJSONObject("result")?.let(GradeSummary::from)
        Grades(exams.orEmpty(), courses.orEmpty(), summary, errors)
    }

    suspend fun pendingApproval(): Approval? {
        val u = selectedUser ?: return null
        val r = authed("Mapi/MobileApprovalList", mapOf("userId" to u.id))
        if (!r.optBoolean("isSuccess")) return null
        return r.optJSONArray("result").objects().map(Approval::from).firstOrNull { it.remainingSec > 0 }
    }

    suspend fun confirmApproval(approvalId: Any, approve: Boolean) {
        val u = selectedUser ?: throw ApiException("Kullanıcı seçili değil")
        val r = authed(
            "Mapi/MobileApprovalConfirm",
            mapOf("approvalId" to approvalId, "userId" to u.id, "isApproved" to approve),
        )
        if (!r.ok) throw ApiException(r.message.ifBlank { "İşlem başarısız" }, r.errorCode)
    }

    private suspend fun authed(type: String, params: Map<String, Any?>): JSONObject {
        val key = authKey ?: throw ApiException("Oturum yok", "NOAUTH")
        return PauApi.call(type, params, key)
    }

    companion object {
        @Volatile private var instance: PauRepository? = null
        fun get(ctx: Context): PauRepository =
            instance ?: synchronized(this) { instance ?: PauRepository(ctx.applicationContext).also { instance = it } }
    }
}
