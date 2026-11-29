package com.example.engine.builder

import android.util.Xml
import com.example.engine.editor.CodeAnalyzer
import com.example.engine.runtime.AndroidXmlPreviewParser
import com.example.model.ApkArtifact
import com.example.model.BuildType
import com.example.model.DiagnosticSeverity
import com.example.model.ProjectSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.StringReader
import java.security.MessageDigest
import java.util.UUID

class OnDeviceApkBuilder {

    suspend fun buildApk(
        project: ProjectSummary,
        files: List<Pair<String, String>>,
        buildsRoot: File,
        buildType: BuildType,
        onProgress: suspend (percent: Int, step: String, logLine: String) -> Unit
    ): Result<ApkArtifact> = withContext(Dispatchers.IO) {
        runCatching {
            val ctx = currentCoroutineContext()
            onProgress(5, "Validating project structure...", "[1/6] Running static analyzer on ${files.size} project files...")
            ctx.ensureActive()

            val diagnostics = CodeAnalyzer.validateProject(files)
            val errors = diagnostics.filter { it.severity == DiagnosticSeverity.ERROR }
            if (errors.isNotEmpty()) {
                val first = errors.first()
                throw IllegalStateException(
                    "Compilation aborted: ${errors.size} error(s) detected.\nFirst error in ${first.filePath}:${first.line} -> ${first.message}"
                )
            }
            delay(150)

            onProgress(20, "Parsing AndroidManifest & Gradle config...", "[2/6] Resolving packageId, version, and permissions...")
            ctx.ensureActive()
            val manifestText = files.firstOrNull { it.first.endsWith("AndroidManifest.xml") }?.second
            val gradleText = files.firstOrNull { it.first.endsWith("build.gradle.kts") || it.first.endsWith("build.gradle") }?.second.orEmpty()

            val packageName = Regex("""applicationId\s*=?\s*["']([a-zA-Z0-9_.]+)["']""").find(gradleText)?.groupValues?.get(1)
                ?: project.packageName
            val versionCode = Regex("""versionCode\s*=?\s*(\d+)""").find(gradleText)?.groupValues?.get(1)?.toIntOrNull() ?: 1
            val versionName = Regex("""versionName\s*=?\s*["']([^"']+)["']""").find(gradleText)?.groupValues?.get(1) ?: "1.0.0"

            val permissions = if (manifestText != null) parseManifestPermissions(manifestText) else emptyList()
            val stringsXml = files.firstOrNull { it.first.endsWith("strings.xml") }?.second
            val colorsXml = files.firstOrNull { it.first.endsWith("colors.xml") }?.second
            val (stringsMap, colorsMap) = AndroidXmlPreviewParser.parseResources(stringsXml, colorsXml)
            val resolvedAppName = stringsMap["app_name"] ?: project.name

            onProgress(38, "Compiling binary AndroidManifest & resources.arsc...", "[3/6] Encoding AXML manifest and resource table for $packageName...")
            ctx.ensureActive()
            val binaryManifest = BinaryManifestAndArsc.buildBinaryManifest(
                packageName = packageName,
                versionCode = versionCode,
                versionName = versionName,
                permissions = permissions
            )
            val resourcesArsc = BinaryManifestAndArsc.buildResourcesArsc(
                packageName = packageName,
                appName = resolvedAppName
            )
            delay(150)

            onProgress(56, "Generating Dalvik classes.dex bytecode...", "[4/6] Assembling DEX 035 bytecode for $packageName.MainActivity...")
            ctx.ensureActive()
            val classesDex = DexGenerator.buildMainActivityDex(packageName)
            delay(150)

            onProgress(74, "Packaging assets and layouts...", "[5/6] Collecting project assets and layout definitions...")
            ctx.ensureActive()
            val entries = mutableListOf<ApkSignerV2.ZipEntryInput>()
            entries.add(ApkSignerV2.ZipEntryInput("AndroidManifest.xml", binaryManifest))
            entries.add(ApkSignerV2.ZipEntryInput("resources.arsc", resourcesArsc, storeUncompressed = true))
            entries.add(ApkSignerV2.ZipEntryInput("classes.dex", classesDex))

            // Include user's assets/ files or root HTML/JS/CSS files directly into APK assets/
            val assetFiles = files.filter { it.first.contains("/assets/") }
            var hasIndexHtml = false
            assetFiles.forEach { (relPath, content) ->
                val assetSubPath = relPath.substringAfter("/assets/").trimStart('/')
                if (assetSubPath == "index.html") hasIndexHtml = true
                entries.add(ApkSignerV2.ZipEntryInput("assets/$assetSubPath", content.toByteArray(Charsets.UTF_8)))
            }
            if (!hasIndexHtml) {
                val rootHtml = files.firstOrNull { it.first.endsWith(".html", ignoreCase = true) || it.first.endsWith(".htm", ignoreCase = true) }
                if (rootHtml != null) {
                    hasIndexHtml = true
                    entries.add(ApkSignerV2.ZipEntryInput("assets/index.html", rootHtml.second.toByteArray(Charsets.UTF_8)))
                }
            }

            // If project doesn't provide HTML, compile activity_main.xml or show package summary
            if (!hasIndexHtml) {
                val layoutXml = files.firstOrNull { it.first.endsWith(".xml") && !it.first.endsWith("AndroidManifest.xml") && !it.first.endsWith("strings.xml") && !it.first.endsWith("colors.xml") }?.second
                val htmlFallback = if (layoutXml != null) {
                    val parsed = AndroidXmlPreviewParser.parseLayout(layoutXml, stringsMap, colorsMap)
                    parsed.fold(
                        onSuccess = { AndroidXmlPreviewParser.renderNodeToHtml(it, resolvedAppName) },
                        onFailure = { "<html><body style='background:#0d1117;color:#f0f6fc;font-family:sans-serif;padding:24px'><h2>$resolvedAppName</h2></body></html>" }
                    )
                } else {
                    "<html><body style='background:#0d1117;color:#f0f6fc;font-family:sans-serif;padding:24px'><h2>$resolvedAppName</h2></body></html>"
                }
                entries.add(ApkSignerV2.ZipEntryInput("assets/index.html", htmlFallback.toByteArray(Charsets.UTF_8)))
            }

            onProgress(90, "Zipaligning & APK v2 signing (${buildType.label})...", "[6/6] Computing SHA-256 chunks and writing APK Signing Block v2...")
            ctx.ensureActive()

            val safeName = project.name.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val suffix = if (buildType == BuildType.RELEASE) "release" else "debug"
            val apkFileName = "${safeName}-v${versionName}-${suffix}.apk"
            val outDir = File(buildsRoot, project.id).apply { mkdirs() }
            val apkFile = File(outDir, apkFileName)

            ApkSignerV2.buildAndSignApk(entries, apkFile)

            if (!apkFile.exists() || apkFile.length() < 1000L) {
                throw IllegalStateException("APK verification failed: output file missing or empty.")
            }
            java.util.zip.ZipFile(apkFile).use { zip ->
                checkNotNull(zip.getEntry("AndroidManifest.xml")) { "APK verification failed: missing AndroidManifest.xml" }
                checkNotNull(zip.getEntry("resources.arsc")) { "APK verification failed: missing resources.arsc" }
                checkNotNull(zip.getEntry("classes.dex")) { "APK verification failed: missing classes.dex" }
            }

            val sha256 = MessageDigest.getInstance("SHA-256")
                .digest(apkFile.readBytes())
                .joinToString("") { "%02x".format(it) }

            onProgress(100, "APK BUILD SUCCESSFUL – READY TO DOWNLOAD!", "[DONE] Verified $apkFileName (${apkFile.length()} bytes) | SHA-256: ${sha256.take(16)}...")

            ApkArtifact(
                id = UUID.randomUUID().toString().take(10),
                projectId = project.id,
                projectName = resolvedAppName,
                packageName = packageName,
                versionName = versionName,
                versionCode = versionCode,
                buildType = buildType,
                fileName = apkFileName,
                internalFilePath = apkFile.absolutePath,
                sizeBytes = apkFile.length(),
                sha256 = sha256,
                createdAt = System.currentTimeMillis()
            )
        }
    }

    private fun parseManifestPermissions(manifestXml: String): List<String> {
        val perms = mutableListOf<String>()
        runCatching {
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            parser.setInput(StringReader(manifestXml))
            var ev = parser.eventType
            while (ev != XmlPullParser.END_DOCUMENT) {
                if (ev == XmlPullParser.START_TAG && parser.name == "uses-permission") {
                    for (i in 0 until parser.attributeCount) {
                        if (parser.getAttributeName(i).endsWith("name")) {
                            perms.add(parser.getAttributeValue(i))
                        }
                    }
                }
                ev = parser.next()
            }
        }
        return perms
    }
}
