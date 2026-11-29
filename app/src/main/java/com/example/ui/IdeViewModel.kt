package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.db.ForgeDatabase
import com.example.data.files.ProjectFileRepository
import com.example.data.preferences.IdePreferencesRepository
import com.example.engine.builder.ApkInstallManager
import com.example.engine.builder.CloudBuildClient
import com.example.engine.builder.InstallLaunchResult
import com.example.engine.builder.OnDeviceApkBuilder
import com.example.engine.editor.CodeAnalyzer
import com.example.engine.editor.SyntaxHighlighter
import com.example.engine.runtime.AndroidXmlPreviewParser
import com.example.engine.runtime.MiniPythonInterpreter
import com.example.model.ApkArtifact
import com.example.model.BuildMode
import com.example.model.BuildState
import com.example.model.BuildType
import com.example.model.CodeLanguage
import com.example.model.DiagnosticItem
import com.example.model.DiagnosticSeverity
import com.example.model.IdeSettings
import com.example.model.IdeTab
import com.example.model.OpenFileTab
import com.example.model.PreviewDevice
import com.example.model.PreviewOrientation
import com.example.model.ProjectNode
import com.example.model.ProjectSummary
import com.example.model.TerminalEntry
import com.example.model.TerminalLevel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class PreviewRuntimePayload(
    val htmlContent: String? = null,
    val pythonOutput: List<String> = emptyList(),
    val errorMessage: String? = null,
    val revision: Int = 0
)

data class IdeUiState(
    val currentTab: IdeTab = IdeTab.DASHBOARD,
    val projects: List<ProjectSummary> = emptyList(),
    val activeProject: ProjectSummary? = null,
    val fileTree: List<ProjectNode> = emptyList(),
    val openTabs: List<OpenFileTab> = emptyList(),
    val activeTabPath: String? = null,
    val diagnostics: List<DiagnosticItem> = emptyList(),
    val terminalLogs: List<TerminalEntry> = emptyList(),
    val buildLogs: List<String> = emptyList(),
    val buildState: BuildState = BuildState.Idle,
    val selectedBuildType: BuildType = BuildType.DEBUG,
    val artifacts: List<ApkArtifact> = emptyList(),
    val latestArtifact: ApkArtifact? = null,
    val previewDevice: PreviewDevice = PreviewDevice.PIXEL_PRO,
    val previewOrientation: PreviewOrientation = PreviewOrientation.PORTRAIT,
    val previewPayload: PreviewRuntimePayload = PreviewRuntimePayload(),
    val previewLogs: List<String> = emptyList(),
    val isPreviewRunning: Boolean = false,
    val statusBanner: String? = null,
    val installPermissionRequired: Boolean = false,
    val pendingInstallArtifact: ApkArtifact? = null,
    val lastDownloadedSummary: String? = null,
    val isDownloadingApk: Boolean = false,
    val isCodingActive: Boolean = false,
    val manualCodeInput: String = "",
    val manualFileName: String = "Main.kt",
    val manualProjectName: String = "ManualProject"
)

class IdeViewModel(application: Application) : AndroidViewModel(application) {

    private val db = ForgeDatabase.getInstance(application)
    private val fileRepo = ProjectFileRepository(application, db.projectDao(), db.buildArtifactDao())
    private val prefsRepo = IdePreferencesRepository(application)
    private val onDeviceBuilder = OnDeviceApkBuilder()
    private val cloudBuilder = CloudBuildClient()

