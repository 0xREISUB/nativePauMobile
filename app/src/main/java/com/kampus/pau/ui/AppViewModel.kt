package com.kampus.pau.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kampus.pau.data.Announcement
import com.kampus.pau.data.ApiException
import com.kampus.pau.data.Approval
import com.kampus.pau.data.Course
import com.kampus.pau.data.EdsClient
import com.kampus.pau.data.EdsCourse
import com.kampus.pau.data.EdsData
import com.kampus.pau.data.EdsExpired
import com.kampus.pau.data.EdsItem
import com.kampus.pau.data.EdsSection
import com.kampus.pau.data.ExamSlot
import com.kampus.pau.data.Food
import com.kampus.pau.data.Grades
import com.kampus.pau.data.LoginResult
import com.kampus.pau.data.PauRepository
import com.kampus.pau.data.PauUser
import com.kampus.pau.data.Profile
import com.kampus.pau.notify.ApprovalNotifier
import com.kampus.pau.security.CredentialVault
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

sealed interface Gate {
    data object Loading : Gate
    data class Locked(val status: String? = null, val error: String? = null) : Gate
    data class Login(val user: String = "", val error: String? = null, val busy: Boolean = false) : Gate
    data class Sms(val user: String, val pass: String, val codeSent: Boolean = false, val info: String? = null, val busy: Boolean = false) : Gate
    data class EnrollBio(val user: String, val pass: String, val users: List<PauUser>) : Gate
    data class SelectUser(val users: List<PauUser>) : Gate
    data object Ready : Gate
}

enum class Tab { Today, Schedule, Eds, Grades, Food, News, More }

enum class EdsStatus { NotConnected, Idle, Loading, Connecting, Expired, NeedsUser, Error }

data class EdsUi(
    val data: EdsData? = null,
    val status: EdsStatus = EdsStatus.NotConnected,
    val error: String? = null,
)

data class EdsCourseUi(val course: EdsCourse, val sections: List<EdsSection>? = null, val loading: Boolean = true, val error: String? = null)

/** Pusula üzerinden EDS'ye giriş yapan WebView: arka planda ya da ekranda. */
enum class EdsConn { Silent, Visible }

data class HomeData(
    val profile: Profile? = null,
    val courses: List<Course> = emptyList(),
    val coursesError: String? = null,
    val coursesLoading: Boolean = false,
    val food: List<Food> = emptyList(),
    val news: List<Announcement> = emptyList(),
    val grades: Grades? = null,
    val exams: List<ExamSlot> = emptyList(),
    val examsError: String? = null,
    val gradesLoading: Boolean = false,
    val approval: Approval? = null,
    val approvalBusy: Boolean = false,
    val toast: String? = null,
    val refreshing: Boolean = false,
    val eds: EdsUi = EdsUi(),
)

class AppViewModel(app: Application) : AndroidViewModel(app) {
    val repo = PauRepository.get(app)
    val vault = CredentialVault(app)

    private val _gate = MutableStateFlow<Gate>(Gate.Loading)
    val gate: StateFlow<Gate> = _gate.asStateFlow()

    val eds = EdsClient.get(app)

    private val _data = MutableStateFlow(
        HomeData(
            profile = repo.profile,
            eds = EdsUi(eds.cached(), if (eds.connected) EdsStatus.Idle else EdsStatus.NotConnected),
        ),
    )
    val data: StateFlow<HomeData> = _data.asStateFlow()

    private val _tab = MutableStateFlow(Tab.Today)
    val tab: StateFlow<Tab> = _tab.asStateFlow()

    private val _webUrl = MutableStateFlow<String?>(null)
    val webUrl: StateFlow<String?> = _webUrl.asStateFlow()

    private val uiPrefs = app.getSharedPreferences("ui", android.content.Context.MODE_PRIVATE)
    private val _hall = MutableStateFlow(uiPrefs.getString("hall", "Yemekhane")!!)
    val preferredHall: StateFlow<String> = _hall.asStateFlow()
    fun setHall(h: String) { _hall.value = h; uiPrefs.edit().putString("hall", h).apply() }

    /** Parmak iziyle çözülen şifre; sadece süreç yaşadığı sürece bellekte durur. */
    private var password: String? = null
    private val authMutex = Mutex()

