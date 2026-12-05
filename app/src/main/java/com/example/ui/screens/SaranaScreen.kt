package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.SaranaItem
import com.example.security.CyberSecurityGuard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.keparahanColors
import com.example.ui.theme.*
import com.example.viewmodel.SpamMonevUiState

@Composable
fun SaranaScreen(
    uiState: SpamMonevUiState,
    onAssignRepairFromSarana: (SaranaItem) -> Unit
) {
    val context = LocalContext.current
    var keparahanFilter by remember { mutableStateOf("Semua") }

    val filtered = uiState.saranaList.filter { item ->
        keparahanFilter == "Semua" || item.keparahan.equals(keparahanFilter, ignoreCase = true)
    }

    val avgTekanan = if (uiState.saranaList.isNotEmpty()) {
        uiState.saranaList.map { it.tekananBar }.average()
    } else 0.0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Monitoring Sarana & Infrastruktur",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "Data lapangan real-time dari sheet Sarana • Rata-rata tekanan ${String.format("%.1f", avgTekanan)} Bar",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("Semua", "Kritis", "Berat", "Sedang", "Normal").forEach { f ->
                        FilterChip(
                            selected = keparahanFilter == f,
                            onClick = { keparahanFilter = f },
                            label = { Text(f) },
                            modifier = Modifier.testTag("sarana_filter_$f")
                        )
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.WaterDrop,
                        title = if (uiState.isSyncing) "Memuat laporan sarana..." else "Belum ada laporan sarana",
                        subtitle = "Laporan kondisi pipa, pompa, dan kualitas air dari Google Sheet akan tampil di sini.",
                        isLoading = uiState.isSyncing
                    )
                }
            }
            items(filtered, key = { it.idLaporan }) { item ->
                val (bgCol, fgCol) = keparahanColors(item.keparahan)

                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sarana_card_${item.idLaporan}")
                ) {
                    Column {
                        val trustedFotoUrl = CyberSecurityGuard.safeRemoteImageUrl(item.fotoUrl)
                        if (trustedFotoUrl != null) {
                            AsyncImage(
                                model = trustedFotoUrl,
                                contentDescription = "Foto kondisi ${item.titikKerusakan}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(170.dp)
                                    .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                            )
                        }

                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.titikKerusakan, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "${item.idLaporan} • ${item.jenisSarana} (${item.diameterMaterial})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                StatusPill(
                                    text = item.keparahan,
                                    containerColor = bgCol,
                                    contentColor = fgCol
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // Telemetry Badges
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SaranaMetricChip(
                                    icon = Icons.Default.Speed,
                                    label = "${item.tekananBar} Bar",
                                    modifier = Modifier.weight(1f)
                                )
                                SaranaMetricChip(
                                    icon = Icons.Default.WaterDrop,
                                    label = item.kualitasAir,
                                    modifier = Modifier.weight(1f)
                                )
                                SaranaMetricChip(
                                    icon = Icons.Default.Waves,
                                    label = item.aliranAir,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Text(
                                text = "Pelapor: ${item.namaPegawai} (${item.unitKerja}) • ${item.waktu}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (item.perkiraanPenyebab != "-" && item.perkiraanPenyebab.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Perkiraan Penyebab: ${item.perkiraanPenyebab}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = item.catatan,
                                style = MaterialTheme.typography.bodyMedium
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val safeGeo = CyberSecurityGuard.safeGeoUri(item.latitude, item.longitude, item.titikKerusakan)
                                if (safeGeo != null) {
                                    OutlinedButton(
                                        onClick = {
                                            val intent = Intent(Intent.ACTION_VIEW, safeGeo)
                                            runCatching { context.startActivity(intent) }
                                        },
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Peta GPS")
                                    }
                                } else {
                                    Spacer(modifier = Modifier.width(1.dp))
                                }

                                if (item.adaKerusakan.equals("Ya", ignoreCase = true)) {
                                    Button(
                                        onClick = { onAssignRepairFromSarana(item) },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.testTag("sarana_tugaskan_${item.idLaporan}")
                                    ) {
                                        Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Tugaskan Perbaikan")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SaranaMetricChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1
            )
        }
    }
}
