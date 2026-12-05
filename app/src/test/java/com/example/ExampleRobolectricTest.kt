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
      com.example.data.AppEndpoints.SPAM_MOBILE_URL.contains("AKfycbxYWADoBt-yu4KYkiStuMTk_r0Xdv2Hd8LaT5H0DlDpZvadMME8ZYwAthuynBqWuUwj")
    )
    assertEquals(3, com.example.data.ThemeMode.entries.size)
  }
}

