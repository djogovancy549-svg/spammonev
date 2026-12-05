package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.viewmodel.SpamMonevUiState

@Composable
fun DashboardScreen(
    uiState: SpamMonevUiState,
    onNavigate: (Int) -> Unit,
    onOpenSettings: () -> Unit,
    onToggleTheme: () -> Unit,
    onRefresh: () -> Unit = {},
    onRelogin: () -> Unit = {}
) {
    var dashboardPillTab by remember { mutableIntStateOf(0) } // 0 = Ringkasan, 1 = Menu Cepat
    val isDark = LocalIsDarkTheme.current
    val cardBg = if (isDark) MidnightCard else MaterialTheme.colorScheme.surface

    val analisis = uiState.analisisBulanan
    val totalStaf = uiState.stafList.size
    val hadirHariIni = uiState.cabangSummaryList.sumOf { it.hadir }
    val tugasAktif = uiState.tugasList.count { it.status != "Selesai" && it.status != "Terverifikasi" }
    val tugasSelesai = uiState.tugasList.count { it.status == "Selesai" || it.status == "Terverifikasi" }
    val saranaKritis = uiState.saranaList.count { it.keparahan == "Kritis" || it.keparahan == "Berat" }

    val (succBg, succFg) = semanticSuccessColors()
    val (warnBg, warnFg) = semanticWarningColors()
    val (errBg, errFg) = semanticErrorColors()
    val (infoBg, infoFg) = semanticInfoColors()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Profile Header Card
        item {
            Card(
                onClick = onOpenSettings,
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = cardBg),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                elevation = CardDefaults.cardElevation(defaultElevation = if (isDark) 3.dp else 1.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_profile_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    ProfileAvatar(
                        photoPath = uiState.profile.photoPath,
                        name = uiState.profile.nama,
                        size = 56.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = uiState.profile.nama,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${uiState.profile.jabatan} • ${uiState.profile.instansi}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (uiState.profile.motto.isNotBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = uiState.profile.motto,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilledTonalIconButton(
                            onClick = onToggleTheme,
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("dashboard_theme_toggle")
                        ) {
                            Icon(
                                imageVector = if (isDark) Icons.Default.LightMode else Icons.Default.DarkMode,
                                contentDescription = if (isDark) "Ubah ke Mode Terang" else "Ubah ke Mode Gelap",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // Sliding Banner Carousel (5 Gambar)
        if (uiState.bannerSettings.showBanner && uiState.bannerSettings.banners.any { it.enabled }) {
            item {
                BannerSliderCarousel(
                    bannerSettings = uiState.bannerSettings,
                    onEditBannerClick = onOpenSettings
                )
            }
        }

        if (!uiState.syncWarningMessage.isNullOrBlank()) {
            item {
                DiagnosticBannerCard(
                    message = uiState.syncWarningMessage,
                    isSessionExpired = uiState.isSessionExpired,
                    onRelogin = onRelogin,
                    onRetry = onRefresh
                )
            }
        }

        // Top Segmented Pill Toggle
        item {
            SegmentedPillToggle(
                selectedTab = dashboardPillTab,
                onTabSelected = { dashboardPillTab = it },
                tabs = listOf(
                    "Ringkasan" to Icons.Default.Assessment,
                    "Menu Cepat" to Icons.Default.GridView
                ),
                modifier = Modifier.testTag("dashboard_pill_toggle")
            )
        }

        if (dashboardPillTab == 1) {
            // TAB 1: Colorful Menu Tiles (4-column App Grid)
            item {
                Text(
                    text = "Aksi & Menu Cepat Pimpinan",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = cardBg),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceAround
                        ) {
                            ColorfulAppTile(
                                title = "Kinerja",
                                icon = Icons.Default.Speed,
                                color = SquircleEmerald,
                                onClick = { onNavigate(1) },
                                modifier = Modifier.weight(1f)
                            )
                            ColorfulAppTile(
                                title = "Beri Tugas",
                                icon = Icons.Default.AddTask,
                                color = SquircleAmber,
                                badgeText = if (tugasAktif > 0) "$tugasAktif" else null,
                                onClick = { onNavigate(2) },
                                modifier = Modifier.weight(1f)
                            )
                            ColorfulAppTile(
                                title = "Surat SP",
                                icon = Icons.Default.Gavel,
                                color = SquircleCoral,
                                badgeText = if (analisis.tundaGaji > 0) "${analisis.tundaGaji}" else null,
                                onClick = { onNavigate(1) },
                                modifier = Modifier.weight(1f)
                            )
                            ColorfulAppTile(
                                title = "Pipa & Air",
                                icon = Icons.Default.WaterDrop,
                                color = SquircleCyan,
                                badgeText = if (saranaKritis > 0) "$saranaKritis" else null,
                                onClick = { onNavigate(3) },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceAround
                        ) {
                            ColorfulAppTile(
                                title = "Presensi",
                                icon = Icons.Default.Schedule,
                                color = SquircleViolet,
                                onClick = { onNavigate(4) },
                                modifier = Modifier.weight(1f)
                            )
                            ColorfulAppTile(
                                title = "Cabang",
                                icon = Icons.Default.Apartment,
                                color = SquircleBlue,
                                onClick = { onNavigate(4) },
                                modifier = Modifier.weight(1f)
                            )
                            ColorfulAppTile(
                                title = "Edit Profil",
                                icon = Icons.Default.Person,
                                color = SquircleTeal,
                                onClick = onOpenSettings,
                                modifier = Modifier.weight(1f)
                            )
                            ColorfulAppTile(
                                title = "Atur Banner",
                                icon = Icons.Default.PhotoLibrary,
                                color = SquirclePink,
                                onClick = onOpenSettings,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Laporan & Tugas Lapangan Terkini",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            if (uiState.saranaList.isEmpty() && uiState.tugasList.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.CloudDone,
                        title = if (uiState.isSyncing) "Memuat data Google Sheet..." else "Belum ada laporan & tugas terbaru",
                        subtitle = "Data laporan sarana dan penugasan dari Google Sheet akan tampil di sini secara otomatis.",
                        isLoading = uiState.isSyncing
                    )
                }
            }

            items(uiState.saranaList.take(2)) { sarana ->
                val iconColor = if (sarana.keparahan == "Kritis" || sarana.keparahan == "Berat") SquircleCoral else SquircleCyan
                SleekListCard(
                    title = sarana.titikKerusakan,
                    subtitle = "${sarana.jenisSarana} • Tekanan ${sarana.tekananBar} Bar • ${sarana.namaPegawai}",
                    icon = Icons.Default.WaterDrop,
                    iconColor = iconColor,
                    tagText = sarana.keparahan,
                    tagBgColor = if (sarana.keparahan == "Kritis") errBg else infoBg,
                    tagFgColor = if (sarana.keparahan == "Kritis") errFg else infoFg,
                    onClick = { onNavigate(3) }
                )
            }

            items(uiState.tugasList.take(2)) { tugas ->
                SleekListCard(
                    title = tugas.judul,
                    subtitle = "${tugas.namaPegawai} • Lokasi: ${tugas.lokasi} • Tenggat: ${tugas.tenggat}",
                    icon = Icons.Default.Assignment,
                    iconColor = SquircleAmber,
                    tagText = tugas.status,
                    tagBgColor = if (tugas.status == "Selesai" || tugas.status == "Terverifikasi") succBg else warnBg,
                    tagFgColor = if (tugas.status == "Selesai" || tugas.status == "Terverifikasi") succFg else warnFg,
                    onClick = { onNavigate(2) }
                )
            }
        } else {
            // TAB 0: Ringkasan Eksekutif & Analytics
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ExecutiveKpiCard(
                            title = "Rata-rata Kinerja",
                            value = "${analisis.avgNilai}",
                            subtitle = analisis.deltaNilai?.let { d ->
                                if (d >= 0) "+$d poin bln ini" else "$d poin bln ini"
                            } ?: "Skor bulanan",
                            icon = Icons.Default.Speed,
                            accentColor = SquircleCyan,
                            cardBg = cardBg,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kpi_kinerja_card"),
                            onClick = { onNavigate(1) }
                        )
                        ExecutiveKpiCard(
                            title = "Kehadiran Hari Ini",
                            value = "$hadirHariIni/$totalStaf",
                            subtitle = "Rata-rata ${analisis.avgHadir}%",
                            icon = Icons.Default.People,
                            accentColor = SquircleEmerald,
                            cardBg = cardBg,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kpi_kehadiran_card"),
                            onClick = { onNavigate(4) }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ExecutiveKpiCard(
                            title = "Penugasan Staf",
                            value = "$tugasAktif Aktif",
                            subtitle = "$tugasSelesai selesai terpantau",
                            icon = Icons.Default.Assignment,
                            accentColor = SquircleAmber,
                            cardBg = cardBg,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kpi_tugas_card"),
                            onClick = { onNavigate(2) }
                        )
                        ExecutiveKpiCard(
                            title = "Pembinaan & Sarana",
                            value = "${analisis.tundaGaji} SP • $saranaKritis Rusak",
                            subtitle = "Tunda gaji & kasus berat",
                            icon = Icons.Default.WarningAmber,
                            accentColor = SquircleCoral,
                            cardBg = cardBg,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kpi_pembinaan_card"),
                            onClick = { onNavigate(3) }
                        )
                    }
                }
            }

            // 6-Month Performance Trend Chart
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = cardBg),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    elevation = CardDefaults.cardElevation(defaultElevation = if (isDark) 2.dp else 1.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Tren Kinerja 6 Bulan Terakhir",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Analisis Data Bulanan (Kinerja.gs)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(
                                text = "${analisis.baik} Baik • ${analisis.tundaGaji} Tunda",
                                containerColor = infoBg,
                                contentColor = infoFg
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        ExecutiveTrendChart(trends = analisis.trenBulanan)
                    }
                }
            }

            // Insights Pimpinan
            if (analisis.insights.isNotEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = cardBg),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = SquircleBlue.copy(alpha = 0.16f),
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Default.Insights,
                                            contentDescription = null,
                                            tint = SquircleBlue,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "Ringkasan Analisis Eksekutif",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            analisis.insights.forEach { line ->
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Text("•", fontWeight = FontWeight.Bold, color = SquircleCyan)
                                    Text(
                                        text = line,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Rekap Kantor Cabang Hari Ini
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Rekap Kantor Cabang Hari Ini",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    TextButton(
                        onClick = { onNavigate(4) },
                        modifier = Modifier.testTag("dashboard_lihat_cabang_btn")
                    ) {
                        Text("Detail Staf")
                    }
                }
            }

            if (uiState.cabangSummaryList.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.Apartment,
                        title = if (uiState.isSyncing) "Memuat data cabang..." else "Belum ada rekap cabang dari Google Sheet",
                        subtitle = "Data kehadiran dan rekap cabang periode ${uiState.selectedPeriode} akan muncul setelah terbaca dari Google Sheet.",
                        isLoading = uiState.isSyncing
                    )
                }
            } else {
                items(uiState.cabangSummaryList) { cab ->
                    val avgVal = cab.rata ?: 0.0
                    val (pillBg, pillFg) = when {
                        avgVal >= 85.0 -> succBg to succFg
                        avgVal >= 70.0 -> warnBg to warnFg
                        else -> errBg to errFg
                    }
                    SleekListCard(
                        title = cab.nama,
                        subtitle = "Hadir ${cab.hadir}/${cab.total} • Belum ${cab.belum} • Luar Radius ${cab.diLuar}",
                        icon = Icons.Default.Apartment,
                        iconColor = if (cab.tunda > 0) SquircleCoral else SquircleBlue,
                        tagText = cab.rata?.let { "${String.format("%.1f", it)}" } ?: "-",
                        tagBgColor = pillBg,
                        tagFgColor = pillFg,
                        onClick = { onNavigate(4) }
                    )
                }
            }

            // Perbandingan Per Unit Kerja
            if (analisis.perUnit.isNotEmpty()) {
                item {
                    Text(
                        text = "Kinerja Per Unit Kerja",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = cardBg),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            analisis.perUnit.forEach { unit ->
                                val color = when {
                                    unit.avgNilai >= 85.0 -> SquircleEmerald
                                    unit.avgNilai >= 70.0 -> SquircleAmber
                                    else -> SquircleCoral
                                }
                                MetricBarRow(
                                    label = "${unit.nama} (${unit.jumlah} staf • Skor ${unit.avgNilai})",
                                    percent = unit.avgNilai.toInt(),
                                    barColor = color
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExecutiveKpiCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    cardBg: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = if (LocalIsDarkTheme.current) 2.dp else 1.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accentColor.copy(alpha = 0.16f),
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accentColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