    init {
        start()
    }

    private fun start() {
        _gate.value = when {
            vault.hasCredentials -> Gate.Locked()
            repo.authKey != null -> Gate.Loading.also {
                viewModelScope.launch {
                    if (repo.isAuthValid()) proceed(repo.users)
                    else _gate.value = Gate.Login(repo.username.orEmpty(), "Oturum süresi dolmuş, tekrar giriş yap.")
                }
            }
            else -> Gate.Login(repo.username.orEmpty())
        }
    }

    // ---------- Kilit / giriş ----------

    private var unlocking = false

    fun onUnlocked(pass: String?) {
        if (unlocking || _gate.value is Gate.Ready) return
        if (pass == null) {
            _gate.value = Gate.Login(vault.username.orEmpty(), "Kayıtlı şifre çözülemedi, tekrar gir.")
            return
        }
        password = pass
        val user = vault.username ?: repo.username.orEmpty()
        unlocking = true
        viewModelScope.launch {
          try {
            _gate.value = Gate.Locked(status = "Oturum kontrol ediliyor…")
            if (repo.authKey != null && repo.isAuthValid()) {
                proceed(repo.users); return@launch
            }
            _gate.value = Gate.Locked(status = "Giriş yapılıyor…")
            when (val r = repo.login(user, pass)) {
                is LoginResult.Success -> proceed(r.users)
                is LoginResult.NeedDeviceVerification -> _gate.value = Gate.Sms(user, pass, info = r.message)
                is LoginResult.Error -> _gate.value = Gate.Locked(error = r.message)
                is LoginResult.SmsSent -> Unit
            }
          } finally {
            unlocking = false
          }
        }
    }

    fun unlockFailed(msg: String?) {
        _gate.value = Gate.Locked(error = msg)
    }

    fun usePasswordInstead() {
        _gate.value = Gate.Login(vault.username ?: repo.username.orEmpty())
    }

    fun submitLogin(user: String, pass: String) {
        val u = user.trim()
        if (u.isEmpty() || pass.isEmpty()) return
        _gate.value = Gate.Login(u, busy = true)
        viewModelScope.launch {
            when (val r = repo.login(u, pass)) {
                is LoginResult.Success -> afterPasswordLogin(u, pass, r.users)
                is LoginResult.NeedDeviceVerification -> _gate.value = Gate.Sms(u, pass, info = r.message)
                is LoginResult.Error -> _gate.value = Gate.Login(u, r.message)
                is LoginResult.SmsSent -> Unit
            }
        }
    }

    fun requestSms() {
        val g = _gate.value as? Gate.Sms ?: return
        _gate.value = g.copy(busy = true)
        viewModelScope.launch {
            _gate.value = when (val r = repo.login(g.user, g.pass, "1")) {
                is LoginResult.SmsSent -> g.copy(codeSent = true, info = r.message, busy = false)
                is LoginResult.Error -> g.copy(info = r.message, busy = false)
                else -> g.copy(busy = false)
            }
        }
    }

    fun submitSms(code: String) {
        val g = _gate.value as? Gate.Sms ?: return
        _gate.value = g.copy(busy = true)
        viewModelScope.launch {
            when (val r = repo.login(g.user, g.pass, code.trim())) {
                is LoginResult.Success -> afterPasswordLogin(g.user, g.pass, r.users)
                is LoginResult.Error -> _gate.value = g.copy(info = r.message, busy = false)
                is LoginResult.NeedDeviceVerification -> _gate.value = g.copy(info = r.message, busy = false)
                is LoginResult.SmsSent -> _gate.value = g.copy(busy = false)
            }
        }
    }

    fun cancelSms() {
        val g = _gate.value as? Gate.Sms ?: return
        _gate.value = Gate.Login(g.user)
    }

    private fun afterPasswordLogin(user: String, pass: String, users: List<PauUser>) {
        password = pass
        val alreadySaved = vault.hasCredentials && vault.username == user
        if (!alreadySaved && CredentialVault.canUseBiometric(getApplication())) {
            _gate.value = Gate.EnrollBio(user, pass, users)
        } else {
            proceed(users)
        }
    }

