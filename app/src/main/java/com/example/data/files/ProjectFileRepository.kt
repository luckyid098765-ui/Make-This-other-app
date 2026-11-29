package com.example.data.files

import android.content.Context
import android.net.Uri
import com.example.data.db.BuildArtifactDao
import com.example.data.db.BuildArtifactEntity
import com.example.data.db.ProjectDao
import com.example.data.db.ProjectEntity
import com.example.data.templates.ProjectTemplates
import com.example.model.ApkArtifact
import com.example.model.BuildType
import com.example.model.ProjectCategory
import com.example.model.ProjectNode
import com.example.model.ProjectSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class ProjectFileRepository(
    private val context: Context,
    private val projectDao: ProjectDao,
    private val buildArtifactDao: BuildArtifactDao
) {
    val projectsRoot: File
        get() = File(context.filesDir, "ForgeIDEProjects").apply { mkdirs() }

    val buildsRoot: File
        get() = File(context.filesDir, "ForgeIDEBuilds").apply { mkdirs() }

    fun observeProjects(): Flow<List<ProjectSummary>> = projectDao.observeAll().map { entities ->
        entities.mapNotNull { entity ->
            val dir = File(entity.rootPath)
            if (!dir.exists()) return@mapNotNull null
            val stats = computeDirStats(dir)
            val category = ProjectCategory.entries.firstOrNull { it.name == entity.categoryName }
                ?: ProjectCategory.CUSTOM_APP
            ProjectSummary(
                id = entity.id,
                name = entity.name,
                packageName = entity.packageName,
                category = category,
                rootPath = entity.rootPath,
                fileCount = stats.first,
                sizeBytes = stats.second,
                lastModified = entity.updatedAt
            )
        }
    }

    fun observeArtifacts(): Flow<List<ApkArtifact>> = buildArtifactDao.observeAll().map { list ->
        list.map { it.toModel() }
    }

    suspend fun ensureDefaultProjectSeeded(): String? = withContext(Dispatchers.IO) {
        val existing = projectsRoot.listFiles()?.filter { it.isDirectory } ?: emptyList()
        if (existing.isEmpty()) {
            val summary = createProject(
                name = "NeonRunner2D",
                packageName = "com.forge.neonrunner",
                category = ProjectCategory.GAME_2D
            )
            return@withContext summary.id
        }
        return@withContext null
    }

    suspend fun createProject(
        name: String,
        packageName: String,
        category: ProjectCategory
    ): ProjectSummary = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString().take(8)
        val safeFolder = name.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "App_$id" }
        val rootDir = File(projectsRoot, "${safeFolder}_$id").apply { mkdirs() }

        val files = ProjectTemplates.generateProjectFiles(name, packageName, category)
        files.forEach { (relPath, content) ->
            val target = File(rootDir, relPath)
            target.parentFile?.mkdirs()
            target.writeText(content)
        }

        val now = System.currentTimeMillis()
        projectDao.upsert(
            ProjectEntity(
                id = id,
                name = name,
                packageName = packageName,
                categoryName = category.name,
                rootPath = rootDir.absolutePath,
                createdAt = now,
                updatedAt = now
            )
        )
        val stats = computeDirStats(rootDir)
        ProjectSummary(
            id = id,
            name = name,
            packageName = packageName,
            category = category,
            rootPath = rootDir.absolutePath,
            fileCount = stats.first,
            sizeBytes = stats.second,
            lastModified = now
        )
    }

    suspend fun createManualProject(
        name: String,
        packageName: String,
        relativeFilePath: String,
        pastedCode: String
    ): ProjectSummary = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString().take(8)
        val safeFolder = name.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "Manual_$id" }
        val rootDir = File(projectsRoot, "${safeFolder}_$id").apply { mkdirs() }

        val cleanRel = relativeFilePath.trim().trimStart('/').ifBlank { "Main.kt" }
        val target = resolveSafeFile(rootDir.absolutePath, cleanRel)
        target.parentFile?.mkdirs()
        target.writeText(pastedCode)

        val now = System.currentTimeMillis()
        projectDao.upsert(
            ProjectEntity(
                id = id,
                name = name,
                packageName = packageName,
                categoryName = ProjectCategory.CUSTOM_APP.name,
                rootPath = rootDir.absolutePath,
                createdAt = now,
                updatedAt = now
            )
        )
        val stats = computeDirStats(rootDir)
        ProjectSummary(
            id = id,
            name = name,
            packageName = packageName,
            category = ProjectCategory.CUSTOM_APP,
            rootPath = rootDir.absolutePath,
            fileCount = stats.first,
            sizeBytes = stats.second,
            lastModified = now
        )
    }

    suspend fun createProjectFromFiles(
        name: String,
        packageName: String,
        category: ProjectCategory,
        files: Map<String, String>
    ): ProjectSummary = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString().take(8)
        val safeFolder = name.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "App_$id" }
        val rootDir = File(projectsRoot, "${safeFolder}_$id").apply { mkdirs() }

        files.forEach { (relPath, content) ->
            val target = resolveSafeFile(rootDir.absolutePath, relPath)
            target.parentFile?.mkdirs()
            target.writeText(content)
        }

        val now = System.currentTimeMillis()
        projectDao.upsert(
            ProjectEntity(
                id = id,
                name = name,
                packageName = packageName,
                categoryName = category.name,
                rootPath = rootDir.absolutePath,
                createdAt = now,
                updatedAt = now
            )
        )
        val stats = computeDirStats(rootDir)
        ProjectSummary(
            id = id,
            name = name,
            packageName = packageName,
            category = category,
            rootPath = rootDir.absolutePath,
            fileCount = stats.first,
            sizeBytes = stats.second,
            lastModified = now
        )
    }

    suspend fun importZipProject(
        zipUri: Uri,
        projectName: String
    ): Result<ProjectSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val id = UUID.randomUUID().toString().take(8)
            val safeName = projectName.ifBlank { "ImportedApp_$id" }
            val safeFolder = safeName.replace(Regex("[^A-Za-z0-9_-]"), "_")
            val rootDir = File(projectsRoot, "${safeFolder}_$id").apply { mkdirs() }

            val inputStream = context.contentResolver.openInputStream(zipUri)
                ?: throw IllegalStateException("Could not open selected archive.")

            var extractedCount = 0
            ZipInputStream(inputStream).use { zis ->
                var entry: ZipEntry? = zis.nextEntry
                while (entry != null) {
                    val cleanName = entry.name.replace('\\', '/').trimStart('/')
                    if (cleanName.isNotEmpty() && !cleanName.contains("..")) {
                        val outFile = File(rootDir, cleanName)
                        if (outFile.canonicalPath.startsWith(rootDir.canonicalPath)) {
                            if (entry.isDirectory) {
                                outFile.mkdirs()
                            } else {
                                outFile.parentFile?.mkdirs()
                                FileOutputStream(outFile).use { fos -> zis.copyTo(fos) }
                                extractedCount++
                            }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }

            if (extractedCount == 0) {
                rootDir.deleteRecursively()
                throw IllegalStateException("ZIP archive was empty or contained no readable files.")
            }

            // Detect package name if AndroidManifest.xml or build.gradle exists
            val detectedPkg = detectPackageName(rootDir) ?: "com.forge.imported.$id"
            val now = System.currentTimeMillis()
            projectDao.upsert(
                ProjectEntity(
                    id = id,
                    name = safeName,
                    packageName = detectedPkg,
                    categoryName = ProjectCategory.CUSTOM_APP.name,
                    rootPath = rootDir.absolutePath,
                    createdAt = now,
                    updatedAt = now
                )
            )
            val stats = computeDirStats(rootDir)
            ProjectSummary(
                id = id,
                name = safeName,
                packageName = detectedPkg,
                category = ProjectCategory.CUSTOM_APP,
                rootPath = rootDir.absolutePath,
                fileCount = stats.first,
                sizeBytes = stats.second,
                lastModified = now
            )
        }
    }

    suspend fun exportProjectZip(projectRoot: String, outputUri: Uri): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val root = File(projectRoot)
            if (!root.exists()) throw IllegalStateException("Project folder does not exist.")
            val outStream = context.contentResolver.openOutputStream(outputUri)
                ?: throw IllegalStateException("Cannot write to destination URI.")
            var bytesWritten = 0L
            ZipOutputStream(outStream).use { zos ->
                root.walkTopDown().filter { it.isFile }.forEach { file ->
                    val rel = file.relativeTo(root).path.replace('\\', '/')
                    zos.putNextEntry(ZipEntry(rel))
                    FileInputStream(file).use { fis ->
                        bytesWritten += fis.copyTo(zos)
                    }
                    zos.closeEntry()
                }
            }
            bytesWritten
        }
    }

    suspend fun deleteProject(projectId: String, rootPath: String) = withContext(Dispatchers.IO) {
        File(rootPath).deleteRecursively()
        File(buildsRoot, projectId).deleteRecursively()
        buildArtifactDao.deleteByProjectId(projectId)
        projectDao.deleteById(projectId)
    }

    suspend fun buildFileTree(rootPath: String): List<ProjectNode> = withContext(Dispatchers.IO) {
        val root = File(rootPath)
        if (!root.exists()) return@withContext emptyList()
        buildTreeChildren(root, root)
    }

    private fun buildTreeChildren(root: File, dir: File): List<ProjectNode> {
        val children = dir.listFiles() ?: return emptyList()
        return children.sortedWith(compareBy<File> { !it.isDirectory }.thenBy { it.name.lowercase() })
            .map { file ->
                val rel = file.relativeTo(root).path.replace('\\', '/')
                if (file.isDirectory) {
                    ProjectNode(
                        name = file.name,
                        relativePath = rel,
                        isDirectory = true,
                        lastModified = file.lastModified(),
                        children = buildTreeChildren(root, file)
                    )
                } else {
                    ProjectNode(
                        name = file.name,
                        relativePath = rel,
                        isDirectory = false,
                        sizeBytes = file.length(),
                        lastModified = file.lastModified()
                    )
                }
            }
    }

    suspend fun listAllFiles(rootPath: String): List<Pair<String, String>> = withContext(Dispatchers.IO) {
        val root = File(rootPath)
        if (!root.exists()) return@withContext emptyList()
        root.walkTopDown()
            .filter { it.isFile }
            .map { file ->
                val rel = file.relativeTo(root).path.replace('\\', '/')
                val content = runCatching { file.readText() }.getOrDefault("")
                rel to content
            }
            .sortedBy { it.first }
            .toList()
    }

    suspend fun readFile(rootPath: String, relativePath: String): String = withContext(Dispatchers.IO) {
        val file = resolveSafeFile(rootPath, relativePath)
        if (file.exists() && file.isFile) file.readText() else ""
    }

    suspend fun writeFile(projectId: String, rootPath: String, relativePath: String, content: String) =
        withContext(Dispatchers.IO) {
            val file = resolveSafeFile(rootPath, relativePath)
            file.parentFile?.mkdirs()
            file.writeText(content)
            projectDao.touch(projectId, System.currentTimeMillis())
        }

    suspend fun createNode(
        projectId: String,
        rootPath: String,
        parentRelativePath: String,
        name: String,
        isDirectory: Boolean,
        initialContent: String = ""
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanName = name.trim().replace('/', '_').replace('\\', '_')
            if (cleanName.isBlank()) throw IllegalArgumentException("Name cannot be empty.")
            val relPath = if (parentRelativePath.isBlank()) cleanName else "$parentRelativePath/$cleanName"
            val target = resolveSafeFile(rootPath, relPath)
            if (target.exists()) throw IllegalStateException("'$cleanName' already exists.")
            if (isDirectory) {
                target.mkdirs()
            } else {
                target.parentFile?.mkdirs()
                target.writeText(initialContent)
            }
            projectDao.touch(projectId, System.currentTimeMillis())
            relPath
        }
    }

    suspend fun renameNode(
        projectId: String,
        rootPath: String,
        relativePath: String,
        newName: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanName = newName.trim().replace('/', '_').replace('\\', '_')
            if (cleanName.isBlank()) throw IllegalArgumentException("New name cannot be empty.")
            val source = resolveSafeFile(rootPath, relativePath)
            if (!source.exists()) throw IllegalStateException("Target does not exist.")
            val dest = File(source.parentFile, cleanName)
            if (dest.exists()) throw IllegalStateException("A file or folder named '$cleanName' already exists.")
            if (!source.renameTo(dest)) throw IllegalStateException("Rename failed.")
            projectDao.touch(projectId, System.currentTimeMillis())
            dest.relativeTo(File(rootPath)).path.replace('\\', '/')
        }
    }

    suspend fun deleteNode(
        projectId: String,
        rootPath: String,
        relativePath: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val target = resolveSafeFile(rootPath, relativePath)
            if (!target.exists()) throw IllegalStateException("Target does not exist.")
            val deleted = if (target.isDirectory) target.deleteRecursively() else target.delete()
            if (!deleted) throw IllegalStateException("Failed to delete '$relativePath'.")
            projectDao.touch(projectId, System.currentTimeMillis())
        }
    }

    suspend fun saveArtifact(artifact: ApkArtifact) = withContext(Dispatchers.IO) {
        buildArtifactDao.insert(
            BuildArtifactEntity(
                id = artifact.id,
                projectId = artifact.projectId,
                projectName = artifact.projectName,
                packageName = artifact.packageName,
                versionName = artifact.versionName,
                versionCode = artifact.versionCode,
                buildType = artifact.buildType.name,
                fileName = artifact.fileName,
                internalFilePath = artifact.internalFilePath,
                sizeBytes = artifact.sizeBytes,
                sha256 = artifact.sha256,
                createdAt = artifact.createdAt,
                downloadedUri = artifact.downloadedUri,
                downloadedDisplayPath = artifact.downloadedDisplayPath
            )
        )
    }

    suspend fun markArtifactDownloaded(artifactId: String, uri: String, displayPath: String) {
        buildArtifactDao.updateDownloadInfo(artifactId, uri, displayPath)
    }

    suspend fun deleteArtifact(artifact: ApkArtifact) = withContext(Dispatchers.IO) {
        File(artifact.internalFilePath).delete()
        buildArtifactDao.deleteById(artifact.id)
    }

    private fun resolveSafeFile(rootPath: String, relativePath: String): File {
        val root = File(rootPath).canonicalFile
        val target = File(root, relativePath.trimStart('/')).canonicalFile
        require(target.path.startsWith(root.path)) { "Path escapes project root: $relativePath" }
        return target
    }

    private fun computeDirStats(dir: File): Pair<Int, Long> {
        var count = 0
        var size = 0L
        dir.walkTopDown().filter { it.isFile }.forEach {
            count++
            size += it.length()
        }
        return count to size
    }

    private fun detectPackageName(rootDir: File): String? {
        val gradle = rootDir.walkTopDown().firstOrNull { it.name == "build.gradle.kts" || it.name == "build.gradle" }
        val gradleText = gradle?.let { runCatching { it.readText() }.getOrNull() }
        if (gradleText != null) {
            Regex("""applicationId\s*=?\s*["']([a-zA-Z0-9_.]+)["']""").find(gradleText)?.let {
                return it.groupValues[1]
            }
            Regex("""namespace\s*=?\s*["']([a-zA-Z0-9_.]+)["']""").find(gradleText)?.let {
                return it.groupValues[1]
            }
        }
        val manifest = rootDir.walkTopDown().firstOrNull { it.name == "AndroidManifest.xml" }
        val manifestText = manifest?.let { runCatching { it.readText() }.getOrNull() }
        if (manifestText != null) {
            Regex("""package\s*=\s*["']([a-zA-Z0-9_.]+)["']""").find(manifestText)?.let {
                return it.groupValues[1]
            }
        }
        return null
    }

    private fun BuildArtifactEntity.toModel(): ApkArtifact = ApkArtifact(
        id = id,
        projectId = projectId,
        projectName = projectName,
        packageName = packageName,
        versionName = versionName,
        versionCode = versionCode,
        buildType = BuildType.entries.firstOrNull { it.name == buildType } ?: BuildType.DEBUG,
        fileName = fileName,
        internalFilePath = internalFilePath,
        sizeBytes = sizeBytes,
        sha256 = sha256,
        createdAt = createdAt,
        downloadedUri = downloadedUri,
        downloadedDisplayPath = downloadedDisplayPath
    )
}
