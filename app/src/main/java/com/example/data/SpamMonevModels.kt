package com.example.data

data class Staf(
    val id: String,
    val nama: String,
    val unit: String,
    val peran: String, // Staf, PIMPINAN, Admin
    val aktif: String, // Aktif / Nonaktif
    val lokasiKerja: String // Kantor Pusat Mbay, Cabang Aesesa, dll.
)

data class LokasiKantor(
    val nama: String,
    val lat: Double,
    val lng: Double,
    val radius: Int,
    val radiusLapangan: Int? = null
)

data class KinerjaRecord(
    val idPegawai: String,
    val nama: String,
    val unit: String,
    val cabang: String = "-",
    val periode: String, // YYYY-MM
    val hk: Int,
    val hadir: Int,
    val kehadiranPct: Int,
    val tepatWaktuPct: Int,
    val diLokasiPct: Int,
    val absenPulangPct: Int,
    val tugasSelesaiPct: Int,
    val nilai: Double,
    val kategori: String, // Baik, Sedang, Buruk, Kritis
    val tundaGaji: Boolean,
    val keterangan: String,
    val catatan: String = "",
    val disimpan: String = "",
    val suratPeringatan: String? = null // SP1, SP2, SP3, Pembinaan Keras
)

data class KinerjaConfig(
    val jamMasuk: String = "08:00",
    val toleransi: Int = 15,
    val bobotHadir: Int = 35,
    val bobotTepat: Int = 20,
    val bobotLokasi: Int = 15,
    val bobotPulang: Int = 10,
    val bobotTugas: Int = 20,
    val ambangBaik: Int = 85,
    val ambangSedang: Int = 70,
    val ambangBuruk: Int = 55
)

data class UnitStats(
    val nama: String,
    val jumlah: Int,
    val avgNilai: Double,
    val avgHadir: Double,
    val avgTepat: Double,
    val avgLokasi: Double,
    val avgTugas: Double,
    val baik: Int,
    val sedang: Int,
    val buruk: Int,
    val kritis: Int,
    val tundaGaji: Int
)

data class TrenBulan(
    val periode: String,
    val avgNilai: Double?,
    val avgHadir: Double?,
    val tundaGaji: Int,
    val totalStaf: Int,
    val isFinal: Boolean,
    val adaData: Boolean
)

data class AbsStat(
    val total: Int,
    val kantor: Int,
    val lapangan: Int,
    val pulang: Int,
    val diLokasi: Int,
    val statusLapangan: Int,
    val diLuar: Int,
    val sesi1: Int,
    val sesi2: Int,
    val sesi3: Int
)

data class TugasStat(
    val total: Int,
    val selesai: Int,
    val proses: Int,
    val belum: Int,
    val terlambat: Int,
    val persen: Int
)

data class AnalisisBulananData(
    val periode: String,
    val hariKerja: Int,
    val akhir: String,
    val avgNilai: Double,
    val avgHadir: Double,
    val avgTepat: Double,
    val avgLokasi: Double,
    val avgPulang: Double,
    val avgTugas: Double,
    val deltaNilai: Double?,
    val deltaHadir: Double?,
    val baik: Int,
    val sedang: Int,
    val buruk: Int,
    val kritis: Int,
    val tundaGaji: Int,
    val absStat: AbsStat,
    val tugasStat: TugasStat,
    val perUnit: List<UnitStats>,
    val perCabang: List<UnitStats>,
    val trenBulanan: List<TrenBulan>,
    val insights: List<String>
)

data class CabangSummary(
    val nama: String,
    val total: Int,
    val hadir: Int,
    val belum: Int,
    val diLuar: Int,
    val rata: Double?,
    val tunda: Int,
    val radius: Int?
)

data class StafAbsenHarian(
    val id: String,
    val nama: String,
    val unit: String,
    val cabang: String,
    val masuk: String,
    val pulang: String,
    val status: String, // Di Lokasi, Lapangan, Di Luar Area, Belum Absen
    val hadir: Int?,
    val hk: Int?,
    val pHadir: Int?,
    val nilai: Double?,
    val kategori: String,
    val tundaGaji: Boolean
)

data class TugasItem(
    val id: String,
    val idPegawai: String,
    val namaPegawai: String,
    val judul: String,
    val deskripsi: String,
    val lokasi: String,
    val tenggat: String,
    val status: String, // Belum, Diberikan, Proses, Diterima, Dilaksanakan, Selesai, Terverifikasi
    val prioritas: String = "Normal", // Tinggi, Normal, Mendesak
    val dibuatOleh: String = "Pimpinan",
    val laporanSelesai: String = "",
    val catatanVerifikasi: String = "",
    val sumberLaporanId: String? = null
)

data class SuratPeringatanItem(
    val id: String,
    val idPegawai: String,
    val namaPegawai: String,
    val unit: String,
    val jenisSP: String, // SP1, SP2, SP3, Pembinaan Keras
    val alasan: String,
    val periode: String,
    val tanggalTerbit: String,
    val tundaGaji: Boolean,
    val statusMobile: String // "Terkirim ke spammobile" / "Dibaca Staf"
)

data class SaranaItem(
    val idLaporan: String,
    val waktu: String,
    val idPegawai: String,
    val namaPegawai: String,
    val unitKerja: String,
    val idTugas: String = "-",
    val titikKerusakan: String,
    val jenisSarana: String,
    val adaKerusakan: String,
    val keparahan: String, // Normal, Ringan, Sedang, Berat, Kritis
    val perkiraanPenyebab: String,
    val kualitasAir: String,
    val tekananBar: Double,
    val aliranAir: String = "Lancar",
    val diameterMaterial: String = "PVC 4\"",
    val catatan: String,
    val latitude: String = "",
    val longitude: String = "",
    val fotoUrl: String,
    val offlineSync: String = "Tersinkron"
)

