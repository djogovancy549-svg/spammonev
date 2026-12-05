package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.security.CryptoKeystoreManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "spam_monev_prefs")

class SettingsPreferences(private val context: Context) {
    companion object {
        private val AUTH_TOKEN = stringPreferencesKey("auth_token")
        private val MOBILE_AUTH_TOKEN = stringPreferencesKey("mobile_auth_token")
        private val IS_LOGGED_IN = booleanPreferencesKey("is_logged_in")
        private val PIN_HASH = stringPreferencesKey("pimpinan_pin_hash")
        private val STAFF_ID_KEY = stringPreferencesKey("pimpinan_staff_id")

        // Profile keys
        private val PIMPINAN_NAME = stringPreferencesKey("pimpinan_name")
        private val PIMPINAN_JABATAN = stringPreferencesKey("pimpinan_jabatan")
        private val PIMPINAN_NIP = stringPreferencesKey("pimpinan_nip")
        private val PIMPINAN_INSTANSI = stringPreferencesKey("pimpinan_instansi")
        private val PIMPINAN_MOTTO = stringPreferencesKey("pimpinan_motto")
        private val PIMPINAN_PHOTO_PATH = stringPreferencesKey("pimpinan_photo_path")

        // Theme & Banner keys
        private val THEME_MODE = stringPreferencesKey("theme_mode")
        private val BANNER_SHOW = booleanPreferencesKey("banner_show")
        private val BANNER_AUTO_SLIDE = booleanPreferencesKey("banner_auto_slide")
        private val BANNER_INTERVAL_SEC = intPreferencesKey("banner_interval_sec")
        private val BANNER_ITEMS_JSON = stringPreferencesKey("banner_items_json")

        // Cyber Security keys
        private val SEC_CAPTURE_BLOCKED = booleanPreferencesKey("sec_capture_blocked")
        private val SEC_APP_LOCK = booleanPreferencesKey("sec_app_lock")
        private val SEC_BIOMETRIC = booleanPreferencesKey("sec_biometric")
        private val SEC_AUTO_LOCK_MIN = intPreferencesKey("sec_auto_lock_min")
        private val SEC_FAILED_ATTEMPTS = intPreferencesKey("sec_failed_attempts")
        private val SEC_LOCKOUT_UNTIL_MS = longPreferencesKey("sec_lockout_until_ms")
        private val SEC_AUDIT_LOGS_JSON = stringPreferencesKey("sec_audit_logs_json")
    }

    val connectionSettings: Flow<ConnectionSettings> = context.dataStore.data.map { prefs ->
        ConnectionSettings(
            adminWebAppUrl = AppEndpoints.PRIMARY_DEPLOY_URL,
            mobileWebAppUrl = AppEndpoints.SPAM_MOBILE_URL,
            saranaWebAppUrl = AppEndpoints.PRIMARY_DEPLOY_URL,
            authToken = CryptoKeystoreManager.decryptToken(prefs[AUTH_TOKEN] ?: ""),
            mobileAuthToken = CryptoKeystoreManager.decryptToken(prefs[MOBILE_AUTH_TOKEN] ?: ""),
            pimpinanName = prefs[PIMPINAN_NAME] ?: "Pimpinan BLUD SPAM"
        )
    }

