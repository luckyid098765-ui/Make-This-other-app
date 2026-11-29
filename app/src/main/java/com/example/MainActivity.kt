package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.BuildType
import com.example.model.DiagnosticSeverity
import com.example.model.IdeTab
import com.example.ui.IdeViewModel
import com.example.ui.components.BottomApkActionBar
import com.example.ui.components.IdeTopHeaderBar
import com.example.ui.components.InstallPermissionDialog
import com.example.ui.screens.ApkManagerScreen
import com.example.ui.screens.CodeEditorScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.EmulatorPreviewScreen
import com.example.ui.screens.ProjectExplorerScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TerminalConsoleScreen
import com.example.ui.theme.ForgeIDETheme
import com.example.ui.theme.IdeBackground
import com.example.ui.theme.IdeSurface

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ForgeIDETheme {
                ForgeIdeRoot()
            }
        }
    }
}

@Composable
fun ForgeIdeRoot(viewModel: IdeViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showDiagnosticsDrawer by remember { mutableStateOf(false) }

    val importZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val defaultName = uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.') ?: "ImportedProject"
            viewModel.importZipProject(uri, defaultName)
        }
    }

    val exportZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            viewModel.exportActiveProjectZip(uri)
        }
    }

    val unknownSourcesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.retryPendingInstallIfAllowed()
    }

    LaunchedEffect(uiState.statusBanner) {
        uiState.statusBanner?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    BackHandler(enabled = uiState.currentTab != IdeTab.DASHBOARD) {
        viewModel.selectTab(IdeTab.DASHBOARD)
    }

    val errorCount = remember(uiState.diagnostics) {
        uiState.diagnostics.count { it.severity == DiagnosticSeverity.ERROR }
    }
    val warningCount = remember(uiState.diagnostics) {
        uiState.diagnostics.count { it.severity == DiagnosticSeverity.WARNING }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(IdeBackground)
    ) {
        val isWideScreen = maxWidth >= 700.dp

        Scaffold(
            containerColor = IdeBackground,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                IdeTopHeaderBar(
                    isCodingActive = uiState.isCodingActive,
                    activeProject = uiState.activeProject,
                    errorCount = errorCount,
                    warningCount = warningCount,
                    buildState = uiState.buildState,
                    onRunClick = { viewModel.runPreview() },
                    onBuildClick = { viewModel.startBuild(uiState.selectedBuildType) },
                    onDiagnosticsClick = {
                        showDiagnosticsDrawer = true
                        viewModel.selectTab(IdeTab.EDITOR)
                    },
                    modifier = Modifier.statusBarsPadding()
                )
            },
            bottomBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(IdeSurface)
                        .navigationBarsPadding()
                        .imePadding()
                ) {
                    BottomApkActionBar(
                        isCodingActive = uiState.isCodingActive,
                        latestArtifact = uiState.latestArtifact,
                        buildState = uiState.buildState,
                        isDownloading = uiState.isDownloadingApk,
                        hasActiveProject = uiState.activeProject != null,
                        onBuildClick = { viewModel.startBuild(BuildType.DEBUG) },
                        onDownloadClick = { viewModel.downloadApk(it) },
                        onInstallClick = { viewModel.installApk(it) }
                    )
                    if (!isWideScreen) {
                        NavigationBar(
                            containerColor = IdeSurface,
                            windowInsets = WindowInsets(0, 0, 0, 0)
                        ) {
                            IdeTab.entries.forEach { tab ->
                                val selected = uiState.currentTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(tab) },
                                    icon = {
                                        Icon(
                                            imageVector = tabIcon(tab),
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                                )
                            }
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
                if (isWideScreen) {
                    NavigationRail(
                        containerColor = IdeSurface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        IdeTab.entries.forEach { tab ->
                            NavigationRailItem(
                                selected = uiState.currentTab == tab,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab),
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (uiState.currentTab) {
                        IdeTab.DASHBOARD -> DashboardScreen(
                            projects = uiState.projects,
                            activeProject = uiState.activeProject,
                            artifacts = uiState.artifacts,
                            isCodingActive = uiState.isCodingActive,
                            manualCodeInput = uiState.manualCodeInput,
                            manualFileName = uiState.manualFileName,
                            manualProjectName = uiState.manualProjectName,
                            onManualCodeChange = { viewModel.updateManualCodeInput(it) },
                            onManualFileNameChange = { viewModel.updateManualFileName(it) },
                            onManualProjectNameChange = { viewModel.updateManualProjectName(it) },
                            onStartCoding = { viewModel.startManualCoding() },
                            onDeactivateCoding = { viewModel.deactivateCodingMode() },
                            onOpenProject = { viewModel.openProject(it, switchToEditor = true) },
                            onDeleteProject = { viewModel.deleteProject(it) },
                            onImportZipClick = { importZipLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed", "*/*")) }
                        )

                        IdeTab.EXPLORER -> ProjectExplorerScreen(
                            activeProject = uiState.activeProject,
                            fileTree = uiState.fileTree,
                            activeFilePath = uiState.activeTabPath,
                            onOpenFile = { viewModel.openFile(it, switchToEditor = true) },
                            onCreateNode = { parent, name, isDir -> viewModel.createFileOrFolder(parent, name, isDir) },
                            onRenameNode = { path, newName -> viewModel.renameNode(path, newName) },
                            onDeleteNode = { path -> viewModel.deleteNode(path) },
                            onExportZipClick = {
                                val projName = uiState.activeProject?.name ?: "project"
                                exportZipLauncher.launch("$projName.zip")
                            }
                        )

                        IdeTab.EDITOR -> CodeEditorScreen(
                            isCodingActive = uiState.isCodingActive,
                            openTabs = uiState.openTabs,
                            activeTab = uiState.openTabs.firstOrNull { it.relativePath == uiState.activeTabPath },
                            diagnostics = uiState.diagnostics,
                            settings = settings,
                            showDiagnosticsDrawer = showDiagnosticsDrawer,
                            onGoToManualInput = { viewModel.selectTab(IdeTab.DASHBOARD) },
                            onToggleDiagnosticsDrawer = { showDiagnosticsDrawer = !showDiagnosticsDrawer },
                            onSelectTab = { viewModel.openFile(it, switchToEditor = false) },
                            onCloseTab = { viewModel.closeFileTab(it) },
                            onOpenFile = { viewModel.openFile(it, switchToEditor = true) },
                            onContentChange = { viewModel.updateActiveFileContent(it) },
                            onUndo = { viewModel.undoActiveFile() },
                            onRedo = { viewModel.redoActiveFile() },
                            onFormat = { viewModel.formatActiveFile() },
                            onSave = { viewModel.saveActiveFileNow() }
                        )

                        IdeTab.PREVIEW -> EmulatorPreviewScreen(
                            activeProject = uiState.activeProject,
                            device = uiState.previewDevice,
                            orientation = uiState.previewOrientation,
                            payload = uiState.previewPayload,
                            previewLogs = uiState.previewLogs,
                            isRunning = uiState.isPreviewRunning,
                            onSelectDevice = { viewModel.setPreviewDevice(it) },
                            onToggleOrientation = { viewModel.togglePreviewOrientation() },
                            onRun = { viewModel.runPreview() },
                            onStop = { viewModel.stopPreview() },
                            onConsoleLog = { viewModel.appendPreviewLog(it) },
                            onOpenEditor = { viewModel.selectTab(IdeTab.EDITOR) }
                        )

                        IdeTab.CONSOLE -> TerminalConsoleScreen(
                            activeProject = uiState.activeProject,
                            selectedBuildType = uiState.selectedBuildType,
                            buildState = uiState.buildState,
                            buildLogs = uiState.buildLogs,
                            terminalLogs = uiState.terminalLogs,
                            onSelectBuildType = { viewModel.selectBuildType(it) },
                            onStartBuild = { viewModel.startBuild(it) },
                            onCancelBuild = { viewModel.cancelBuild() },
                            onDownloadApk = { viewModel.downloadApk(it) },
                            onInstallApk = { viewModel.installApk(it) },
                            onRunTerminalCommand = { viewModel.runTerminalCommand(it) }
                        )

                        IdeTab.APKS -> ApkManagerScreen(
                            artifacts = uiState.artifacts,
                            lastDownloadedSummary = uiState.lastDownloadedSummary,
                            onBuildNewDebug = { viewModel.startBuild(BuildType.DEBUG) },
                            onDownloadApk = { viewModel.downloadApk(it) },
                            onInstallApk = { viewModel.installApk(it) },
                            onDeleteArtifact = { viewModel.deleteArtifact(it) }
                        )

                        IdeTab.SETTINGS -> SettingsScreen(
                            settings = settings,
                            onUpdateSettings = { viewModel.updateSettings(it) }
                        )
                    }
                }
            }
        }
    }

    if (uiState.installPermissionRequired) {
        InstallPermissionDialog(
            onGrantClick = {
                viewModel.dismissInstallPermissionDialog()
                unknownSourcesLauncher.launch(viewModel.openInstallPermissionSettings())
            },
            onDismiss = { viewModel.dismissInstallPermissionDialog() }
        )
    }
}

private fun tabIcon(tab: IdeTab): ImageVector = when (tab) {
    IdeTab.DASHBOARD -> Icons.Default.Home
    IdeTab.EXPLORER -> Icons.Default.Folder
    IdeTab.EDITOR -> Icons.Default.Code
    IdeTab.PREVIEW -> Icons.Default.PlayCircle
    IdeTab.CONSOLE -> Icons.Default.Terminal
    IdeTab.APKS -> Icons.Default.Android
    IdeTab.SETTINGS -> Icons.Default.Settings
}
