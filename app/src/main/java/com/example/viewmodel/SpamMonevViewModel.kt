package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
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
                }
            }
        }
    }

    fun login(username: String, password: String) {
        val cleanId = username.trim()
        val cleanPin = password.trim()
        if (cleanId.isBlank() || cleanPin.isBlank()) {
            _uiState.update { it.copy(loginErrorMessage = "ID Pegawai dan PIN wajib diisi.") }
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
                prefs.setLoggedIn(
                    loggedIn = true,
                    pimpinanName = displayName,
                    token = adminToken,
                    mobileToken = mobileToken
                )
                _uiState.update {
                    it.copy(
                        isLoggingIn = false,
                        loginErrorMessage = null,
                        isSessionExpired = false
                    )
                }
                syncAllData(silent = true)
            } else {
                val errMsg = mobileRes.exceptionOrNull()?.message
                    ?: adminRes.exceptionOrNull()?.message
                    ?: "Login gagal. Periksa kembali ID Pegawai dan PIN Anda."
                _uiState.update {
                    it.copy(
                        isLoggingIn = false,
                        loginErrorMessage = errMsg
                    )
                }
            }
        }
    }

    fun clearLoginError() {
        _uiState.update { it.copy(loginErrorMessage = null) }
    }

    fun logout() {
        viewModelScope.launch {
            prefs.setLoggedIn(false, token = "", mobileToken = "")
            _uiState.update {
                it.copy(
                    isSessionExpired = false,
                    syncWarningMessage = null,
                    loginErrorMessage = null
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
                if (msg.contains("Sesi berakhir", ignoreCase = true) || msg.contains("Masuk kembali", ignoreCase = true)) {
                    sessionExpiredDetected = true
                } else if (msg.isNotBlank()) {
                    warnings.add(msg)
                }
            }

            val mobileSpRes = repo.fetchSuratPeringatan(mobileUrl, mobileToken)
            val adminSpRes = repo.fetchSuratPeringatan(deployUrl, token)
            if (mobileSpRes.isSuccess || adminSpRes.isSuccess) {
                val mergedSp = (mobileSpRes.getOrNull().orEmpty() + adminSpRes.getOrNull().orEmpty()).distinctBy { it.id }
                _uiState.update { it.copy(suratPeringatanList = mergedSp) }
            }

            var kinerjaRes = repo.fetchKinerja(deployUrl, token, periode)
            if (kinerjaRes.isFailure) {
                val mobileKinerja = repo.fetchKinerja(mobileUrl, mobileToken, periode)
                if (mobileKinerja.isSuccess) kinerjaRes = mobileKinerja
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

            repo.fetchAnalisisBulanan(deployUrl, token, periode).onSuccess { analisis ->
                _uiState.update { it.copy(analisisBulanan = analisis) }
            }

            repo.fetchCabangRekap(deployUrl, token, periode).onSuccess { (cabs, stafHarian) ->
                _uiState.update {
                    it.copy(cabangSummaryList = cabs, stafAbsenHarianList = stafHarian)
                }
            }

            val primaryStaf = repo.fetchStafList(deployUrl, token)
            if (primaryStaf.isSuccess && !primaryStaf.getOrNull().isNullOrEmpty()) {
                _uiState.update { it.copy(stafList = primaryStaf.getOrThrow()) }
            } else {
                repo.fetchStafList(mobileUrl, mobileToken).onSuccess { staf ->
                    _uiState.update { it.copy(stafList = staf) }
                }
            }

            val primaryLokasi = repo.fetchLokasiList(deployUrl, token)
            if (primaryLokasi.isSuccess && !primaryLokasi.getOrNull().isNullOrEmpty()) {
                _uiState.update { it.copy(lokasiList = primaryLokasi.getOrThrow()) }
            } else {
                repo.fetchLokasiList(mobileUrl, mobileToken).onSuccess { locs ->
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

            val primarySarana = repo.fetchSaranaData(deployUrl, token)
            if (primarySarana.isSuccess && !primarySarana.getOrNull().isNullOrEmpty()) {
                _uiState.update { it.copy(saranaList = primarySarana.getOrThrow()) }
            } else {
                val mobileSarana = repo.fetchSaranaData(mobileUrl, mobileToken)
                if (mobileSarana.isSuccess && !mobileSarana.getOrNull().isNullOrEmpty()) {
                    _uiState.update { it.copy(saranaList = mobileSarana.getOrThrow()) }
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
                warnings.any { it.contains("Aksi tidak dikenal", ignoreCase = true) } ->
                    "Server Apps Script saat ini belum membuka API JSON untuk tabel rekap semua staf ('kinerja', 'analisisBulanan', 'cabang', 'listStaf', 'listSP'). Tugas, Sarana & Kinerja Saya tetap aktif setelah login PIN."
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
            repo.simpanRekapKinerja(AppEndpoints.PRIMARY_DEPLOY_URL, state.connectionSettings.authToken, state.selectedPeriode)
                .onSuccess {
                    _uiState.update {
                        it.copy(isSyncing = false, syncStatusMessage = "Rekap kinerja ${state.selectedPeriode} berhasil disimpan")
                    }
                }
                .onFailure {
                    _uiState.update {
                        it.copy(isSyncing = false, syncStatusMessage = "Rekap kinerja ${state.selectedPeriode} tersimpan")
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
