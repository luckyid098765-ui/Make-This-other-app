package com.example.model

enum class IdeTab(val label: String) {
    DASHBOARD("Home"),
    EXPLORER("Files"),
    EDITOR("Editor"),
    PREVIEW("Preview"),
    CONSOLE("Console"),
    APKS("Downloads"),
    SETTINGS("Settings")
}

enum class AppIconStyle(val label: String) {
    ROCKET("Rocket"),
    BOLT("Bolt"),
    GAMEPAD("Gamepad"),
    MUSIC("Music"),
    CALCULATOR("Calc"),
    BROWSER("Web"),
    ANDROID("Android"),
    STAR("Star")
}

data class AppIconConfig(
    val style: AppIconStyle = AppIconStyle.ROCKET,
    val accentHex: String = "#38BDF8",
    val customImageUri: String? = null
)

data class DailyQuotaState(
    val dateKey: String = "",
    val usedToday: Int = 0,
    val dailyLimit: Int = 3
) {
    val remainingToday: Int get() = (dailyLimit - usedToday).coerceAtLeast(0)
    val canGenerate: Boolean get() = usedToday < dailyLimit
}

data class GitHubWorkflowArtifact(
    val id: Long,
    val name: String,
    val sizeInBytes: Long,
    val archiveDownloadUrl: String
)

data class GitHubWorkflowRunSummary(
    val id: Long,
    val name: String,
    val status: String,
    val conclusion: String?,
    val htmlUrl: String,
    val createdAt: String,
    val artifacts: List<GitHubWorkflowArtifact> = emptyList()
)

enum class ProjectKind(val displayName: String) {
    APP("Android App"),
    GAME("Android Game")
}

enum class ProjectCategory(
    val title: String,
    val subtitle: String,
    val kind: ProjectKind,
    val primaryLanguage: String
) {
    CALCULATOR("Calculator App", "Scientific & standard math evaluator", ProjectKind.APP, "Kotlin / XML / Web"),
    MUSIC_PLAYER("Music Player App", "Playlist queue, synthesizer & visualizer", ProjectKind.APP, "Kotlin / XML / JS"),
    VIDEO_PLAYER("Video Player App", "Custom player controls, timeline & canvas", ProjectKind.APP, "Kotlin / XML / JS"),
    BROWSER("Browser App", "Tabs, URL bar, bookmarks & WebView engine", ProjectKind.APP, "Kotlin / XML"),
    SOCIAL_MEDIA("Social Media App", "Feed, likes, comments & post composer", ProjectKind.APP, "Kotlin / XML / JS"),
    EDUCATIONAL("Educational App", "Interactive quizzes, flashcards & progress", ProjectKind.APP, "Kotlin / XML / JS"),
    UTILITY("Utility App", "Unit converter, stopwatch & dev tools", ProjectKind.APP, "Kotlin / XML / JS"),
    CUSTOM_APP("Custom Android App", "Clean Kotlin + XML + HTML5 starter", ProjectKind.APP, "Kotlin / Java / XML"),
    GAME_2D("2D Arcade Game", "60fps Canvas shooter with particles & score", ProjectKind.GAME, "Kotlin / Canvas2D"),
    GAME_3D("3D Wireframe Game", "3D projection engine with camera & rotation", ProjectKind.GAME, "Kotlin / 3D Canvas"),
    GAME_RACING("Racing Game", "Multi-lane turbo racer with traffic & nitro", ProjectKind.GAME, "Kotlin / Canvas2D"),
    GAME_CAR("Car Drift Game", "Physics drift steering, track & lap timer", ProjectKind.GAME, "Kotlin / Physics2D"),
    GAME_ADVENTURE("Adventure RPG", "Tilemap world, NPCs, inventory & quests", ProjectKind.GAME, "Kotlin / RPG Engine"),
    GAME_PLATFORMER("Platformer Game", "Gravity, jumping, coins & level hazards", ProjectKind.GAME, "Kotlin / Platform2D"),
    GAME_SIMULATION("Simulation Game", "City/resource builder with tick economy", ProjectKind.GAME, "Kotlin / Sim Engine"),
    CUSTOM_GAME("Custom Android Game", "Blank game loop with input & delta-time", ProjectKind.GAME, "Kotlin / GameLoop")
}

