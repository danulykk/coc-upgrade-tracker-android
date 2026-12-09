package com.danulykk.coctracker

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.danulykk.coctracker.ui.TrackerViewModel
import com.danulykk.coctracker.ui.components.ApprenticeAssignSheet
import com.danulykk.coctracker.ui.components.ImportJsonDialog
import com.danulykk.coctracker.ui.components.StatusPill
import com.danulykk.coctracker.ui.screens.OresScreen
import com.danulykk.coctracker.ui.screens.SettingsSheet
import com.danulykk.coctracker.ui.screens.TimelineScreen
import com.danulykk.coctracker.ui.screens.UpgradesScreen
import com.danulykk.coctracker.ui.screens.VillageScreen
import com.danulykk.coctracker.ui.theme.CoCTrackerTheme
import com.danulykk.coctracker.ui.theme.CocColors

private data class NavTab(
    val label: String,
    val icon: ImageVector
)

class MainActivity : ComponentActivity() {
    private val viewModel: TrackerViewModel by viewModels()

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* handled gracefully by NotificationScheduler */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(CocColors.BgRoot.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(CocColors.BgCard.toArgb())
        )
        requestNotificationPermissionIfNeeded()

        setContent {
            CoCTrackerTheme {
                CoCTrackerRoot(viewModel = viewModel)
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            // Android 10+ allows clipboard reading only once window has focus
            viewModel.checkClipboardForVillageJson()
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CoCTrackerRoot(viewModel: TrackerViewModel) {
    val state by viewModel.state.collectAsState()
    val now by viewModel.nowMs.collectAsState()
    val clipboardJson by viewModel.clipboardJson.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showImportDialog by rememberSaveable { mutableStateOf(false) }
    var showSettingsSheet by rememberSaveable { mutableStateOf(false) }
    var apprenticeSheetHighlightSlot by remember { mutableStateOf<Int?>(null) }
    var showApprenticeSheet by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.toastEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val tabs = remember {
        listOf(
            NavTab("Upgrades", Icons.Rounded.Build),
            NavTab("Timeline", Icons.Rounded.Timeline),
            NavTab("Village", Icons.Rounded.AccountBalance),
            NavTab("Ores", Icons.Rounded.Diamond)
        )
    }

    Scaffold(
        containerColor = CocColors.BgRoot,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = CocColors.BgRoot,
                    titleContentColor = CocColors.TextPrimary
                ),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("CoC Tracker", fontWeight = FontWeight.ExtraBold, fontSize = 19.sp)
                        StatusPill("TH19", CocColors.Amber)
                        if (state.settings.playerTag.isNotBlank()) {
                            Text(
                                state.settings.playerTag,
                                fontSize = 11.sp,
                                color = CocColors.TextMuted
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.launchClashOfClans() }) {
                        Icon(
                            Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = "Launch Clash of Clans",
                            tint = CocColors.Amber,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    IconButton(onClick = { showSettingsSheet = true }) {
                        Icon(
                            Icons.Rounded.Settings,
                            contentDescription = "Settings",
                            tint = CocColors.TextSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showImportDialog = true },
                containerColor = CocColors.Amber,
                contentColor = CocColors.BgRoot
            ) {
                Icon(Icons.Rounded.Download, contentDescription = "Import Village JSON")
            }
        },
        bottomBar = {
            NavigationBar(
                containerColor = CocColors.BgCard,
                tonalElevation = 0.dp
            ) {
                tabs.forEachIndexed { idx, tab ->
                    NavigationBarItem(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = CocColors.AmberBright,
                            selectedTextColor = CocColors.AmberBright,
                            indicatorColor = CocColors.Amber.copy(alpha = 0.16f),
                            unselectedIconColor = CocColors.TextSecondary,
                            unselectedTextColor = CocColors.TextSecondary
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                0 -> UpgradesScreen(
                    state = state,
                    gameData = viewModel.gameData,
                    now = now,
                    clipboardJson = clipboardJson,
                    onImportClipboard = { viewModel.importVillageJson(it) },
                    onDismissClipboard = { viewModel.dismissClipboardBanner() },
                    onOpenImportDialog = { showImportDialog = true },
                    onOpenApprenticeSheet = { highlightId ->
                        apprenticeSheetHighlightSlot = highlightId
                        showApprenticeSheet = true
                    },
                    onClearSlot = { viewModel.clearSlot(it) }
                )

                1 -> TimelineScreen(
                    state = state,
                    gameData = viewModel.gameData,
                    now = now,
                    onStaggerSlot = { slotId ->
                        apprenticeSheetHighlightSlot = slotId
                        showApprenticeSheet = true
                    }
                )

                2 -> VillageScreen(
                    state = state,
                    gameData = viewModel.gameData,
                    now = now,
                    onOpenImportDialog = { showImportDialog = true }
                )

                3 -> OresScreen(
                    state = state,
                    gameData = viewModel.gameData,
                    now = now,
                    onTogglePriorityOnly = { viewModel.togglePriorityOnly() },
                    onTogglePriorityEquip = { viewModel.togglePriorityEquipment(it) },
                    onUpdateOreSettings = { viewModel.updateOreSettings(it) },
                    onOpenImportDialog = { showImportDialog = true }
                )
            }
        }
    }

    if (showImportDialog) {
        ImportJsonDialog(
            onDismiss = { showImportDialog = false },
            onImport = { viewModel.importVillageJson(it) }
        )
    }

    if (showApprenticeSheet) {
        ApprenticeAssignSheet(
            state = state,
            now = now,
            highlightSlotId = apprenticeSheetHighlightSlot,
            onDismiss = { showApprenticeSheet = false },
            onAssign = { slotId, isOnce -> viewModel.toggleApprentice(slotId, isOnce) }
        )
    }

    if (showSettingsSheet) {
        SettingsSheet(
            settings = state.settings,
            onUpdateSettings = { viewModel.updateSettings(it) },
            onSendTestNotification = { viewModel.sendTestNotification() },
            onDismiss = { showSettingsSheet = false }
        )
    }
}
