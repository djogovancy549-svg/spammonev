package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "spam_monev_prefs")

class SettingsPreferences(private val context: Context) {
    companion object {
        private val AUTH_TOKEN = stringPreferencesKey("auth_token")
        private val MOBILE_AUTH_TOKEN = stringPreferencesKey("mobile_auth_token")
        private val IS_LOGGED_IN = booleanPreferencesKey("is_logged_in")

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
    }

    val connectionSettings: Flow<ConnectionSettings> = context.dataStore.data.map { prefs ->
        ConnectionSettings(
            adminWebAppUrl = AppEndpoints.PRIMARY_DEPLOY_URL,
            mobileWebAppUrl = AppEndpoints.SPAM_MOBILE_URL,
            saranaWebAppUrl = AppEndpoints.PRIMARY_DEPLOY_URL,
            authToken = prefs[AUTH_TOKEN] ?: "",
            mobileAuthToken = prefs[MOBILE_AUTH_TOKEN] ?: "",
            pimpinanName = prefs[PIMPINAN_NAME] ?: "Pimpinan BLUD SPAM"
        )
    }

    val isLoggedIn: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[IS_LOGGED_IN] ?: false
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

    suspend fun setLoggedIn(
        loggedIn: Boolean,
        pimpinanName: String? = null,
        token: String? = null,
        mobileToken: String? = null
    ) {
        context.dataStore.edit { prefs ->
            prefs[IS_LOGGED_IN] = loggedIn
            if (!pimpinanName.isNullOrBlank()) {
                prefs[PIMPINAN_NAME] = pimpinanName
            }
            if (token != null) {
                prefs[AUTH_TOKEN] = token
            }
            if (mobileToken != null) {
                prefs[MOBILE_AUTH_TOKEN] = mobileToken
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
}
