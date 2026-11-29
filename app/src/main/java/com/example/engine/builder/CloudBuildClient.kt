package com.example.engine.builder

import com.example.model.ApkArtifact
import com.example.model.BuildType
import com.example.model.ProjectSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Optional remote Gradle Cloud Build client for users who configure their own external Gradle build server.
 */
class CloudBuildClient {

    suspend fun buildViaCloud(
        serverUrl: String,
        authToken: String,
        timeoutSeconds: Int,
        project: ProjectSummary,
        buildsRoot: File,
        buildType: BuildType,
        onProgress: suspend (Int, String, String) -> Unit
    ): Result<ApkArtifact> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmedUrl = serverUrl.trim()
            if (trimmedUrl.isBlank() || (!trimmedUrl.startsWith("http://") && !trimmedUrl.startsWith("https://"))) {
                throw IllegalArgumentException(
                    "Invalid Cloud Build URL. Configure a valid http(s):// Gradle build endpoint in Settings, or switch to On-Device APK Compiler."
                )
            }

            onProgress(15, "Archiving project source tree...", "[CLOUD 1/4] Zipping project files for upload...")
            currentCoroutineContext().ensureActive()

            val projectDir = File(project.rootPath)
            val tempZip = File.createTempFile("forge_upload_", ".zip")
            try {
                ZipOutputStream(FileOutputStream(tempZip)).use { zos ->
                    projectDir.walkTopDown().filter { it.isFile }.forEach { f ->
                        val rel = f.relativeTo(projectDir).path.replace('\\', '/')
                        zos.putNextEntry(ZipEntry(rel))
                        f.inputStream().use { it.copyTo(zos) }
                        zos.closeEntry()
                    }
                }

                onProgress(40, "Uploading to Cloud Gradle Server...", "[CLOUD 2/4] POST $trimmedUrl (buildType=${buildType.label})...")
                currentCoroutineContext().ensureActive()

                val client = OkHttpClient.Builder()
                    .connectTimeout(15, TimeUnit.SECONDS)
                    .readTimeout(timeoutSeconds.toLong().coerceAtLeast(15L), TimeUnit.SECONDS)
                    .writeTimeout(30, TimeUnit.SECONDS)
                    .build()

                val body = MultipartBody.Builder()
                    .setType(MultipartBody.FORM)
                    .addFormDataPart("projectName", project.name)
                    .addFormDataPart("packageName", project.packageName)
                    .addFormDataPart("buildType", buildType.name.lowercase())
                    .addFormDataPart(
                        "projectZip",
                        "${project.name}.zip",
                        tempZip.asRequestBody("application/zip".toMediaType())
                    )
                    .build()

                val reqBuilder = Request.Builder().url(trimmedUrl).post(body)
                if (authToken.isNotBlank()) {
                    reqBuilder.addHeader("Authorization", "Bearer $authToken")
                }

                onProgress(70, "Waiting for remote Gradle APK output...", "[CLOUD 3/4] Compiling remotely...")
                client.newCall(reqBuilder.build()).execute().use { response ->
                    if (!response.isSuccessful) {
                        val errText = response.body?.string()?.take(400).orEmpty()
                        throw IllegalStateException("Cloud build server returned HTTP ${response.code}: $errText")
                    }
                    val bytes = response.body?.bytes()
                        ?: throw IllegalStateException("Cloud build server returned an empty body.")
                    if (bytes.size < 100 || bytes[0] != 0x50.toByte() || bytes[1] != 0x4B.toByte()) {
                        throw IllegalStateException("Remote response was not a valid APK/ZIP archive.")
                    }

                    val safeName = project.name.replace(Regex("[^A-Za-z0-9._-]"), "_")
                    val apkFileName = "${safeName}-cloud-${buildType.name.lowercase()}.apk"
                    val outDir = File(buildsRoot, project.id).apply { mkdirs() }
                    val apkFile = File(outDir, apkFileName)
                    apkFile.writeBytes(bytes)

                    val sha256 = MessageDigest.getInstance("SHA-256")
                        .digest(bytes)
                        .joinToString("") { "%02x".format(it) }

                    onProgress(100, "BUILD SUCCESSFUL!", "[CLOUD 4/4] Downloaded $apkFileName (${bytes.size} bytes)")

                    ApkArtifact(
                        id = UUID.randomUUID().toString().take(10),
                        projectId = project.id,
                        projectName = project.name,
                        packageName = project.packageName,
                        versionName = "1.0.0",
                        versionCode = 1,
                        buildType = buildType,
                        fileName = apkFileName,
                        internalFilePath = apkFile.absolutePath,
                        sizeBytes = apkFile.length(),
                        sha256 = sha256,
                        createdAt = System.currentTimeMillis()
                    )
                }
            } finally {
                tempZip.delete()
            }
        }
    }
}
