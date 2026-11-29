package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ApkArtifact
import com.example.model.AppIconConfig
import com.example.model.AppIconStyle
import com.example.model.DailyQuotaState
import com.example.model.IdeSettings
import com.example.model.ProjectCategory
import com.example.model.ProjectSummary
import com.example.ui.IdeViewModel
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSecondary
import com.example.ui.theme.IdeBackground
import com.example.ui.theme.IdeBorder
import com.example.ui.theme.IdeSurface
import com.example.ui.theme.IdeSurfaceElevated
import com.example.ui.theme.VioletTertiary

private val IconAccentSwatches = listOf(
    "#38BDF8" to Color(0xFF38BDF8),
    "#3FB950" to Color(0xFF3FB950),
    "#A371F7" to Color(0xFFA371F7),
    "#F59E0B" to Color(0xFFF59E0B),
    "#F43F5E" to Color(0xFFF43F5E)
)

@Composable
fun DashboardScreen(
    projects: List<ProjectSummary>,
    activeProject: ProjectSummary?,
    artifacts: List<ApkArtifact>,
    latestVerifiedArtifact: ApkArtifact?,
    apkReadyHeadline: String?,
    builderAppName: String,
    builderPackageName: String,
    builderCategory: ProjectCategory,
    builderPrompt: String,
    builderIconConfig: AppIconConfig,
    dailyQuota: DailyQuotaState,
    isGeneratingApp: Boolean,
    aiEngineNotice: String,
    lastAutoFixSummary: String?,
    settings: IdeSettings,
    isGitHubBusy: Boolean,
    onBuilderAppNameChange: (String) -> Unit,
    onBuilderPackageNameChange: (String) -> Unit,
    onBuilderCategoryChange: (ProjectCategory) -> Unit,
    onBuilderPromptChange: (String) -> Unit,
    onIconStyleChange: (AppIconStyle) -> Unit,
    onIconAccentChange: (String) -> Unit,
    onPickIconPhotoClick: () -> Unit,
    onGenerateAndBuildClick: () -> Unit,
    onOpenDownloadsTab: () -> Unit,
    onDownloadApk: (ApkArtifact) -> Unit,
    onInstallApk: (ApkArtifact) -> Unit,
    onOpenProject: (ProjectSummary) -> Unit,
    onDeleteProject: (ProjectSummary) -> Unit,
    onImportZipClick: () -> Unit,
    onPushToGitHubClick: () -> Unit,
    onOpenSettingsTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(IdeBackground),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Studio Hero Header
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(155.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .border(1.dp, IdeBorder, RoundedCornerShape(18.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_studio_hero_1795923912732),
                    contentDescription = "ForgeIDE Mobile App Builder",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    IdeBackground.copy(alpha = 0.95f),
                                    IdeBackground.copy(alpha = 0.78f),
                                    Color.Transparent
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(EmeraldSecondary)
                            )
                            Text(
                                text = "MOBILE APP BUILDER",
                                style = MaterialTheme.typography.labelMedium,
                                color = EmeraldSecondary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Surface(
                            color = IdeSurfaceElevated.copy(alpha = 0.92f),
                            shape = RoundedCornerShape(99.dp),
                            modifier = Modifier.border(
                                1.dp,
                                if (dailyQuota.canGenerate) CyanPrimary else AmberWarning,
                                RoundedCornerShape(99.dp)
                            )
                        ) {
                            Text(
                                text = "Free Builds: ${dailyQuota.remainingToday}/${dailyQuota.dailyLimit} left today",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (dailyQuota.canGenerate) CyanPrimary else AmberWarning,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Column {
                        Text(
                            text = "Build & Install Android APKs on Your Phone",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "No PC required • 3 free apps/day • On-device & GitHub Actions APK compiler",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Verified APK Ready Banner (Only shown when verified APK exists on disk)
        if (apkReadyHeadline != null && latestVerifiedArtifact != null && latestVerifiedArtifact.existsOnDisk()) {
            item {
                Surface(
                    color = EmeraldContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, EmeraldSecondary, RoundedCornerShape(16.dp))
                        .testTag("dashboard_apk_ready_card")
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldSecondary)
                                Text(
                                    text = apkReadyHeadline,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = EmeraldSecondary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Text(
                            text = "${latestVerifiedArtifact.fileName} • ${IdeViewModel.formatSize(latestVerifiedArtifact.sizeBytes)} • Verified SHA-256",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onDownloadApk(latestVerifiedArtifact) },
                                modifier = Modifier.weight(1f).height(46.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary)
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("DOWNLOAD APK", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { onInstallApk(latestVerifiedArtifact) },
                                modifier = Modifier.height(46.dp)
                            ) {
                                Icon(Icons.Default.InstallMobile, contentDescription = null, tint = EmeraldSecondary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("INSTALL", color = EmeraldSecondary, fontWeight = FontWeight.Bold)
                            }
                            TextButton(onClick = onOpenDownloadsTab) {
                                Text("Downloads Tab", color = CyanPrimary)
                            }
                        }
                    }
                }
            }
        }

        // Transparent AI / Platform Limitations Notice
        item {
            Surface(
                color = IdeSurface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, AmberWarning.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(Icons.Default.Info, contentDescription = null, tint = AmberWarning, modifier = Modifier.size(18.dp))
                    Text(
                        text = aiEngineNotice,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // App Builder Form Card
        item {
            Surface(
                color = IdeSurface,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, IdeBorder, RoundedCornerShape(16.dp))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = CyanPrimary)
                        Text("Create & Build New Android App", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = builderAppName,
                            onValueChange = onBuilderAppNameChange,
                            label = { Text("App Name") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("builder_app_name_input")
                        )
                        OutlinedTextField(
                            value = builderPackageName,
                            onValueChange = onBuilderPackageNameChange,
                            label = { Text("Package Name") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("builder_package_name_input")
                        )
                    }

                    Text("App / Game Template Type", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(ProjectCategory.entries) { cat ->
                            FilterChip(
                                selected = cat == builderCategory,
                                onClick = { onBuilderCategoryChange(cat) },
                                label = { Text(cat.title) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = builderPrompt,
                        onValueChange = onBuilderPromptChange,
                        label = { Text("App Features / Prompt") },
                        placeholder = { Text("Describe screens, game rules, or custom features...") },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth().testTag("builder_prompt_input")
                    )

                    // App Icon Customizer
                    Text("App Icon Customization", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(AppIconStyle.entries) { style ->
                            FilterChip(
                                selected = builderIconConfig.style == style,
                                onClick = { onIconStyleChange(style) },
                                label = { Text(style.label) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconAccentSwatches.forEach { (hex, color) ->
                                val selected = builderIconConfig.accentHex.equals(hex, ignoreCase = true)
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                        .border(
                                            width = if (selected) 3.dp else 1.dp,
                                            color = if (selected) Color.White else IdeBorder,
                                            shape = CircleShape
                                        )
                                        .clickable { onIconAccentChange(hex) }
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = onPickIconPhotoClick,
                            modifier = Modifier.height(42.dp).testTag("builder_pick_icon_photo_btn")
                        ) {
                            Icon(Icons.Default.Image, contentDescription = "Pick custom icon image", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (builderIconConfig.customImageUri != null) "Photo Set" else "Pick Icon Photo")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onGenerateAndBuildClick,
                            enabled = !isGeneratingApp && dailyQuota.canGenerate,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("generate_build_apk_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldSecondary, contentColor = IdeBackground),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            if (isGeneratingApp) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = IdeBackground)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Generating & Building...", fontWeight = FontWeight.Bold)
                            } else {
                                Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (dailyQuota.canGenerate) "GENERATE & BUILD APK" else "DAILY LIMIT (3/3) REACHED",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = onImportZipClick,
                            modifier = Modifier.height(50.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.UploadFile, contentDescription = "Import ZIP", modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("ZIP")
                        }
                    }

                    if (!lastAutoFixSummary.isNullOrBlank()) {
                        Text(
                            text = "Auto-Fix Applied: $lastAutoFixSummary",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldSecondary
                        )
                    }
                }
            }
        }

        // GitHub Actions Quick Integration Card
        item {
            Surface(
                color = IdeSurface,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, IdeBorder, RoundedCornerShape(14.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("GitHub & Actions CI/CD", style = MaterialTheme.typography.titleMedium, color = CyanPrimary)
                        TextButton(onClick = onOpenSettingsTab) { Text("Configure") }
                    }
                    val hasRepo = settings.githubOwner.isNotBlank() && settings.githubRepo.isNotBlank() && settings.githubToken.isNotBlank()
                    Text(
                        text = if (hasRepo) {
                            "Target Repo: ${settings.githubOwner}/${settings.githubRepo} (${settings.githubBranch})"
                        } else {
                            "Add your GitHub username, repo, and PAT ('repo' + 'workflow' scopes) in Settings to push source code and build APKs with GitHub Actions."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = if (hasRepo) onPushToGitHubClick else onOpenSettingsTab,
                            enabled = !isGitHubBusy && activeProject != null,
                            modifier = Modifier.weight(1f).height(44.dp)
                        ) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (hasRepo) "Push & Build on GitHub" else "Set Up GitHub Integration")
                        }
                    }
                }
            }
        }

        // Studio Metrics
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile("Free Today", "${dailyQuota.remainingToday}/${dailyQuota.dailyLimit}", CyanPrimary, Modifier.weight(1f))
                MetricTile("Projects", "${projects.size}", EmeraldSecondary, Modifier.weight(1f))
                MetricTile("Verified APKs", "${artifacts.count { it.existsOnDisk() }}", VioletTertiary, Modifier.weight(1f))
            }
        }

        // Projects List
        if (projects.isNotEmpty()) {
            item {
                Text(
                    text = "Generated & Saved Apps",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            items(projects, key = { it.id }) { proj ->
                val isActive = activeProject?.id == proj.id
                Surface(
                    color = if (isActive) IdeSurfaceElevated else IdeSurface,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = 1.dp,
                            color = if (isActive) CyanPrimary else IdeBorder,
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable { onOpenProject(proj) }
                        .testTag("project_card_${proj.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Android, contentDescription = null, tint = CyanPrimary)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = proj.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${proj.packageName} • ${proj.category.title} • ${proj.fileCount} files",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { onOpenProject(proj) }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.FolderOpen, contentDescription = "Open project", tint = CyanPrimary)
                        }
                        IconButton(onClick = { onDeleteProject(proj) }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete project", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricTile(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Surface(
        color = IdeSurface,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.border(1.dp, IdeBorder, RoundedCornerShape(12.dp))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = value, style = MaterialTheme.typography.titleMedium, color = accent, fontWeight = FontWeight.Bold)
        }
    }
}