    val isLoggedIn: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[IS_LOGGED_IN] ?: false
    }

    val savedPinHash: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[PIN_HASH] ?: ""
    }

    val savedStaffId: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[STAFF_ID_KEY] ?: ""
    }

    val themeMode: Flow<ThemeMode> = context.dataStore.data.map { prefs ->
        val raw = prefs[THEME_MODE] ?: ThemeMode.DARK.name
        runCatching { ThemeMode.valueOf(raw) }.getOrDefault(ThemeMode.DARK)
    }

    val pimpinanProfile: Flow<PimpinanProfile> = context.dataStore.data.map { prefs ->
        PimpinanProfile(
            nama = prefs[PIMPINAN_NAME] ?: "Pimpinan BLUD SPAM",
            jabatan = prefs[PIMPINAN_JABATAN] ?: "Direktur / Pimpinan",
            nip = prefs[PIMPINAN_NIP] ?: "19780512 200501 1 004",
            instansi = prefs[PIMPINAN_INSTANSI] ?: "BLUD SPAM Kab. Nagekeo",
            motto = prefs[PIMPINAN_MOTTO] ?: "Pelayanan Air Bersih Berkualitas & Berkelanjutan",
            photoPath = prefs[PIMPINAN_PHOTO_PATH] ?: ""
        )
    }

    val bannerSettings: Flow<BannerSettings> = context.dataStore.data.map { prefs ->
        val defaults = defaultBannerSlides()
        val parsedBanners = parseBannerJson(prefs[BANNER_ITEMS_JSON], defaults)
        BannerSettings(
            showBanner = prefs[BANNER_SHOW] ?: true,
            autoSlide = prefs[BANNER_AUTO_SLIDE] ?: true,
            slideIntervalSeconds = prefs[BANNER_INTERVAL_SEC] ?: 5,
            banners = parsedBanners
        )
    }

    val securitySettings: Flow<SecuritySettings> = context.dataStore.data.map { prefs ->
        SecuritySettings(
            screenCaptureBlocked = prefs[SEC_CAPTURE_BLOCKED] ?: false,
            appLockEnabled = prefs[SEC_APP_LOCK] ?: true,
            biometricEnabled = prefs[SEC_BIOMETRIC] ?: true,
            autoLockMinutes = prefs[SEC_AUTO_LOCK_MIN] ?: 5
        )
    }

    val bruteForceState: Flow<Pair<Int, Long>> = context.dataStore.data.map { prefs ->
        (prefs[SEC_FAILED_ATTEMPTS] ?: 0) to (prefs[SEC_LOCKOUT_UNTIL_MS] ?: 0L)
    }

    val securityLogs: Flow<List<SecurityAuditLogEntry>> = context.dataStore.data.map { prefs ->
        parseAuditLogsJson(prefs[SEC_AUDIT_LOGS_JSON])
    }

    suspend fun saveThemeMode(mode: ThemeMode) {
        context.dataStore.edit { prefs ->
            prefs[THEME_MODE] = mode.name
        }
    }

    suspend fun saveProfile(profile: PimpinanProfile) {
        context.dataStore.edit { prefs ->
            prefs[PIMPINAN_NAME] = profile.nama.ifBlank { "Pimpinan BLUD SPAM" }
            prefs[PIMPINAN_JABATAN] = profile.jabatan.ifBlank { "Direktur / Pimpinan" }
            prefs[PIMPINAN_NIP] = profile.nip.trim()
            prefs[PIMPINAN_INSTANSI] = profile.instansi.ifBlank { "BLUD SPAM Kab. Nagekeo" }
            prefs[PIMPINAN_MOTTO] = profile.motto.trim()
            prefs[PIMPINAN_PHOTO_PATH] = profile.photoPath
        }
    }

    suspend fun saveBannerSettings(settings: BannerSettings) {
        context.dataStore.edit { prefs ->
            prefs[BANNER_SHOW] = settings.showBanner
            prefs[BANNER_AUTO_SLIDE] = settings.autoSlide
            prefs[BANNER_INTERVAL_SEC] = settings.slideIntervalSeconds.coerceIn(2, 15)
            val arr = JSONArray()
            settings.banners.forEach { b ->
                arr.put(
                    JSONObject().apply {
                        put("id", b.id)
                        put("title", b.title)
                        put("subtitle", b.subtitle)
                        put("enabled", b.enabled)
                    }
                )
            }
            prefs[BANNER_ITEMS_JSON] = arr.toString()
        }
    }

    suspend fun saveSecuritySettings(settings: SecuritySettings) {
        context.dataStore.edit { prefs ->
            prefs[SEC_CAPTURE_BLOCKED] = settings.screenCaptureBlocked
            prefs[SEC_APP_LOCK] = settings.appLockEnabled
            prefs[SEC_BIOMETRIC] = settings.biometricEnabled
            prefs[SEC_AUTO_LOCK_MIN] = settings.autoLockMinutes.coerceIn(0, 60)
        }
    }

    suspend fun saveBruteForceState(failedAttempts: Int, lockoutUntilMs: Long) {
        context.dataStore.edit { prefs ->
            prefs[SEC_FAILED_ATTEMPTS] = failedAttempts
            prefs[SEC_LOCKOUT_UNTIL_MS] = lockoutUntilMs
        }
    }

    suspend fun appendSecurityLog(event: String, severity: String = "INFO") {
        val ts = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        context.dataStore.edit { prefs ->
            val current = parseAuditLogsJson(prefs[SEC_AUDIT_LOGS_JSON])
            val updated = (listOf(SecurityAuditLogEntry(ts, event, severity)) + current).take(15)
            val arr = JSONArray()
            updated.forEach { item ->
                arr.put(
                    JSONObject().apply {
                        put("timestamp", item.timestamp)
                        put("event", item.event)
                        put("severity", item.severity)
                    }
                )
            }
            prefs[SEC_AUDIT_LOGS_JSON] = arr.toString()
        }
    }

    suspend fun setLoggedIn(
        loggedIn: Boolean,
        pimpinanName: String? = null,
        token: String? = null,
        mobileToken: String? = null,
        staffId: String? = null,
        rawPinForHash: String? = null
    ) {
        context.dataStore.edit { prefs ->
            prefs[IS_LOGGED_IN] = loggedIn
            if (!pimpinanName.isNullOrBlank()) {
                prefs[PIMPINAN_NAME] = pimpinanName
            }
            if (token != null) {
                prefs[AUTH_TOKEN] = CryptoKeystoreManager.encryptToken(token)
            }
            if (mobileToken != null) {
                prefs[MOBILE_AUTH_TOKEN] = CryptoKeystoreManager.encryptToken(mobileToken)
            }
            if (staffId != null) {
                prefs[STAFF_ID_KEY] = staffId
            }
            if (!rawPinForHash.isNullOrBlank()) {
                prefs[PIN_HASH] = CryptoKeystoreManager.hashPinWithSalt(rawPinForHash)
            } else if (!loggedIn) {
                prefs[PIN_HASH] = ""
                prefs[STAFF_ID_KEY] = ""
            }
        }
    }

    private fun parseBannerJson(jsonStr: String?, defaults: List<BannerSlideItem>): List<BannerSlideItem> {
        if (jsonStr.isNullOrBlank()) return defaults
        return runCatching {
            val arr = JSONArray(jsonStr)
            val byId = mutableMapOf<Int, Triple<String, String, Boolean>>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val id = obj.optInt("id", -1)
                if (id > 0) {
                    byId[id] = Triple(
                        obj.optString("title", ""),
                        obj.optString("subtitle", ""),
                        obj.optBoolean("enabled", true)
                    )
                }
            }
            defaults.map { def ->
                val saved = byId[def.id]
                if (saved != null) {
                    def.copy(
                        title = saved.first.ifBlank { def.title },
                        subtitle = saved.second.ifBlank { def.subtitle },
                        enabled = saved.third
                    )
                } else def
            }
        }.getOrDefault(defaults)
    }

    private fun parseAuditLogsJson(jsonStr: String?): List<SecurityAuditLogEntry> {
        if (jsonStr.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(jsonStr)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        SecurityAuditLogEntry(
                            timestamp = obj.optString("timestamp", "-"),
                            event = obj.optString("event", "-"),
                            severity = obj.optString("severity", "INFO")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
