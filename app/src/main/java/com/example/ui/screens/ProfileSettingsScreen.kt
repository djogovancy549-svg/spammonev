package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.BannerSettings
import com.example.data.KinerjaConfig
import com.example.data.PimpinanProfile
import com.example.data.SecurityCheckStatus
import com.example.data.SecuritySettings
import com.example.data.ThemeMode
import com.example.ui.components.ProfileAvatar
import com.example.ui.components.StatusPill
import com.example.ui.components.semanticErrorColors
import com.example.ui.components.semanticInfoColors
import com.example.ui.components.semanticSuccessColors
import com.example.ui.components.semanticWarningColors
import com.example.ui.theme.*
import com.example.viewmodel.SpamMonevUiState

@Composable
fun ProfileSettingsScreen(
    uiState: SpamMonevUiState,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSaveProfile: (PimpinanProfile, Uri?) -> Unit,
    onRemoveProfilePhoto: () -> Unit,
    onSaveBannerSettings: (BannerSettings) -> Unit,
    onResetBanners: () -> Unit,
    onSaveKinerjaConfig: (KinerjaConfig) -> Unit,
    onSaveSecuritySettings: (SecuritySettings) -> Unit = {},
    onRunSecurityAudit: () -> Unit = {},
    onLockAppNow: () -> Unit = {},
    onLogout: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val cardBg = if (isDark) MidnightCard else MaterialTheme.colorScheme.surface

    // Profile local edit states
    var nama by remember(uiState.profile.nama) { mutableStateOf(uiState.profile.nama) }
    var jabatan by remember(uiState.profile.jabatan) { mutableStateOf(uiState.profile.jabatan) }
    var nip by remember(uiState.profile.nip) { mutableStateOf(uiState.profile.nip) }
    var instansi by remember(uiState.profile.instansi) { mutableStateOf(uiState.profile.instansi) }
    var motto by remember(uiState.profile.motto) { mutableStateOf(uiState.profile.motto) }
    var pendingPhotoUri by remember { mutableStateOf<Uri?>(null) }

    // Banner local edit states
    var showBanner by remember(uiState.bannerSettings.showBanner) { mutableStateOf(uiState.bannerSettings.showBanner) }
    var autoSlide by remember(uiState.bannerSettings.autoSlide) { mutableStateOf(uiState.bannerSettings.autoSlide) }
    var intervalSec by remember(uiState.bannerSettings.slideIntervalSeconds) { mutableIntStateOf(uiState.bannerSettings.slideIntervalSeconds) }
    var bannerList by remember(uiState.bannerSettings.banners) { mutableStateOf(uiState.bannerSettings.banners) }
    var editingBannerId by remember { mutableStateOf<Int?>(null) }

    // Kinerja config
    var jamMasuk by remember(uiState.kinerjaConfig.jamMasuk) { mutableStateOf(uiState.kinerjaConfig.jamMasuk) }
    var toleransi by remember(uiState.kinerjaConfig.toleransi) { mutableStateOf(uiState.kinerjaConfig.toleransi.toString()) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            pendingPhotoUri = uri
            onSaveProfile(
                uiState.profile.copy(
                    nama = nama,
                    jabatan = jabatan,
                    nip = nip,
                    instansi = instansi,
                    motto = motto
                ),
                uri
            )
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Section 1: Theme Mode (Dark / Light)
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = cardBg),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SquircleViolet.copy(alpha = 0.18f),
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isDark) Icons.Default.DarkMode else Icons.Default.LightMode,
                                    contentDescription = null,
                                    tint = SquircleViolet,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = "Tampilan Mode Gelap & Terang",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Sesuaikan kenyamanan mata Anda saat memonitor data",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            Triple(ThemeMode.DARK, "Gelap", Icons.Default.DarkMode),
                            Triple(ThemeMode.LIGHT, "Terang", Icons.Default.LightMode),
                            Triple(ThemeMode.SYSTEM, "Sistem", Icons.Default.BrightnessAuto)
                        ).forEach { (mode, shortLabel, icon) ->
                            val selected = uiState.themeMode == mode
                            Surface(
                                onClick = { onSelectThemeMode(mode) },
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("theme_mode_${mode.name.lowercase()}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = shortLabel,
                                        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Text(
                                        text = shortLabel,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Section 2: Edit Profil Pimpinan
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = cardBg),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SquircleBlue.copy(alpha = 0.18f),
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = null,
                                    tint = SquircleBlue,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = "Profil Pimpinan",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Identitas pimpinan yang tampil pada beranda & disposisi tugas",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Avatar & Photo Picker
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ProfileAvatar(
                            photoPath = uiState.profile.photoPath,
                            name = nama,
                            size = 72.dp
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilledTonalButton(
                                    onClick = {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.testTag("btn_pick_profile_photo")
                                ) {
                                    Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Ganti Foto")
                                }
                                if (uiState.profile.photoPath.isNotBlank()) {
                                    OutlinedButton(
                                        onClick = onRemoveProfilePhoto,
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                                    ) {
                                        Text("Reset")
                                    }
                                }
                            }
                            Text(
                                text = "Pilih foto profil dari galeri perangkat",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    OutlinedTextField(
                        value = nama,
                        onValueChange = { nama = it },
                        label = { Text("Nama Lengkap Pimpinan") },
                        leadingIcon = { Icon(Icons.Default.Badge, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_nama_input")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = jabatan,
                            onValueChange = { jabatan = it },
                            label = { Text("Jabatan") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = nip,
                            onValueChange = { nip = it },
                            label = { Text("NIP / ID") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = instansi,
                        onValueChange = { instansi = it },
                        label = { Text("Instansi / Unit Kerja") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = motto,
                        onValueChange = { motto = it },
                        label = { Text("Motto / Catatan Kepemimpinan") },
                        maxLines = 2,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            onSaveProfile(
                                uiState.profile.copy(
                                    nama = nama,
                                    jabatan = jabatan,
                                    nip = nip,
                                    instansi = instansi,
                                    motto = motto
                                ),
                                pendingPhotoUri
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("btn_save_profile")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Simpan Perubahan Profil")
                    }
                }
            }
        }

        // Section 3: Pengaturan Banner Slide (5 Gambar)
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = cardBg),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = SquircleCyan.copy(alpha = 0.18f),
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Collections,
                                        contentDescription = null,
                                        tint = SquircleCyan,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = "Banner Penghias (5 Slide)",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "Aktifkan, edit judul, dan atur kecepatan slide banner",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        TextButton(onClick = onResetBanners) {
                            Text("Reset")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Tampilkan Banner di Beranda", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = showBanner,
                            onCheckedChange = {
                                showBanner = it
                                onSaveBannerSettings(
                                    BannerSettings(
                                        showBanner = it,
                                        autoSlide = autoSlide,
                                        slideIntervalSeconds = intervalSec,
                                        banners = bannerList
                                    )
                                )
                            },
                            modifier = Modifier.testTag("switch_show_banner")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Geser Otomatis (Auto-Slide)", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = autoSlide,
                            onCheckedChange = {
                                autoSlide = it
                                onSaveBannerSettings(
                                    BannerSettings(
                                        showBanner = showBanner,
                                        autoSlide = it,
                                        slideIntervalSeconds = intervalSec,
                                        banners = bannerList
                                    )
                                )
                            },
                            modifier = Modifier.testTag("switch_auto_slide")
                        )
                    }

                    Text("Kecepatan Pergantian Slide:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(3 to "3 Detik", 5 to "5 Detik", 8 to "8 Detik").forEach { (sec, label) ->
                            FilterChip(
                                selected = intervalSec == sec,
                                onClick = {
                                    intervalSec = sec
                                    onSaveBannerSettings(
                                        BannerSettings(
                                            showBanner = showBanner,
                                            autoSlide = autoSlide,
                                            slideIntervalSeconds = sec,
                                            banners = bannerList
                                        )
                                    )
                                },
                                label = { Text(label) }
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // List of 5 banners
                    bannerList.forEachIndexed { idx, banner ->
                        val isEditing = editingBannerId == banner.id
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Image(
                                        painter = painterResource(id = banner.drawableRes),
                                        contentDescription = banner.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .width(74.dp)
                                            .height(46.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Banner ${idx + 1}: ${banner.title}",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            maxLines = 1
                                        )
                                        Text(
                                            text = banner.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                    IconButton(
                                        onClick = { editingBannerId = if (isEditing) null else banner.id }
                                    ) {
                                        Icon(
                                            imageVector = if (isEditing) Icons.Default.ExpandLess else Icons.Default.Edit,
                                            contentDescription = "Edit Teks Banner ${idx + 1}"
                                        )
                                    }
                                    Switch(
                                        checked = banner.enabled,
                                        onCheckedChange = { checked ->
                                            val updatedList = bannerList.map {
                                                if (it.id == banner.id) it.copy(enabled = checked) else it
                                            }
                                            bannerList = updatedList
                                            onSaveBannerSettings(
                                                BannerSettings(
                                                    showBanner = showBanner,
                                                    autoSlide = autoSlide,
                                                    slideIntervalSeconds = intervalSec,
                                                    banners = updatedList
                                                )
                                            )
                                        }
                                    )
                                }

                                if (isEditing) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    OutlinedTextField(
                                        value = banner.title,
                                        onValueChange = { newTitle ->
                                            bannerList = bannerList.map {
                                                if (it.id == banner.id) it.copy(title = newTitle) else it
                                            }
                                        },
                                        label = { Text("Judul Banner ${idx + 1}") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    OutlinedTextField(
                                        value = banner.subtitle,
                                        onValueChange = { newSub ->
                                            bannerList = bannerList.map {
                                                if (it.id == banner.id) it.copy(subtitle = newSub) else it
                                            }
                                        },
                                        label = { Text("Subjudul Banner ${idx + 1}") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Button(
                                        onClick = {
                                            editingBannerId = null
                                            onSaveBannerSettings(
                                                BannerSettings(
                                                    showBanner = showBanner,
                                                    autoSlide = autoSlide,
                                                    slideIntervalSeconds = intervalSec,
                                                    banners = bannerList
                                                )
                                            )
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.align(Alignment.End)
                                    ) {
                                        Text("Terapkan Banner")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Section 4: Parameter Penilaian Kinerja
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = cardBg),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Parameter Penilaian Kinerja",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = jamMasuk,
                            onValueChange = { jamMasuk = it },
                            label = { Text("Jam Masuk") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = toleransi,
                            onValueChange = { toleransi = it.filter { c -> c.isDigit() } },
                            label = { Text("Toleransi (mnt)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    FilledTonalButton(
                        onClick = {
                            onSaveKinerjaConfig(
                                uiState.kinerjaConfig.copy(
                                    jamMasuk = jamMasuk.ifBlank { "08:00" },
                                    toleransi = toleransi.toIntOrNull() ?: 15
                                )
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Simpan Parameter")
                    }
                }
            }
        }

        // Section 5: Pusat Keamanan Siber & Integritas
        item {
            val sec = uiState.securitySettings
            val audit = uiState.securityAuditReport
            val (succBg, succFg) = semanticSuccessColors()
            val (warnBg, warnFg) = semanticWarningColors()
            val (errBg, errFg) = semanticErrorColors()
            val (infoBg, infoFg) = semanticInfoColors()

            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = cardBg),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("cyber_security_center_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = SquircleEmerald.copy(alpha = 0.18f),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Security,
                                        contentDescription = null,
                                        tint = SquircleEmerald,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = "Pusat Keamanan Siber",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "${audit.summaryLabel} • Pemindaian ${audit.lastScannedAt}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        StatusPill(
                            text = "${audit.scorePercent}%",
                            containerColor = if (audit.scorePercent >= 85) succBg else warnBg,
                            contentColor = if (audit.scorePercent >= 85) succFg else warnFg
                        )
                    }

                    LinearProgressIndicator(
                        progress = { (audit.scorePercent / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(6.dp)),
                        color = if (audit.scorePercent >= 85) SquircleEmerald else SquircleAmber,
                        trackColor = MaterialTheme.colorScheme.outlineVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onRunSecurityAudit,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("btn_scan_security")
                        ) {
                            Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Pindai Integritas")
                        }
                        OutlinedButton(
                            onClick = onLockAppNow,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("btn_lock_app_now")
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Kunci Layar")
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Anti-Screenshot & Rekam Layar", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text("Blokir tangkapan layar di HP fisik (layar mirroring/siaran akan gelap jika aktif)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = sec.screenCaptureBlocked,
                            onCheckedChange = {
                                onSaveSecuritySettings(sec.copy(screenCaptureBlocked = it))
                            },
                            modifier = Modifier.testTag("switch_flag_secure")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Kunci Aplikasi Otomatis", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text("Minta PIN / Biometrik saat kembali dari background", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = sec.appLockEnabled,
                            onCheckedChange = {
                                onSaveSecuritySettings(sec.copy(appLockEnabled = it))
                            },
                            modifier = Modifier.testTag("switch_app_lock")
                        )
                    }

                    if (sec.appLockEnabled) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Buka Kunci Biometrik", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text("Sidik jari / Face Unlock / Kredensial Perangkat", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = sec.biometricEnabled,
                                onCheckedChange = {
                                    onSaveSecuritySettings(sec.copy(biometricEnabled = it))
                                },
                                modifier = Modifier.testTag("switch_biometric_lock")
                            )
                        }

                        Text("Waktu Kunci Otomatis:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0 to "Langsung", 1 to "1 Mnt", 5 to "5 Mnt", 15 to "15 Mnt").forEach { (min, lbl) ->
                                FilterChip(
                                    selected = sec.autoLockMinutes == min,
                                    onClick = { onSaveSecuritySettings(sec.copy(autoLockMinutes = min)) },
                                    label = { Text(lbl) }
                                )
                            }
                        }
                    }

                    if (audit.checks.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text(
                            text = "Status Lapisan Pertahanan (${audit.checks.size} Proteksi)",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        audit.checks.forEach { chk ->
                            val (pillBg, pillFg) = when (chk.status) {
                                SecurityCheckStatus.AMAN -> succBg to succFg
                                SecurityCheckStatus.PERINGATAN -> warnBg to warnFg
                                SecurityCheckStatus.BAHAYA -> errBg to errFg
                            }
                            val statusText = when (chk.status) {
                                SecurityCheckStatus.AMAN -> "AMAN"
                                SecurityCheckStatus.PERINGATAN -> "PERINGATAN"
                                SecurityCheckStatus.BAHAYA -> "BAHAYA"
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(chk.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text(chk.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                StatusPill(text = statusText, containerColor = pillBg, contentColor = pillFg)
                            }
                        }
                    }

                    if (uiState.securityLogs.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text(
                            text = "Log Aktivitas Keamanan Terbaru",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        uiState.securityLogs.take(5).forEach { log ->
                            val (logBg, logFg) = if (log.severity == "WARNING") warnBg to warnFg else infoBg to infoFg
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${log.timestamp} • ${log.event}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                StatusPill(text = log.severity, containerColor = logBg, contentColor = logFg)
                            }
                        }
                    }
                }
            }
        }

        // Logout card
        item {
            OutlinedButton(
                onClick = onLogout,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("settings_logout_btn")
            ) {
                Icon(Icons.Default.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Keluar dari Akun Pimpinan", fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
