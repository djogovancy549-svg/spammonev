package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.SaranaItem
import com.example.ui.components.DrawerNavRow
import com.example.ui.components.ProfileAvatar
import com.example.ui.screens.*
import com.example.ui.theme.*
import com.example.viewmodel.SpamMonevViewModel
import kotlinx.coroutines.launch

import android.view.WindowManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: SpamMonevViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val lifecycleOwner = LocalLifecycleOwner.current

            // Ensure window is always clear of FLAG_SECURE for web emulator visibility
            LaunchedEffect(Unit) {
                window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }

            // Auto-lock session when app moves to background
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_STOP -> viewModel.onAppMovedToBackground()
                        Lifecycle.Event.ON_START -> viewModel.onAppReturnedToForeground()
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                }
            }

            SpamMonevTheme(themeMode = uiState.themeMode) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    when {
                        !uiState.isLoggedIn -> LoginScreen(viewModel = viewModel)
                        uiState.isAppLocked -> AppLockScreen(
                            uiState = uiState,
                            onUnlockPin = { viewModel.unlockWithPin(it) },
                            onUnlockBiometricSuccess = { viewModel.unlockWithBiometricSuccess() },
                            onClearError = { viewModel.clearLockError() },
                            onLogout = { viewModel.logout() }
                        )
                        else -> MainScreen(viewModel = viewModel)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(viewModel: SpamMonevViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isDark = LocalIsDarkTheme.current
    var selectedTab by remember { mutableIntStateOf(0) }

    // Pre-filled task state (from Sarana damage report or Staff quick action)
    var prefillJudul by remember { mutableStateOf<String?>(null) }
    var prefillLokasi by remember { mutableStateOf<String?>(null) }
    var prefillDeskripsi by remember { mutableStateOf<String?>(null) }
    var prefillSaranaId by remember { mutableStateOf<String?>(null) }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.syncStatusMessage) {
        val msg = uiState.syncStatusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSyncMessage()
        }
    }

    // Back handling: close drawer if open, else navigate to home tab
    BackHandler(enabled = drawerState.isOpen || selectedTab != 0) {
        if (drawerState.isOpen) {
            scope.launch { drawerState.close() }
        } else {
            selectedTab = 0
        }
    }

    val tugasAktifCount = uiState.tugasList.count { it.status != "Selesai" && it.status != "Terverifikasi" }
    val saranaRusakCount = uiState.saranaList.count { it.adaKerusakan.equals("Ya", ignoreCase = true) }
    val tundaGajiCount = uiState.kinerjaList.count { it.tundaGaji }

    val activeHeaderBanner = uiState.bannerSettings.banners.firstOrNull { it.enabled }?.drawableRes
        ?: R.drawable.img_banner_1_1796459093008

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = true,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MaterialTheme.colorScheme.surface,
                drawerContentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .widthIn(max = 330.dp)
                    .fillMaxHeight()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 24.dp)
                ) {
                    // Drawer Profile Header
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                    ) {
                        Image(
                            painter = painterResource(id = activeHeaderBanner),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Black.copy(alpha = 0.2f),
                                            Color(0xFF090D16).copy(alpha = 0.92f)
                                        )
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(16.dp)
                        ) {
                            ProfileAvatar(
                                photoPath = uiState.profile.photoPath,
                                name = uiState.profile.nama,
                                size = 54.dp
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = uiState.profile.nama,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                            Text(
                                text = "${uiState.profile.jabatan} • ${uiState.profile.instansi}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFCBD5E1)
                            )
                        }
                    }

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )

                    // Navigation Items with distinct vibrant squircle icons
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        DrawerNavRow(
                            title = "Beranda",
                            subtitle = "Dashboard, Banner & Ringkasan",
                            icon = Icons.Default.Dashboard,
                            iconBgColor = SquircleBlue,
                            isSelected = selectedTab == 0,
                            onClick = {
                                selectedTab = 0
                                scope.launch { drawerState.close() }
                            }
                        )

                        DrawerNavRow(
                            title = "Penilaian Kinerja",
                            subtitle = "5 Indikator & Ambang Gaji",
                            icon = Icons.Default.Assessment,
                            iconBgColor = SquircleEmerald,
                            isSelected = selectedTab == 1,
                            badgeText = if (tundaGajiCount > 0) "$tundaGajiCount Tunda" else null,
                            onClick = {
                                selectedTab = 1
                                scope.launch { drawerState.close() }
                            }
                        )

                        DrawerNavRow(
                            title = "Penugasan Staf",
                            subtitle = "Kirim Tugas ke spammobile",
                            icon = Icons.Default.Assignment,
                            iconBgColor = SquircleAmber,
                            isSelected = selectedTab == 2,
                            badgeText = if (tugasAktifCount > 0) "$tugasAktifCount Aktif" else null,
                            onClick = {
                                selectedTab = 2
                                scope.launch { drawerState.close() }
                            }
                        )

                        DrawerNavRow(
                            title = "Monitoring Sarana",
                            subtitle = "Pipa, Pompa & Tekanan Air",
                            icon = Icons.Default.WaterDrop,
                            iconBgColor = SquircleCyan,
                            isSelected = selectedTab == 3,
                            badgeText = if (saranaRusakCount > 0) "$saranaRusakCount Rusak" else null,
                            onClick = {
                                selectedTab = 3
                                scope.launch { drawerState.close() }
                            }
                        )

                        DrawerNavRow(
                            title = "Staf & Cabang",
                            subtitle = "Presensi GPS & Direktori",
                            icon = Icons.Default.People,
                            iconBgColor = SquircleViolet,
                            isSelected = selectedTab == 4,
                            onClick = {
                                selectedTab = 4
                                scope.launch { drawerState.close() }
                            }
                        )

                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
                        )

                        DrawerNavRow(
                            title = "Profil & Pengaturan",
                            subtitle = "Edit Profil, 5 Banner & Tema",
                            icon = Icons.Default.ManageAccounts,
                            iconBgColor = SquircleTeal,
                            isSelected = selectedTab == 5,
                            onClick = {
                                selectedTab = 5
                                scope.launch { drawerState.close() }
                            }
                        )

                        DrawerNavRow(
                            title = if (isDark) "Ubah ke Mode Terang" else "Ubah ke Mode Gelap",
                            subtitle = if (isDark) "Saat ini: Mode Gelap" else "Saat ini: Mode Terang",
                            icon = if (isDark) Icons.Default.LightMode else Icons.Default.DarkMode,
                            iconBgColor = SquirclePink,
                            isSelected = false,
                            onClick = {
                                viewModel.toggleDarkLightTheme(isDark)
                            }
                        )

                        DrawerNavRow(
                            title = "Kunci Layar Sekarang",
                            subtitle = "Skor Keamanan ${uiState.securityAuditReport.scorePercent}% • Terproteksi",
                            icon = Icons.Default.Lock,
                            iconBgColor = SquircleAmber,
                            isSelected = false,
                            onClick = {
                                scope.launch { drawerState.close() }
                                viewModel.lockAppNow()
                            }
                        )

                        DrawerNavRow(
                            title = "Keluar Akun",
                            subtitle = "Keluar dari Dashboard Pimpinan",
                            icon = Icons.Default.Logout,
                            iconBgColor = CrimsonError,
                            isSelected = false,
                            onClick = {
                                scope.launch { drawerState.close() }
                                viewModel.logout()
                            }
                        )
                    }
                }
            }
        }
    ) {
        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = when (selectedTab) {
                                    0 -> "SPAM Monev Pimpinan"
                                    1 -> "Penilaian Kinerja"
                                    2 -> "Penugasan Staf"
                                    3 -> "Monitoring Sarana"
                                    4 -> "Staf & Kantor Cabang"
                                    5 -> "Profil & Pengaturan"
                                    else -> "SPAM Monev"
                                },
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = uiState.profile.instansi,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = { scope.launch { drawerState.open() } },
                            modifier = Modifier.testTag("btn_hamburger_garis_tiga")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Menu,
                                contentDescription = "Menu Garis Tiga (Buka Navigasi)",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { viewModel.refreshData() },
                            enabled = !uiState.isSyncing,
                            modifier = Modifier.testTag("topbar_refresh_btn")
                        ) {
                            if (uiState.isSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Muat Ulang Data",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        IconButton(
                            onClick = { viewModel.toggleDarkLightTheme(isDark) },
                            modifier = Modifier.testTag("topbar_theme_toggle_btn")
                        ) {
                            Icon(
                                imageVector = if (isDark) Icons.Default.LightMode else Icons.Default.DarkMode,
                                contentDescription = if (isDark) "Mode Terang" else "Mode Gelap",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = { selectedTab = 5 },
                            modifier = Modifier.testTag("topbar_profile_btn")
                        ) {
                            ProfileAvatar(
                                photoPath = uiState.profile.photoPath,
                                name = uiState.profile.nama,
                                size = 32.dp
                            )
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    )
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(MaterialTheme.colorScheme.background)
            ) {
                when (selectedTab) {
                    0 -> DashboardScreen(
                        uiState = uiState,
                        onNavigate = { selectedTab = it },
                        onOpenSettings = { selectedTab = 5 },
                        onToggleTheme = { viewModel.toggleDarkLightTheme(isDark) },
                        onRefresh = { viewModel.refreshData() },
                        onRelogin = { viewModel.logout() }
                    )

                    1 -> KinerjaScreen(
                        uiState = uiState,
                        onChangePeriode = { viewModel.changePeriode(it) },
                        onIssueSP = { idPeg, jenisSP, alasan, tundaGaji ->
                            viewModel.issueSuratPeringatan(idPeg, jenisSP, alasan, tundaGaji)
                        },
                        onSimpanRekap = { viewModel.simpanRekapPeriode() },
                        onRefresh = { viewModel.refreshData() },
                        onRelogin = { viewModel.logout() }
                    )

                    2 -> TugasScreen(
                        uiState = uiState,
                        preselectedJudul = prefillJudul,
                        preselectedLokasi = prefillLokasi,
                        preselectedDeskripsi = prefillDeskripsi,
                        preselectedSaranaId = prefillSaranaId,
                        onClearPreselection = {
                            prefillJudul = null
                            prefillLokasi = null
                            prefillDeskripsi = null
                            prefillSaranaId = null
                        },
                        onAddTask = { idPeg, judul, desc, lok, tenggat, prio, saranaId ->
                            viewModel.addTask(idPeg, judul, desc, lok, tenggat, prio, saranaId)
                        },
                        onUpdateStatus = { taskId, status ->
                            viewModel.updateTaskStatus(taskId, status)
                        }
                    )

                    3 -> SaranaScreen(
                        uiState = uiState,
                        onAssignRepairFromSarana = { sarana: SaranaItem ->
                            prefillJudul = "Perbaikan ${sarana.jenisSarana}: ${sarana.titikKerusakan}"
                            prefillLokasi = sarana.titikKerusakan
                            prefillDeskripsi = "Tindak lanjut laporan ${sarana.idLaporan} (${sarana.keparahan}). Penyebab: ${sarana.perkiraanPenyebab}. Catatan: ${sarana.catatan}"
                            prefillSaranaId = sarana.idLaporan
                            selectedTab = 2
                        }
                    )

                    4 -> StafScreen(
                        uiState = uiState,
                        onQuickAssignTask = { _, nama ->
                            prefillJudul = "Penugasan Lapangan - $nama"
                            prefillLokasi = "Area Kerja BLUD SPAM"
                            prefillDeskripsi = ""
                            prefillSaranaId = null
                            selectedTab = 2
                        },
                        onQuickNavigateToKinerja = { selectedTab = 1 }
                    )

                    5 -> ProfileSettingsScreen(
                        uiState = uiState,
                        onSelectThemeMode = { viewModel.updateThemeMode(it) },
                        onSaveProfile = { prof, uri -> viewModel.updateProfile(prof, uri) },
                        onRemoveProfilePhoto = { viewModel.removeProfilePhoto() },
                        onSaveBannerSettings = { viewModel.updateBannerSettings(it) },
                        onResetBanners = { viewModel.resetBannerDefaults() },
                        onSaveKinerjaConfig = { viewModel.updateKinerjaConfig(it) },
                        onSaveSecuritySettings = { viewModel.updateSecuritySettings(it) },
                        onRunSecurityAudit = { viewModel.runSecurityAudit(silent = false) },
                        onLockAppNow = { viewModel.lockAppNow() },
                        onLogout = { viewModel.logout() }
                    )
                }
            }
        }
    }
}
