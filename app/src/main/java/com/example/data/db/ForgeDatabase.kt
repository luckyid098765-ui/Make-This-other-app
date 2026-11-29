package com.example.data.db

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val packageName: String,
    val categoryName: String,
    val rootPath: String,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(tableName = "build_artifacts")
data class BuildArtifactEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val projectName: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Int,
    val buildType: String,
    val fileName: String,
    val internalFilePath: String,
    val sizeBytes: Long,
    val sha256: String,
    val createdAt: Long,
    val downloadedUri: String? = null,
    val downloadedDisplayPath: String? = null
)

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("UPDATE projects SET updatedAt = :updatedAt WHERE id = :id")
    suspend fun touch(id: String, updatedAt: Long)
}

@Dao
interface BuildArtifactDao {
    @Query("SELECT * FROM build_artifacts ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<BuildArtifactEntity>>

    @Query("SELECT * FROM build_artifacts WHERE projectId = :projectId ORDER BY createdAt DESC")
    fun observeForProject(projectId: String): Flow<List<BuildArtifactEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: BuildArtifactEntity)

    @Query("UPDATE build_artifacts SET downloadedUri = :uri, downloadedDisplayPath = :displayPath WHERE id = :id")
    suspend fun updateDownloadInfo(id: String, uri: String, displayPath: String)

    @Query("DELETE FROM build_artifacts WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM build_artifacts WHERE projectId = :projectId")
    suspend fun deleteByProjectId(projectId: String)
}

@Database(
    entities = [ProjectEntity::class, BuildArtifactEntity::class],
    version = 1,
    exportSchema = false
)
abstract class ForgeDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun buildArtifactDao(): BuildArtifactDao

    companion object {
        @Volatile
        private var instance: ForgeDatabase? = null

        fun getInstance(context: Context): ForgeDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ForgeDatabase::class.java,
                    "forge_ide.db"
                ).build().also { instance = it }
            }
        }
    }
}