object AppEndpoints {
    const val PRIMARY_DEPLOY_URL =
        "https://script.google.com/macros/s/AKfycbyLvTOYFf_DF5sUEgjBtnx84J-bSV4j0-3fNGvvc_oulRY0qiUmBzcBn5Ava8FuL3h6/exec"
    const val SPAM_MOBILE_URL =
        "https://script.google.com/macros/s/AKfycbwtTRfpvm9vIoeB5xgcdN3DZ7QAbMJgQYW1QEnuf0BcXMC8G1eewCs8AU9sZ-ygQDaa/exec"
    const val FALLBACK_SARANA_URL =
        "https://script.google.com/macros/s/AKfycbxNijdKwNm3Fdaved_0x_APqO2l5rmDvMCXfwsCoUtfYHN3ay_ADA0_dLrgUK3IIM6zDQ/exec"
}

enum class ThemeMode(val label: String) {
    DARK("Mode Gelap"),
    LIGHT("Mode Terang"),
    SYSTEM("Ikuti Sistem")
}

data class PimpinanProfile(
    val nama: String = "Pimpinan BLUD SPAM",
    val jabatan: String = "Direktur / Pimpinan",
    val nip: String = "19780512 200501 1 004",
    val instansi: String = "BLUD SPAM Kab. Nagekeo",
    val motto: String = "Pelayanan Air Bersih Berkualitas & Berkelanjutan",
    val photoPath: String = ""
)

data class BannerSlideItem(
    val id: Int,
    val drawableRes: Int,
    val title: String,
    val subtitle: String,
    val enabled: Boolean = true
)

data class BannerSettings(
    val showBanner: Boolean = true,
    val autoSlide: Boolean = true,
    val slideIntervalSeconds: Int = 5,
    val banners: List<BannerSlideItem> = defaultBannerSlides()
)

fun defaultBannerSlides(): List<BannerSlideItem> = listOf(
    BannerSlideItem(
        id = 1,
        drawableRes = com.example.R.drawable.img_banner_1_1796459093008,
        title = "Instalasi Pengolahan Air Bersih",
        subtitle = "Pemantauan kualitas & kapasitas reservoir utama",
        enabled = true
    ),
    BannerSlideItem(
        id = 2,
        drawableRes = com.example.R.drawable.img_banner_2_1796459091711,
        title = "Telemetri & Analitik Eksekutif",
        subtitle = "Evaluasi kinerja staf berbasis data terpadu",
        enabled = true
    ),
    BannerSlideItem(
        id = 3,
        drawableRes = com.example.R.drawable.img_banner_3_1796459091785,
        title = "Sumber Mata Air Pegunungan",
        subtitle = "Menjaga kontinuitas pasokan air baku Nagekeo",
        enabled = true
    ),
    BannerSlideItem(
        id = 4,
        drawableRes = com.example.R.drawable.img_banner_4_1796459092882,
        title = "Stasiun Pompa & Distribusi",
        subtitle = "Kontrol tekanan pipa dan deteksi kebocoran dini",
        enabled = true
    ),
    BannerSlideItem(
        id = 5,
        drawableRes = com.example.R.drawable.img_banner_5_1796459093296,
        title = "Menara Air & Cakupan Layanan",
        subtitle = "Distribusi merata untuk seluruh cabang wilayah",
        enabled = true
    )
)

data class ConnectionSettings(
    val adminWebAppUrl: String = AppEndpoints.PRIMARY_DEPLOY_URL,
    val mobileWebAppUrl: String = AppEndpoints.SPAM_MOBILE_URL,
    val saranaWebAppUrl: String = AppEndpoints.PRIMARY_DEPLOY_URL,
    val authToken: String = "",
    val mobileAuthToken: String = "",
    val pimpinanName: String = "Pimpinan BLUD SPAM"
)

data class LoginResponse(
    val token: String,
    val staffId: String,
    val nama: String,
    val unit: String = "",
    val peran: String = "Pimpinan"
)

data class SecuritySettings(
    val screenCaptureBlocked: Boolean = false,
    val appLockEnabled: Boolean = true,
    val biometricEnabled: Boolean = true,
    val autoLockMinutes: Int = 5
)

enum class SecurityCheckStatus {
    AMAN, PERINGATAN, BAHAYA
}

data class SecurityCheckItem(
    val id: String,
    val title: String,
    val detail: String,
    val status: SecurityCheckStatus
)

data class SecurityAuditReport(
    val scorePercent: Int = 100,
    val summaryLabel: String = "Pertahanan Optimal",
    val lastScannedAt: String = "-",
    val checks: List<SecurityCheckItem> = emptyList()
)

data class SecurityAuditLogEntry(
    val timestamp: String,
    val event: String,
    val severity: String = "INFO"
)

fun emptyAnalisisBulanan(periode: String = "2026-12"): AnalisisBulananData = AnalisisBulananData(
    periode = periode,
    hariKerja = 0,
    akhir = "",
    avgNilai = 0.0,
    avgHadir = 0.0,
    avgTepat = 0.0,
    avgLokasi = 0.0,
    avgPulang = 0.0,
    avgTugas = 0.0,
    deltaNilai = null,
    deltaHadir = null,
    baik = 0,
    sedang = 0,
    buruk = 0,
    kritis = 0,
    tundaGaji = 0,
    absStat = AbsStat(0, 0, 0, 0, 0, 0, 0, 0, 0, 0),
    tugasStat = TugasStat(0, 0, 0, 0, 0, 0),
    perUnit = emptyList(),
    perCabang = emptyList(),
    trenBulanan = emptyList(),
    insights = emptyList()
)

