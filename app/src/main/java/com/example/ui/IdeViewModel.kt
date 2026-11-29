package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.db.ForgeDatabase
import com.example.data.files.ProjectFileRepository
import com.example.data.preferences.IdePreferencesRepository
import com.example.engine.ai.AiAppBuilderRepository
import com.example.engine.ai.LocalStarterAiAppBuilderRepository
import com.example.engine.builder.ApkInstallManager
import com.example.engine.builder.CloudBuildClient
import com.example.engine.builder.InstallLaunchResult
import com.example.engine.builder.OnDeviceApkBuilder
import com.example.engine.editor.CodeAnalyzer
import com.example.engine.editor.SyntaxHighlighter
import com.example.engine.github.GitHubIntegrationClient
import com.example.engine.runtime.AndroidXmlPreviewParser
import com.example.engine.runtime.MiniPythonInterpreter
import com.example.model.ApkArtifact
import com.example.model.AppIconConfig
import com.example.model.AppIconStyle
import com.example.model.BuildMode
import com.example.model.BuildState
import com.example.model.BuildType
import com.example.model.CodeLanguage
import com.example.model.DailyQuotaState
import com.example.model.DiagnosticItem
import com.example.model.DiagnosticSeverity
import com.example.model.GitHubWorkflowRunSummary
import com.example.model.IdeSettings
import com.example.model.IdeTab
import com.example.model.OpenFileTab
import com.example.model.PreviewDevice
import com.example.model.PreviewOrientation
import com.example.model.ProjectCategory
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
    // AI App Builder & Quota state
    val builderAppName: String = "PulseCalc",
    val builderPackageName: String = "com.forge.pulsecalc",
    val builderCategory: ProjectCategory = ProjectCategory.CALCULATOR,
    val builderPrompt: String = "",
    val builderIconConfig: AppIconConfig = AppIconConfig(),
    val dailyQuota: DailyQuotaState = DailyQuotaState(),
    val isGeneratingApp: Boolean = false,
    val aiEngineNotice: String = "",
    val lastAutoFixSummary: String? = null,
    val apkReadyHeadline: String? = null,
    // GitHub Integration state
    val isGitHubBusy: Boolean = false,
    val githubStatusMessage: String? = null,
    val githubWorkflowRuns: List<GitHubWorkflowRunSummary> = emptyList()
)

class IdeViewModel(application: Application) : AndroidViewModel(application) {

    private val db = ForgeDatabase.getInstance(application)
    private val fileRepo = ProjectFileRepository(application, db.projectDao(), db.buildArtifactDao())
    private val prefsRepo = IdePreferencesRepository(application)
    private val onDeviceBuilder = OnDeviceApkBuilder()
    private val cloudBuilder = CloudBuildClient()
    private val aiRepository: AiAppBuilderRepository = LocalStarterAiAppBuilderRepository()
    private val githubClient = GitHubIntegrationClient()

