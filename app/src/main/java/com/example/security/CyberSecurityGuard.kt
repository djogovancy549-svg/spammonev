package com.example.security

import android.net.Uri
import okhttp3.ConnectionSpec
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.TlsVersion
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Pusat validasi input, sanitasi formula sheet, proteksi SSRF/URL,
 * dan pengerasan transport HTTPS/TLS 1.2–1.3 untuk seluruh komunikasi data.
 */
object CyberSecurityGuard {

    private val ALLOWED_API_HOSTS = setOf(
        "script.google.com",
        "script.googleusercontent.com"
    )

    private val ALLOWED_MEDIA_HOST_SUFFIXES = listOf(
        "googleusercontent.com",
        "drive.google.com",
        "script.google.com",
        "ggpht.com"
    )

    private val STAFF_ID_REGEX = Regex("^[A-Za-z0-9._-]{2,40}$")
    private val FORMULA_PREFIXES = setOf('=', '+', '@', '\t', '\r')

    fun isTrustedApiUrl(rawUrl: String): Boolean {
        val httpUrl = rawUrl.trim().toHttpUrlOrNull() ?: return false
        if (!httpUrl.isHttps) return false
        val host = httpUrl.host.lowercase()
        return ALLOWED_API_HOSTS.any { allowed ->
            host == allowed || host.endsWith(".$allowed")
        }
    }

    fun safeRemoteImageUrl(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return null
        val parsed = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return null
        if (!parsed.scheme.equals("https", ignoreCase = true)) return null
        val host = parsed.host?.lowercase() ?: return null
        val trusted = ALLOWED_MEDIA_HOST_SUFFIXES.any { suffix ->
            host == suffix || host.endsWith(".$suffix")
        }
        return if (trusted) trimmed else null
    }

    fun safeGeoUri(latRaw: String, lngRaw: String, label: String): Uri? {
        val lat = latRaw.trim().toDoubleOrNull() ?: return null
        val lng = lngRaw.trim().toDoubleOrNull() ?: return null
        if (!lat.isFinite() || !lng.isFinite()) return null
        if (lat < -90.0 || lat > 90.0 || lng < -180.0 || lng > 180.0) return null
        val cleanLabel = sanitizePlainText(label, 80)
        return Uri.parse("geo:$lat,$lng?q=$lat,$lng(${Uri.encode(cleanLabel)})")
    }

    fun sanitizePlainText(raw: String, maxLength: Int = 500): String {
        val cleaned = buildString(raw.length) {
            for (ch in raw) {
                if (ch == '\n' || ch.code >= 0x20 && ch.code != 0x7F) {
                    append(ch)
                }
            }
        }.trim()
        return if (cleaned.length > maxLength) cleaned.substring(0, maxLength) else cleaned
    }

    /**
     * Mencegah CSV/Spreadsheet Formula Injection saat teks pimpinan ditulis ke Google Sheet.
     */
    fun sanitizeSheetText(raw: String, maxLength: Int = 1000): String {
        val clean = sanitizePlainText(raw, maxLength)
        if (clean.isEmpty()) return ""
        return if (clean[0] in FORMULA_PREFIXES) {
            "'$clean"
        } else {
            clean
        }
    }

    fun isValidStaffId(rawId: String): Boolean = STAFF_ID_REGEX.matches(rawId.trim())

    fun isFileInsideDirectory(file: File, baseDir: File): Boolean = runCatching {
        val baseCanonical = baseDir.canonicalPath
        val fileCanonical = file.canonicalPath
        fileCanonical.startsWith(baseCanonical + File.separator)
    }.getOrDefault(false)

    fun buildHardenedOkHttpClient(): OkHttpClient {
        val modernTlsSpec = ConnectionSpec.Builder(ConnectionSpec.MODERN_TLS)
            .tlsVersions(TlsVersion.TLS_1_3, TlsVersion.TLS_1_2)
            .build()

        return OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .connectionSpecs(listOf(modernTlsSpec))
            .addInterceptor(TrustedAppsScriptInterceptor())
            .build()
    }

    private class TrustedAppsScriptInterceptor : Interceptor {
        override fun intercept(chain: Interceptor.Chain): Response {
            val original = chain.request()
            if (!isTrustedApiUrl(original.url.toString())) {
                throw IOException("Koneksi diblokir oleh kebijakan keamanan: host tidak tepercaya (${original.url.host}).")
            }
            val hardenedRequest = original.newBuilder()
                .header("Cache-Control", "no-store, no-cache, must-revalidate")
                .header("Pragma", "no-cache")
                .header("X-Content-Type-Options", "nosniff")
                .build()
            val response = chain.proceed(hardenedRequest)
            if (!isTrustedApiUrl(response.request.url.toString())) {
                response.close()
                throw IOException("Redirect diblokir oleh kebijakan keamanan: tujuan tidak tepercaya.")
            }
            return response
        }
    }
}
