package com.example.ui.screens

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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.semanticErrorColors
import com.example.ui.components.semanticInfoColors
import com.example.ui.components.semanticSuccessColors
import com.example.ui.components.semanticWarningColors
import com.example.ui.theme.*
import com.example.viewmodel.SpamMonevUiState

@Composable
fun StafScreen(
    uiState: SpamMonevUiState,
    onQuickAssignTask: (idPegawai: String, nama: String) -> Unit,
    onQuickNavigateToKinerja: () -> Unit
) {
    var subTab by remember { mutableIntStateOf(0) } // 0 = Absensi Hari Ini, 1 = Direktori Staf, 2 = Kantor & Radius

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
            Column(modifier = Modifier.padding(top = 14.dp)) {
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Text(
                        text = "Staf, Absensi & Lokasi Cabang",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "Data terpadu dari modul Cabang.gs • ${uiState.stafList.size} Pegawai & ${uiState.lokasiList.size} Lokasi",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                TabRow(selectedTabIndex = subTab, containerColor = MaterialTheme.colorScheme.surface) {
                    Tab(
                        selected = subTab == 0,
                        onClick = { subTab = 0 },
                        text = { Text("Absensi") },
                        modifier = Modifier.testTag("staf_tab_absensi")
                    )
                    Tab(
                        selected = subTab == 1,
                        onClick = { subTab = 1 },
                        text = { Text("Direktori") },
                        modifier = Modifier.testTag("staf_tab_direktori")
                    )
                    Tab(
                        selected = subTab == 2,
                        onClick = { subTab = 2 },
                        text = { Text("Cabang") },
                        modifier = Modifier.testTag("staf_tab_cabang")
                    )
                }
            }
        }

        when (subTab) {
            0 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (uiState.stafAbsenHarianList.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Default.Schedule,
                                title = if (uiState.isSyncing) "Memuat presensi..." else "Belum ada data presensi hari ini",
                                subtitle = "Data kehadiran staf dari Google Sheet akan ditampilkan di sini.",
                                isLoading = uiState.isSyncing
                            )
                        }
                    }
                    items(uiState.stafAbsenHarianList, key = { it.id }) { row ->
                        val (bgCol, fgCol) = when (row.status) {
                            "Di Lokasi" -> semanticSuccessColors()
                            "Lapangan" -> semanticInfoColors()
                            "Di Luar Area" -> semanticWarningColors()
                            else -> semanticErrorColors()
                        }

                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(row.nama, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = "${row.cabang} • ${row.unit}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    StatusPill(row.status, bgCol, fgCol)
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Masuk: ${row.masuk.ifBlank { "-" }}  •  Pulang: ${row.pulang.ifBlank { "-" }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = "Skor: ${row.nilai ?: "-"} (${row.kategori.ifBlank { "-" }})",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (row.tundaGaji) CrimsonError else MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (uiState.stafList.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Default.People,
                                title = if (uiState.isSyncing) "Memuat direktori staf..." else "Belum ada daftar staf",
                                subtitle = "Daftar pegawai dari tab Staf Google Sheet akan tampil di sini.",
                                isLoading = uiState.isSyncing
                            )
                        }
                    }
                    items(uiState.stafList, key = { it.id }) { staf ->
                        val (aktBg, aktFg) = if (staf.aktif == "Aktif") semanticSuccessColors() else semanticErrorColors()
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
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(staf.nama, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = "ID: ${staf.id} • ${staf.unit} • ${staf.peran}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    StatusPill(
                                        text = staf.aktif,
                                        containerColor = aktBg,
                                        contentColor = aktFg
                                    )
                                }

                                Spacer(modifier = Modifier.height(8.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Penempatan: ${staf.lokasiKerja.ifBlank { "Bebas / Pusat" }}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }

                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(onClick = onQuickNavigateToKinerja) {
                                        Text("Lihat Kinerja & SP")
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    FilledTonalButton(
                                        onClick = { onQuickAssignTask(staf.id, staf.nama) },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.testTag("staf_assign_${staf.id}")
                                    ) {
                                        Icon(Icons.Default.AddTask, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Beri Tugas")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (uiState.lokasiList.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Default.Apartment,
                                title = if (uiState.isSyncing) "Memuat lokasi cabang..." else "Belum ada data lokasi cabang",
                                subtitle = "Titik koordinat dan radius cabang dari Google Sheet akan tampil di sini.",
                                isLoading = uiState.isSyncing
                            )
                        }
                    }
                    items(uiState.lokasiList, key = { it.nama }) { loc ->
                        val (radBg, radFg) = semanticInfoColors()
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
                                    Text(loc.nama, style = MaterialTheme.typography.titleMedium)
                                    StatusPill("Radius ${loc.radius}m", radBg, radFg)
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Koordinat: ${loc.lat}, ${loc.lng}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Radius Lapangan Sesi 1: ${loc.radiusLapangan?.let { "$it meter" } ?: "Tidak dibatasi"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