    val settings: StateFlow<IdeSettings> = prefsRepo.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = IdeSettings()
    )

    private val _uiState = MutableStateFlow(IdeUiState())
    val uiState: StateFlow<IdeUiState> = _uiState.asStateFlow()

    private var autoSaveJob: Job? = null
    private var buildJob: Job? = null
    private var logCounter = 0L

    init {
        appendTerminal("Manual Coding Mode active. Waiting for Your Code...", TerminalLevel.WARNING)
        viewModelScope.launch {
            launch {
                fileRepo.observeProjects().collect { list ->
                    _uiState.update { state ->
                        val updatedActive = state.activeProject?.let { cur ->
                            list.firstOrNull { it.id == cur.id }
                        }
                        state.copy(projects = list, activeProject = updatedActive ?: state.activeProject)
                    }
                }
            }

            launch {
                fileRepo.observeArtifacts().collect { artifacts ->
                    val activeProjId = _uiState.value.activeProject?.id
                    val latest = artifacts.firstOrNull { it.projectId == activeProjId } ?: artifacts.firstOrNull()
                    _uiState.update { it.copy(artifacts = artifacts, latestArtifact = latest) }
                }
            }
        }
    }

    fun updateManualCodeInput(code: String) {
        _uiState.update { it.copy(manualCodeInput = code) }
    }

    fun updateManualFileName(fileName: String) {
        _uiState.update { it.copy(manualFileName = fileName) }
    }

    fun updateManualProjectName(projectName: String) {
        _uiState.update { it.copy(manualProjectName = projectName) }
    }

    fun startManualCoding() {
        val pasted = _uiState.value.manualCodeInput
        if (pasted.isBlank()) {
            _uiState.update { it.copy(statusBanner = "Waiting for Your Code... Paste code before clicking Start Coding.") }
            return
        }
        val projectName = _uiState.value.manualProjectName.trim().ifBlank { "ManualProject" }
        val fileName = _uiState.value.manualFileName.trim().ifBlank { "Main.kt" }
        val slug = projectName.lowercase().replace(Regex("[^a-z0-9]"), "").ifBlank { "manual" }
        val pkgName = "com.forge.$slug"

        viewModelScope.launch {
            val project = fileRepo.createManualProject(
                name = projectName,
                packageName = pkgName,
                relativeFilePath = fileName,
                pastedCode = pasted
            )
            appendTerminal("Manual Coding started: '$fileName' (${pasted.lines().size} lines)", TerminalLevel.SUCCESS)
            openProjectInternal(
                project = project,
                switchToEditor = true,
                statusBanner = "Coding started with your pasted code in $fileName.",
                clearManualInput = true
            )
        }
    }

    fun deactivateCodingMode() {
        _uiState.update {
            it.copy(
                isCodingActive = false,
                activeProject = null,
                openTabs = emptyList(),
                activeTabPath = null,
                fileTree = emptyList(),
                diagnostics = emptyList(),
                isPreviewRunning = false,
                buildState = BuildState.Idle,
                currentTab = IdeTab.DASHBOARD
            )
        }
        appendTerminal("Returned to Manual Coding wait state: Waiting for Your Code...", TerminalLevel.WARNING)
    }

    fun selectTab(tab: IdeTab) {
        _uiState.update { it.copy(currentTab = tab) }
        if (tab == IdeTab.PREVIEW && _uiState.value.isCodingActive && !_uiState.value.isPreviewRunning) {
            runPreview()
        }
    }

    fun clearStatusBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    fun openProject(project: ProjectSummary, switchToEditor: Boolean = true) {
        viewModelScope.launch {
            openProjectInternal(project = project, switchToEditor = switchToEditor)
        }
    }

    private suspend fun openProjectInternal(
        project: ProjectSummary,
        switchToEditor: Boolean = true,
        statusBanner: String? = null,
        clearManualInput: Boolean = false
    ) {
        prefsRepo.setLastProjectId(project.id)
        val tree = fileRepo.buildFileTree(project.rootPath)
        val allFiles = fileRepo.listAllFiles(project.rootPath)
        val diagnostics = CodeAnalyzer.validateProject(allFiles)

        // Pick best default entry file to open
        val preferredPaths = listOf(
            allFiles.firstOrNull { it.first.endsWith("assets/index.html") }?.first,
            allFiles.firstOrNull { it.first.endsWith("MainActivity.kt") }?.first,
            allFiles.firstOrNull { it.first.endsWith("MainActivity.java") }?.first,
            allFiles.firstOrNull { it.first.endsWith("activity_main.xml") }?.first,
            allFiles.firstOrNull()?.first
        ).filterNotNull()

        val tabs = mutableListOf<OpenFileTab>()
        preferredPaths.firstOrNull()?.let { path ->
            val content = allFiles.first { it.first == path }.second
            tabs.add(
                OpenFileTab(
                    relativePath = path,
                    fileName = path.substringAfterLast('/'),
                    language = CodeLanguage.fromFileName(path),
                    content = content
                )
            )
        }

        _uiState.update { state ->
            val latestForProject = state.artifacts.firstOrNull { it.projectId == project.id } ?: state.artifacts.firstOrNull()
            state.copy(
                isCodingActive = true,
                activeProject = project,
                fileTree = tree,
                openTabs = tabs,
                activeTabPath = tabs.firstOrNull()?.relativePath,
                diagnostics = diagnostics,
                latestArtifact = latestForProject,
                buildState = BuildState.Idle,
                isPreviewRunning = false,
                manualCodeInput = if (clearManualInput) "" else state.manualCodeInput,
                statusBanner = statusBanner ?: state.statusBanner,
                currentTab = if (switchToEditor) IdeTab.EDITOR else state.currentTab
            )
        }
        refreshPreviewPayload()
    }

    fun deleteProject(project: ProjectSummary) {
        viewModelScope.launch {
            fileRepo.deleteProject(project.id, project.rootPath)
            appendTerminal("Deleted project '${project.name}'", TerminalLevel.WARNING)
            if (_uiState.value.activeProject?.id == project.id) {
                deactivateCodingMode()
            }
        }
    }

    fun importZipProject(uri: Uri, name: String) {
        viewModelScope.launch {
            fileRepo.importZipProject(uri, name).fold(
                onSuccess = { project ->
                    appendTerminal("Imported ZIP project '${project.name}' (${project.fileCount} files)", TerminalLevel.SUCCESS)
                    openProject(project, switchToEditor = true)
                    _uiState.update { it.copy(statusBanner = "Imported '${project.name}' successfully.") }
                },
                onFailure = { err ->
                    appendTerminal("ZIP import failed: ${err.message}", TerminalLevel.ERROR)
                    _uiState.update { it.copy(statusBanner = "Import failed: ${err.message}") }
                }
            )
        }
    }

    fun exportActiveProjectZip(outputUri: Uri) {
        val project = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            flushDirtyTabs()
            fileRepo.exportProjectZip(project.rootPath, outputUri).fold(
                onSuccess = { bytes ->
                    appendTerminal("Exported ${project.name}.zip (${formatSize(bytes)})", TerminalLevel.SUCCESS)
                    _uiState.update { it.copy(statusBanner = "Exported project ZIP (${formatSize(bytes)}).") }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(statusBanner = "Export failed: ${err.message}") }
                }
            )
        }
    }

    fun openFile(relativePath: String, switchToEditor: Boolean = true) {
        val project = _uiState.value.activeProject ?: return
        val existing = _uiState.value.openTabs.firstOrNull { it.relativePath == relativePath }
        if (existing != null) {
            _uiState.update {
                it.copy(
                    activeTabPath = existing.relativePath,
                    currentTab = if (switchToEditor) IdeTab.EDITOR else it.currentTab
                )
            }
            return
        }
        viewModelScope.launch {
            val content = fileRepo.readFile(project.rootPath, relativePath)
            val newTab = OpenFileTab(
                relativePath = relativePath,
                fileName = relativePath.substringAfterLast('/'),
                language = CodeLanguage.fromFileName(relativePath),
                content = content
            )
            _uiState.update { state ->
                state.copy(
                    openTabs = state.openTabs + newTab,
                    activeTabPath = newTab.relativePath,
                    currentTab = if (switchToEditor) IdeTab.EDITOR else state.currentTab
                )
            }
        }
    }

    fun closeFileTab(relativePath: String) {
        viewModelScope.launch {
            flushDirtyTabs()
            _uiState.update { state ->
                val remaining = state.openTabs.filterNot { it.relativePath == relativePath }
                val nextActive = if (state.activeTabPath == relativePath) remaining.lastOrNull()?.relativePath else state.activeTabPath
                state.copy(openTabs = remaining, activeTabPath = nextActive)
            }
        }
    }

    fun updateActiveFileContent(newContent: String, pushUndo: Boolean = true) {
        val activePath = _uiState.value.activeTabPath ?: return
        _uiState.update { state ->
            val updatedTabs = state.openTabs.map { tab ->
                if (tab.relativePath == activePath && tab.content != newContent) {
                    val nextUndo = if (pushUndo) (tab.undoStack + tab.content).takeLast(40) else tab.undoStack
                    tab.copy(
                        content = newContent,
                        isDirty = true,
                        undoStack = nextUndo,
                        redoStack = if (pushUndo) emptyList() else tab.redoStack
                    )
                } else tab
            }
            state.copy(openTabs = updatedTabs)
        }
        scheduleAutoSaveAndAnalyze(activePath, newContent)
    }

    fun undoActiveFile() {
        val activePath = _uiState.value.activeTabPath ?: return
        val tab = _uiState.value.openTabs.firstOrNull { it.relativePath == activePath } ?: return
        val previous = tab.undoStack.lastOrNull() ?: return
        _uiState.update { state ->
            val updated = state.openTabs.map {
                if (it.relativePath == activePath) {
                    it.copy(
                        content = previous,
                        isDirty = true,
                        undoStack = it.undoStack.dropLast(1),
                        redoStack = (it.redoStack + it.content).takeLast(40)
                    )
                } else it
            }
            state.copy(openTabs = updated)
        }
        scheduleAutoSaveAndAnalyze(activePath, previous)
    }

    fun redoActiveFile() {
        val activePath = _uiState.value.activeTabPath ?: return
        val tab = _uiState.value.openTabs.firstOrNull { it.relativePath == activePath } ?: return
        val next = tab.redoStack.lastOrNull() ?: return
        _uiState.update { state ->
            val updated = state.openTabs.map {
                if (it.relativePath == activePath) {
                    it.copy(
                        content = next,
                        isDirty = true,
                        undoStack = (it.undoStack + it.content).takeLast(40),
                        redoStack = it.redoStack.dropLast(1)
                    )
                } else it
            }
            state.copy(openTabs = updated)
        }
        scheduleAutoSaveAndAnalyze(activePath, next)
    }

    fun formatActiveFile() {
        val tab = activeOpenTab() ?: return
        val formatted = SyntaxHighlighter.formatCode(tab.content, tab.language, settings.value.tabWidth)
        updateActiveFileContent(formatted)
        _uiState.update { it.copy(statusBanner = "Formatted ${tab.fileName}.") }
    }

    fun saveActiveFileNow() {
        val project = _uiState.value.activeProject ?: return
        val tab = activeOpenTab() ?: return
        viewModelScope.launch {
            fileRepo.writeFile(project.id, project.rootPath, tab.relativePath, tab.content)
            _uiState.update { state ->
                state.copy(
                    openTabs = state.openTabs.map {
                        if (it.relativePath == tab.relativePath) it.copy(isDirty = false) else it
                    },
                    statusBanner = "Saved ${tab.fileName}."
                )
            }
            revalidateProject()
        }
    }

    private fun scheduleAutoSaveAndAnalyze(path: String, content: String) {
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(550)
            val project = _uiState.value.activeProject ?: return@launch
            if (settings.value.autoSaveEnabled) {
                fileRepo.writeFile(project.id, project.rootPath, path, content)
                _uiState.update { state ->
                    state.copy(
                        openTabs = state.openTabs.map {
                            if (it.relativePath == path) it.copy(isDirty = false) else it
                        }
                    )
                }
            }
            revalidateProject()
            if (_uiState.value.isPreviewRunning) refreshPreviewPayload()
        }
    }

    private suspend fun flushDirtyTabs() {
        val project = _uiState.value.activeProject ?: return
        val dirty = _uiState.value.openTabs.filter { it.isDirty }
        dirty.forEach { tab ->
            fileRepo.writeFile(project.id, project.rootPath, tab.relativePath, tab.content)
        }
        if (dirty.isNotEmpty()) {
            _uiState.update { state ->
                state.copy(openTabs = state.openTabs.map { it.copy(isDirty = false) })
            }
        }
    }

    private suspend fun revalidateProject() {
        val project = _uiState.value.activeProject ?: return
        val files = fileRepo.listAllFiles(project.rootPath).toMutableList()
        // Overlay unsaved open tabs so diagnostics reflect live edits immediately
        val openMap = _uiState.value.openTabs.associateBy { it.relativePath }
        val merged = files.map { (path, diskContent) ->
            path to (openMap[path]?.content ?: diskContent)
        }
        val diagnostics = CodeAnalyzer.validateProject(merged)
        _uiState.update { it.copy(diagnostics = diagnostics) }
    }

    fun createFileOrFolder(parentRelPath: String, name: String, isDirectory: Boolean) {
        if (!_uiState.value.isCodingActive) return
        val project = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            fileRepo.createNode(project.id, project.rootPath, parentRelPath, name, isDirectory, "").fold(
                onSuccess = { createdPath ->
                    val tree = fileRepo.buildFileTree(project.rootPath)
                    _uiState.update { it.copy(fileTree = tree) }
                    appendTerminal("Created ${if (isDirectory) "folder" else "file"}: $createdPath", TerminalLevel.SUCCESS)
                    if (!isDirectory) openFile(createdPath, switchToEditor = true)
                },
                onFailure = { err ->
                    _uiState.update { it.copy(statusBanner = err.message) }
                }
            )
        }
    }

    fun renameNode(relPath: String, newName: String) {
        val project = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            fileRepo.renameNode(project.id, project.rootPath, relPath, newName).fold(
                onSuccess = { newPath ->
                    val tree = fileRepo.buildFileTree(project.rootPath)
                    _uiState.update { state ->
                        val updatedTabs = state.openTabs.map { tab ->
                            if (tab.relativePath == relPath) {
                                tab.copy(
                                    relativePath = newPath,
                                    fileName = newPath.substringAfterLast('/'),
                                    language = CodeLanguage.fromFileName(newPath)
                                )
                            } else tab
                        }
                        val nextActive = if (state.activeTabPath == relPath) newPath else state.activeTabPath
                        state.copy(fileTree = tree, openTabs = updatedTabs, activeTabPath = nextActive)
                    }
                    revalidateProject()
                },
                onFailure = { err -> _uiState.update { it.copy(statusBanner = err.message) } }
            )
        }
    }

    fun deleteNode(relPath: String) {
        val project = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            fileRepo.deleteNode(project.id, project.rootPath, relPath).fold(
                onSuccess = {
                    val tree = fileRepo.buildFileTree(project.rootPath)
                    _uiState.update { state ->
                        val remaining = state.openTabs.filterNot { it.relativePath == relPath || it.relativePath.startsWith("$relPath/") }
                        val nextActive = if (state.activeTabPath == relPath) remaining.lastOrNull()?.relativePath else state.activeTabPath
                        state.copy(fileTree = tree, openTabs = remaining, activeTabPath = nextActive)
                    }
                    revalidateProject()
                },
                onFailure = { err -> _uiState.update { it.copy(statusBanner = err.message) } }
            )
        }
    }

    fun setPreviewDevice(device: PreviewDevice) {
        _uiState.update { it.copy(previewDevice = device) }
    }

    fun togglePreviewOrientation() {
        _uiState.update {
            val next = if (it.previewOrientation == PreviewOrientation.PORTRAIT) PreviewOrientation.LANDSCAPE else PreviewOrientation.PORTRAIT
            it.copy(previewOrientation = next)
        }
    }

    fun runPreview() {
        if (!_uiState.value.isCodingActive) {
            _uiState.update { it.copy(statusBanner = "Waiting for Your Code... Paste code and click Start Coding first.") }
            return
        }
        viewModelScope.launch {
            flushDirtyTabs()
            revalidateProject()
            refreshPreviewPayload()
            _uiState.update { it.copy(isPreviewRunning = true, currentTab = IdeTab.PREVIEW) }
        }
    }

    fun stopPreview() {
        _uiState.update { it.copy(isPreviewRunning = false) }
    }

    fun appendPreviewLog(msg: String) {
        _uiState.update { state ->
            state.copy(previewLogs = (state.previewLogs + msg).takeLast(60))
        }
    }

    private suspend fun refreshPreviewPayload() {
        val project = _uiState.value.activeProject ?: return
        val files = fileRepo.listAllFiles(project.rootPath)
        val openMap = _uiState.value.openTabs.associateBy { it.relativePath }
        val merged = files.map { (p, disk) -> p to (openMap[p]?.content ?: disk) }

        val activeTab = activeOpenTab()
        if (activeTab?.language == CodeLanguage.PYTHON) {
            val pyRes = MiniPythonInterpreter.execute(activeTab.content)
            _uiState.update {
                it.copy(
                    previewPayload = PreviewRuntimePayload(
                        pythonOutput = pyRes.outputLines,
                        errorMessage = pyRes.error,
                        revision = it.previewPayload.revision + 1
                    )
                )
            }
            return
        }

        val errors = CodeAnalyzer.validateProject(merged).filter { it.severity == DiagnosticSeverity.ERROR }
        if (errors.isNotEmpty()) {
            val errSummary = errors.joinToString("\n") { "${it.filePath}:${it.line} -> ${it.message}" }
            _uiState.update {
                it.copy(
                    previewPayload = PreviewRuntimePayload(
                        errorMessage = errSummary,
                        revision = it.previewPayload.revision + 1
                    )
                )
            }
            return
        }

        val indexHtml = (if (activeTab?.language == CodeLanguage.HTML) activeTab.content else null)
            ?: merged.firstOrNull { it.first.endsWith("assets/index.html") || it.first.endsWith(".html", ignoreCase = true) }?.second
        if (indexHtml != null) {
            _uiState.update {
                it.copy(
                    previewPayload = PreviewRuntimePayload(
                        htmlContent = indexHtml,
                        revision = it.previewPayload.revision + 1
                    )
                )
            }
            return
        }

        val layoutXml = (if (activeTab?.language == CodeLanguage.XML) activeTab.content else null)
            ?: merged.firstOrNull { it.first.endsWith("activity_main.xml") || (it.first.endsWith(".xml") && !it.first.endsWith("AndroidManifest.xml")) }?.second
        if (layoutXml != null) {
            val stringsXml = merged.firstOrNull { it.first.endsWith("strings.xml") }?.second
            val colorsXml = merged.firstOrNull { it.first.endsWith("colors.xml") }?.second
            val (strings, colors) = AndroidXmlPreviewParser.parseResources(stringsXml, colorsXml)
            val parsed = AndroidXmlPreviewParser.parseLayout(layoutXml, strings, colors)
            parsed.fold(
                onSuccess = { node ->
                    val html = AndroidXmlPreviewParser.renderNodeToHtml(node, project.name)
                    _uiState.update {
                        it.copy(
                            previewPayload = PreviewRuntimePayload(
                                htmlContent = html,
                                revision = it.previewPayload.revision + 1
                            )
                        )
                    }
                },
                onFailure = { e ->
                    _uiState.update {
                        it.copy(
                            previewPayload = PreviewRuntimePayload(
                                errorMessage = "XML Layout Error: ${e.message}",
                                revision = it.previewPayload.revision + 1
                            )
                        )
                    }
                }
            )
            return
        }

        // Fallback for non-HTML/XML user-pasted code (e.g. Kotlin/Java/JS): display user's exact code summary safely
        val activeFileText = activeTab?.content ?: merged.firstOrNull()?.second.orEmpty()
        val escaped = activeFileText.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        val codeSummaryHtml = "<html><body style='background:#0d1117;color:#f0f6fc;font-family:monospace;padding:16px'>" +
            "<div style='color:#38bdf8;font-weight:bold;margin-bottom:8px'>${project.name} • ${activeTab?.fileName ?: "Source"}</div>" +
            "<pre style='white-space:pre-wrap;font-size:12px;color:#e6edf3'>$escaped</pre></body></html>"
        _uiState.update {
            it.copy(
                previewPayload = PreviewRuntimePayload(
                    htmlContent = codeSummaryHtml,
                    revision = it.previewPayload.revision + 1
                )
            )
        }
    }

    fun selectBuildType(buildType: BuildType) {
        _uiState.update { it.copy(selectedBuildType = buildType) }
    }

    fun startBuild(buildType: BuildType = _uiState.value.selectedBuildType) {
        if (!_uiState.value.isCodingActive) {
            _uiState.update { it.copy(statusBanner = "Waiting for Your Code... Paste code and click Start Coding first.") }
            return
        }
        val project = _uiState.value.activeProject ?: return
        buildJob?.cancel()
        buildJob = viewModelScope.launch {
            flushDirtyTabs()
            val startMs = System.currentTimeMillis()
            _uiState.update {
                it.copy(
                    selectedBuildType = buildType,
                    buildLogs = listOf("Starting ${buildType.label} APK build for '${project.name}'..."),
                    buildState = BuildState.Building(buildType, 2, "Initializing build pipeline..."),
                    currentTab = IdeTab.CONSOLE
                )
            }
            appendTerminal("build ${buildType.name.lowercase()}", TerminalLevel.COMMAND)

            val curSettings = settings.value
            val timeoutMs = curSettings.buildTimeoutSeconds.coerceIn(15, 300) * 1000L

            try {
                val files = fileRepo.listAllFiles(project.rootPath)
                val result = withTimeout(timeoutMs) {
                    if (curSettings.buildMode == BuildMode.CLOUD_GRADLE) {
                        cloudBuilder.buildViaCloud(
                            serverUrl = curSettings.cloudBuildUrl,
                            authToken = curSettings.cloudBuildToken,
                            timeoutSeconds = curSettings.buildTimeoutSeconds,
                            project = project,
                            buildsRoot = fileRepo.buildsRoot,
                            buildType = buildType
                        ) { pct, step, logLine ->
                            _uiState.update { st ->
                                st.copy(
                                    buildState = BuildState.Building(buildType, pct, step),
                                    buildLogs = st.buildLogs + logLine
                                )
                            }
                        }
                    } else {
                        onDeviceBuilder.buildApk(
                            project = project,
                            files = files,
                            buildsRoot = fileRepo.buildsRoot,
                            buildType = buildType
                        ) { pct, step, logLine ->
                            _uiState.update { st ->
                                st.copy(
                                    buildState = BuildState.Building(buildType, pct, step),
                                    buildLogs = st.buildLogs + logLine
                                )
                            }
                        }
                    }
                }

                result.fold(
                    onSuccess = { artifact ->
                        fileRepo.saveArtifact(artifact)
                        val elapsed = System.currentTimeMillis() - startMs
                        _uiState.update { st ->
                            st.copy(
                                buildState = BuildState.Success(artifact, elapsed),
                                latestArtifact = artifact,
                                buildLogs = st.buildLogs + "BUILD SUCCESSFUL! Your APK is ready: ${artifact.fileName} (${formatSize(artifact.sizeBytes)})"
                            )
                        }
                        appendTerminal("BUILD SUCCESSFUL! Your APK is ready: ${artifact.fileName}", TerminalLevel.SUCCESS)
                    },
                    onFailure = { err ->
                        val hint = buildTroubleshootingHint(err.message.orEmpty(), curSettings.buildMode)
                        _uiState.update { st ->
                            st.copy(
                                buildState = BuildState.Failed(
                                    errorTitle = "Build Failed",
                                    errorDetails = err.message ?: "Unknown compilation error.",
                                    troubleshootingHint = hint
                                ),
                                buildLogs = st.buildLogs + "BUILD FAILED: ${err.message}"
                            )
                        }
                        appendTerminal("Build failed: ${err.message}", TerminalLevel.ERROR)
                    }
                )
            } catch (_: TimeoutCancellationException) {
                _uiState.update { st ->
                    st.copy(
                        buildState = BuildState.Failed(
                            errorTitle = "Build Timed Out",
                            errorDetails = "Build exceeded ${curSettings.buildTimeoutSeconds}s timeout.",
                            troubleshootingHint = "Increase build timeout in Settings or check network connectivity if using Remote Cloud Gradle."
                        ),
                        buildLogs = st.buildLogs + "ERROR: Build timed out after ${curSettings.buildTimeoutSeconds}s."
                    )
                }
            } catch (_: CancellationException) {
                _uiState.update { st ->
                    st.copy(
                        buildState = BuildState.Cancelled,
                        buildLogs = st.buildLogs + "Build cancelled by user."
                    )
                }
                appendTerminal("Build cancelled.", TerminalLevel.WARNING)
            }
        }
    }

    fun cancelBuild() {
        buildJob?.cancel()
    }

    fun downloadApk(artifact: ApkArtifact) {
        viewModelScope.launch {
            _uiState.update { it.copy(isDownloadingApk = true) }
            ApkInstallManager.saveApkToDownloads(getApplication(), artifact).fold(
                onSuccess = { dl ->
                    fileRepo.markArtifactDownloaded(artifact.id, dl.uriString, dl.displayPath)
                    val summary = "${dl.fileName} (${formatSize(dl.sizeBytes)}) saved to ${dl.displayPath}"
                    _uiState.update {
                        it.copy(
                            isDownloadingApk = false,
                            lastDownloadedSummary = summary,
                            statusBanner = "Downloaded: $summary"
                        )
                    }
                    appendTerminal("APK saved: $summary", TerminalLevel.SUCCESS)
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isDownloadingApk = false,
                            statusBanner = "Download failed: ${err.message}"
                        )
                    }
                    appendTerminal("APK download failed: ${err.message}", TerminalLevel.ERROR)
                }
            )
        }
    }

    fun installApk(artifact: ApkArtifact) {
        val result = ApkInstallManager.launchPackageInstaller(getApplication(), artifact)
        when (result) {
            InstallLaunchResult.LaunchedInstaller -> {
                _uiState.update {
                    it.copy(
                        installPermissionRequired = false,
                        pendingInstallArtifact = null,
                        statusBanner = "Launched Android Package Installer for ${artifact.fileName}."
                    )
                }
                appendTerminal("Launched Android Package Installer for ${artifact.fileName}", TerminalLevel.SUCCESS)
            }
            InstallLaunchResult.NeedsInstallPermission -> {
                _uiState.update {
                    it.copy(
                        installPermissionRequired = true,
                        pendingInstallArtifact = artifact
                    )
                }
            }
            is InstallLaunchResult.Failed -> {
                _uiState.update {
                    it.copy(statusBanner = "Install failed: ${result.reason}")
                }
                appendTerminal("Install failed: ${result.reason}", TerminalLevel.ERROR)
            }
        }
    }

    fun dismissInstallPermissionDialog() {
        _uiState.update { it.copy(installPermissionRequired = false) }
    }

    fun openInstallPermissionSettings(): Intent =
        ApkInstallManager.createUnknownSourcesPermissionIntent(getApplication())

    fun retryPendingInstallIfAllowed() {
        val pending = _uiState.value.pendingInstallArtifact ?: return
        if (ApkInstallManager.canInstallPackages(getApplication())) {
            installApk(pending)
        }
    }

    fun deleteArtifact(artifact: ApkArtifact) {
        viewModelScope.launch {
            fileRepo.deleteArtifact(artifact)
        }
    }

    fun runTerminalCommand(rawCommand: String) {
        val cmd = rawCommand.trim()
        if (cmd.isEmpty()) return
        appendTerminal("$ $cmd", TerminalLevel.COMMAND)

        val parts = cmd.split(Regex("\\s+"))
        val verb = parts.first().lowercase()
        val project = _uiState.value.activeProject

        viewModelScope.launch {
            when (verb) {
                "help" -> appendTerminal(
                    "Commands: help, ls, tree, cat <file>, python <file.py>, validate, build [debug|release], info, clear",
                    TerminalLevel.OUTPUT
                )
                "clear" -> _uiState.update { it.copy(terminalLogs = emptyList()) }
                "info" -> {
                    if (project == null) appendTerminal("No active project.", TerminalLevel.WARNING)
                    else appendTerminal(
                        "Project: ${project.name} | Package: ${project.packageName} | Files: ${project.fileCount} | Size: ${formatSize(project.sizeBytes)}",
                        TerminalLevel.OUTPUT
                    )
                }
                "ls", "tree" -> {
                    if (project == null) appendTerminal("No active project.", TerminalLevel.WARNING)
                    else {
                        val files = fileRepo.listAllFiles(project.rootPath)
                        files.forEach { (path, content) ->
                            appendTerminal("  $path (${content.length} chars)", TerminalLevel.OUTPUT)
                        }
                    }
                }
                "cat" -> {
                    val target = parts.getOrNull(1)
                    if (project == null || target == null) {
                        appendTerminal("Usage: cat <relative/path>", TerminalLevel.WARNING)
                    } else {
                        val files = fileRepo.listAllFiles(project.rootPath)
                        val match = files.firstOrNull { it.first == target || it.first.endsWith("/$target") }
                        if (match == null) appendTerminal("File not found: $target", TerminalLevel.ERROR)
                        else appendTerminal(match.second.take(1500), TerminalLevel.OUTPUT)
                    }
                }
                "validate" -> {
                    if (project == null) appendTerminal("No active project.", TerminalLevel.WARNING)
                    else {
                        revalidateProject()
                        val diags = _uiState.value.diagnostics
                        if (diags.isEmpty()) appendTerminal("0 errors, 0 warnings. Project is valid.", TerminalLevel.SUCCESS)
                        else diags.forEach { d ->
                            appendTerminal("${d.severity}: ${d.filePath}:${d.line} -> ${d.message}", if (d.severity == DiagnosticSeverity.ERROR) TerminalLevel.ERROR else TerminalLevel.WARNING)
                        }
                    }
                }
                "python" -> {
                    val target = parts.getOrNull(1)
                    if (project == null || target == null) {
                        appendTerminal("Usage: python <script.py>", TerminalLevel.WARNING)
                    } else {
                        val files = fileRepo.listAllFiles(project.rootPath)
                        val match = files.firstOrNull { it.first == target || it.first.endsWith("/$target") }
                        if (match == null) {
                            appendTerminal("Python script not found: $target", TerminalLevel.ERROR)
                        } else {
                            val res = MiniPythonInterpreter.execute(match.second)
                            res.outputLines.forEach { appendTerminal(it, TerminalLevel.OUTPUT) }
                            if (res.error != null) appendTerminal("PythonError: ${res.error}", TerminalLevel.ERROR)
                        }
                    }
                }
                "build" -> {
                    val type = if (parts.getOrNull(1)?.equals("release", true) == true) BuildType.RELEASE else BuildType.DEBUG
                    startBuild(type)
                }
                else -> appendTerminal("Unknown command '$verb'. Type 'help' for available commands.", TerminalLevel.WARNING)
            }
        }
    }

    fun updateSettings(transform: (IdeSettings) -> IdeSettings) {
        viewModelScope.launch { prefsRepo.updateSettings(transform) }
    }

    fun activeOpenTab(): OpenFileTab? {
        val path = _uiState.value.activeTabPath ?: return null
        return _uiState.value.openTabs.firstOrNull { it.relativePath == path }
    }

    private fun appendTerminal(text: String, level: TerminalLevel) {
        val ts = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        val entry = TerminalEntry(id = ++logCounter, timestamp = ts, text = text, level = level)
        _uiState.update { state ->
            state.copy(terminalLogs = (state.terminalLogs + entry).takeLast(200))
        }
    }

    private fun buildTroubleshootingHint(errorMsg: String, mode: BuildMode): String = when {
        errorMsg.contains("XML", ignoreCase = true) -> "Open the XML file listed above and verify all tags are properly closed and attribute values are wrapped in double quotes."
        errorMsg.contains("AndroidManifest", ignoreCase = true) -> "Ensure app/src/main/AndroidManifest.xml includes <manifest>, <application>, and a launcher <activity>."
        errorMsg.contains("Cloud", ignoreCase = true) || mode == BuildMode.CLOUD_GRADLE -> "Check your internet connection and verify the Remote Cloud Gradle URL in Settings, or switch to On-Device APK Compiler."
        else -> "Review the Diagnostics panel in the Code Editor to inspect exact line numbers and syntax suggestions."
    }

    companion object {
        fun formatSize(bytes: Long): String = when {
            bytes < 1024 -> "$bytes B"
            bytes < 1024 * 1024 -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
            else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
        }
    }
}