    fun enrollFinished() {
        val g = _gate.value as? Gate.EnrollBio ?: return
        proceed(g.users)
    }

    private fun proceed(users: List<PauUser>) {
        val sel = repo.selectedUser
        when {
            sel != null && users.any { it.id.toString() == sel.id.toString() } -> ready()
            users.size == 1 -> { repo.selectUser(users[0]); ready() }
            users.isEmpty() && sel != null -> ready()
            users.isEmpty() -> _gate.value = Gate.Login(repo.username.orEmpty(), "Hesapta kullanıcı profili bulunamadı.")
            else -> _gate.value = Gate.SelectUser(users)
        }
    }

    fun selectUser(u: PauUser) {
        repo.selectUser(u)
        _data.update { HomeData() }
        ready()
    }

    fun switchUser() {
        val users = repo.users
        if (users.size > 1) _gate.value = Gate.SelectUser(users)
    }

    private fun ready() {
        _gate.value = Gate.Ready
        refreshAll()
        viewModelScope.launch {
            repo.selectedUser?.let { u -> runCatching { repo.loadProfile(u) }.getOrNull()?.let { p -> _data.update { it.copy(profile = p) } } }
        }
    }

    // ---------- Veri ----------

    fun refreshAll() = viewModelScope.launch {
        _data.update { it.copy(refreshing = true, coursesLoading = it.courses.isEmpty()) }
        val c = async { runCatching { withAuth { repo.courseProgram() } } }
        val f = async { runCatching { repo.foodMenu() } }
        val n = async { runCatching { repo.announcements() } }
        val a = async { runCatching { withAuth { repo.pendingApproval() } } }
        val g = async { runCatching { repo.grades() } }
        val x = async { runCatching { repo.examProgram() } }
        // Onay sorulmadan yapılabiliyorsa düşmüş EDS oturumunu da arka planda yenile.
        if (eds.connected) refreshEds(reconnect = eds.canReconnectQuietly)
        val cr = c.await()
        val xr = x.await()
        _data.update {
            it.copy(
                courses = cr.getOrNull() ?: it.courses,
                coursesError = cr.exceptionOrNull()?.message,
                coursesLoading = false,
                food = f.await().getOrNull() ?: it.food,
                news = n.await().getOrNull() ?: it.news,
                approval = a.await().getOrNull(),
                grades = g.await().getOrNull() ?: it.grades,
                exams = xr.getOrNull() ?: it.exams,
                examsError = xr.exceptionOrNull()?.message,
                refreshing = false,
            )
        }
    }

    fun refreshGrades() = viewModelScope.launch {
        _data.update { it.copy(gradesLoading = true) }
        val g = runCatching { withAuth { repo.grades() } }.getOrNull()
        _data.update { it.copy(grades = g ?: it.grades, gradesLoading = false) }
    }

    private var autoApprovedId: String? = null

    /** EDS bağlanırken onay isteği birkaç saniye içinde gelir; daha sık bak. */
    val approvalPollMs get() = if (_edsConn.value != null) 1_500L else 5_000L

    fun refreshApproval() = viewModelScope.launch {
        val a = runCatching { repo.pendingApproval() }.getOrNull()
        if (a != null && eds.shouldAutoApprove(a) && autoApprovedId != a.id.toString()) {
            autoApprovedId = a.id.toString()
            if (runCatching { repo.confirmApproval(a.id, true) }.isSuccess) {
                ApprovalNotifier.cancel(getApplication())
                _data.update { it.copy(approval = null) }
                return@launch
            }
        }
        _data.update { if (it.approvalBusy) it else it.copy(approval = a) }
    }

    fun respondApproval(approve: Boolean) {
        val a = _data.value.approval ?: return
        if (approve) eds.learn(a)
        _data.update { it.copy(approvalBusy = true) }
        viewModelScope.launch {
            val r = runCatching { withAuth { repo.confirmApproval(a.id, approve) } }
            ApprovalNotifier.cancel(getApplication())
            _data.update {
                it.copy(
                    approvalBusy = false,
                    approval = if (r.isSuccess) null else it.approval,
                    toast = r.exceptionOrNull()?.message ?: if (approve) "Giriş onaylandı" else "Giriş reddedildi",
                )
            }
        }
    }

