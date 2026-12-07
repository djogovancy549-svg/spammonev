package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("SPAM Monev", appName)
  }

  @Test
  fun `verify tugas item default structure`() {
    val item = com.example.data.TugasItem(
      id = "T101",
      idPegawai = "STAF-01",
      namaPegawai = "Ahmad Dani",
      judul = "Perbaikan Pipa Transmisi",
      deskripsi = "Pipa bocor 2 inch di Wolowae",
      lokasi = "Wolowae",
      tenggat = "2026-12-10",
      status = "Diberikan",
      prioritas = "Mendesak",
      dibuatOleh = "Pimpinan"
    )
    assertEquals("T101", item.id)
    assertEquals("Perbaikan Pipa Transmisi", item.judul)
    assertEquals("Mendesak", item.prioritas)
  }

  @Test
  fun `verify empty analisis default state`() {
    val empty = com.example.data.emptyAnalisisBulanan("2026-12")
    assertEquals("2026-12", empty.periode)
    org.junit.Assert.assertTrue(empty.perUnit.isEmpty())
    org.junit.Assert.assertTrue(empty.trenBulanan.isEmpty())
  }

  @Test
  fun `verify 5 default banners and embedded deploy url`() {
    val banners = com.example.data.defaultBannerSlides()
    assertEquals(5, banners.size)
    org.junit.Assert.assertTrue(banners.all { it.enabled })
    org.junit.Assert.assertTrue(
      com.example.data.AppEndpoints.PRIMARY_DEPLOY_URL.contains("AKfycbyLvTOYFf_DF5sUEgjBtnx84J-bSV4j0-3fNGvvc_oulRY0qiUmBzcBn5Ava8FuL3h6")
    )
    org.junit.Assert.assertTrue(
      com.example.data.AppEndpoints.SPAM_MOBILE_URL.contains("AKfycbwtTRfpvm9vIoeB5xgcdN3DZ7QAbMJgQYW1QEnuf0BcXMC8G1eewCs8AU9sZ-ygQDaa")
    )
    assertEquals(3, com.example.data.ThemeMode.entries.size)
  }

  @Test
  fun `cybersecurity url allowlist accepts https apps script and blocks untrusted hosts`() {
    org.junit.Assert.assertTrue(
      com.example.security.CyberSecurityGuard.isTrustedApiUrl(
        "https://script.google.com/macros/s/AKfycbwtTRfpvm9vIoeB5xgcdN3DZ7QAbMJgQYW1QEnuf0BcXMC8G1eewCs8AU9sZ-ygQDaa/exec"
      )
    )
    org.junit.Assert.assertTrue(
      com.example.security.CyberSecurityGuard.isTrustedApiUrl(
        "https://script.googleusercontent.com/macros/echo?user_content_key=abc"
      )
    )
    org.junit.Assert.assertFalse(
      com.example.security.CyberSecurityGuard.isTrustedApiUrl("http://script.google.com/macros/s/abc/exec")
    )
    org.junit.Assert.assertFalse(
      com.example.security.CyberSecurityGuard.isTrustedApiUrl("https://evil.example.com/steal")
    )
    org.junit.Assert.assertFalse(
      com.example.security.CyberSecurityGuard.isTrustedApiUrl("http://127.0.0.1:8080/internal")
    )
  }

  @Test
  fun `cybersecurity remote image url rejects http and untrusted hosts`() {
    org.junit.Assert.assertNotNull(
      com.example.security.CyberSecurityGuard.safeRemoteImageUrl("https://lh3.googleusercontent.com/d/sample")
    )
    org.junit.Assert.assertNotNull(
      com.example.security.CyberSecurityGuard.safeRemoteImageUrl("https://drive.google.com/uc?id=123")
    )
    org.junit.Assert.assertNull(
      com.example.security.CyberSecurityGuard.safeRemoteImageUrl("http://drive.google.com/uc?id=123")
    )
    org.junit.Assert.assertNull(
      com.example.security.CyberSecurityGuard.safeRemoteImageUrl("https://untrusted-site.net/photo.jpg")
    )
  }

  @Test
  fun `cybersecurity sanitizeSheetText neutralizes formula injection`() {
    assertEquals("'=CMD()", com.example.security.CyberSecurityGuard.sanitizeSheetText("=CMD()"))
    assertEquals("'+1+1", com.example.security.CyberSecurityGuard.sanitizeSheetText("+1+1"))
    assertEquals("'@SUM(A1:A2)", com.example.security.CyberSecurityGuard.sanitizeSheetText("@SUM(A1:A2)"))
    assertEquals("Tugas Lapangan Normal", com.example.security.CyberSecurityGuard.sanitizeSheetText("Tugas Lapangan Normal"))
  }

  @Test
  fun `cybersecurity safeGeoUri validates coordinate bounds`() {
    org.junit.Assert.assertNotNull(
      com.example.security.CyberSecurityGuard.safeGeoUri("-8.7467", "121.2584", "Nagekeo")
    )
    org.junit.Assert.assertNull(
      com.example.security.CyberSecurityGuard.safeGeoUri("95.0", "121.0", "InvalidLat")
    )
    org.junit.Assert.assertNull(
      com.example.security.CyberSecurityGuard.safeGeoUri("abc", "121.0", "NonNumeric")
    )
  }

  @Test
  fun `crypto pbkdf2 pin hash verifies matching pin and rejects wrong pin`() {
    val hash = com.example.security.CryptoKeystoreManager.hashPinWithSalt("246810")
    org.junit.Assert.assertTrue(hash.startsWith("pbkdf2:v1:"))
    org.junit.Assert.assertTrue(com.example.security.CryptoKeystoreManager.verifyPinHash("246810", hash))
    org.junit.Assert.assertFalse(com.example.security.CryptoKeystoreManager.verifyPinHash("000000", hash))
  }

  @Test
  fun `default security settings keep screen visible for emulator and audit succeeds`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val defaults = com.example.data.SecuritySettings()
    org.junit.Assert.assertFalse(defaults.screenCaptureBlocked)
    val report = com.example.security.DeviceIntegrityChecker.runAudit(
      context = context,
      securitySettings = defaults,
      hasEncryptedToken = false
    )
    org.junit.Assert.assertTrue(report.checks.isNotEmpty())
  }
}

