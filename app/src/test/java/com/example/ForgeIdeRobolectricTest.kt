package com.example

import com.example.data.templates.ProjectTemplates
import com.example.engine.builder.OnDeviceApkBuilder
import com.example.engine.editor.CodeAnalyzer
import com.example.engine.editor.SyntaxHighlighter
import com.example.engine.runtime.MiniPythonInterpreter
import com.example.model.BuildType
import com.example.model.CodeLanguage
import com.example.model.DiagnosticSeverity
import com.example.model.ProjectCategory
import com.example.model.ProjectSummary
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.zip.ZipFile

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.ui.IdeViewModel
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ForgeIdeRobolectricTest {

    @Test
    fun `manual coding mode starts inactive and waits for pasted code`() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = IdeViewModel(app)
        val initial = vm.uiState.value
        assertFalse("Coding must be inactive on launch", initial.isCodingActive)
        assertNull("No active project should be auto-created", initial.activeProject)
        assertTrue("No auto-generated tabs should be open", initial.openTabs.isEmpty())

        // Blank code must keep coding disabled and not activate
        vm.updateManualCodeInput("   ")
        vm.startManualCoding()
        assertFalse(vm.uiState.value.isCodingActive)
        assertNull(vm.uiState.value.activeProject)
        assertTrue(vm.uiState.value.statusBanner?.contains("Waiting for Your Code...") == true)
    }

    @Test
    fun `manual coding mode activates only after pasted code and preserves exact code`() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = IdeViewModel(app)
        val pastedCode = """
            <html><body><h1>My Exact Code</h1></body></html>
        """.trimIndent()

        vm.updateManualProjectName("MyManualApp")
        vm.updateManualFileName("index.html")
        vm.updateManualCodeInput(pastedCode)
        vm.startManualCoding()

        // Allow viewModelScope + Room IO coroutines to complete on Robolectric main looper
        val deadline = System.currentTimeMillis() + 5000
        while (!vm.uiState.value.isCodingActive && System.currentTimeMillis() < deadline) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            Thread.sleep(25)
        }
        org.robolectric.shadows.ShadowLooper.idleMainLooper()

        val activeState = vm.uiState.value
        assertTrue("Expected coding to activate after pasted code + Start Coding", activeState.isCodingActive)
        assertEquals("MyManualApp", activeState.activeProject?.name)
        assertEquals(1, activeState.openTabs.size)
        assertEquals(pastedCode, activeState.openTabs.first().content)

        // Reset returns cleanly to Waiting state
        vm.deactivateCodingMode()
        assertFalse(vm.uiState.value.isCodingActive)
        assertNull(vm.uiState.value.activeProject)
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
            assertTrue(apkFile.exists())
            assertTrue(apkFile.length() > 1000L)

            // Verify ZIP entries
            ZipFile(apkFile).use { zip ->
                assertTrue(zip.getEntry("AndroidManifest.xml") != null)
                assertTrue(zip.getEntry("resources.arsc") != null)
                assertTrue(zip.getEntry("classes.dex") != null)
                assertTrue(zip.getEntry("assets/index.html") != null)
                val dexBytes = zip.getInputStream(zip.getEntry("classes.dex")).readBytes()
                assertEquals("dex\n035\u0000", String(dexBytes.copyOfRange(0, 8), Charsets.US_ASCII))
            }

            // Verify APK Signature Scheme v2 magic exists
            val allBytes = apkFile.readBytes()
            val magic = "APK Sig Block 42".toByteArray(Charsets.US_ASCII)
            val hasMagic = allBytes.indices.any { i ->
                i + magic.size <= allBytes.size &&
                    allBytes.copyOfRange(i, i + magic.size).contentEquals(magic)
            }
            assertTrue("APK Signing Block v2 magic missing", hasMagic)

            // If Android SDK build-tools aapt2 / apksigner exist in environment, verify with official tools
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
                    assertTrue("aapt2 output missing package name: $out", out.contains("com.forge.testcalc"))
                }
            }
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `on-device apk builder supports single manual html file without manifest on disk`() = runTest {
        val tempDir = kotlin.io.path.createTempDirectory("forge_manual_apk_test").toFile()
        try {
            val summary = ProjectSummary(
                id = "manual123",
                name = "ManualHtml",
                packageName = "com.forge.manualhtml",
                category = ProjectCategory.CUSTOM_APP,
                rootPath = tempDir.absolutePath,
                fileCount = 1,
                sizeBytes = 64L,
                lastModified = System.currentTimeMillis()
            )
            val result = OnDeviceApkBuilder().buildApk(
                project = summary,
                files = listOf("index.html" to "<html><body><h1>Manual</h1></body></html>"),
                buildsRoot = tempDir,
                buildType = BuildType.DEBUG
            ) { _, _, _ -> }

            assertTrue("Manual APK build failed: ${result.exceptionOrNull()}", result.isSuccess)
            val apkFile = File(result.getOrThrow().internalFilePath)
            ZipFile(apkFile).use { zip ->
                assertTrue(zip.getEntry("AndroidManifest.xml") != null)
                assertTrue(zip.getEntry("assets/index.html") != null)
            }
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
