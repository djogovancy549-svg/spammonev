package com.example.data

import com.example.security.CyberSecurityGuard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

class AppsScriptRepository {

    private val client = CyberSecurityGuard.buildHardenedOkHttpClient()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun pingSarana(saranaUrl: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = saranaUrl.trim()
            require(cleanUrl.startsWith("https://")) { "URL Sarana harus diawali https://" }
            val sep = if (cleanUrl.contains("?")) "&" else "?"
            val request = Request.Builder()
                .url("${cleanUrl}${sep}action=pingTest")
                .get()
                .build()

            client.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("HTTP ${resp.code}: ${resp.message}")
                if (body.contains("Dashboard Monitoring Sarana") || body.contains("Sarana") || body.contains("google.script")) {
                    "Terhubung ke Web App Sarana SPAM (Online & Aktif)"
                } else {
                    val json = runCatching { JSONObject(body) }.getOrNull()
                    if (json != null && (json.optBoolean("ok", false) || json.optString("status") == "success")) {
                        "Terhubung (${json.optString("time", "OK")})"
                    } else {
                        "Respons diterima dari endpoint Sarana (HTTP ${resp.code})"
                    }
                }
            }
        }
    }

    suspend fun fetchSaranaData(saranaUrl: String, token: String = ""): Result<List<SaranaItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = saranaUrl.trim()
            require(cleanUrl.startsWith("https://")) { "URL Sarana belum diatur" }

            // 1. Try POST listFacilityReports (Mobile) or listSarana (Admin)
            var body = ""
            fun postAction(actionName: String): String {
                val postPayload = JSONObject().apply {
                    put("action", actionName)
                    put("token", token)
                }
                val postReq = Request.Builder()
                    .url(cleanUrl)
                    .post(postPayload.toString().toRequestBody(jsonMediaType))
                    .build()
                return runCatching {
                    client.newCall(postReq).execute().use { resp ->
                        if (resp.isSuccessful) resp.body?.string().orEmpty() else ""
                    }
                }.getOrDefault("")
            }

            if (token.isNotBlank()) {
                body = postAction("listSarana")
                val bTrim = body.trim()
                val errLower = bTrim.lowercase()
                if (bTrim.isBlank() || bTrim.startsWith("<") || errLower.contains("aksi tidak dikenal") || errLower.contains("permintaan tidak dikenal")) {
                    body = postAction("listFacilityReports")
                }
            }

            // 2. Fallback to GET getDashboardData if still empty/HTML
            if (body.isBlank() || body.trim().startsWith("<") || (!body.trim().startsWith("{") && !body.trim().startsWith("["))) {
                runCatching {
                    val sep = if (cleanUrl.contains("?")) "&" else "?"
                    val request = Request.Builder()
                        .url("${cleanUrl}${sep}action=getDashboardData")
                        .get()
                        .build()
                    client.newCall(request).execute().use { resp ->
                        if (resp.isSuccessful) {
                            body = resp.body?.string().orEmpty()
                        }
                    }
                }
            }

            val trimmed = body.trim()
            if (trimmed.startsWith("{")) {
                val json = JSONObject(trimmed)
                if (!json.optBoolean("ok", true) || (json.has("error") && !json.optBoolean("ok", true))) {
                    val errMsg = json.optString("error").ifBlank { json.optString("msg") }
                    error(errMsg.ifBlank { "Gagal memuat data sarana" })
                }
                val rawArr = when {
                    json.has("data") && json.opt("data") is JSONArray -> json.getJSONArray("data")
                    json.has("items") && json.opt("items") is JSONArray -> json.getJSONArray("items")
                    json.has("rows") && json.opt("rows") is JSONArray -> json.getJSONArray("rows")
                    json.optJSONObject("data")?.has("reports") == true -> json.getJSONObject("data").getJSONArray("reports")
                    json.optJSONObject("data")?.has("rows") == true -> json.getJSONObject("data").getJSONArray("rows")
                    else -> JSONArray()
                }
                buildList {
                    for (i in 0 until rawArr.length()) {
                        val o = rawArr.getJSONObject(i)
                        add(parseSaranaItem(o, i))
                    }
                }
            } else if (trimmed.startsWith("[")) {
                val arr = JSONArray(trimmed)
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        add(parseSaranaItem(o, i))
                    }
                }
            } else {
                emptyList()
            }
        }
    }

    private fun parseSaranaItem(o: JSONObject, index: Int): SaranaItem {
        val photoLinksArr = o.optJSONArray("photoLinks") ?: o.optJSONArray("foto")
        val firstPhoto = if (photoLinksArr != null && photoLinksArr.length() > 0) {
            photoLinksArr.optString(0)
        } else {
            o.optString("fotoUrl", "")
        }

        val hasDamage = when {
            o.has("hasDamage") -> if (o.optBoolean("hasDamage", true)) "Ya" else "Tidak"
            o.opt("adaKerusakan") is Boolean -> if (o.optBoolean("adaKerusakan", true)) "Ya" else "Tidak"
            else -> o.optString("adaKerusakan", "Ya")
        }

        val tekanVal = when {
            o.has("tekananBar") && !o.isNull("tekananBar") -> o.optDouble("tekananBar", 0.0)
            o.has("pressureBar") && !o.isNull("pressureBar") -> o.optDouble("pressureBar", 0.0)
            o.has("tekanan") && !o.isNull("tekanan") -> o.optDouble("tekanan", 0.0)
            else -> 0.0
        }

        val latStr = if (!o.isNull("latitude") && o.optString("latitude").isNotBlank()) {
            o.optString("latitude")
        } else if (!o.isNull("lat")) {
            o.optString("lat", "")
        } else ""

        val lngStr = if (!o.isNull("longitude") && o.optString("longitude").isNotBlank()) {
            o.optString("longitude")
        } else if (!o.isNull("lng")) {
            o.optString("lng", "")
        } else ""

        return SaranaItem(
            idLaporan = o.optString("idLaporan", o.optString("id", "SR-${index + 1}")),
            waktu = o.optString("waktu", o.optString("createdAt", "-")),
            idPegawai = o.optString("idPegawai", o.optString("staffId", "-")),
            namaPegawai = o.optString("nama", o.optString("staffName", o.optString("namaPegawai", "-"))),
            unitKerja = o.optString("unitKerja", o.optString("unit", "-")),
            idTugas = o.optString("idTugas", o.optString("taskId", "-")),
            titikKerusakan = o.optString("titikKerusakan", o.optString("titik", o.optString("locationPoint", "-"))),
            jenisSarana = o.optString("jenisSarana", o.optString("jenis", o.optString("facilityType", "Lainnya"))),
            adaKerusakan = hasDamage,
            keparahan = o.optString("keparahan", o.optString("severity", "Sedang")),
            perkiraanPenyebab = o.optString("perkiraanPenyebab", o.optString("penyebab", o.optString("suspectedCause", "-"))),
            kualitasAir = o.optString("kualitasAir", o.optString("waterQuality", "Jernih")),
            tekananBar = if (tekanVal.isNaN()) 0.0 else tekanVal,
            aliranAir = o.optString("aliranAir", o.optString("aliran", o.optString("flowStatus", "Lancar"))),
            diameterMaterial = o.optString("diameterMaterial", o.optString("diameter", o.optString("pipeDiameter", "-"))),
            catatan = o.optString("catatan", o.optString("notes", "-")),
            latitude = latStr,
            longitude = lngStr,
            fotoUrl = firstPhoto,
            offlineSync = o.optString("offlineSync", "-")
        )
    }

    suspend fun loginWithPin(
        url: String,
        staffId: String,
        pin: String
    ): Result<LoginResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = url.trim()
            require(cleanUrl.startsWith("https://")) { "URL Apps Script tidak valid" }

            val payload = JSONObject().apply {
                put("action", "login")
                put("staffId", staffId.trim())
                put("idPegawai", staffId.trim())
                put("username", staffId.trim())
                put("pin", pin.trim())
                put("password", pin.trim())
                put("args", JSONArray().put(staffId.trim()).put(pin.trim()))
            }

            val request = Request.Builder()
                .url(cleanUrl)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty().trim()
                if (!resp.isSuccessful) error("HTTP ${resp.code}: ${resp.message}")
                if (!body.startsWith("{")) error("Endpoint login tidak mengembalikan JSON")
                val root = JSONObject(body)
                if (!root.optBoolean("ok", true) || root.has("error")) {
                    val errMsg = root.optString("error").ifBlank { root.optString("msg") }
                    error(errMsg.ifBlank { "Login gagal" })
                }
                val data = root.optJSONObject("data") ?: root
                val userObj = data.optJSONObject("user")
                    ?: data.optJSONObject("staff")
                    ?: data.optJSONObject("staf")
                    ?: data.optJSONObject("profile")
                    ?: data
                val token = data.optString("token", root.optString("token", ""))
                if (token.isBlank()) {
                    error(root.optString("error").ifBlank { "Token sesi tidak diterima dari server" })
                }
                LoginResponse(
                    token = token,
                    staffId = userObj.optString("staffId", userObj.optString("idPegawai", userObj.optString("id", staffId.trim()))),
                    nama = userObj.optString("nama", userObj.optString("name", "Pimpinan BLUD SPAM")),
                    unit = userObj.optString("unit", userObj.optString("unitKerja", "")),
                    peran = userObj.optString("peran", userObj.optString("role", "Pimpinan"))
                )
            }
        }
    }

    suspend fun callAdminAction(
        adminUrl: String,
        token: String,
        action: String,
        args: List<Any?> = emptyList(),
        extraParams: Map<String, Any?> = emptyMap()
    ): Result<JSONObject> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = adminUrl.trim()
            require(cleanUrl.startsWith("https://")) { "URL Admin Apps Script belum diatur" }

            val payload = JSONObject().apply {
                put("action", action)
                put("token", token)
                put("args", JSONArray(args))
                extraParams.forEach { (k, v) -> if (v != null) put(k, v) }
            }

            val request = Request.Builder()
                .url(cleanUrl)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("[$action] HTTP ${resp.code}: ${resp.message}")
                val trimmed = body.trim()
                if (trimmed.startsWith("{")) {
                    val obj = JSONObject(trimmed)
                    if (!obj.optBoolean("ok", true) || (obj.has("error") && !obj.optBoolean("ok", false))) {
                        val errMsg = obj.optString("error").ifBlank { obj.optString("msg") }
                        error("[$action] ${errMsg.ifBlank { "Permintaan ditolak oleh server" }}")
                    }
                    // Unwrap { ok: true, data: { ... } } if Apps Script wraps payload in 'data'
                    val innerData = obj.optJSONObject("data")
                    if (innerData != null && obj.has("ok")) innerData else obj
                } else if (trimmed.startsWith("[")) {
                    JSONObject().put("items", JSONArray(trimmed))
                } else if (trimmed.startsWith("<")) {
                    val detail = summarizeHtmlError(trimmed)
                    error("[$action] Endpoint mengembalikan halaman HTML ($detail)")
                } else {
                    JSONObject()
                }
            }
        }
    }

    private fun summarizeHtmlError(html: String): String {
        val titleMatch = Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(html)?.groupValues?.getOrNull(1).orEmpty()
        val bodyText = html.replace(Regex("<script[^>]*>.*?</script>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), " ")
            .replace(Regex("<style[^>]*>.*?</style>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), " ")
            .replace(Regex("<[^>]+>"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        val raw = titleMatch.ifBlank { bodyText }.replace(Regex("\\s+"), " ").trim()
        return if (raw.isBlank()) "bukan JSON API" else raw.take(120)
    }

    private fun parseKinerjaRow(o: JSONObject, fallbackPeriode: String): KinerjaRecord {
        val pObj = o.optJSONObject("p") ?: JSONObject()
        val tundaRaw = o.opt("tundaGaji") ?: o.opt("Tunda Gaji") ?: o.opt("Tunda")
        val tundaBool = when (tundaRaw) {
            is Boolean -> tundaRaw
            is String -> tundaRaw.equals("Ya", ignoreCase = true) || tundaRaw.equals("true", ignoreCase = true)
            else -> o.optBoolean("tundaGaji", false)
        }
        return KinerjaRecord(
            idPegawai = o.optString("id", o.optString("idPegawai", o.optString("ID Pegawai", ""))),
            nama = o.optString("nama", o.optString("Nama", "-")),
            unit = o.optString("unit", o.optString("unitKerja", o.optString("Unit Kerja", "-"))),
            cabang = o.optString("cabang", o.optString("Cabang", "-")),
            periode = o.optString("periode", o.optString("Periode", fallbackPeriode)),
            hk = if (o.has("hk")) o.optInt("hk", 0) else o.optInt("Hari Kerja", 0),
            hadir = if (o.has("hadir")) o.optInt("hadir", 0) else o.optInt("Hadir", 0),
            kehadiranPct = if (pObj.has("hadir")) pObj.optInt("hadir", 0) else o.optInt("Kehadiran (%)", o.optInt("kehadiranPct", 0)),
            tepatWaktuPct = if (pObj.has("tepat")) pObj.optInt("tepat", 0) else o.optInt("Tepat Waktu (%)", o.optInt("tepatWaktuPct", 0)),
            diLokasiPct = if (pObj.has("lokasi")) pObj.optInt("lokasi", 0) else o.optInt("Di Lokasi (%)", o.optInt("diLokasiPct", 0)),
            absenPulangPct = if (pObj.has("pulang")) pObj.optInt("pulang", 0) else o.optInt("Absen Pulang (%)", o.optInt("absenPulangPct", 0)),
            tugasSelesaiPct = if (pObj.has("tugas")) pObj.optInt("tugas", 0) else o.optInt("Tugas Selesai (%)", o.optInt("tugasSelesaiPct", 0)),
            nilai = if (o.has("nilai")) o.optDouble("nilai", 0.0) else o.optDouble("Nilai", 0.0),
            kategori = o.optString("kategori", o.optString("Kategori", "Sedang")),
            tundaGaji = tundaBool,
            keterangan = o.optString("keterangan", o.optString("Keterangan", "")),
            catatan = o.optString("catatan", o.optString("Catatan", "")),
            disimpan = o.optString("disimpan", "")
        )
    }

    suspend fun fetchKinerja(adminUrl: String, token: String, periode: String): Result<List<KinerjaRecord>> {
        return callAdminAction(
            adminUrl = adminUrl,
            token = token,
            action = "kinerja",
            args = listOf(periode),
            extraParams = mapOf("periode" to periode)
        ).map { json ->
            val arr = json.optJSONArray("hasil")
                ?: json.optJSONArray("rows")
                ?: json.optJSONArray("data")
                ?: json.optJSONArray("items")
                ?: JSONArray()
            val p = json.optString("periode", periode)
            buildList {
                for (i in 0 until arr.length()) {
                    add(parseKinerjaRow(arr.getJSONObject(i), p))
                }
            }
        }
    }

    suspend fun fetchKinerjaSaya(mobileUrl: String, token: String, periode: String): Result<List<KinerjaRecord>> {
        return callAdminAction(
            adminUrl = mobileUrl,
            token = token,
            action = "kinerjaSaya",
            args = listOf(periode),
            extraParams = mapOf("periode" to periode)
        ).map { json ->
            val p = json.optString("periode", periode)
            val row = json.optJSONObject("row")
            val arr = json.optJSONArray("hasil") ?: json.optJSONArray("rows")
            when {
                arr != null -> buildList {
                    for (i in 0 until arr.length()) {
                        add(parseKinerjaRow(arr.getJSONObject(i), p))
                    }
                }
                row != null -> listOf(parseKinerjaRow(row, p))
                else -> emptyList()
            }
        }
    }

    suspend fun fetchAnalisisBulanan(
        adminUrl: String,
        token: String,
        periode: String,
        scope: String = ""
    ): Result<AnalisisBulananData> {
        return callAdminAction(adminUrl, token, "analisisBulanan", listOf(periode, scope)).map { json ->
            val ring = json.optJSONObject("ringkasan") ?: JSONObject()
            val abs = json.optJSONObject("absStat") ?: JSONObject()
            val tgs = json.optJSONObject("tugasStat") ?: JSONObject()

            fun parseUnits(arr: JSONArray?): List<UnitStats> = buildList {
                if (arr == null) return@buildList
                for (i in 0 until arr.length()) {
                    val u = arr.getJSONObject(i)
                    add(
                        UnitStats(
                            nama = u.optString("nama", "-"),
                            jumlah = u.optInt("jumlah", 0),
                            avgNilai = u.optDouble("avgNilai", 0.0),
                            avgHadir = u.optDouble("avgHadir", 0.0),
                            avgTepat = u.optDouble("avgTepat", 0.0),
                            avgLokasi = u.optDouble("avgLokasi", 0.0),
                            avgTugas = u.optDouble("avgTugas", 0.0),
                            baik = u.optInt("baik", 0),
                            sedang = u.optInt("sedang", 0),
                            buruk = u.optInt("buruk", 0),
                            kritis = u.optInt("kritis", 0),
                            tundaGaji = u.optInt("tundaGaji", 0)
                        )
                    )
                }
            }

            val trenArr = json.optJSONArray("trenBulanan") ?: JSONArray()
            val tren = buildList {
                for (i in 0 until trenArr.length()) {
                    val t = trenArr.getJSONObject(i)
                    add(
                        TrenBulan(
                            periode = t.optString("periode"),
                            avgNilai = if (t.isNull("avgNilai")) null else t.optDouble("avgNilai"),
                            avgHadir = if (t.isNull("avgHadir")) null else t.optDouble("avgHadir"),
                            tundaGaji = t.optInt("tundaGaji", 0),
                            totalStaf = t.optInt("totalStaf", 0),
                            isFinal = t.optBoolean("final", false),
                            adaData = t.optBoolean("adaData", false)
                        )
                    )
                }
            }

            val insArr = json.optJSONArray("insights") ?: JSONArray()
            val insights = buildList {
                for (i in 0 until insArr.length()) {
                    add(insArr.optString(i))
                }
            }

            AnalisisBulananData(
                periode = json.optString("periode", periode),
                hariKerja = json.optInt("hariKerja", 0),
                akhir = json.optString("akhir", ""),
                avgNilai = ring.optDouble("avgNilai", 0.0),
                avgHadir = ring.optDouble("avgHadir", 0.0),
                avgTepat = ring.optDouble("avgTepat", 0.0),
                avgLokasi = ring.optDouble("avgLokasi", 0.0),
                avgPulang = ring.optDouble("avgPulang", 0.0),
                avgTugas = ring.optDouble("avgTugas", 0.0),
                deltaNilai = if (json.isNull("deltaNilai")) null else json.optDouble("deltaNilai"),
                deltaHadir = if (json.isNull("deltaHadir")) null else json.optDouble("deltaHadir"),
                baik = ring.optInt("baik", 0),
                sedang = ring.optInt("sedang", 0),
                buruk = ring.optInt("buruk", 0),
                kritis = ring.optInt("kritis", 0),
                tundaGaji = ring.optInt("tundaGaji", 0),
                absStat = AbsStat(
                    total = abs.optInt("total", 0),
                    kantor = abs.optInt("kantor", 0),
                    lapangan = abs.optInt("lapangan", 0),
                    pulang = abs.optInt("pulang", 0),
                    diLokasi = abs.optInt("diLokasi", 0),
                    statusLapangan = abs.optInt("statusLapangan", 0),
                    diLuar = abs.optInt("diLuar", 0),
                    sesi1 = abs.optInt("sesi1", 0),
                    sesi2 = abs.optInt("sesi2", 0),
                    sesi3 = abs.optInt("sesi3", 0)
                ),
                tugasStat = TugasStat(
                    total = tgs.optInt("total", 0),
                    selesai = tgs.optInt("selesai", 0),
                    proses = tgs.optInt("proses", 0),
                    belum = tgs.optInt("belum", 0),
                    terlambat = tgs.optInt("terlambat", 0),
                    persen = tgs.optInt("persen", 0)
                ),
                perUnit = parseUnits(json.optJSONArray("perUnit")),
                perCabang = parseUnits(json.optJSONArray("perCabang")),
                trenBulanan = tren,
                insights = insights
            )
        }
    }

    suspend fun fetchCabangRekap(
        adminUrl: String,
        token: String,
        periode: String
    ): Result<Pair<List<CabangSummary>, List<StafAbsenHarian>>> {
        return callAdminAction(adminUrl, token, "cabang", listOf(periode)).map { json ->
            val cabArr = json.optJSONArray("cabang") ?: JSONArray()
            val cabangs = buildList {
                for (i in 0 until cabArr.length()) {
                    val c = cabArr.getJSONObject(i)
                    add(
                        CabangSummary(
                            nama = c.optString("nama", "-"),
                            total = c.optInt("total", 0),
                            hadir = c.optInt("hadir", 0),
                            belum = c.optInt("belum", 0),
                            diLuar = c.optInt("diLuar", 0),
                            rata = if (c.isNull("rata")) null else c.optDouble("rata"),
                            tunda = c.optInt("tunda", 0),
                            radius = if (c.isNull("radius")) null else c.optInt("radius")
                        )
                    )
                }
            }
            val stafArr = json.optJSONArray("staf") ?: JSONArray()
            val stafHarian = buildList {
                for (i in 0 until stafArr.length()) {
                    val s = stafArr.getJSONObject(i)
                    add(
                        StafAbsenHarian(
                            id = s.optString("id"),
                            nama = s.optString("nama"),
                            unit = s.optString("unit", "-"),
                            cabang = s.optString("cabang", "Pusat"),
                            masuk = s.optString("masuk", "-"),
                            pulang = s.optString("pulang", "-"),
                            status = s.optString("status", "Belum Absen"),
                            hadir = if (s.isNull("hadir")) null else s.optInt("hadir"),
                            hk = if (s.isNull("hk")) null else s.optInt("hk"),
                            pHadir = if (s.isNull("pHadir")) null else s.optInt("pHadir"),
                            nilai = if (s.isNull("nilai")) null else s.optDouble("nilai"),
                            kategori = s.optString("kategori", ""),
                            tundaGaji = s.optBoolean("tundaGaji", false)
                        )
                    )
                }
            }
            cabangs to stafHarian
        }
    }

    suspend fun fetchStafList(adminUrl: String, token: String): Result<List<Staf>> {
        return callAdminAction(adminUrl, token, "listStaf").map { json ->
            val arr = json.optJSONArray("items")
                ?: json.optJSONArray("staf")
                ?: json.optJSONArray("data")
                ?: json.optJSONArray("rows")
                ?: JSONArray()
            buildList {
                for (i in 0 until arr.length()) {
                    val s = arr.getJSONObject(i)
                    add(
                        Staf(
                            id = s.optString("id", s.optString("idPegawai", s.optString("ID Pegawai", ""))),
                            nama = s.optString("nama", s.optString("Nama", "-")),
                            unit = s.optString("unit", s.optString("unitKerja", s.optString("Unit Kerja", "-"))),
                            peran = s.optString("peran", s.optString("Peran", "Staf")),
                            aktif = s.optString("aktif", s.optString("Aktif", "Aktif")),
                            lokasiKerja = s.optString("lokasi", s.optString("lokasiKerja", s.optString("Lokasi Kerja", "")))
                        )
                    )
                }
            }
        }
    }

    suspend fun fetchLokasiList(adminUrl: String, token: String): Result<List<LokasiKantor>> {
        return callAdminAction(adminUrl, token, "listLokasi").map { json ->
            val arr = json.optJSONArray("items")
                ?: json.optJSONArray("lokasi")
                ?: json.optJSONArray("data")
                ?: json.optJSONArray("rows")
                ?: JSONArray()
            buildList {
                for (i in 0 until arr.length()) {
                    val l = arr.getJSONObject(i)
                    add(
                        LokasiKantor(
                            nama = l.optString("nama"),
                            lat = l.optDouble("lat", 0.0),
                            lng = l.optDouble("lng", 0.0),
                            radius = l.optInt("radius", 100),
                            radiusLapangan = if (l.isNull("radiusLapangan")) null else l.optInt("radiusLapangan")
                        )
                    )
                }
            }
        }
    }

    suspend fun fetchTasks(adminUrl: String, token: String): Result<List<TugasItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = adminUrl.trim()
            require(cleanUrl.startsWith("https://")) { "URL Admin belum diatur" }

            fun executeTaskAction(actionName: String): String {
                val payload = JSONObject().apply {
                    put("action", actionName)
                    put("token", token)
                }
                val request = Request.Builder()
                    .url(cleanUrl)
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .build()
                return client.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) error("HTTP ${resp.code}: ${resp.message}")
                    resp.body?.string().orEmpty()
                }
            }

            var body = executeTaskAction("listTasks")
            val lowerCheck = body.lowercase()
            if (lowerCheck.contains("permintaan tidak dikenal") || lowerCheck.contains("aksi tidak dikenal")) {
                body = executeTaskAction("listTugas")
            }

            fun mapTaskObj(o: JSONObject, i: Int): TugasItem = TugasItem(
                id = o.optString("id", o.optString("idTugas", "T${i + 1}")),
                idPegawai = o.optString("staffId", o.optString("idPegawai", "")),
                namaPegawai = o.optString("staffName", o.optString("namaStaf", o.optString("nama", ""))),
                judul = o.optString("title", o.optString("judul", o.optString("judulTugas", ""))),
                deskripsi = o.optString("description", o.optString("deskripsi", "")),
                lokasi = o.optString("location", o.optString("lokasi", "")),
                tenggat = o.optString("deadline", o.optString("dueAt", o.optString("tenggat", ""))),
                status = o.optString("status", "Diberikan"),
                prioritas = o.optString("priority", o.optString("prioritas", "Normal")),
                dibuatOleh = o.optString("leaderName", o.optString("namaPimpinan", "Pimpinan")),
                laporanSelesai = o.optString("executionReport", o.optString("laporanPelaksanaan", o.optString("laporan", ""))),
                sumberLaporanId = if (o.isNull("sourceId")) null else o.optString("sourceId")
            )

            val trimmed = body.trim()
            if (trimmed.startsWith("{")) {
                val json = JSONObject(trimmed)
                if (!json.optBoolean("ok", true) || (json.has("error") && !json.optBoolean("ok", false))) {
                    val errMsg = json.optString("error").ifBlank { json.optString("msg") }
                    error(errMsg.ifBlank { "Gagal memuat daftar tugas" })
                }
                val dataObj = json.optJSONObject("data")
                val rawArr = when {
                    dataObj != null && dataObj.has("tasks") -> dataObj.getJSONArray("tasks")
                    json.has("tasks") -> json.getJSONArray("tasks")
                    json.has("items") -> json.getJSONArray("items")
                    json.opt("data") is JSONArray -> json.getJSONArray("data")
                    else -> JSONArray()
                }
                buildList {
                    for (i in 0 until rawArr.length()) {
                        add(mapTaskObj(rawArr.getJSONObject(i), i))
                    }
                }
            } else if (trimmed.startsWith("[")) {
                val arr = JSONArray(trimmed)
                buildList {
                    for (i in 0 until arr.length()) {
                        add(mapTaskObj(arr.getJSONObject(i), i))
                    }
                }
            } else if (trimmed.startsWith("<")) {
                error("Endpoint mengembalikan halaman HTML, bukan JSON API")
            } else {
                emptyList()
            }
        }
    }

    suspend fun fetchSuratPeringatan(adminUrl: String, token: String): Result<List<SuratPeringatanItem>> {
        return callAdminAction(adminUrl, token, "listSP").map { json ->
            val arr = json.optJSONArray("items")
                ?: json.optJSONArray("sp")
                ?: json.optJSONArray("spList")
                ?: json.optJSONArray("suratPeringatan")
                ?: json.optJSONArray("warnings")
                ?: json.optJSONArray("list")
                ?: json.optJSONArray("data")
                ?: json.optJSONArray("rows")
                ?: JSONArray()
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val tundaRaw = o.opt("tundaGaji") ?: o.opt("Tunda Gaji")
                    val tundaBool = when (tundaRaw) {
                        is Boolean -> tundaRaw
                        is String -> tundaRaw.equals("Ya", ignoreCase = true) || tundaRaw.equals("true", ignoreCase = true)
                        else -> o.optBoolean("tundaGaji", false)
                    }
                    add(
                        SuratPeringatanItem(
                            id = o.optString("id", o.optString("idSp", o.optString("idSP", o.optString("ID SP", "SP-${i + 1}")))),
                            idPegawai = o.optString("idPegawai", o.optString("staffId", o.optString("ID Pegawai", ""))),
                            namaPegawai = o.optString("namaPegawai", o.optString("staffName", o.optString("namaStaf", o.optString("Nama Staf", o.optString("nama", "-"))))),
                            unit = o.optString("unit", o.optString("unitKerja", o.optString("Unit Kerja", "-"))),
                            jenisSP = o.optString("jenisSP", o.optString("Jenis SP", o.optString("jenis", o.optString("level", "SP1")))),
                            alasan = o.optString("alasan", o.optString("Alasan", o.optString("reason", o.optString("keterangan", "-")))),
                            periode = o.optString("periode", o.optString("Periode", "")),
                            tanggalTerbit = o.optString("tanggalTerbit", o.optString("waktuTerbit", o.optString("Waktu Terbit", o.optString("createdAt", o.optString("tanggal", ""))))),
                            tundaGaji = tundaBool,
                            statusMobile = o.optString("statusMobile", o.optString("status", "Terkirim ke spammobile"))
                        )
                    )
                }
            }
        }
    }

    suspend fun verifyTask(
        adminUrl: String,
        token: String,
        taskId: String,
        note: String = "Diverifikasi dan disetujui oleh Pimpinan"
    ): Result<JSONObject> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = adminUrl.trim()
            require(cleanUrl.startsWith("https://")) { "URL Admin belum diatur" }

            val safeTaskId = CyberSecurityGuard.sanitizePlainText(taskId, 60)
            val safeNote = CyberSecurityGuard.sanitizeSheetText(note, 500)
            val payload = JSONObject().apply {
                put("action", "verifyTask")
                put("token", token)
                put("taskId", safeTaskId)
                put("note", safeNote)
            }

            val request = Request.Builder()
                .url(cleanUrl)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("HTTP ${resp.code}: ${resp.message}")
                val trimmed = body.trim()
                if (trimmed.startsWith("{")) {
                    val json = JSONObject(trimmed)
                    if (!json.optBoolean("ok", true) || (json.has("error") && !json.optBoolean("ok", false))) {
                        val errMsg = json.optString("error").ifBlank { json.optString("msg") }
                        error(errMsg.ifBlank { "Verifikasi tugas ditolak server" })
                    }
                    json
                } else {
                    JSONObject().put("status", "ok")
                }
            }
        }
    }

    suspend fun pushTugasToSheet(
        adminUrl: String,
        token: String,
        tugas: TugasItem
    ): Result<JSONObject> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = adminUrl.trim()
            require(cleanUrl.startsWith("https://")) { "URL Admin Apps Script belum diatur" }

            val safeJudul = CyberSecurityGuard.sanitizeSheetText(tugas.judul, 200)
            val safeDesk = CyberSecurityGuard.sanitizeSheetText(tugas.deskripsi, 1000)
            val safeLokasi = CyberSecurityGuard.sanitizeSheetText(tugas.lokasi, 200)
            val safeTenggat = CyberSecurityGuard.sanitizePlainText(tugas.tenggat, 40)
            val safeAuthor = CyberSecurityGuard.sanitizeSheetText(tugas.dibuatOleh, 120)

            // Support format GS Mobile (createTask) & Admin (tambahTugas) simultaneously
            val taskPayload = JSONObject().apply {
                put("staffId", tugas.idPegawai)
                put("title", safeJudul)
                put("description", safeDesk)
                put("dueAt", safeTenggat)
                put("location", safeLokasi)
            }

            val payload = JSONObject().apply {
                put("action", "createTask")
                put("token", token)
                put("task", taskPayload)
                put("id", tugas.id)
                put("idPegawai", tugas.idPegawai)
                put("namaPegawai", CyberSecurityGuard.sanitizeSheetText(tugas.namaPegawai, 120))
                put("judul", safeJudul)
                put("deskripsi", safeDesk)
                put("lokasi", safeLokasi)
                put("tenggat", safeTenggat)
                put("status", tugas.status)
                put("prioritas", tugas.prioritas)
                put("dibuatOleh", safeAuthor)
                put("args", JSONArray().put(taskPayload))
            }

            val request = Request.Builder()
                .url(cleanUrl)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("HTTP ${resp.code}: ${resp.message}")
                val trimmed = body.trim()
                if (trimmed.startsWith("{")) {
                    val json = JSONObject(trimmed)
                    if (!json.optBoolean("ok", true) || (json.has("error") && !json.optBoolean("ok", true))) {
                        // If createTask not found, fallback to Admin Code.gs saveTugas
                        val adminRes = callAdminAction(adminUrl, token, "saveTugas", listOf(mapOf(
                            "id" to "",
                            "idPegawai" to tugas.idPegawai,
                            "namaPegawai" to CyberSecurityGuard.sanitizeSheetText(tugas.namaPegawai, 120),
                            "judul" to safeJudul,
                            "deskripsi" to safeDesk,
                            "lokasi" to safeLokasi,
                            "tenggat" to safeTenggat,
                            "status" to tugas.status,
                            "prioritas" to tugas.prioritas,
                            "dibuatOleh" to safeAuthor
                        )))
                        adminRes.getOrThrow()
                    } else {
                        json
                    }
                } else {
                    JSONObject().put("status", "ok")
                }
            }
        }
    }

    suspend fun pushSuratPeringatanToSheet(
        adminUrl: String,
        token: String,
        sp: SuratPeringatanItem
    ): Result<JSONObject> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = adminUrl.trim()
            require(cleanUrl.startsWith("https://")) { "URL Admin belum diatur" }

            val safeNama = CyberSecurityGuard.sanitizeSheetText(sp.namaPegawai, 120)
            val safeAlasan = CyberSecurityGuard.sanitizeSheetText(sp.alasan, 1000)
            val safeUnit = CyberSecurityGuard.sanitizeSheetText(sp.unit, 120)

            val spMap = mapOf(
                "id" to sp.id,
                "idPegawai" to sp.idPegawai,
                "namaPegawai" to safeNama,
                "jenisSP" to sp.jenisSP,
                "alasan" to safeAlasan,
                "periode" to sp.periode,
                "tundaGaji" to sp.tundaGaji,
                "tanggalTerbit" to sp.tanggalTerbit
            )

            val payload = JSONObject().apply {
                put("action", "kirimSP")
                put("token", token)
                put("id", sp.id)
                put("idPegawai", sp.idPegawai)
                put("staffId", sp.idPegawai)
                put("namaPegawai", safeNama)
                put("unit", safeUnit)
                put("jenisSP", sp.jenisSP)
                put("alasan", safeAlasan)
                put("periode", sp.periode)
                put("tundaGaji", sp.tundaGaji)
                put("tanggalTerbit", sp.tanggalTerbit)
                put("sp", JSONObject(spMap))
                put("args", JSONArray().put(JSONObject(spMap)))
            }

            val request = Request.Builder()
                .url(cleanUrl)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("HTTP ${resp.code}: ${resp.message}")
                val trimmed = body.trim()
                if (trimmed.startsWith("{")) {
                    val json = JSONObject(trimmed)
                    if (!json.optBoolean("ok", true) || (json.has("error") && !json.optBoolean("ok", false))) {
                        val errMsg = json.optString("error").ifBlank { json.optString("msg") }
                        error(errMsg.ifBlank { "Gagal mengirim surat peringatan" })
                    }
                    json
                } else {
                    JSONObject().put("status", "ok")
                }
            }
        }
    }

    suspend fun simpanRekapKinerja(adminUrl: String, token: String, periode: String): Result<JSONObject> {
        return callAdminAction(adminUrl, token, "kinerjaSimpan", listOf(periode))
    }
}
