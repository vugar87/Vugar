package com.example

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.ContentPasteGo
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.ContentPasteGo
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.cloud.CloudSyncRepository
import com.example.data.cloud.attemptAutoSignIn
import com.example.data.local.KadroDatabase
import com.example.data.local.ThemeMode
import com.example.data.local.ThemePreferences
import com.example.ui.components.CellEditorDialog
import com.example.ui.screens.MatrixScreen
import com.example.ui.screens.PasteScheduleScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SummaryScreen
import com.example.ui.state.AppTab
import com.example.ui.state.CloudSyncViewModel
import com.example.ui.state.KadroViewModel
import com.example.ui.state.UiEvent
import com.example.ui.theme.KadroSayimTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: KadroViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            val darkTheme = when (uiState.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            KadroSayimTheme(darkTheme = darkTheme) {
                KadroSayimApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun KadroSayimApp(viewModel: KadroViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val cloudViewModel: CloudSyncViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                CloudSyncViewModel(
                    dao = KadroDatabase.getInstance(app).kadroDao(),
                    preferences = ThemePreferences(app),
                    cloudRepository = CloudSyncRepository(app)
                )
            }
        }
    )
    val cloudState by cloudViewModel.uiState.collectAsStateWithLifecycle()
    var currentTab by rememberSaveable { mutableStateOf(AppTab.MATRIX) }
    var showExitUnsavedDialog by rememberSaveable { mutableStateOf(false) }
    var isSavingAndExiting by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }

    // Non-blocking silent sign-in check deferred until after initial window sync completes
    // so CredentialManager never stalls MainActivity's first SurfaceSyncGroup transaction.
    LaunchedEffect(Unit) {
        androidx.compose.runtime.withFrameNanos { }
        kotlinx.coroutines.delay(1500L)
        val credentialManager = CredentialManager.create(context)
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            scope = this,
            onAuthSuccess = { },
            onUnauthenticated = { }
        )
    }

    LaunchedEffect(cloudViewModel) {
        cloudViewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // SAF Document launchers — zero storage permissions needed
    val excelCreateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        )
    ) { uri ->
        if (uri != null) {
            viewModel.exportExcelToUri(uri)
        }
    }

    val pdfCreateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            viewModel.exportPdfToUri(uri)
        }
    }

    val summaryExcelCreateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        )
    ) { uri ->
        if (uri != null) {
            viewModel.exportSummaryExcelToUri(uri)
        }
    }

    val summaryPdfCreateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            viewModel.exportSummaryPdfToUri(uri)
        }
    }

    val backupExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportJsonBackupToUri(uri)
        }
    }

    val backupImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importJsonBackupFromUri(uri)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.Snackbar -> {
                    snackbarHostState.showSnackbar(event.message)
                }
                is UiEvent.ShareFile -> {
                    try {
                        val uri = FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            event.file
                        )
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = event.mimeType
                            putExtra(Intent.EXTRA_STREAM, uri)
                            putExtra(Intent.EXTRA_TITLE, event.file.name)
                            clipData = ClipData.newUri(context.contentResolver, event.file.name, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        val chooser = Intent.createChooser(shareIntent, event.chooserTitle).apply {
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(chooser)
                    } catch (e: Exception) {
                        snackbarHostState.showSnackbar(
                            "Dosya paylaşılamadı: ${e.localizedMessage ?: "Uygun uygulama bulunamadı"}"
                        )
                    }
                }
            }
        }
    }

    // Back gesture returns from secondary tabs to Matrix tab, or prompts Save/Discard on exit
    BackHandler(enabled = currentTab != AppTab.MATRIX) {
        currentTab = AppTab.MATRIX
    }
    BackHandler(enabled = currentTab == AppTab.MATRIX && state.hasUnsavedChanges) {
        showExitUnsavedDialog = true
    }

    val navItems = remember {
        listOf(
            Triple(AppTab.MATRIX, Icons.Rounded.GridOn, Icons.Outlined.GridOn),
            Triple(AppTab.PASTE, Icons.Rounded.ContentPasteGo, Icons.Outlined.ContentPasteGo),
            Triple(AppTab.SUMMARY, Icons.Rounded.BarChart, Icons.Outlined.BarChart),
            Triple(AppTab.SETTINGS, Icons.Rounded.Settings, Icons.Outlined.Settings),
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        navItems.forEach { (tab, selectedIcon, unselectedIcon) ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) selectedIcon else unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        Spacer(modifier = Modifier.weight(1f))
                        navItems.forEach { (tab, selectedIcon, unselectedIcon) ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) selectedIcon else unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("rail_${tab.name.lowercase()}")
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Crossfade(
                        targetState = currentTab,
                        animationSpec = tween(durationMillis = 180),
                        label = "tabTransition"
                    ) { tab ->
                        when (tab) {
                            AppTab.MATRIX -> MatrixScreen(
                                state = state,
                                onStepMonth = viewModel::stepMonth,
                                onSelectMonthYear = viewModel::selectMonthYear,
                                onJumpToToday = viewModel::jumpToCurrentMonth,
                                onCellTap = viewModel::onCellTap,
                                onCellLongPress = viewModel::onCellLongPress,
                                onToggleTapMode = viewModel::setCellTapMode,
                                onUndo = viewModel::undo,
                                onRedo = viewModel::redo,
                                onSavePendingEdits = { viewModel.savePendingEdits() },
                                onExportExcel = {
                                    excelCreateLauncher.launch(viewModel.currentExcelFileName())
                                },
                                onExportPdf = {
                                    pdfCreateLauncher.launch(viewModel.currentPdfFileName())
                                },
                                onSharePdf = viewModel::sharePdf,
                                onShareExcel = viewModel::shareExcel
                            )

                            AppTab.PASTE -> PasteScheduleScreen(
                                state = state,
                                onApplySchedule = { days, detectedMonth, clearEmpty ->
                                    viewModel.applyParsedSchedule(days, detectedMonth, clearEmpty)
                                    currentTab = AppTab.MATRIX
                                }
                            )

                            AppTab.SUMMARY -> SummaryScreen(
                                state = state,
                                onSelectScope = viewModel::setSummaryScope,
                                onStepMonth = viewModel::stepMonth,
                                onSelectMonthYear = viewModel::selectMonthYear,
                                onSelectSortMode = viewModel::setSortMode,
                                onExportExcel = {
                                    summaryExcelCreateLauncher.launch(viewModel.currentSummaryExcelFileName())
                                },
                                onShareExcel = viewModel::shareSummaryExcel,
                                onExportPdf = {
                                    summaryPdfCreateLauncher.launch(viewModel.currentSummaryPdfFileName())
                                },
                                onSharePdf = viewModel::shareSummaryPdf
                            )

                            AppTab.SETTINGS -> SettingsScreen(
                                state = state,
                                onSetThemeMode = viewModel::setThemeMode,
                                onSetCellTapMode = viewModel::setCellTapMode,
                                onUpdateMemberName = viewModel::updateMemberName,
                                onReorderMembers = viewModel::reorderRoster,
                                onResetRosterToDefaults = viewModel::resetRosterToDefaults,
                                onExportJsonBackup = {
                                    backupExportLauncher.launch(viewModel.currentBackupFileName())
                                },
                                onImportJsonBackup = {
                                    backupImportLauncher.launch(arrayOf("application/json", "*/*"))
                                },
                                onClearSelectedMonth = viewModel::clearSelectedMonth,
                                onClearAllEntries = viewModel::clearAllEntries,
                                cloudState = cloudState,
                                onCloudSyncNow = cloudViewModel::syncNow,
                                onCloudSetShareEnabled = cloudViewModel::setShareEnabled,
                                onCloudRotateShareLink = cloudViewModel::rotateShareLink,
                                onCloudSaveViewerBaseUrl = cloudViewModel::setViewerBaseUrl,
                                onCloudMessage = cloudViewModel::notifyMessage
                            )
                        }
                    }
                }
            }
        }

        // Cell editor modal dialog (long-press or Düzenle mode)
        state.editingCell?.let { editing ->
            CellEditorDialog(
                cell = editing,
                year = state.selectedYear,
                month = state.selectedMonth,
                onDismiss = viewModel::dismissCellEditor,
                onSave = { newCount ->
                    viewModel.setCellCount(editing.member.id, editing.day, newCount)
                    viewModel.dismissCellEditor()
                }
            )
        }
        if (showExitUnsavedDialog) {
            AlertDialog(
                onDismissRequest = {
                    if (!isSavingAndExiting) {
                        showExitUnsavedDialog = false
                    }
                },
                title = { Text("Kaydedilmemiş Değişiklikler") },
                text = {
                    Text("Tabloda ${state.unsavedChangeCount} kaydedilmemiş değişiklik var. Çıkmadan önce kaydedilsin mi?")
                },
                dismissButton = {
                    TextButton(
                        enabled = !isSavingAndExiting,
                        onClick = {
                            showExitUnsavedDialog = false
                            viewModel.discardPendingEdits()
                            activity?.finish()
                        },
                        modifier = Modifier.testTag("exit_discard_button")
                    ) {
                        Text("Vazgeç")
                    }
                },
                confirmButton = {
                    Button(
                        enabled = !isSavingAndExiting,
                        onClick = {
                            isSavingAndExiting = true
                            viewModel.savePendingEdits {
                                showExitUnsavedDialog = false
                                isSavingAndExiting = false
                                activity?.finish()
                            }
                        },
                        modifier = Modifier.testTag("exit_save_button")
                    ) {
                        Text("Kaydet")
                    }
                }
            )
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