    val settings: StateFlow<IdeSettings> = prefsRepo.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = IdeSettings()
    )

    private val _uiState = MutableStateFlow(
        IdeUiState(aiEngineNotice = aiRepository.setupNotice)
    )
    val uiState: StateFlow<IdeUiState> = _uiState.asStateFlow()

    private var autoSaveJob: Job? = null
    private var buildJob: Job? = null
    private var logCounter = 0L

    init {
        appendTerminal("ForgeIDE App Builder ready. Daily free builds: 3/day.", TerminalLevel.SUCCESS)
        viewModelScope.launch {
            fileRepo.ensureDefaultProjectSeeded()

            launch {
                prefsRepo.dailyQuotaFlow.collect { quota ->
                    _uiState.update { it.copy(dailyQuota = quota) }
                }
            }

            launch {
                fileRepo.observeProjects().collect { list ->
                    _uiState.update { state ->
                        val updatedActive = state.activeProject?.let { cur ->
                            list.firstOrNull { it.id == cur.id }
                        }
                        state.copy(projects = list, activeProject = updatedActive ?: state.activeProject)
                    }
                    if (_uiState.value.activeProject == null && list.isNotEmpty()) {
                        val lastId = prefsRepo.lastProjectIdFlow.first()
                        val toOpen = list.firstOrNull { it.id == lastId } ?: list.first()
                        openProjectInternal(toOpen, switchToEditor = false)
                    }
                }
            }

            launch {
                fileRepo.observeArtifacts().collect { artifacts ->
                    val verifiedArtifacts = artifacts.filter { it.existsOnDisk() }
                    val activeProjId = _uiState.value.activeProject?.id
                    val latest = verifiedArtifacts.firstOrNull { it.projectId == activeProjId }
                        ?: verifiedArtifacts.firstOrNull()
                    _uiState.update {
                        it.copy(
                            artifacts = artifacts,
                            latestArtifact = latest,
                            apkReadyHeadline = if (latest != null) "APK BUILD SUCCESSFUL – READY TO DOWNLOAD!" else null
                        )
                    }
                }
            }
        }
    }

    fun selectTab(tab: IdeTab) {
        _uiState.update { it.copy(currentTab = tab) }
        if (tab == IdeTab.PREVIEW && _uiState.value.activeProject != null && !_uiState.value.isPreviewRunning) {
            runPreview()
        }
    }

    fun clearStatusBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    fun updateBuilderAppName(name: String) {
        val slug = name.trim().lowercase().replace(Regex("[^a-z0-9]"), "").ifBlank { "myapp" }
        _uiState.update {
            it.copy(
                builderAppName = name,
                builderPackageName = "com.forge.$slug"
            )
        }
    }

    fun updateBuilderPackageName(pkg: String) {
        _uiState.update { it.copy(builderPackageName = pkg) }
    }

    fun updateBuilderCategory(category: ProjectCategory) {
        _uiState.update { it.copy(builderCategory = category) }
    }

    fun updateBuilderPrompt(prompt: String) {
        _uiState.update { it.copy(builderPrompt = prompt) }
    }

    fun updateBuilderIconStyle(style: AppIconStyle) {
        _uiState.update { it.copy(builderIconConfig = it.builderIconConfig.copy(style = style)) }
    }

    fun updateBuilderIconAccent(hex: String) {
        _uiState.update { it.copy(builderIconConfig = it.builderIconConfig.copy(accentHex = hex)) }
    }

    fun updateBuilderCustomIconUri(uriString: String?) {
        _uiState.update { it.copy(builderIconConfig = it.builderIconConfig.copy(customImageUri = uriString)) }
    }

    /**
     * Generates complete Android source code (via AiAppBuilderRepository), detects & auto-fixes
     * errors, saves to workspace, compiles + verifies the APK, and pushes it to the Downloads tab.
     */
    fun generateAndBuildApp(autoBuildApk: Boolean = true) {
        val state = _uiState.value
        if (state.isGeneratingApp) return

        val appName = state.builderAppName.trim().ifBlank { "ForgeApp" }
        val pkgName = state.builderPackageName.trim().lowercase()
            .replace(Regex("[^a-z0-9_.]"), "")
            .ifBlank { "com.forge.${appName.lowercase().replace(Regex("[^a-z0-9]"), "").ifBlank { "app" }}" }

        viewModelScope.launch {
            val allowed = prefsRepo.consumeDailyGeneration()
            if (!allowed) {
                _uiState.update {
                    it.copy(
                        statusBanner = "Daily free limit reached (${IdePreferencesRepository.FREE_DAILY_GENERATION_LIMIT}/day). You can still edit & rebuild existing apps anytime!"
                    )
                }
                appendTerminal("Free daily generation limit (3/3) reached for today. Existing projects remain editable & buildable.", TerminalLevel.WARNING)
                return@launch
            }

            _uiState.update {
                it.copy(
                    isGeneratingApp = true,
                    lastAutoFixSummary = null,
                    statusBanner = "Generating '$appName' (${state.builderCategory.title})..."
                )
            }
            appendTerminal("Generating app '$appName' ($pkgName) [${state.builderCategory.title}]...", TerminalLevel.COMMAND)

            val genResult = aiRepository.generateAppProject(
                appName = appName,
                packageName = pkgName,
                category = state.builderCategory,
                prompt = state.builderPrompt,
                iconConfig = state.builderIconConfig
            )

            genResult.fold(
                onSuccess = { generated ->
                    var finalFiles = generated.files
                    val initialDiagnostics = CodeAnalyzer.validateProject(finalFiles.toList())
                    val errors = initialDiagnostics.filter { it.severity == DiagnosticSeverity.ERROR }
                    var autoFixNote: String? = null

                    if (errors.isNotEmpty()) {
                        appendTerminal("Detected ${errors.size} issue(s); running automatic code fixer...", TerminalLevel.WARNING)
                        aiRepository.autoFixDiagnostics(appName, pkgName, finalFiles, initialDiagnostics).onSuccess { fix ->
                            finalFiles = fix.updatedFiles
                            if (fix.fixesApplied.isNotEmpty()) {
                                autoFixNote = fix.fixesApplied.joinToString(" ")
                                appendTerminal("Auto-Fix: $autoFixNote", TerminalLevel.SUCCESS)
                            }
                        }
                    }

                    val project = fileRepo.createProjectFromFiles(
                        name = appName,
                        packageName = pkgName,
                        category = state.builderCategory,
                        files = finalFiles
                    )
                    appendTerminal(generated.summary, TerminalLevel.SUCCESS)
                    openProjectInternal(
                        project = project,
                        switchToEditor = !autoBuildApk,
                        statusBanner = null
                    )
                    _uiState.update {
                        it.copy(
                            isGeneratingApp = false,
                            lastAutoFixSummary = autoFixNote
                        )
                    }
                    if (autoBuildApk) {
                        startBuild(BuildType.DEBUG, openDownloadsOnSuccess = true)
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isGeneratingApp = false,
                            statusBanner = "App generation failed: ${err.message}"
                        )
                    }
                    appendTerminal("Generation failed: ${err.message}", TerminalLevel.ERROR)
                }
            )
        }
    }

    fun autoFixActiveProject() {
        val project = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            flushDirtyTabs()
            val allFiles = fileRepo.listAllFiles(project.rootPath).toMap()
            val diagnostics = CodeAnalyzer.validateProject(allFiles.toList())
            val errors = diagnostics.filter { it.severity == DiagnosticSeverity.ERROR }
            if (errors.isEmpty()) {
                _uiState.update { it.copy(statusBanner = "No syntax or manifest errors detected in ${project.name}.") }
                return@launch
            }
            aiRepository.autoFixDiagnostics(project.name, project.packageName, allFiles, diagnostics).fold(
                onSuccess = { res ->
                    res.updatedFiles.forEach { (path, content) ->
                        if (allFiles[path] != content) {
                            fileRepo.writeFile(project.id, project.rootPath, path, content)
                        }
                    }
                    val refreshed = fileRepo.listAllFiles(project.rootPath).toMap()
                    val postDiagnostics = CodeAnalyzer.validateProject(refreshed.toList())
                    _uiState.update { st ->
                        val updatedTabs = st.openTabs.map { tab ->
                            val newText = refreshed[tab.relativePath]
                            if (newText != null && newText != tab.content) {
                                tab.copy(content = newText, isDirty = false)
                            } else tab
                        }
                        val summary = res.fixesApplied.joinToString(" • ").ifBlank { "Checked project files." }
                        st.copy(
                            openTabs = updatedTabs,
                            diagnostics = postDiagnostics,
                            lastAutoFixSummary = summary,
                            statusBanner = "Auto-Fix: $summary"
                        )
                    }
                    appendTerminal("Auto-Fix completed: ${res.fixesApplied.joinToString("; ")}", TerminalLevel.SUCCESS)
                },
                onFailure = { err ->
                    _uiState.update { it.copy(statusBanner = "Auto-Fix failed: ${err.message}") }
                }
            )
        }
    }

    fun createProject(name: String, packageName: String, category: ProjectCategory) {
        val cleanName = name.trim().ifBlank { "ForgeApp" }
        val cleanPkg = packageName.trim().lowercase().replace(Regex("[^a-z0-9_.]"), "")
            .ifBlank { "com.forge.${cleanName.lowercase().replace(Regex("[^a-z0-9]"), "")}" }
        viewModelScope.launch {
            val project = fileRepo.createProject(cleanName, cleanPkg, category)
            appendTerminal("Created project '$cleanName' ($cleanPkg)", TerminalLevel.SUCCESS)
            openProjectInternal(project, switchToEditor = true)
        }
    }

    fun openProject(project: ProjectSummary, switchToEditor: Boolean = true) {
        viewModelScope.launch {
            openProjectInternal(project = project, switchToEditor = switchToEditor)
        }
    }

    private suspend fun openProjectInternal(
        project: ProjectSummary,
        switchToEditor: Boolean = true,
        statusBanner: String? = null
    ) {
        prefsRepo.setLastProjectId(project.id)
        val tree = fileRepo.buildFileTree(project.rootPath)
        val allFiles = fileRepo.listAllFiles(project.rootPath)
        val diagnostics = CodeAnalyzer.validateProject(allFiles)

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
            val verifiedArtifacts = state.artifacts.filter { it.existsOnDisk() }
            val latestForProject = verifiedArtifacts.firstOrNull { it.projectId == project.id }
                ?: verifiedArtifacts.firstOrNull()
            state.copy(
                activeProject = project,
                fileTree = tree,
                openTabs = tabs,
                activeTabPath = tabs.firstOrNull()?.relativePath,
                diagnostics = diagnostics,
                latestArtifact = latestForProject,
                apkReadyHeadline = if (latestForProject != null) "APK BUILD SUCCESSFUL – READY TO DOWNLOAD!" else null,
                buildState = BuildState.Idle,
                isPreviewRunning = false,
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
                val remaining = _uiState.value.projects.filter { it.id != project.id }
                if (remaining.isNotEmpty()) {
                    openProjectInternal(remaining.first(), switchToEditor = false)
                } else {
                    _uiState.update {
                        it.copy(activeProject = null, fileTree = emptyList(), openTabs = emptyList(), activeTabPath = null)
                    }
                }
            }
        }
    }

    fun importZipProject(uri: Uri, name: String) {
        viewModelScope.launch {
            fileRepo.importZipProject(uri, name).fold(
                onSuccess = { project ->
                    appendTerminal("Imported ZIP project '${project.name}' (${project.fileCount} files)", TerminalLevel.SUCCESS)
                    openProjectInternal(project, switchToEditor = true, statusBanner = "Imported '${project.name}' successfully.")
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
        val openMap = _uiState.value.openTabs.associateBy { it.relativePath }
        val merged = files.map { (path, diskContent) ->
            path to (openMap[path]?.content ?: diskContent)
        }
        val diagnostics = CodeAnalyzer.validateProject(merged)
        _uiState.update { it.copy(diagnostics = diagnostics) }
    }

    fun createFileOrFolder(parentRelPath: String, name: String, isDirectory: Boolean) {
        val project = _uiState.value.activeProject ?: return
        val starter = if (isDirectory) "" else defaultContentForNewFile(name, project.packageName)
        viewModelScope.launch {
            fileRepo.createNode(project.id, project.rootPath, parentRelPath, name, isDirectory, starter).fold(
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
        if (_uiState.value.activeProject == null) {
            _uiState.update { it.copy(statusBanner = "Generate or open an app project first.") }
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
        }
    }

    fun selectBuildType(buildType: BuildType) {
        _uiState.update { it.copy(selectedBuildType = buildType) }
    }

    fun startBuild(
        buildType: BuildType = _uiState.value.selectedBuildType,
        openDownloadsOnSuccess: Boolean = false
    ) {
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
                    currentTab = if (openDownloadsOnSuccess) it.currentTab else IdeTab.CONSOLE
                )
            }
            appendTerminal("build ${buildType.name.lowercase()}", TerminalLevel.COMMAND)

            val curSettings = settings.value
            val timeoutMs = curSettings.buildTimeoutSeconds.coerceIn(15, 300) * 1000L

            try {
                var files = fileRepo.listAllFiles(project.rootPath)
                // Auto-fix detectable syntax errors before compilation
                val diags = CodeAnalyzer.validateProject(files)
                if (diags.any { it.severity == DiagnosticSeverity.ERROR }) {
                    aiRepository.autoFixDiagnostics(project.name, project.packageName, files.toMap(), diags)
                        .onSuccess { fix ->
                            fix.updatedFiles.forEach { (p, content) ->
                                fileRepo.writeFile(project.id, project.rootPath, p, content)
                            }
                            files = fileRepo.listAllFiles(project.rootPath)
                            if (fix.fixesApplied.isNotEmpty()) {
                                _uiState.update { st ->
                                    st.copy(buildLogs = st.buildLogs + "[AUTO-FIX] ${fix.fixesApplied.joinToString("; ")}")
                                }
                            }
                        }
                }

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
                        if (!artifact.existsOnDisk()) {
                            throw IllegalStateException("APK verification failed: output artifact was not written to storage.")
                        }
                        fileRepo.saveArtifact(artifact)
                        val elapsed = System.currentTimeMillis() - startMs
                        _uiState.update { st ->
                            st.copy(
                                buildState = BuildState.Success(artifact, elapsed),
                                latestArtifact = artifact,
                                apkReadyHeadline = "APK BUILD SUCCESSFUL – READY TO DOWNLOAD!",
                                statusBanner = "APK BUILD SUCCESSFUL – READY TO DOWNLOAD!",
                                currentTab = if (openDownloadsOnSuccess) IdeTab.APKS else st.currentTab,
                                buildLogs = st.buildLogs + "APK BUILD SUCCESSFUL – READY TO DOWNLOAD! (${artifact.fileName}, ${formatSize(artifact.sizeBytes)})"
                            )
                        }
                        appendTerminal("APK BUILD SUCCESSFUL – READY TO DOWNLOAD! (${artifact.fileName})", TerminalLevel.SUCCESS)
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
        if (!artifact.existsOnDisk()) {
            _uiState.update {
                it.copy(statusBanner = "APK file missing on disk. Rebuild the project before downloading.")
            }
            return
        }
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
        if (!artifact.existsOnDisk()) {
            _uiState.update { it.copy(statusBanner = "APK file does not exist on disk. Rebuild first.") }
            return
        }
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
                _uiState.update { it.copy(statusBanner = "Install failed: ${result.reason}") }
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

    // --- GitHub & GitHub Actions Integration ---

    fun verifyGitHubConnection() {
        val cur = settings.value
        viewModelScope.launch {
            _uiState.update { it.copy(isGitHubBusy = true, githubStatusMessage = "Verifying GitHub token & repository...") }
            githubClient.verifyRepositoryAccess(cur.githubToken, cur.githubOwner, cur.githubRepo).fold(
                onSuccess = { msg ->
                    _uiState.update { it.copy(isGitHubBusy = false, githubStatusMessage = msg, statusBanner = msg) }
                    appendTerminal("GitHub: $msg", TerminalLevel.SUCCESS)
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isGitHubBusy = false, githubStatusMessage = err.message, statusBanner = err.message) }
                    appendTerminal("GitHub Error: ${err.message}", TerminalLevel.ERROR)
                }
            )
        }
    }

    fun createGitHubRepoForActiveProject(isPrivate: Boolean = true) {
        val cur = settings.value
        val activeName = _uiState.value.activeProject?.name ?: _uiState.value.builderAppName
        val desiredRepo = cur.githubRepo.ifBlank { activeName.lowercase().replace(Regex("[^a-z0-9-]"), "-") }
        viewModelScope.launch {
            _uiState.update { it.copy(isGitHubBusy = true, githubStatusMessage = "Creating repository '$desiredRepo'...") }
            githubClient.createRepository(cur.githubToken, desiredRepo, isPrivate).fold(
                onSuccess = { (owner, repo) ->
                    prefsRepo.updateSettings { it.copy(githubOwner = owner, githubRepo = repo) }
                    val msg = "Created GitHub repository $owner/$repo"
                    _uiState.update { it.copy(isGitHubBusy = false, githubStatusMessage = msg, statusBanner = msg) }
                    appendTerminal(msg, TerminalLevel.SUCCESS)
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isGitHubBusy = false, githubStatusMessage = err.message, statusBanner = err.message) }
                    appendTerminal("GitHub Error: ${err.message}", TerminalLevel.ERROR)
                }
            )
        }
    }

    fun pushActiveProjectToGitHub(triggerWorkflowAfterPush: Boolean = true) {
        val project = _uiState.value.activeProject ?: run {
            _uiState.update { it.copy(statusBanner = "Open or generate a project before pushing to GitHub.") }
            return
        }
        val cur = settings.value
        viewModelScope.launch {
            flushDirtyTabs()
            _uiState.update { it.copy(isGitHubBusy = true, githubStatusMessage = "Pushing ${project.name} files to GitHub...") }
            val files = fileRepo.listAllFiles(project.rootPath)
            githubClient.pushProjectFiles(
                token = cur.githubToken,
                owner = cur.githubOwner,
                repo = cur.githubRepo,
                branch = cur.githubBranch,
                files = files
            ) { msg ->
                _uiState.update { it.copy(githubStatusMessage = msg) }
            }.fold(
                onSuccess = { count ->
                    appendTerminal("Pushed $count file(s) to ${cur.githubOwner}/${cur.githubRepo}", TerminalLevel.SUCCESS)
                    if (triggerWorkflowAfterPush) {
                        githubClient.triggerApkWorkflow(cur.githubToken, cur.githubOwner, cur.githubRepo, cur.githubBranch).fold(
                            onSuccess = { wfMsg ->
                                _uiState.update { it.copy(isGitHubBusy = false, githubStatusMessage = "Pushed $count files. $wfMsg", statusBanner = wfMsg) }
                                appendTerminal(wfMsg, TerminalLevel.SUCCESS)
                                refreshGitHubWorkflowRuns()
                            },
                            onFailure = { wfErr ->
                                _uiState.update { it.copy(isGitHubBusy = false, githubStatusMessage = "Pushed $count files. Workflow note: ${wfErr.message}", statusBanner = "Pushed $count files to GitHub.") }
                            }
                        )
                    } else {
                        _uiState.update { it.copy(isGitHubBusy = false, githubStatusMessage = "Pushed $count files to ${cur.githubOwner}/${cur.githubRepo}.", statusBanner = "Pushed $count files to GitHub.") }
                    }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isGitHubBusy = false, githubStatusMessage = err.message, statusBanner = err.message) }
                    appendTerminal("GitHub push failed: ${err.message}", TerminalLevel.ERROR)
                }
            )
        }
    }

    fun refreshGitHubWorkflowRuns() {
        val cur = settings.value
        viewModelScope.launch {
            _uiState.update { it.copy(isGitHubBusy = true) }
            githubClient.listWorkflowRuns(cur.githubToken, cur.githubOwner, cur.githubRepo).fold(
                onSuccess = { runs ->
                    _uiState.update {
                        it.copy(
                            isGitHubBusy = false,
                            githubWorkflowRuns = runs,
                            githubStatusMessage = "Loaded ${runs.size} GitHub Actions workflow run(s)."
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isGitHubBusy = false, githubStatusMessage = err.message, statusBanner = err.message) }
                }
            )
        }
    }

    fun downloadGitHubActionApk(archiveDownloadUrl: String) {
        val project = _uiState.value.activeProject ?: return
        val cur = settings.value
        viewModelScope.launch {
            _uiState.update { it.copy(isGitHubBusy = true, githubStatusMessage = "Downloading & verifying APK from GitHub Actions...") }
            githubClient.downloadArtifactToVerifiedApk(
                token = cur.githubToken,
                archiveDownloadUrl = archiveDownloadUrl,
                buildsRoot = fileRepo.buildsRoot,
                project = project
            ).fold(
                onSuccess = { artifact ->
                    fileRepo.saveArtifact(artifact)
                    _uiState.update {
                        it.copy(
                            isGitHubBusy = false,
                            latestArtifact = artifact,
                            apkReadyHeadline = "APK BUILD SUCCESSFUL – READY TO DOWNLOAD!",
                            currentTab = IdeTab.APKS,
                            githubStatusMessage = "Verified GitHub Actions APK: ${artifact.fileName}",
                            statusBanner = "APK BUILD SUCCESSFUL – READY TO DOWNLOAD!"
                        )
                    }
                    appendTerminal("Downloaded verified GitHub Actions APK: ${artifact.fileName}", TerminalLevel.SUCCESS)
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isGitHubBusy = false, githubStatusMessage = err.message, statusBanner = err.message) }
                    appendTerminal("GitHub artifact error: ${err.message}", TerminalLevel.ERROR)
                }
            )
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
                    "Commands: help, ls, tree, cat <file>, python <file.py>, validate, autofix, build [debug|release], info, clear",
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
                "autofix" -> autoFixActiveProject()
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
        errorMsg.contains("XML", ignoreCase = true) -> "Open the XML file listed above or tap Auto-Fix Errors to repair unclosed tags."
        errorMsg.contains("AndroidManifest", ignoreCase = true) -> "Ensure app/src/main/AndroidManifest.xml includes <manifest>, <application>, and a launcher <activity>."
        errorMsg.contains("Cloud", ignoreCase = true) || mode == BuildMode.CLOUD_GRADLE -> "Check your internet connection and verify the Remote Cloud Gradle URL in Settings, or switch to On-Device APK Compiler."
        else -> "Review the Diagnostics panel in the Code Editor or run Auto-Fix Errors."
    }

    private fun defaultContentForNewFile(name: String, packageName: String): String {
        return when (CodeLanguage.fromFileName(name)) {
            CodeLanguage.KOTLIN -> "package $packageName\n\nclass ${name.substringBefore('.')} {\n    fun run() {\n        // Write Kotlin code here\n    }\n}\n"
            CodeLanguage.JAVA -> "package $packageName;\n\npublic class ${name.substringBefore('.')} {\n    public void run() {\n        // Write Java code here\n    }\n}\n"
            CodeLanguage.XML -> "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<LinearLayout xmlns:android=\"http://schemas.android.com/apk/res/android\"\n    android:layout_width=\"match_parent\"\n    android:layout_height=\"match_parent\"\n    android:orientation=\"vertical\">\n</LinearLayout>\n"
            CodeLanguage.HTML -> "<!DOCTYPE html>\n<html>\n<head><meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\"></head>\n<body>\n  <h2>New Screen</h2>\n</body>\n</html>\n"
            CodeLanguage.PYTHON -> "# Python script\nprint(\"Hello from ForgeIDE\")\n"
            CodeLanguage.JAVASCRIPT -> "// JavaScript module\nconsole.log('Initialized');\n"
            CodeLanguage.CSS -> "body {\n  background: #0d1117;\n  color: #f0f6fc;\n}\n"
            else -> ""
        }
    }

    companion object {
        fun formatSize(bytes: Long): String = when {
            bytes < 1024 -> "$bytes B"
            bytes < 1024 * 1024 -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
            else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
        }
    }
}
