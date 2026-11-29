package com.example.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.BuildMode
import com.example.model.DailyQuotaState
import com.example.model.IdeSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Context.dataStore by preferencesDataStore(name = "forge_ide_settings")

class IdePreferencesRepository(private val context: Context) {

    private object Keys {
        val FONT_SIZE = floatPreferencesKey("editor_font_size")
        val TAB_WIDTH = intPreferencesKey("tab_width")
        val AUTO_SAVE = booleanPreferencesKey("auto_save_enabled")
        val LINE_NUMBERS = booleanPreferencesKey("show_line_numbers")
        val WORD_WRAP = booleanPreferencesKey("word_wrap")
        val BUILD_MODE = stringPreferencesKey("build_mode")
        val CLOUD_URL = stringPreferencesKey("cloud_build_url")
        val CLOUD_TOKEN = stringPreferencesKey("cloud_build_token")
        val BUILD_TIMEOUT = intPreferencesKey("build_timeout_seconds")
        val LAST_PROJECT_ID = stringPreferencesKey("last_project_id")
        val GITHUB_OWNER = stringPreferencesKey("github_owner")
        val GITHUB_REPO = stringPreferencesKey("github_repo")
        val GITHUB_BRANCH = stringPreferencesKey("github_branch")
        val GITHUB_TOKEN = stringPreferencesKey("github_token")
        val QUOTA_DATE = stringPreferencesKey("daily_quota_date")
        val QUOTA_USED = intPreferencesKey("daily_quota_used")
    }

    val settingsFlow: Flow<IdeSettings> = context.dataStore.data.map { prefs ->
        val modeName = prefs[Keys.BUILD_MODE] ?: BuildMode.ON_DEVICE.name
        val mode = BuildMode.entries.firstOrNull { it.name == modeName } ?: BuildMode.ON_DEVICE
        IdeSettings(
            editorFontSizeSp = prefs[Keys.FONT_SIZE] ?: 13f,
            tabWidth = prefs[Keys.TAB_WIDTH] ?: 4,
            autoSaveEnabled = prefs[Keys.AUTO_SAVE] ?: true,
            showLineNumbers = prefs[Keys.LINE_NUMBERS] ?: true,
            wordWrap = prefs[Keys.WORD_WRAP] ?: false,
            buildMode = mode,
            cloudBuildUrl = prefs[Keys.CLOUD_URL] ?: "",
            cloudBuildToken = prefs[Keys.CLOUD_TOKEN] ?: "",
            buildTimeoutSeconds = prefs[Keys.BUILD_TIMEOUT] ?: 60,
            githubOwner = prefs[Keys.GITHUB_OWNER] ?: "",
            githubRepo = prefs[Keys.GITHUB_REPO] ?: "",
            githubBranch = prefs[Keys.GITHUB_BRANCH] ?: "main",
            githubToken = prefs[Keys.GITHUB_TOKEN] ?: ""
        )
    }

    val lastProjectIdFlow: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[Keys.LAST_PROJECT_ID]
    }

    val dailyQuotaFlow: Flow<DailyQuotaState> = context.dataStore.data.map { prefs ->
        val today = todayDateKey()
        val storedDate = prefs[Keys.QUOTA_DATE] ?: today
        val used = if (storedDate == today) (prefs[Keys.QUOTA_USED] ?: 0) else 0
        DailyQuotaState(dateKey = today, usedToday = used, dailyLimit = FREE_DAILY_GENERATION_LIMIT)
    }

    suspend fun consumeDailyGeneration(): Boolean {
        var allowed = false
        val today = todayDateKey()
        context.dataStore.edit { prefs ->
            val storedDate = prefs[Keys.QUOTA_DATE] ?: today
            val currentUsed = if (storedDate == today) (prefs[Keys.QUOTA_USED] ?: 0) else 0
            if (currentUsed < FREE_DAILY_GENERATION_LIMIT) {
                prefs[Keys.QUOTA_DATE] = today
                prefs[Keys.QUOTA_USED] = currentUsed + 1
                allowed = true
            }
        }
        return allowed
    }

    suspend fun updateSettings(transform: (IdeSettings) -> IdeSettings) {
        context.dataStore.edit { prefs ->
            val currentModeName = prefs[Keys.BUILD_MODE] ?: BuildMode.ON_DEVICE.name
            val current = IdeSettings(
                editorFontSizeSp = prefs[Keys.FONT_SIZE] ?: 13f,
                tabWidth = prefs[Keys.TAB_WIDTH] ?: 4,
                autoSaveEnabled = prefs[Keys.AUTO_SAVE] ?: true,
                showLineNumbers = prefs[Keys.LINE_NUMBERS] ?: true,
                wordWrap = prefs[Keys.WORD_WRAP] ?: false,
                buildMode = BuildMode.entries.firstOrNull { it.name == currentModeName } ?: BuildMode.ON_DEVICE,
                cloudBuildUrl = prefs[Keys.CLOUD_URL] ?: "",
                cloudBuildToken = prefs[Keys.CLOUD_TOKEN] ?: "",
                buildTimeoutSeconds = prefs[Keys.BUILD_TIMEOUT] ?: 60,
                githubOwner = prefs[Keys.GITHUB_OWNER] ?: "",
                githubRepo = prefs[Keys.GITHUB_REPO] ?: "",
                githubBranch = prefs[Keys.GITHUB_BRANCH] ?: "main",
                githubToken = prefs[Keys.GITHUB_TOKEN] ?: ""
            )
            val updated = transform(current)
            prefs[Keys.FONT_SIZE] = updated.editorFontSizeSp
            prefs[Keys.TAB_WIDTH] = updated.tabWidth
            prefs[Keys.AUTO_SAVE] = updated.autoSaveEnabled
            prefs[Keys.LINE_NUMBERS] = updated.showLineNumbers
            prefs[Keys.WORD_WRAP] = updated.wordWrap
            prefs[Keys.BUILD_MODE] = updated.buildMode.name
            prefs[Keys.CLOUD_URL] = updated.cloudBuildUrl
            prefs[Keys.CLOUD_TOKEN] = updated.cloudBuildToken
            prefs[Keys.BUILD_TIMEOUT] = updated.buildTimeoutSeconds
            prefs[Keys.GITHUB_OWNER] = updated.githubOwner
            prefs[Keys.GITHUB_REPO] = updated.githubRepo
            prefs[Keys.GITHUB_BRANCH] = updated.githubBranch
            prefs[Keys.GITHUB_TOKEN] = updated.githubToken
        }
    }

    suspend fun setLastProjectId(projectId: String?) {
        context.dataStore.edit { prefs ->
            if (projectId == null) prefs.remove(Keys.LAST_PROJECT_ID)
            else prefs[Keys.LAST_PROJECT_ID] = projectId
        }
    }

    private fun todayDateKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    companion object {
        const val FREE_DAILY_GENERATION_LIMIT = 3
    }
}
