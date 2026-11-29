package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.model.BuildMode
import com.example.model.GitHubWorkflowRunSummary
import com.example.model.IdeSettings
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.EmeraldSecondary
import com.example.ui.theme.IdeBackground
import com.example.ui.theme.IdeBorder
import com.example.ui.theme.IdeSurface
import com.example.ui.theme.IdeSurfaceElevated

@Composable
fun SettingsScreen(
    settings: IdeSettings,
    aiEngineNotice: String,
    isGitHubBusy: Boolean,
    githubStatusMessage: String?,
    githubWorkflowRuns: List<GitHubWorkflowRunSummary>,
    onUpdateSettings: ((IdeSettings) -> IdeSettings) -> Unit,
    onVerifyGitHub: () -> Unit,
    onCreateGitHubRepo: () -> Unit,
    onPushToGitHub: () -> Unit,
    onRefreshGitHubRuns: () -> Unit,
    onDownloadGitHubArtifact: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(IdeBackground),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text("IDE, GitHub & API Settings", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)
        }

        // GitHub Repository & Actions Integration
        item {
            Surface(
                color = IdeSurface,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, IdeBorder, RoundedCornerShape(14.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("GitHub & GitHub Actions APK Builds", style = MaterialTheme.typography.titleMedium, color = CyanPrimary)
                    Text(
                        text = "Store generated Android source code in GitHub and compile release/debug APKs automatically via .github/workflows/android-apk.yml.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = settings.githubOwner,
                            onValueChange = { v -> onUpdateSettings { it.copy(githubOwner = v) } },
                            label = { Text("GitHub Username / Org") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("settings_github_owner")
                        )
                        OutlinedTextField(
                            value = settings.githubRepo,
                            onValueChange = { v -> onUpdateSettings { it.copy(githubRepo = v) } },
                            label = { Text("Repository") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("settings_github_repo")
                        )
                    }

                    OutlinedTextField(
                        value = settings.githubBranch,
                        onValueChange = { v -> onUpdateSettings { it.copy(githubBranch = v) } },
                        label = { Text("Branch (default: main)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = settings.githubToken,
                        onValueChange = { v -> onUpdateSettings { it.copy(githubToken = v) } },
                        label = { Text("GitHub Personal Access Token (PAT)") },
                        placeholder = { Text("ghp_... or github_pat_...") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("settings_github_token")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onVerifyGitHub,
                            enabled = !isGitHubBusy,
                            modifier = Modifier.weight(1f).height(46.dp)
                        ) {
                            Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Verify")
                        }
                        OutlinedButton(
                            onClick = onCreateGitHubRepo,
                            enabled = !isGitHubBusy,
                            modifier = Modifier.weight(1f).height(46.dp)
                        ) {
                            Icon(Icons.Default.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Create Repo")
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onPushToGitHub,
                            enabled = !isGitHubBusy,
                            modifier = Modifier.weight(1f).height(46.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldSecondary, contentColor = IdeBackground)
                        ) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Push & Run Actions", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onRefreshGitHubRuns,
                            enabled = !isGitHubBusy,
                            modifier = Modifier.height(46.dp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh Runs", modifier = Modifier.size(18.dp))
                        }
                    }

                    if (!githubStatusMessage.isNullOrBlank()) {
                        Surface(
                            color = IdeSurfaceElevated,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = githubStatusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = CyanPrimary,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    if (githubWorkflowRuns.isNotEmpty()) {
                        Text("Recent GitHub Actions Builds", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                        githubWorkflowRuns.take(4).forEach { run ->
                            Surface(
                                color = IdeSurfaceElevated,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth().border(1.dp, IdeBorder, RoundedCornerShape(10.dp))
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "${run.name} • ${run.status} (${run.conclusion ?: "running"})",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (run.conclusion == "success") EmeraldSecondary else AmberWarning
                                    )
                                    run.artifacts.forEach { art ->
                                        Button(
                                            onClick = { onDownloadGitHubArtifact(art.archiveDownloadUrl) },
                                            modifier = Modifier.fillMaxWidth().height(42.dp)
                                        ) {
                                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Pull APK Artifact: ${art.name}")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // API Keys & Permissions Setup Instructions
        item {
            Surface(
                color = IdeSurface,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, IdeBorder, RoundedCornerShape(14.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("API & GitHub Setup Instructions", style = MaterialTheme.typography.titleMedium, color = CyanPrimary)
                    Text(
                        text = "• Google AI / Gemini: $aiEngineNotice",
                        style = MaterialTheme.typography.bodySmall,
                        color = AmberWarning
                    )
                    Text(
                        text = "• GitHub PAT Permissions: Create a GitHub token at github.com/settings/tokens with 'repo' and 'workflow' scopes so ForgeIDE can push generated projects and trigger GitHub Actions APK builds.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "• Daily Free Builds: Up to 3 complete app generations per day are enabled locally at zero cost (unlimited manual edits & APK rebuilds).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Editor Preferences
        item {
            Surface(
                color = IdeSurface,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, IdeBorder, RoundedCornerShape(14.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Code Editor", style = MaterialTheme.typography.titleMedium, color = CyanPrimary)

                    Column {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Font Size", style = MaterialTheme.typography.bodyMedium)
                            Text("${settings.editorFontSizeSp.toInt()} sp", style = MaterialTheme.typography.labelMedium, color = CyanPrimary)
                        }
                        Slider(
                            value = settings.editorFontSizeSp,
                            onValueChange = { v -> onUpdateSettings { it.copy(editorFontSizeSp = v) } },
                            valueRange = 10f..20f,
                            steps = 9
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Tab Indentation Width", style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(2, 4, 8).forEach { w ->
                                FilterChip(
                                    selected = settings.tabWidth == w,
                                    onClick = { onUpdateSettings { it.copy(tabWidth = w) } },
                                    label = { Text("$w") }
                                )
                            }
                        }
                    }

                    SettingToggleRow(
                        title = "Auto-Save Project Files",
                        subtitle = "Automatically saves edits to storage after 550ms",
                        checked = settings.autoSaveEnabled,
                        onCheckedChange = { c -> onUpdateSettings { it.copy(autoSaveEnabled = c) } }
                    )
                    SettingToggleRow(
                        title = "Show Line Numbers",
                        subtitle = "Display synchronized line-number & error gutter",
                        checked = settings.showLineNumbers,
                        onCheckedChange = { c -> onUpdateSettings { it.copy(showLineNumbers = c) } }
                    )
                    SettingToggleRow(
                        title = "Word Wrap",
                        subtitle = "Wrap long lines inside the viewport",
                        checked = settings.wordWrap,
                        onCheckedChange = { c -> onUpdateSettings { it.copy(wordWrap = c) } }
                    )
                }
            }
        }

        // Build Engine Selection
        item {
            Surface(
                color = IdeSurface,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, IdeBorder, RoundedCornerShape(14.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("APK Build Engine", style = MaterialTheme.typography.titleMedium, color = CyanPrimary)

                    BuildMode.entries.forEach { mode ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onUpdateSettings { it.copy(buildMode = mode) } }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = settings.buildMode == mode,
                                onClick = { onUpdateSettings { it.copy(buildMode = mode) } }
                            )
                            Column {
                                Text(mode.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text(mode.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }

                    if (settings.buildMode == BuildMode.CLOUD_GRADLE) {
                        OutlinedTextField(
                            value = settings.cloudBuildUrl,
                            onValueChange = { url -> onUpdateSettings { it.copy(cloudBuildUrl = url) } },
                            label = { Text("Cloud Gradle Build Server URL") },
                            placeholder = { Text("https://build.example.com/api/build-apk") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_cloud_url_input")
                        )
                        OutlinedTextField(
                            value = settings.cloudBuildToken,
                            onValueChange = { tok -> onUpdateSettings { it.copy(cloudBuildToken = tok) } },
                            label = { Text("Optional Bearer Auth Token") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Column {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Build Timeout", style = MaterialTheme.typography.bodyMedium)
                            Text("${settings.buildTimeoutSeconds}s", style = MaterialTheme.typography.labelMedium, color = CyanPrimary)
                        }
                        Slider(
                            value = settings.buildTimeoutSeconds.toFloat(),
                            onValueChange = { v -> onUpdateSettings { it.copy(buildTimeoutSeconds = v.toInt()) } },
                            valueRange = 15f..180f
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
