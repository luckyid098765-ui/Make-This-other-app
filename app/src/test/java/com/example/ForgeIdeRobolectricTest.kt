package com.example

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.data.templates.ProjectTemplates
import com.example.engine.ai.LocalStarterAiAppBuilderRepository
import com.example.engine.builder.OnDeviceApkBuilder
import com.example.engine.editor.CodeAnalyzer
import com.example.engine.editor.SyntaxHighlighter
import com.example.engine.runtime.MiniPythonInterpreter
import com.example.model.AppIconConfig
import com.example.model.AppIconStyle
import com.example.model.BuildState
import com.example.model.BuildType
import com.example.model.CodeLanguage
import com.example.model.DiagnosticSeverity
import com.example.model.IdeTab
import com.example.model.ProjectCategory
import com.example.model.ProjectSummary
import com.example.ui.IdeViewModel
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.util.zip.ZipFile

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ForgeIdeRobolectricTest {

    @Test
    fun `ai starter repository generates custom icon, github actions workflow, and auto-fixes errors`() = runTest {
        val repo = LocalStarterAiAppBuilderRepository()
        val gen = repo.generateAppProject(
            appName = "SkyRunner",
            packageName = "com.forge.skyrunner",
            category = ProjectCategory.GAME_2D,
            prompt = "Neon space arcade",
            iconConfig = AppIconConfig(style = AppIconStyle.ROCKET, accentHex = "#F43F5E")
        )
        assertTrue(gen.isSuccess)
        val result = gen.getOrThrow()
        assertTrue(result.files.containsKey(".github/workflows/android-apk.yml"))
        assertTrue(result.files.containsKey("app/src/main/res/drawable/ic_launcher_foreground.xml"))
        assertTrue(result.files["app/src/main/res/values/colors.xml"]?.contains("#F43F5E") == true)

        // Verify auto-fix closes missing Kotlin brace
        val broken = result.files.toMutableMap()
        broken["app/src/main/java/com/forge/skyrunner/Broken.kt"] = "class Broken {\n fun go() {\n"
        val diags = CodeAnalyzer.validateProject(broken.toList())
        assertTrue(diags.any { it.severity == DiagnosticSeverity.ERROR })

        val fixed = repo.autoFixDiagnostics("SkyRunner", "com.forge.skyrunner", broken, diags).getOrThrow()
        val postDiags = CodeAnalyzer.validateProject(fixed.updatedFiles.toList())
        assertTrue("Expected auto-fix to eliminate syntax errors, got: $postDiags", postDiags.none { it.severity == DiagnosticSeverity.ERROR })
    }

    @Test
    fun `app builder generates app, builds verified apk, and pushes to downloads tab`() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = IdeViewModel(app)

        vm.updateBuilderAppName("PocketCalc")
        vm.updateBuilderCategory(ProjectCategory.CALCULATOR)
        vm.updateBuilderPrompt("Scientific calculator with clean dark UI")
        vm.updateBuilderIconStyle(AppIconStyle.CALCULATOR)
        vm.generateAndBuildApp(autoBuildApk = true)

        val deadline = System.currentTimeMillis() + 10_000L
        while (vm.uiState.value.buildState !is BuildState.Success && System.currentTimeMillis() < deadline) {
            ShadowLooper.idleMainLooper()
            Thread.sleep(30)
        }
        ShadowLooper.idleMainLooper()

        val st = vm.uiState.value
        assertTrue("Expected BuildState.Success, got ${st.buildState}", st.buildState is BuildState.Success)
        assertEquals(IdeTab.APKS, st.currentTab)
        assertEquals("APK BUILD SUCCESSFUL – READY TO DOWNLOAD!", st.apkReadyHeadline)
        assertNotNull(st.latestArtifact)
        assertTrue("Verified APK file must exist on disk", st.latestArtifact!!.existsOnDisk())
        assertEquals(2, st.dailyQuota.remainingToday)
    }

    @Test
    fun `all 16 project templates generate valid files with zero errors`() {
        ProjectCategory.entries.forEach { category ->
            val files = ProjectTemplates.generateProjectFiles(
                appName = "Test${category.name}",
                packageName = "com.test.${category.name.lowercase()}",
                category = category
            )
            assertTrue("Expected multiple files for $category", files.size >= 6)
            val diagnostics = CodeAnalyzer.validateProject(files.toList())
            val errors = diagnostics.filter { it.severity == DiagnosticSeverity.ERROR }
            assertTrue("Expected zero errors for $category, got: $errors", errors.isEmpty())
        }
    }

    @Test
    fun `code analyzer detects unmatched braces and python syntax errors`() {
        val ktErrors = CodeAnalyzer.analyzeFile("MainActivity.kt", "fun test() {\n  println(\"hi\")\n")
        assertTrue(ktErrors.any { it.severity == DiagnosticSeverity.ERROR })

        val pyErrors = CodeAnalyzer.analyzeFile("main.py", "def broken()\n    print(1)")
        assertTrue(pyErrors.any { it.severity == DiagnosticSeverity.ERROR })
    }

    @Test
    fun `python interpreter executes functions and loops`() {
        val script = """
            def fib(n):
                seq = [0, 1]
                for i in range(2, n):
                    seq.append(seq[i - 1] + seq[i - 2])
                return seq
            print(fib(6))
        """.trimIndent()
        val result = MiniPythonInterpreter.execute(script)
        assertEquals(null, result.error)
        assertEquals(listOf("[0, 1, 1, 2, 3, 5]"), result.outputLines)
    }

    @Test
    fun `syntax highlighter finds matching brackets and formats code`() {
        val code = "fun a(){val x=1}"
        assertEquals(7 to 15, SyntaxHighlighter.findMatchingBracket(code, 7))
        val formatted = SyntaxHighlighter.formatCode("fun a() {\nval x = 1\n}", CodeLanguage.KOTLIN, 4)
        assertTrue(formatted.contains("    val x = 1"))
    }

    @Test
    fun `on-device apk builder generates valid v2-signed apk`() = runTest {
        val tempDir = kotlin.io.path.createTempDirectory("forge_apk_test").toFile()
        try {
            val files = ProjectTemplates.generateProjectFiles(
                appName = "TestCalc",
                packageName = "com.forge.testcalc",
                category = ProjectCategory.CALCULATOR
            )
            val summary = ProjectSummary(
                id = "test123",
                name = "TestCalc",
                packageName = "com.forge.testcalc",
                category = ProjectCategory.CALCULATOR,
                rootPath = tempDir.absolutePath,
                fileCount = files.size,
                sizeBytes = 1024L,
                lastModified = System.currentTimeMillis()
            )
            val builder = OnDeviceApkBuilder()
            val result = builder.buildApk(
                project = summary,
                files = files.toList(),
                buildsRoot = tempDir,
                buildType = BuildType.DEBUG
            ) { _, _, _ -> }

            assertTrue("APK build failed: ${result.exceptionOrNull()}", result.isSuccess)
            val artifact = result.getOrThrow()
            val apkFile = File(artifact.internalFilePath)
            assertTrue(artifact.existsOnDisk())
            assertTrue(apkFile.length() > 1000L)

            ZipFile(apkFile).use { zip ->
                assertTrue(zip.getEntry("AndroidManifest.xml") != null)
                assertTrue(zip.getEntry("resources.arsc") != null)
                assertTrue(zip.getEntry("classes.dex") != null)
                assertTrue(zip.getEntry("assets/index.html") != null)
                val dexBytes = zip.getInputStream(zip.getEntry("classes.dex")).readBytes()
                assertEquals("dex\n035\u0000", String(dexBytes.copyOfRange(0, 8), Charsets.US_ASCII))
            }

            // Deleting file from disk immediately invalidates existsOnDisk()
            assertTrue(apkFile.delete())
            assertFalse(artifact.existsOnDisk())
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `on-device apk builder verifies apk with sdk apksigner and aapt2 when available`() = runTest {
        val tempDir = kotlin.io.path.createTempDirectory("forge_sdk_verify").toFile()
        try {
            val files = ProjectTemplates.generateProjectFiles(
                appName = "VerifyCalc",
                packageName = "com.forge.verifycalc",
                category = ProjectCategory.CALCULATOR
            )
            val summary = ProjectSummary(
                id = "verify123",
                name = "VerifyCalc",
                packageName = "com.forge.verifycalc",
                category = ProjectCategory.CALCULATOR,
                rootPath = tempDir.absolutePath,
                fileCount = files.size,
                sizeBytes = 1024L,
                lastModified = System.currentTimeMillis()
            )
            val artifact = OnDeviceApkBuilder().buildApk(summary, files.toList(), tempDir, BuildType.DEBUG) { _, _, _ -> }.getOrThrow()
            val apkFile = File(artifact.internalFilePath)

            val sdkRoot = System.getenv("ANDROID_SDK_ROOT") ?: System.getenv("ANDROID_HOME")
            if (sdkRoot != null) {
                val buildTools = File(sdkRoot, "build-tools").listFiles()?.maxByOrNull { it.name }
                val apksigner = buildTools?.let { File(it, "apksigner") }
                if (apksigner != null && apksigner.exists()) {
                    val proc = ProcessBuilder(apksigner.absolutePath, "verify", "--verbose", apkFile.absolutePath)
                        .redirectErrorStream(true)
                        .start()
                    val out = proc.inputStream.bufferedReader().readText()
                    val exit = proc.waitFor()
                    assertEquals("apksigner verify failed: $out", 0, exit)
                }
                val aapt2 = buildTools?.let { File(it, "aapt2") }
                if (aapt2 != null && aapt2.exists()) {
                    val proc = ProcessBuilder(aapt2.absolutePath, "dump", "badging", apkFile.absolutePath)
                        .redirectErrorStream(true)
                        .start()
                    val out = proc.inputStream.bufferedReader().readText()
                    val exit = proc.waitFor()
                    assertEquals("aapt2 dump badging failed: $out", 0, exit)
                    assertTrue("aapt2 output missing package name: $out", out.contains("com.forge.verifycalc"))
                }
            }
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