    fun consumeToast() = _data.update { it.copy(toast = null) }

    // ---------- EDS ----------

    private val _edsConn = MutableStateFlow<EdsConn?>(null)
    val edsConn: StateFlow<EdsConn?> = _edsConn.asStateFlow()

    private val _edsCourse = MutableStateFlow<EdsCourseUi?>(null)
    val edsCourse: StateFlow<EdsCourseUi?> = _edsCourse.asStateFlow()

    private fun setEds(f: (EdsUi) -> EdsUi) = _data.update { it.copy(eds = f(it.eds)) }

    /** Pusula formunu doldurmak için; yalnızca parmak iziyle açılmış oturumda vardır. */
    fun pusulaCredentials(): Pair<String, String>? {
        val p = password ?: return null
        val u = vault.username ?: repo.username ?: return null
        return u to p
    }

    /**
     * EDS verisini tazeler. Oturum düşmüşse ve [reconnect] ise Pusula girişi arka planda
     * yeniden yapılır (Pusula Mobil Onay isteyebilir, bu yüzden yalnızca kullanıcı EDS'ye
     * baktığında).
     */
    fun refreshEds(reconnect: Boolean = true) {
        if (!eds.connected) { setEds { it.copy(status = EdsStatus.NotConnected) }; return }
        if (_data.value.eds.status == EdsStatus.Loading || _edsConn.value != null) return
        setEds { it.copy(status = EdsStatus.Loading, error = null) }
        viewModelScope.launch {
            try {
                val d = eds.load()
                com.kampus.pau.notify.EdsWorker.remind(getApplication(), d)
                setEds { it.copy(data = d, status = EdsStatus.Idle, error = null) }
            } catch (_: EdsExpired) {
                if (reconnect && pusulaCredentials() != null) {
                    setEds { it.copy(status = EdsStatus.Connecting) }
                    eds.connectingSince = System.currentTimeMillis()
                    _edsConn.value = EdsConn.Silent
                } else setEds { it.copy(status = EdsStatus.Expired) }
            } catch (e: Exception) {
                setEds { it.copy(status = EdsStatus.Error, error = e.message) }
            }
        }
    }

    fun connectEds(visible: Boolean = true) {
        setEds { it.copy(status = EdsStatus.Connecting, error = null) }
        eds.connectingSince = System.currentTimeMillis()
        _edsConn.value = if (visible || pusulaCredentials() == null) EdsConn.Visible else EdsConn.Silent
    }

    fun onEdsConnected(site: Int) {
        _edsConn.value = null
        eds.connectingSince = 0
        com.kampus.pau.notify.EdsWorker.schedule(getApplication())
        if (!eds.onConnected(site)) {
            setEds { it.copy(status = EdsStatus.Error, error = "EDS oturum çerezi alınamadı.") }
            return
        }
        setEds { it.copy(status = EdsStatus.Idle) }
        refreshEds(reconnect = false)
    }

    fun onEdsSilentTimeout() {
        if (_edsConn.value == EdsConn.Silent) {
            _edsConn.value = null
            eds.connectingSince = 0
            setEds { it.copy(status = EdsStatus.NeedsUser) }
        }
    }

    fun onEdsConnectAborted() {
        if (_data.value.eds.status == EdsStatus.Connecting && _edsConn.value == null) {
            setEds { it.copy(status = if (eds.site > 0) EdsStatus.Expired else EdsStatus.NotConnected) }
        }
    }

    fun closeEdsConnect() {
        _edsConn.value = null
        eds.connectingSince = 0
        setEds { it.copy(status = if (eds.connected) EdsStatus.Expired else EdsStatus.NotConnected) }
    }

    fun disconnectEds() {
        eds.disconnect()
        com.kampus.pau.notify.EdsWorker.cancel(getApplication())
        _data.update { it.copy(eds = EdsUi(), toast = "EDS bağlantısı kaldırıldı") }
    }

