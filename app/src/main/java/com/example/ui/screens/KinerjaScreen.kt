package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MetricBarRow
import com.example.ui.components.StatusPill
import com.example.ui.components.kategoriColors
import com.example.ui.components.semanticErrorColors
import com.example.ui.components.semanticInfoColors
import com.example.ui.components.semanticWarningColors
import com.example.ui.theme.*
import com.example.viewmodel.SpamMonevUiState

import com.example.ui.components.DiagnosticBannerCard

@Composable
fun KinerjaScreen(
    uiState: SpamMonevUiState,
    onChangePeriode: (String) -> Unit,
    onIssueSP: (idPegawai: String, jenisSP: String, alasan: String, tundaGaji: Boolean) -> Unit,
    onSimpanRekap: () -> Unit,
    onRefresh: () -> Unit = {},
    onRelogin: () -> Unit = {}
) {
    var subTab by remember { mutableIntStateOf(0) } // 0 = Penilaian, 1 = Riwayat SP
    var selectedFilter by remember { mutableStateOf("Semua") }
    var expandedId by remember { mutableStateOf<String?>(null) }
    var spTargetId by remember { mutableStateOf<String?>(null) }
    var spTargetName by remember { mutableStateOf("") }

    val filteredList = uiState.kinerjaList.filter {
        when (selectedFilter) {
            "Baik" -> it.kategori == "Baik"
            "Sedang" -> it.kategori == "Sedang"
            "Buruk / Kritis" -> it.kategori == "Buruk" || it.kategori == "Kritis"
            else -> true
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Header & Sub-tabs
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Kinerja & Surat Peringatan",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "Periode ${uiState.selectedPeriode} • Bobot 35/20/15/10/20",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilledTonalButton(
                        onClick = onSimpanRekap,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("kinerja_simpan_rekap_btn")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Simpan")
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Periode Chips
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("2026-10", "2026-11", "2026-12").forEach { per ->
                        FilterChip(
                            selected = uiState.selectedPeriode == per,
                            onClick = { onChangePeriode(per) },
                            label = { Text(per) },
                            modifier = Modifier.testTag("periode_chip_$per")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                TabRow(selectedTabIndex = subTab, containerColor = MaterialTheme.colorScheme.surface) {
                    Tab(
                        selected = subTab == 0,
                        onClick = { subTab = 0 },
                        text = { Text("Penilaian (${uiState.kinerjaList.size})") },
                        modifier = Modifier.testTag("tab_penilaian_staf")
                    )
                    Tab(
                        selected = subTab == 1,
                        onClick = { subTab = 1 },
                        text = { Text("Riwayat SP (${uiState.suratPeringatanList.size})") },
                        modifier = Modifier.testTag("tab_riwayat_sp")
                    )
                }
            }
        }

        if (subTab == 0) {
            // Filter Kategori
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Semua", "Baik", "Sedang", "Buruk / Kritis").forEach { filter ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text(filter) },
                        modifier = Modifier.testTag("filter_kinerja_$filter")
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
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
                if (filteredList.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.Assessment,
                            title = if (uiState.isSyncing) "Memuat penilaian kinerja..." else "Belum ada data kinerja",
                            subtitle = "Data kinerja staf dari Google Sheet periode ${uiState.selectedPeriode} akan muncul di sini.",
                            isLoading = uiState.isSyncing
                        )
                    }
                }
                items(filteredList, key = { it.idPegawai }) { item ->
                    val (bgCol, fgCol) = kategoriColors(item.kategori)
                    val isExpanded = expandedId == item.idPegawai

                    Card(
                        onClick = { expandedId = if (isExpanded) null else item.idPegawai },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("kinerja_card_${item.idPegawai}")
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.nama, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "${item.idPegawai} • ${item.unit} • ${item.cabang}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusPill(
                                    text = "${item.kategori} (${item.nilai})",
                                    containerColor = bgCol,
                                    contentColor = fgCol
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Hadir: ${item.hadir}/${item.hk} hari (${item.kehadiranPct}%)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (item.tundaGaji) {
                                    val (errBg, errFg) = semanticErrorColors()
                                    StatusPill(
                                        text = "Tunda Gaji",
                                        containerColor = errBg,
                                        contentColor = errFg
                                    )
                                }
                                if (item.suratPeringatan != null) {
                                    val (warnBg, warnFg) = semanticWarningColors()
                                    StatusPill(
                                        text = item.suratPeringatan,
                                        containerColor = warnBg,
                                        contentColor = warnFg
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = item.keterangan,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            AnimatedVisibility(visible = isExpanded) {
                                Column(
                                    modifier = Modifier.padding(top = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    HorizontalDivider()
                                    MetricBarRow("Kehadiran (Bobot 35%)", item.kehadiranPct, OceanCyan)
                                    MetricBarRow("Tepat Waktu (Bobot 20%)", item.tepatWaktuPct, EmeraldSuccess)
                                    MetricBarRow("Di Lokasi Kerja (Bobot 15%)", item.diLokasiPct, NavyDeep)
                                    MetricBarRow("Absen Pulang (Bobot 10%)", item.absenPulangPct, OceanCyan)
                                    MetricBarRow("Tugas Selesai (Bobot 20%)", item.tugasSelesaiPct, EmeraldSuccess)
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = { expandedId = if (isExpanded) null else item.idPegawai }
                                ) {
                                    Text(if (isExpanded) "Tutup Rincian" else "Rincian 5 Indikator")
                                }
                                OutlinedButton(
                                    onClick = {
                                        spTargetId = item.idPegawai
                                        spTargetName = item.nama
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.testTag("btn_beri_sp_${item.idPegawai}")
                                ) {
                                    Icon(
                                        Icons.Default.Gavel,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = CrimsonError
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Kirim SP", color = CrimsonError)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Riwayat Surat Peringatan
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (uiState.suratPeringatanList.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.Gavel,
                            title = if (uiState.isSyncing) "Memuat riwayat Surat Peringatan..." else "Belum ada Surat Peringatan",
                            subtitle = "Riwayat SP yang diterbitkan dari Google Sheet akan tampil di sini.",
                            isLoading = uiState.isSyncing
                        )
                    }
                } else {
                    items(uiState.suratPeringatanList, key = { it.id }) { sp ->
                        val (errBg, errFg) = semanticErrorColors()
                        val (infoBg, infoFg) = semanticInfoColors()
                        val (warnBg, warnFg) = semanticWarningColors()
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(sp.namaPegawai, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = "${sp.id} • ${sp.unit} • ${sp.tanggalTerbit}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    StatusPill(
                                        text = sp.jenisSP,
                                        containerColor = errBg,
                                        contentColor = errFg
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(sp.alasan, style = MaterialTheme.typography.bodyMedium)
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StatusPill(
                                        text = sp.statusMobile,
                                        containerColor = infoBg,
                                        contentColor = infoFg
                                    )
                                    if (sp.tundaGaji) {
                                        StatusPill(
                                            text = "Penundaan Gaji",
                                            containerColor = warnBg,
                                            contentColor = warnFg
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (spTargetId != null) {
        IssueSpDialog(
            namaPegawai = spTargetName,
            onDismiss = { spTargetId = null },
            onConfirm = { jenisSP, alasan, tundaGaji ->
                spTargetId?.let { onIssueSP(it, jenisSP, alasan, tundaGaji) }
                spTargetId = null
            }
        )
    }
}

@Composable
private fun IssueSpDialog(
    namaPegawai: String,
    onDismiss: () -> Unit,
    onConfirm: (jenisSP: String, alasan: String, tundaGaji: Boolean) -> Unit
) {
    var selectedSP by remember { mutableStateOf("SP1") }
    var alasan by remember { mutableStateOf("") }
    var tundaGaji by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Terbitkan Surat Peringatan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Penerima: $namaPegawai",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Surat akan langsung dikirim ke aplikasi spammobile staf & Sheet database.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("SP1", "SP2", "SP3", "Pembinaan Keras").forEach { sp ->
                        FilterChip(
                            selected = selectedSP == sp,
                            onClick = { selectedSP = sp },
                            label = { Text(sp) }
                        )
                    }
                }

                OutlinedTextField(
                    value = alasan,
                    onValueChange = { alasan = it },
                    label = { Text("Alasan & Arahan Pembinaan") },
                    placeholder = { Text("Contoh: Kehadiran di bawah ambang minimal...") },
                    minLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sp_alasan_input")
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Aktifkan Penundaan Gaji", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = tundaGaji,
                        onCheckedChange = { tundaGaji = it },
                        modifier = Modifier.testTag("sp_tunda_gaji_switch")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedSP, alasan, tundaGaji) },
                modifier = Modifier.testTag("sp_confirm_send_btn")
            ) {
                Text("Kirim ke spammobile")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