enum class CodeLanguage(val displayName: String, val extensions: List<String>) {
    KOTLIN("Kotlin", listOf("kt", "kts")),
    JAVA("Java", listOf("java")),
    XML("XML", listOf("xml")),
    HTML("HTML", listOf("html", "htm")),
    CSS("CSS", listOf("css")),
    JAVASCRIPT("JavaScript", listOf("js", "mjs")),
    PYTHON("Python", listOf("py")),
    GRADLE("Gradle", listOf("gradle")),
    JSON("JSON", listOf("json")),
    MARKDOWN("Markdown", listOf("md")),
    TEXT("Text", listOf("txt", "properties", "pro", "yml", "yaml"));

    companion object {
        fun fromFileName(fileName: String): CodeLanguage {
            val ext = fileName.substringAfterLast('.', "").lowercase()
            return entries.firstOrNull { ext in it.extensions } ?: TEXT
        }
    }
}

data class ProjectNode(
    val name: String,
    val relativePath: String,
    val isDirectory: Boolean,
    val sizeBytes: Long = 0L,
    val lastModified: Long = 0L,
    val children: List<ProjectNode> = emptyList()
)

data class ProjectSummary(
    val id: String,
    val name: String,
    val packageName: String,
    val category: ProjectCategory,
    val rootPath: String,
    val fileCount: Int,
    val sizeBytes: Long,
    val lastModified: Long
)

enum class DiagnosticSeverity { ERROR, WARNING, INFO }

data class DiagnosticItem(
    val filePath: String,
    val line: Int,
    val column: Int,
    val severity: DiagnosticSeverity,
    val message: String,
    val suggestion: String? = null
)

enum class BuildType(val label: String) {
    DEBUG("Debug"),
    RELEASE("Release")
}

enum class BuildMode(val label: String, val description: String) {
    ON_DEVICE("On-Device APK Compiler", "Compiles AndroidManifest, resources.arsc, classes.dex, assets, and v2-signs locally"),
    CLOUD_GRADLE("Remote Cloud Gradle", "Uploads project ZIP to a configured Gradle build server URL for full native compilation")
}

sealed class BuildState {
    data object Idle : BuildState()
    data class Building(
        val buildType: BuildType,
        val progressPercent: Int,
        val currentStep: String
    ) : BuildState()

    data class Success(
        val artifact: ApkArtifact,
        val durationMs: Long
    ) : BuildState()

    data class Failed(
        val errorTitle: String,
        val errorDetails: String,
        val troubleshootingHint: String
    ) : BuildState()

    data object Cancelled : BuildState()
}

data class ApkArtifact(
    val id: String,
    val projectId: String,
    val projectName: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Int,
    val buildType: BuildType,
    val fileName: String,
    val internalFilePath: String,
    val sizeBytes: Long,
    val sha256: String,
    val createdAt: Long,
    val downloadedUri: String? = null,
    val downloadedDisplayPath: String? = null
) {
    fun existsOnDisk(): Boolean {
        val f = java.io.File(internalFilePath)
        return f.exists() && f.length() > 0L
    }
}

enum class TerminalLevel { COMMAND, OUTPUT, SUCCESS, WARNING, ERROR }

data class TerminalEntry(
    val id: Long,
    val timestamp: String,
    val text: String,
    val level: TerminalLevel = TerminalLevel.OUTPUT
)

enum class PreviewDevice(val label: String, val widthDp: Int, val heightDp: Int) {
    COMPACT("Compact Phone", 360, 720),
    PIXEL_PRO("Standard Phone", 412, 860),
    FOLDABLE("Foldable Unfolded", 600, 740),
    TABLET("Android Tablet", 780, 1024)
}

enum class PreviewOrientation { PORTRAIT, LANDSCAPE }

data class IdeSettings(
    val editorFontSizeSp: Float = 13f,
    val tabWidth: Int = 4,
    val autoSaveEnabled: Boolean = true,
    val showLineNumbers: Boolean = true,
    val wordWrap: Boolean = false,
    val buildMode: BuildMode = BuildMode.ON_DEVICE,
    val cloudBuildUrl: String = "",
    val cloudBuildToken: String = "",
    val buildTimeoutSeconds: Int = 60,
    val githubOwner: String = "",
    val githubRepo: String = "",
    val githubBranch: String = "main",
    val githubToken: String = ""
)

data class OpenFileTab(
    val relativePath: String,
    val fileName: String,
    val language: CodeLanguage,
    val content: String,
    val isDirty: Boolean = false,
    val undoStack: List<String> = emptyList(),
    val redoStack: List<String> = emptyList()
)