    fun openEdsCourse(c: EdsCourse) {
        _edsCourse.value = EdsCourseUi(c)
        viewModelScope.launch {
            val r = runCatching { eds.courseContents(c.id) }
            _edsCourse.update { cur ->
                if (cur?.course?.id != c.id) cur
                else cur.copy(
                    sections = r.getOrNull(), loading = false,
                    error = when (val e = r.exceptionOrNull()) {
                        null -> null
                        is EdsExpired -> "EDS oturumu sona erdi. EDS sekmesinden yeniden bağlan."
                        else -> e.message ?: "Ders içeriği alınamadı"
                    },
                )
            }
            if (r.exceptionOrNull() is EdsExpired) setEds { it.copy(status = EdsStatus.Expired) }
        }
    }

    fun closeEdsCourse() { _edsCourse.value = null }

    fun openEdsUrl(url: String) {
        eds.restoreWebCookie()
        _webUrl.value = url
    }

    /** Dosyaları doğrudan indir; sayfa olan etkinlikleri (ödev, forum…) uygulama içi tarayıcıda aç. */
    fun openEdsItem(item: EdsItem) {
        val url = item.url ?: return
        if (item.type != "resource") { openEdsUrl(url); return }
        viewModelScope.launch {
            val r = runCatching { eds.resolveFile(url) }
            val file = r.getOrNull()
            if (file == null) {
                if (r.exceptionOrNull() is EdsExpired) {
                    setEds { it.copy(status = EdsStatus.Expired) }
                    _data.update { it.copy(toast = "EDS oturumu sona erdi, yeniden bağlan") }
                } else openEdsUrl(url)
                return@launch
            }
            val name = com.kampus.pau.notify.Downloads.enqueue(getApplication(), file.first, file.second ?: item.name, eds.cookieHeader)
            _data.update { it.copy(toast = "$name indiriliyor") }
        }
    }

    fun openTab(t: Tab) { _tab.value = t }

    /** Program sekmesindeki bölüm: 0 haftalık, 1 sınavlar */
    private val _scheduleSeg = MutableStateFlow(0)
    val scheduleSeg: StateFlow<Int> = _scheduleSeg.asStateFlow()
    fun setScheduleSeg(i: Int) { _scheduleSeg.value = i }
    fun openExams() { _scheduleSeg.value = 1; _tab.value = Tab.Schedule }
    fun openWeb(path: String = "/app") { _webUrl.value = "https://mobil.pau.edu.tr$path" }
    fun openTabEds() { _tab.value = Tab.Eds; if (_data.value.eds.status == EdsStatus.Expired) refreshEds() }
    fun closeWeb() { _webUrl.value = null }

    fun onNotificationOpened() {
        _tab.value = Tab.Today
        _webUrl.value = null
        if (_gate.value is Gate.Ready) refreshApproval()
    }

    fun logout(forgetFingerprint: Boolean) = viewModelScope.launch {
        repo.logout()
        if (forgetFingerprint) vault.clear()
        eds.disconnect()
        com.kampus.pau.notify.EdsWorker.cancel(getApplication())
        password = null
        _data.value = HomeData()
        _tab.value = Tab.Today
        _gate.value = Gate.Login(repo.username.orEmpty())
    }

    fun forgetFingerprint() {
        vault.clear()
        _data.update { it.copy(toast = "Parmak izi kaydı silindi") }
    }

    fun saveFingerprintLater() {
        val p = password ?: return
        val u = repo.username ?: return
        _gate.value = Gate.EnrollBio(u, p, repo.users)
    }

    val hasPasswordInMemory get() = password != null

    /**
     * Oturum anahtarı düşmüşse (sunucu "arada bir" geçersiz kılıyor) bellekteki
     * şifreyle sessizce yeniden giriş yapıp çağrıyı bir kez tekrarlar.
     */
    private suspend fun <T> withAuth(block: suspend () -> T): T = try {
        block()
    } catch (e: ApiException) {
        if (reauth()) block() else throw e
    }

    private suspend fun reauth(): Boolean = authMutex.withLock {
        if (repo.isAuthValid()) return@withLock true
        val p = password
        val u = repo.username
        if (p == null || u == null) {
            _gate.value = if (vault.hasCredentials) Gate.Locked(error = "Oturum süresi doldu") else Gate.Login(u.orEmpty(), "Oturum süresi doldu")
            return@withLock false
        }
        when (repo.login(u, p)) {
            is LoginResult.Success -> true
            else -> false
        }
    }
}
