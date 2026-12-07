package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.example.security.CryptoKeystoreManager
import com.example.security.CyberSecurityGuard
import com.example.security.DeviceIntegrityChecker
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SpamMonevUiState(
    val isLoggedIn: Boolean = false,
    val pimpinanName: String = "Pimpinan BLUD SPAM",
    val profile: PimpinanProfile = PimpinanProfile(),
    val bannerSettings: BannerSettings = BannerSettings(),
    val themeMode: ThemeMode = ThemeMode.DARK,
    val selectedPeriode: String = "2026-12",
    val connectionSettings: ConnectionSettings = ConnectionSettings(),
    val securitySettings: SecuritySettings = SecuritySettings(),
    val securityAuditReport: SecurityAuditReport = SecurityAuditReport(),
    val securityLogs: List<SecurityAuditLogEntry> = emptyList(),
    val isAppLocked: Boolean = false,
    val lockErrorMessage: String? = null,
    val failedAttempts: Int = 0,
    val lockoutRemainingSec: Int = 0,
    val savedStaffId: String = "",
    val isSyncing: Boolean = false,
    val isLoggingIn: Boolean = false,
    val hasLoadedOnce: Boolean = false,
    val isSessionExpired: Boolean = false,
    val loginErrorMessage: String? = null,
    val syncWarningMessage: String? = null,
    val syncStatusMessage: String? = null,
    val lastSyncTime: String = "Menunggu data Google Sheet",
    val stafList: List<Staf> = emptyList(),
    val lokasiList: List<LokasiKantor> = emptyList(),
    val kinerjaList: List<KinerjaRecord> = emptyList(),
    val suratPeringatanList: List<SuratPeringatanItem> = emptyList(),
    val tugasList: List<TugasItem> = emptyList(),
    val saranaList: List<SaranaItem> = emptyList(),
    val cabangSummaryList: List<CabangSummary> = emptyList(),
    val stafAbsenHarianList: List<StafAbsenHarian> = emptyList(),
    val analisisBulanan: AnalisisBulananData = emptyAnalisisBulanan(),
    val kinerjaConfig: KinerjaConfig = KinerjaConfig()
) {
    val isLiveConnected: Boolean
        get() = connectionSettings.adminWebAppUrl.startsWith("https://")
}

class SpamMonevViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = SettingsPreferences(application.applicationContext)
    private val repo = AppsScriptRepository()

    private val _uiState = MutableStateFlow(SpamMonevUiState())
    val uiState: StateFlow<SpamMonevUiState> = _uiState.asStateFlow()

    private var savedPinHashMemory: String = ""
    private var backgroundTimestampMs: Long = 0L
    private var lockoutTimerJob: Job? = null

    init {
        viewModelScope.launch {
            combine(
                prefs.isLoggedIn,
                prefs.connectionSettings,
                prefs.pimpinanProfile,
                prefs.bannerSettings,
                prefs.themeMode
            ) { loggedIn, settings, profile, banners, theme ->
                listOf(loggedIn, settings, profile, banners, theme)
            }.collect { values ->
                val loggedIn = values[0] as Boolean
                val settings = values[1] as ConnectionSettings
                val profile = values[2] as PimpinanProfile
                val banners = values[3] as BannerSettings
                val theme = values[4] as ThemeMode
                val wasLoggedIn = _uiState.value.isLoggedIn

                _uiState.update {
                    it.copy(
                        isLoggedIn = loggedIn,
                        pimpinanName = profile.nama,
                        profile = profile,
                        bannerSettings = banners,
                        themeMode = theme,
                        connectionSettings = settings
                    )
                }

                if (loggedIn && !wasLoggedIn) {
                    syncAllData(silent = true)
                    runSecurityAudit(silent = true)
                }
            }
        }

        viewModelScope.launch {
            prefs.securitySettings.collect { sec ->
                _uiState.update { it.copy(securitySettings = sec) }
                runSecurityAudit(silent = true)
            }
        }

        viewModelScope.launch {
            prefs.savedPinHash.collect { hash ->
                savedPinHashMemory = hash
            }
        }

        viewModelScope.launch {
            prefs.savedStaffId.collect { id ->
                _uiState.update { it.copy(savedStaffId = id) }
            }
        }

        viewModelScope.launch {
            prefs.bruteForceState.collect { (attempts, untilMs) ->
                _uiState.update { it.copy(failedAttempts = attempts) }
                updateLockoutTicker(untilMs)
            }
        }

        viewModelScope.launch {
            prefs.securityLogs.collect { logs ->
                _uiState.update { it.copy(securityLogs = logs) }
            }
        }
    }

    private fun updateLockoutTicker(lockoutUntilMs: Long) {
        lockoutTimerJob?.cancel()
        val now = System.currentTimeMillis()
        if (lockoutUntilMs <= now) {
            _uiState.update { it.copy(lockoutRemainingSec = 0) }
            return
        }
        lockoutTimerJob = viewModelScope.launch {
            while (true) {
                val remMs = lockoutUntilMs - System.currentTimeMillis()
                if (remMs <= 0L) {
                    _uiState.update { it.copy(lockoutRemainingSec = 0) }
                    prefs.saveBruteForceState(0, 0L)
                    break
                }
                _uiState.update { it.copy(lockoutRemainingSec = ((remMs + 999L) / 1000L).toInt()) }
                delay(1000L)
            }
        }
    }

    fun login(username: String, password: String) {
        val cleanId = CyberSecurityGuard.sanitizePlainText(username, 40)
        val cleanPin = password.trim()
        val lockoutRem = _uiState.value.lockoutRemainingSec
        if (lockoutRem > 0) {
            _uiState.update {
                it.copy(loginErrorMessage = "Terlalu banyak percobaan gagal. Tunggu $lockoutRem detik.")
            }
            return
        }
        if (cleanId.isBlank() || cleanPin.isBlank()) {
            _uiState.update { it.copy(loginErrorMessage = "ID Pegawai dan PIN wajib diisi.") }
            return
        }
        if (!CyberSecurityGuard.isValidStaffId(cleanId)) {
            _uiState.update { it.copy(loginErrorMessage = "Format ID Pegawai mengandung karakter tidak diizinkan.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoggingIn = true, loginErrorMessage = null) }

            val mobileRes = repo.loginWithPin(AppEndpoints.SPAM_MOBILE_URL, cleanId, cleanPin)
            val adminRes = repo.loginWithPin(AppEndpoints.PRIMARY_DEPLOY_URL, cleanId, cleanPin)

            val bestSuccess = mobileRes.getOrNull() ?: adminRes.getOrNull()
            if (bestSuccess != null) {
                val adminToken = adminRes.getOrNull()?.token ?: bestSuccess.token
                val mobileToken = mobileRes.getOrNull()?.token ?: bestSuccess.token
                val currentProfile = _uiState.value.profile
                val displayName = if (currentProfile.nama != "Pimpinan BLUD SPAM" && currentProfile.nama.isNotBlank()) {
                    currentProfile.nama
                } else {
                    bestSuccess.nama.ifBlank { cleanId }
                }
                if (currentProfile.nama == "Pimpinan BLUD SPAM" && bestSuccess.nama.isNotBlank()) {
                    prefs.saveProfile(
                        currentProfile.copy(
                            nama = bestSuccess.nama,
                            nip = bestSuccess.staffId.ifBlank { currentProfile.nip },
                            jabatan = bestSuccess.peran.ifBlank { currentProfile.jabatan }
                        )
                    )
                }
                prefs.saveBruteForceState(0, 0L)
                prefs.setLoggedIn(
                    loggedIn = true,
                    pimpinanName = displayName,
                    token = adminToken,
                    mobileToken = mobileToken,
                    staffId = cleanId,
                    rawPinForHash = cleanPin
                )
                prefs.appendSecurityLog("Login pimpinan berhasil ($cleanId) • Token terenkripsi AES-256", "INFO")
                _uiState.update {
                    it.copy(
                        isLoggingIn = false,
                        loginErrorMessage = null,
                        isSessionExpired = false,
                        isAppLocked = false
                    )
                }
                syncAllData(silent = true)
                runSecurityAudit(silent = true)
            } else {
                val nextAttempts = _uiState.value.failedAttempts + 1
                val lockoutUntil = if (nextAttempts >= 5) System.currentTimeMillis() + 30_000L else 0L
                prefs.saveBruteForceState(nextAttempts, lockoutUntil)
                val baseErr = mobileRes.exceptionOrNull()?.message
                    ?: adminRes.exceptionOrNull()?.message
                    ?: "Login gagal. Periksa kembali ID Pegawai dan PIN Anda."
                val finalErr = if (lockoutUntil > 0L) {
                    prefs.appendSecurityLog("Blokir brute-force aktif (5x login gagal)", "WARNING")
                    "Terlalu banyak percobaan gagal. Akses dikunci 30 detik."
                } else {
                    "$baseErr (Percobaan $nextAttempts/5)"
                }
                _uiState.update {
                    it.copy(
                        isLoggingIn = false,
                        loginErrorMessage = finalErr
                    )
                }
            }
        }
    }

    fun clearLoginError() {
        _uiState.update { it.copy(loginErrorMessage = null) }
    }

    fun clearLockError() {
        _uiState.update { it.copy(lockErrorMessage = null) }
    }

    fun lockAppNow(reason: String = "Layar dikunci manual oleh Pimpinan") {
        if (!_uiState.value.isLoggedIn) return
        _uiState.update {
            it.copy(isAppLocked = true, lockErrorMessage = null)
        }
        viewModelScope.launch {
            prefs.appendSecurityLog(reason, "INFO")
        }
    }

    fun onAppMovedToBackground() {
        backgroundTimestampMs = System.currentTimeMillis()
    }

    fun onAppReturnedToForeground() {
        val state = _uiState.value
        if (!state.isLoggedIn || !state.securitySettings.appLockEnabled) return
        if (backgroundTimestampMs == 0L) return
        val elapsedMs = System.currentTimeMillis() - backgroundTimestampMs
        backgroundTimestampMs = 0L
        val thresholdMs = state.securitySettings.autoLockMinutes * 60_000L
        if (state.securitySettings.autoLockMinutes == 0 || elapsedMs >= thresholdMs) {
            lockAppNow("Kunci otomatis setelah aplikasi di latar belakang")
        }
    }

    fun unlockWithBiometricSuccess() {
        _uiState.update {
            it.copy(isAppLocked = false, lockErrorMessage = null)
        }
        viewModelScope.launch {
            prefs.saveBruteForceState(0, 0L)
            prefs.appendSecurityLog("Aplikasi dibuka via Biometrik / Kredensial Perangkat", "INFO")
        }
    }

    fun unlockWithPin(enteredPin: String) {
        val cleanPin = enteredPin.trim()
        val lockoutRem = _uiState.value.lockoutRemainingSec
        if (lockoutRem > 0) {
            _uiState.update { it.copy(lockErrorMessage = "Terkunci sementara. Tunggu $lockoutRem detik.") }
            return
        }
        if (cleanPin.isBlank()) {
            _uiState.update { it.copy(lockErrorMessage = "Masukkan PIN untuk membuka kunci.") }
            return
        }
        viewModelScope.launch {
            val hashMatches = savedPinHashMemory.isNotBlank() &&
                CryptoKeystoreManager.verifyPinHash(cleanPin, savedPinHashMemory)

            val unlocked = if (hashMatches) {
                true
            } else if (savedPinHashMemory.isBlank() && _uiState.value.savedStaffId.isNotBlank()) {
                val res = repo.loginWithPin(AppEndpoints.SPAM_MOBILE_URL, _uiState.value.savedStaffId, cleanPin)
                if (res.isSuccess) {
                    prefs.setLoggedIn(
                        loggedIn = true,
                        mobileToken = res.getOrThrow().token,
                        rawPinForHash = cleanPin
                    )
                    true
                } else false
            } else {
                false
            }

            if (unlocked) {
                prefs.saveBruteForceState(0, 0L)
                prefs.appendSecurityLog("Kunci layar dibuka dengan verifikasi PIN", "INFO")
                _uiState.update { it.copy(isAppLocked = false, lockErrorMessage = null) }
            } else {
                val nextAttempts = _uiState.value.failedAttempts + 1
                val lockoutUntil = if (nextAttempts >= 5) System.currentTimeMillis() + 30_000L else 0L
                prefs.saveBruteForceState(nextAttempts, lockoutUntil)
                val msg = if (lockoutUntil > 0L) {
                    prefs.appendSecurityLog("5x salah buka kunci layar — cooldown 30 detik aktif", "WARNING")
                    "5x salah PIN. Akses ditahan 30 detik."
                } else {
                    "PIN tidak sesuai (Percobaan $nextAttempts/5)"
                }
                _uiState.update { it.copy(lockErrorMessage = msg) }
            }
        }
    }

    fun updateSecuritySettings(settings: SecuritySettings) {
        viewModelScope.launch {
            prefs.saveSecuritySettings(settings)
            prefs.appendSecurityLog(
                "Kebijakan keamanan diperbarui (Anti-Screenshot: ${if (settings.screenCaptureBlocked) "ON" else "OFF"}, Kunci: ${if (settings.appLockEnabled) "ON" else "OFF"})",
                "INFO"
            )
            _uiState.update {
                it.copy(
                    securitySettings = settings,
                    syncStatusMessage = "Pengaturan keamanan siber disimpan"
                )
            }
            runSecurityAudit(silent = true)
        }
    }

    fun runSecurityAudit(silent: Boolean = false) {
        viewModelScope.launch {
            val state = _uiState.value
            val hasToken = state.connectionSettings.authToken.isNotBlank() ||
                state.connectionSettings.mobileAuthToken.isNotBlank()
            val report = withContext(Dispatchers.Default) {
                DeviceIntegrityChecker.runAudit(
                    context = getApplication<Application>().applicationContext,
                    securitySettings = state.securitySettings,
                    hasEncryptedToken = hasToken
                )
            }
            if (!silent) {
                prefs.appendSecurityLog("Audit integritas selesai • Skor ${report.scorePercent}%", "INFO")
            }
            _uiState.update {
                it.copy(
                    securityAuditReport = report,
                    syncStatusMessage = if (silent) it.syncStatusMessage else "Pemindaian keamanan selesai: Skor ${report.scorePercent}%"
                )
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            prefs.appendSecurityLog("Sesi pimpinan ditutup (Logout & hapus token lokal)", "INFO")
            prefs.setLoggedIn(false, token = "", mobileToken = "", staffId = "", rawPinForHash = null)
            _uiState.update {
                it.copy(
                    isSessionExpired = false,
                    isAppLocked = false,
                    syncWarningMessage = null,
                    loginErrorMessage = null,
                    lockErrorMessage = null
                )
            }
        }
    }

    fun clearSyncMessage() {
        _uiState.update { it.copy(syncStatusMessage = null) }
    }

    fun refreshData() {
        syncAllData(silent = false)
    }

    fun updateThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            prefs.saveThemeMode(mode)
            _uiState.update {
                it.copy(
                    themeMode = mode,
                    syncStatusMessage = "Tampilan diubah ke ${mode.label}"
                )
            }
        }
    }

    fun toggleDarkLightTheme(currentlyDark: Boolean) {
        val next = if (currentlyDark) ThemeMode.LIGHT else ThemeMode.DARK
        updateThemeMode(next)
    }

    fun updateProfile(newProfile: PimpinanProfile, pickedPhotoUri: Uri? = null) {
        viewModelScope.launch {
            var finalPhotoPath = newProfile.photoPath
            if (pickedPhotoUri != null) {
                val savedPath = copyProfileImageToInternal(pickedPhotoUri)
                if (savedPath != null) {
                    finalPhotoPath = savedPath
                }
            }
            val updated = newProfile.copy(photoPath = finalPhotoPath)
            prefs.saveProfile(updated)
            _uiState.update {
                it.copy(
                    profile = updated,
                    pimpinanName = updated.nama,
                    syncStatusMessage = "Profil pimpinan berhasil diperbarui"
                )
            }
        }
    }

    fun removeProfilePhoto() {
        viewModelScope.launch {
            val cur = _uiState.value.profile
            if (cur.photoPath.isNotBlank()) {
                runCatching { File(cur.photoPath).delete() }
            }
            val updated = cur.copy(photoPath = "")
            prefs.saveProfile(updated)
            _uiState.update {
                it.copy(
                    profile = updated,
                    syncStatusMessage = "Foto profil dikembalikan ke avatar default"
                )
            }
        }
    }

    fun updateBannerSettings(settings: BannerSettings) {
        viewModelScope.launch {
            prefs.saveBannerSettings(settings)
            _uiState.update {
                it.copy(
                    bannerSettings = settings,
                    syncStatusMessage = "Pengaturan banner slide disimpan"
                )
            }
        }
    }

    fun resetBannerDefaults() {
        updateBannerSettings(BannerSettings())
    }

    private suspend fun copyProfileImageToInternal(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val context = getApplication<Application>().applicationContext
            val outFile = File(context.filesDir, "pimpinan_avatar_${System.currentTimeMillis()}.jpg")
            if (!CyberSecurityGuard.isFileInsideDirectory(outFile, context.filesDir)) {
                return@runCatching null
            }
            context.filesDir.listFiles { f -> f.name.startsWith("pimpinan_avatar_") }?.forEach { it.delete() }
            context.contentResolver.openInputStream(uri)?.use { input ->
                outFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            if (outFile.exists() && outFile.length() > 0L) outFile.absolutePath else null
        }.getOrNull()
    }

    fun changePeriode(periode: String) {
        _uiState.update { it.copy(selectedPeriode = periode) }
        syncAllData(silent = true)
    }

    fun syncAllData(silent: Boolean = false) {
        viewModelScope.launch {
            val state = _uiState.value
            val deployUrl = AppEndpoints.PRIMARY_DEPLOY_URL
            val mobileUrl = AppEndpoints.SPAM_MOBILE_URL
            val token = state.connectionSettings.authToken
            val mobileToken = state.connectionSettings.mobileAuthToken.ifBlank { token }
            val periode = state.selectedPeriode

            _uiState.update { it.copy(isSyncing = true) }

            val warnings = mutableListOf<String>()
            var sessionExpiredDetected = false

            fun inspectError(err: Throwable?) {
                val msg = err?.message.orEmpty()
                if (msg.contains("Sesi berakhir", ignoreCase = true) ||
                    msg.contains("Masuk kembali", ignoreCase = true) ||
                    msg.contains("masuk lagi", ignoreCase = true)
                ) {
                    sessionExpiredDetected = true
                } else if (msg.isNotBlank()) {
                    warnings.add(msg)
                }
            }

            val mobileSpRes = repo.fetchSuratPeringatan(mobileUrl, mobileToken)
            val adminSpRes = if (mobileSpRes.isSuccess) Result.success(emptyList()) else repo.fetchSuratPeringatan(deployUrl, token)
            if (mobileSpRes.isSuccess || adminSpRes.isSuccess) {
                val mergedSp = (mobileSpRes.getOrNull().orEmpty() + adminSpRes.getOrNull().orEmpty()).distinctBy { it.id }
                _uiState.update { it.copy(suratPeringatanList = mergedSp) }
            }

            var kinerjaRes = repo.fetchKinerja(mobileUrl, mobileToken, periode)
            if (kinerjaRes.isFailure) {
                val adminKinerja = repo.fetchKinerja(deployUrl, token, periode)
                if (adminKinerja.isSuccess) kinerjaRes = adminKinerja
            }
            if (kinerjaRes.isSuccess) {
                val list = kinerjaRes.getOrThrow()
                val existingSpMap = _uiState.value.suratPeringatanList.associateBy { it.idPegawai }
                val merged = list.map { rec ->
                    val sp = existingSpMap[rec.idPegawai]
                    if (sp != null) rec.copy(suratPeringatan = sp.jenisSP) else rec
                }
                _uiState.update { it.copy(kinerjaList = merged) }
            } else {
                inspectError(kinerjaRes.exceptionOrNull())
                // Partial fallback: load at least the logged-in leader's kinerjaSaya from spammobile
                val sayaRes = repo.fetchKinerjaSaya(mobileUrl, mobileToken, periode)
                if (sayaRes.isSuccess && !sayaRes.getOrNull().isNullOrEmpty()) {
                    _uiState.update { it.copy(kinerjaList = sayaRes.getOrThrow()) }
                } else {
                    inspectError(sayaRes.exceptionOrNull())
                }
            }

            val mobileAnalisis = repo.fetchAnalisisBulanan(mobileUrl, mobileToken, periode)
            if (mobileAnalisis.isSuccess) {
                _uiState.update { it.copy(analisisBulanan = mobileAnalisis.getOrThrow()) }
            } else {
                repo.fetchAnalisisBulanan(deployUrl, token, periode).onSuccess { analisis ->
                    _uiState.update { it.copy(analisisBulanan = analisis) }
                }.onFailure {
                    inspectError(mobileAnalisis.exceptionOrNull())
                }
            }

            val mobileCabang = repo.fetchCabangRekap(mobileUrl, mobileToken, periode)
            if (mobileCabang.isSuccess) {
                val (cabs, stafHarian) = mobileCabang.getOrThrow()
                _uiState.update { it.copy(cabangSummaryList = cabs, stafAbsenHarianList = stafHarian) }
            } else {
                repo.fetchCabangRekap(deployUrl, token, periode).onSuccess { (cabs, stafHarian) ->
                    _uiState.update { it.copy(cabangSummaryList = cabs, stafAbsenHarianList = stafHarian) }
                }.onFailure {
                    inspectError(mobileCabang.exceptionOrNull())
                }
            }

            val mobileStaf = repo.fetchStafList(mobileUrl, mobileToken)
            if (mobileStaf.isSuccess && !mobileStaf.getOrNull().isNullOrEmpty()) {
                _uiState.update { it.copy(stafList = mobileStaf.getOrThrow()) }
            } else {
                repo.fetchStafList(deployUrl, token).onSuccess { staf ->
                    _uiState.update { it.copy(stafList = staf) }
                }
            }

            val mobileLokasi = repo.fetchLokasiList(mobileUrl, mobileToken)
            if (mobileLokasi.isSuccess && !mobileLokasi.getOrNull().isNullOrEmpty()) {
                _uiState.update { it.copy(lokasiList = mobileLokasi.getOrThrow()) }
            } else {
                repo.fetchLokasiList(deployUrl, token).onSuccess { locs ->
                    _uiState.update { it.copy(lokasiList = locs) }
                }
            }

            val mobileTasks = repo.fetchTasks(mobileUrl, mobileToken)
            if (mobileTasks.isSuccess && !mobileTasks.getOrNull().isNullOrEmpty()) {
                _uiState.update { it.copy(tugasList = mobileTasks.getOrThrow()) }
            } else {
                val adminTasks = repo.fetchTasks(deployUrl, token)
                if (adminTasks.isSuccess) {
                    _uiState.update { it.copy(tugasList = adminTasks.getOrThrow()) }
                } else if (mobileTasks.isSuccess) {
                    _uiState.update { it.copy(tugasList = mobileTasks.getOrThrow()) }
                } else {
                    inspectError(mobileTasks.exceptionOrNull())
                }
            }

            val mobileSarana = repo.fetchSaranaData(mobileUrl, mobileToken)
            if (mobileSarana.isSuccess && !mobileSarana.getOrNull().isNullOrEmpty()) {
                _uiState.update { it.copy(saranaList = mobileSarana.getOrThrow()) }
            } else {
                val primarySarana = repo.fetchSaranaData(deployUrl, token)
                if (primarySarana.isSuccess && !primarySarana.getOrNull().isNullOrEmpty()) {
                    _uiState.update { it.copy(saranaList = primarySarana.getOrThrow()) }
                } else {
                    val fallbackSarana = repo.fetchSaranaData(AppEndpoints.FALLBACK_SARANA_URL, token)
                    if (fallbackSarana.isSuccess) {
                        _uiState.update { it.copy(saranaList = fallbackSarana.getOrThrow()) }
                    } else {
                        inspectError(mobileSarana.exceptionOrNull())
                    }
                }
            }

            val warningText = when {
                sessionExpiredDetected ->
                    "Sesi login di Google Sheet berakhir atau token tidak aktif. Silakan tekan 'Masuk Ulang' dengan ID Pegawai & PIN 6 digit Anda."
                warnings.any { it.contains("halaman HTML", ignoreCase = true) } -> {
                    val firstHtml = warnings.first { it.contains("halaman HTML", ignoreCase = true) }
                    "$firstHtml — Pastikan di Apps Script Deploy: 'Execute as = Me' & 'Who has access = Anyone'."
                }
                warnings.any {
                    it.contains("Aksi tidak dikenal", ignoreCase = true) ||
                        it.contains("Permintaan tidak dikenal", ignoreCase = true)
                } -> {
                    val actionsSummary = warnings.distinct().take(2).joinToString(" | ")
                    "$actionsSummary — Pastikan case 'kinerja', 'analisisBulanan', 'cabang', 'listStaf' sudah ditambahkan di Code.gs doPost() lalu Deploy New Version."
                }
                warnings.isNotEmpty() -> warnings.first()
                else -> null
            }

            _uiState.update {
                it.copy(
                    isSyncing = false,
                    hasLoadedOnce = true,
                    isSessionExpired = sessionExpiredDetected,
                    syncWarningMessage = warningText,
                    lastSyncTime = "Google Sheet • ${currentTimeLabel()}",
                    syncStatusMessage = if (silent) null else (warningText ?: "Data Google Sheet diperbarui")
                )
            }
        }
    }

    fun issueSuratPeringatan(
        idPegawai: String,
        jenisSP: String,
        alasan: String,
        tundaGaji: Boolean
    ) {
        val state = _uiState.value
        val staf = state.stafList.find { it.id == idPegawai }
        val nama = staf?.nama ?: state.kinerjaList.find { it.idPegawai == idPegawai }?.nama ?: idPegawai
        val unit = staf?.unit ?: "-"
        val spItem = SuratPeringatanItem(
            id = "SP-${System.currentTimeMillis().toString().takeLast(6)}",
            idPegawai = idPegawai,
            namaPegawai = nama,
            unit = unit,
            jenisSP = jenisSP,
            alasan = alasan.ifBlank { "Evaluasi kinerja dan pembinaan disiplin oleh Pimpinan." },
            periode = state.selectedPeriode,
            tanggalTerbit = currentDateTimeLabel(),
            tundaGaji = tundaGaji,
            statusMobile = "Terkirim ke spammobile"
        )

        _uiState.update { cur ->
            val updatedKinerja = cur.kinerjaList.map { rec ->
                if (rec.idPegawai == idPegawai) {
                    rec.copy(
                        suratPeringatan = jenisSP,
                        tundaGaji = tundaGaji,
                        keterangan = "$jenisSP diterbitkan: ${spItem.alasan}"
                    )
                } else rec
            }
            cur.copy(
                kinerjaList = updatedKinerja,
                suratPeringatanList = listOf(spItem) + cur.suratPeringatanList,
                syncStatusMessage = "$jenisSP untuk $nama diterbitkan ke spammobile"
            )
        }

        viewModelScope.launch {
            val adminToken = state.connectionSettings.authToken
            val mobileToken = state.connectionSettings.mobileAuthToken.ifBlank { adminToken }
            val mobileResult = repo.pushSuratPeringatanToSheet(AppEndpoints.SPAM_MOBILE_URL, mobileToken, spItem)
            if (mobileResult.isFailure) {
                repo.pushSuratPeringatanToSheet(AppEndpoints.PRIMARY_DEPLOY_URL, adminToken, spItem)
            }
        }
    }

    fun addTask(
        idPegawai: String,
        judul: String,
        deskripsi: String,
        lokasi: String,
        tenggat: String,
        prioritas: String = "Normal",
        sumberLaporanId: String? = null
    ) {
        val state = _uiState.value
        val staf = state.stafList.find { it.id == idPegawai }
        val nama = staf?.nama ?: "Staf"
        val newItem = TugasItem(
            id = "T${System.currentTimeMillis().toString().takeLast(8)}",
            idPegawai = idPegawai,
            namaPegawai = nama,
            judul = judul.trim(),
            deskripsi = deskripsi.trim(),
            lokasi = lokasi.trim(),
            tenggat = tenggat.trim(),
            status = "Diberikan",
            prioritas = prioritas,
            dibuatOleh = state.profile.nama,
            sumberLaporanId = sumberLaporanId
        )

        _uiState.update { cur ->
            cur.copy(
                tugasList = listOf(newItem) + cur.tugasList,
                syncStatusMessage = "Tugas '${newItem.judul}' dikirim ke $nama (spammobile)"
            )
        }

        viewModelScope.launch {
            val adminToken = state.connectionSettings.authToken
            val mobileToken = state.connectionSettings.mobileAuthToken.ifBlank { adminToken }
            val mobileResult = repo.pushTugasToSheet(AppEndpoints.SPAM_MOBILE_URL, mobileToken, newItem)
            if (mobileResult.isFailure) {
                repo.pushTugasToSheet(AppEndpoints.PRIMARY_DEPLOY_URL, adminToken, newItem)
            }
        }
    }

    fun updateTaskStatus(taskId: String, newStatus: String) {
        _uiState.update { cur ->
            cur.copy(
                tugasList = cur.tugasList.map {
                    if (it.id == taskId) it.copy(status = newStatus) else it
                },
                syncStatusMessage = "Status tugas diperbarui ke $newStatus"
            )
        }
        val adminToken = _uiState.value.connectionSettings.authToken
        val mobileToken = _uiState.value.connectionSettings.mobileAuthToken.ifBlank { adminToken }
        if (newStatus == "Terverifikasi") {
            viewModelScope.launch {
                val mobileRes = repo.verifyTask(AppEndpoints.SPAM_MOBILE_URL, mobileToken, taskId)
                if (mobileRes.isFailure) {
                    repo.verifyTask(AppEndpoints.PRIMARY_DEPLOY_URL, adminToken, taskId)
                }
            }
        }
    }

    fun simpanRekapPeriode() {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true) }
            val mobileToken = state.connectionSettings.mobileAuthToken.ifBlank { state.connectionSettings.authToken }
            val mobileRes = repo.simpanRekapKinerja(AppEndpoints.SPAM_MOBILE_URL, mobileToken, state.selectedPeriode)
            val finalRes = if (mobileRes.isSuccess) {
                mobileRes
            } else {
                repo.simpanRekapKinerja(AppEndpoints.PRIMARY_DEPLOY_URL, state.connectionSettings.authToken, state.selectedPeriode)
            }
            finalRes
                .onSuccess {
                    _uiState.update {
                        it.copy(isSyncing = false, syncStatusMessage = "Rekap kinerja ${state.selectedPeriode} berhasil disimpan ke Google Sheet")
                    }
                    syncAllData(silent = true)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isSyncing = false, syncStatusMessage = err.message ?: "Gagal menyimpan rekap kinerja ${state.selectedPeriode}")
                    }
                }
        }
    }

    fun updateKinerjaConfig(cfg: KinerjaConfig) {
        _uiState.update {
            it.copy(
                kinerjaConfig = cfg,
                syncStatusMessage = "Konfigurasi jam masuk & bobot penilaian diperbarui"
            )
        }
    }

    private fun currentTimeLabel(): String =
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())

    private fun currentDateTimeLabel(): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
}
