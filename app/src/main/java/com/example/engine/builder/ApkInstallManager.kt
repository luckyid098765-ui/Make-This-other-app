package com.example.engine.builder

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.model.ApkArtifact
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

sealed class InstallLaunchResult {
    data object LaunchedInstaller : InstallLaunchResult()
    data object NeedsInstallPermission : InstallLaunchResult()
    data class Failed(val reason: String) : InstallLaunchResult()
}

data class DownloadResult(
    val uriString: String,
    val displayPath: String,
    val fileName: String,
    val sizeBytes: Long
)

object ApkInstallManager {

    suspend fun saveApkToDownloads(context: Context, artifact: ApkArtifact): Result<DownloadResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val sourceFile = File(artifact.internalFilePath)
                if (!sourceFile.exists() || sourceFile.length() == 0L) {
                    throw IllegalStateException("Generated APK file not found on disk. Rebuild the APK first.")
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, artifact.fileName)
                        put(MediaStore.Downloads.MIME_TYPE, "application/vnd.android.package-archive")
                        put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/ForgeIDE")
                        put(MediaStore.Downloads.IS_PENDING, 1)
                    }
                    val resolver = context.contentResolver
                    val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                        ?: throw IllegalStateException("Failed to create entry in Android Downloads.")

                    resolver.openOutputStream(uri)?.use { out ->
                        sourceFile.inputStream().use { inp -> inp.copyTo(out) }
                    } ?: throw IllegalStateException("Could not open Downloads output stream.")

                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)

                    DownloadResult(
                        uriString = uri.toString(),
                        displayPath = "Downloads/ForgeIDE/${artifact.fileName}",
                        fileName = artifact.fileName,
                        sizeBytes = sourceFile.length()
                    )
                } else {
                    @Suppress("DEPRECATION")
                    val downloadsDir = File(
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                        "ForgeIDE"
                    ).apply { mkdirs() }
                    val destFile = File(downloadsDir, artifact.fileName)
                    sourceFile.copyTo(destFile, overwrite = true)
                    val uri = FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        destFile
                    )
                    DownloadResult(
                        uriString = uri.toString(),
                        displayPath = destFile.absolutePath,
                        fileName = artifact.fileName,
                        sizeBytes = destFile.length()
                    )
                }
            }
        }

    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun createUnknownSourcesPermissionIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    }

    fun launchPackageInstaller(context: Context, artifact: ApkArtifact): InstallLaunchResult {
        if (!canInstallPackages(context)) {
            return InstallLaunchResult.NeedsInstallPermission
        }
        val apkFile = File(artifact.internalFilePath)
        if (!apkFile.exists() || apkFile.length() == 0L) {
            return InstallLaunchResult.Failed("APK file does not exist on disk. Please rebuild the APK.")
        }

        return try {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
            InstallLaunchResult.LaunchedInstaller
        } catch (e: Exception) {
            InstallLaunchResult.Failed(e.message ?: "Failed to launch Android package installer.")
        }
    }
}
