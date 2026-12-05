package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.Staf
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.semanticErrorColors
import com.example.ui.components.semanticInfoColors
import com.example.ui.components.semanticSuccessColors
import com.example.ui.components.semanticWarningColors
import com.example.ui.theme.*
import com.example.viewmodel.SpamMonevUiState

@Composable
fun TugasScreen(
    uiState: SpamMonevUiState,
    preselectedJudul: String? = null,
    preselectedLokasi: String? = null,
    preselectedDeskripsi: String? = null,
    preselectedSaranaId: String? = null,
    onClearPreselection: () -> Unit = {},
    onAddTask: (
        idPegawai: String,
        judul: String,
        deskripsi: String,
        lokasi: String,
        tenggat: String,
        prioritas: String,
        sumberLaporanId: String?
    ) -> Unit,
    onUpdateStatus: (taskId: String, newStatus: String) -> Unit
) {
    var statusFilter by remember { mutableStateOf("Semua") }
    var searchQuery by remember { mutableStateOf("") }
    var showAddDialog by remember(preselectedJudul) { mutableStateOf(preselectedJudul != null) }

    val filteredTasks = uiState.tugasList.filter { t ->
        val matchStatus = when (statusFilter) {
            "Semua" -> true
            "Aktif" -> t.status !in listOf("Selesai", "Terverifikasi")
            else -> t.status.equals(statusFilter, ignoreCase = true)
        }
        val matchQuery = searchQuery.isBlank() ||
            t.judul.contains(searchQuery, ignoreCase = true) ||
            t.namaPegawai.contains(searchQuery, ignoreCase = true) ||
            t.lokasi.contains(searchQuery, ignoreCase = true)
        matchStatus && matchQuery
    }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddDialog = true },
                icon = { Icon(Icons.Default.AddTask, contentDescription = null) },
                text = { Text("Beri Tugas") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("tugas_add_fab")
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Penugasan Langsung Pimpinan",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "Tugas otomatis masuk ke aplikasi spammobile staf",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Cari judul tugas, staf, atau lokasi...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tugas_search_input")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("Semua", "Aktif", "Diberikan", "Proses", "Selesai", "Terverifikasi").forEach { st ->
                            FilterChip(
                                selected = statusFilter == st,
                                onClick = { statusFilter = st },
                                label = { Text(st) },
                                modifier = Modifier.testTag("tugas_filter_$st")
                            )
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (filteredTasks.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.Assignment,
                            title = if (uiState.isSyncing) "Memuat penugasan..." else "Belum ada penugasan staf",
                            subtitle = "Tekan tombol Beri Tugas atau tunggu data penugasan dari Google Sheet.",
                            isLoading = uiState.isSyncing
                        )
                    }
                }
                items(filteredTasks, key = { it.id }) { tugas ->
                    val statusColors = when (tugas.status) {
                        "Terverifikasi", "Selesai" -> semanticSuccessColors()
                        "Proses", "Dilaksanakan" -> semanticInfoColors()
                        else -> semanticWarningColors()
                    }
                    val priorityColors = when (tugas.prioritas) {
                        "Mendesak" -> semanticErrorColors()
                        "Tinggi" -> semanticWarningColors()
                        else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
                    }

                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tugas_card_${tugas.id}")
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tugas.judul, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "Kepada: ${tugas.namaPegawai}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    StatusPill(tugas.status, statusColors.first, statusColors.second)
                                    StatusPill(tugas.prioritas, priorityColors.first, priorityColors.second)
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            Text(tugas.deskripsi, style = MaterialTheme.typography.bodyMedium)

                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Place, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(tugas.lokasi, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Event, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text("Tenggat: ${tugas.tenggat}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }

                            if (tugas.sumberLaporanId != null) {
                                val (infoBg, infoFg) = semanticInfoColors()
                                Spacer(modifier = Modifier.height(6.dp))
                                StatusPill(
                                    text = "Terkait Laporan ${tugas.sumberLaporanId}",
                                    containerColor = infoBg,
                                    contentColor = infoFg
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider()
                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Verifikasi:",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(end = 8.dp)
                                )
                                listOf("Proses", "Selesai", "Terverifikasi").forEach { st ->
                                    val isCurrent = tugas.status == st
                                    OutlinedButton(
                                        onClick = { onUpdateStatus(tugas.id, st) },
                                        shape = RoundedCornerShape(8.dp),
                                        colors = if (isCurrent) {
                                            ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                                        } else {
                                            ButtonDefaults.outlinedButtonColors()
                                        },
                                        modifier = Modifier.padding(start = 4.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                                    ) {
                                        Text(st, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddTaskDialog(
            stafList = uiState.stafList,
            initialJudul = preselectedJudul.orEmpty(),
            initialLokasi = preselectedLokasi ?: "Kantor Pusat Mbay",
            initialDeskripsi = preselectedDeskripsi.orEmpty(),
            onDismiss = {
                showAddDialog = false
                onClearPreselection()
            },
            onConfirm = { idPegawai, judul, deskripsi, lokasi, tenggat, prioritas ->
                onAddTask(idPegawai, judul, deskripsi, lokasi, tenggat, prioritas, preselectedSaranaId)
                showAddDialog = false
                onClearPreselection()
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTaskDialog(
    stafList: List<Staf>,
    initialJudul: String = "",
    initialLokasi: String = "Kantor Pusat Mbay",
    initialDeskripsi: String = "",
    onDismiss: () -> Unit,
    onConfirm: (
        idPegawai: String,
        judul: String,
        deskripsi: String,
        lokasi: String,
        tenggat: String,
        prioritas: String
    ) -> Unit
) {
    var selectedStaf by remember { mutableStateOf(stafList.firstOrNull()) }
    var dropdownExpanded by remember { mutableStateOf(false) }
    var judul by remember { mutableStateOf(initialJudul) }
    var deskripsi by remember { mutableStateOf(initialDeskripsi) }
    var lokasi by remember { mutableStateOf(initialLokasi) }
    var tenggat by remember { mutableStateOf("2026-12-10") }
    var prioritas by remember { mutableStateOf("Tinggi") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Kirim Tugas ke spammobile Staf") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ExposedDropdownMenuBox(
                    expanded = dropdownExpanded,
                    onExpandedChange = { dropdownExpanded = !dropdownExpanded }
                ) {
                    OutlinedTextField(
                        value = selectedStaf?.let { "${it.nama} (${it.unit})" } ?: "Pilih Staf",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Staf Penerima Tugas") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = dropdownExpanded) },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth()
                            .testTag("tugas_staf_dropdown")
                    )
                    ExposedDropdownMenu(
                        expanded = dropdownExpanded,
                        onDismissRequest = { dropdownExpanded = false }
                    ) {
                        stafList.forEach { staf ->
                            DropdownMenuItem(
                                text = { Text("${staf.nama} • ${staf.lokasiKerja}") },
                                onClick = {
                                    selectedStaf = staf
                                    dropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                Text("Prioritas:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Normal", "Tinggi", "Mendesak").forEach { p ->
                        FilterChip(
                            selected = prioritas == p,
                            onClick = { prioritas = p },
                            label = { Text(p) }
                        )
                    }
                }

                OutlinedTextField(
                    value = judul,
                    onValueChange = { judul = it },
                    label = { Text("Judul Penugasan") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tugas_judul_input")
                )
                OutlinedTextField(
                    value = deskripsi,
                    onValueChange = { deskripsi = it },
                    label = { Text("Instruksi / Detail Pekerjaan") },
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tugas_deskripsi_input")
                )
                OutlinedTextField(
                    value = lokasi,
                    onValueChange = { lokasi = it },
                    label = { Text("Titik / Lokasi Lapangan") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tugas_lokasi_input")
                )
                OutlinedTextField(
                    value = tenggat,
                    onValueChange = { tenggat = it },
                    label = { Text("Tenggat (YYYY-MM-DD)") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tugas_tenggat_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val stafId = selectedStaf?.id ?: return@Button
                    if (judul.isNotBlank()) {
                        onConfirm(stafId, judul, deskripsi, lokasi, tenggat, prioritas)
                    }
                },
                modifier = Modifier.testTag("tugas_submit_btn")
            ) {
                Text("Kirim Tugas")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
