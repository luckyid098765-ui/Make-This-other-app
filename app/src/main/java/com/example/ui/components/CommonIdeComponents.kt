package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.ApkArtifact
import com.example.model.BuildState
import com.example.model.BuildType
import com.example.model.ProjectSummary
import com.example.ui.IdeViewModel
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.EmeraldSecondary
import com.example.ui.theme.IdeBorder
import com.example.ui.theme.IdeSurface
import com.example.ui.theme.IdeSurfaceElevated

@Composable
fun IdeTopHeaderBar(
    isCodingActive: Boolean,
    activeProject: ProjectSummary?,
    errorCount: Int,
    warningCount: Int,
    buildState: BuildState,
    onRunClick: () -> Unit,
    onBuildClick: () -> Unit,
    onDiagnosticsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = IdeSurface,
        tonalElevation = 2.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(if (isCodingActive && activeProject != null) EmeraldSecondary else AmberWarning)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isCodingActive && activeProject != null) activeProject.name else "ForgeIDE • Manual Mode",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isCodingActive && activeProject != null) activeProject.packageName else "Waiting for Your Code...",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isCodingActive) MaterialTheme.colorScheme.onSurfaceVariant else AmberWarning,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (errorCount > 0 || warningCount > 0) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(if (errorCount > 0) CrimsonError.copy(alpha = 0.18f) else AmberWarning.copy(alpha = 0.18f))
                            .clickable(onClick = onDiagnosticsClick)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("header_diagnostics_badge"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (errorCount > 0) Icons.Default.Error else Icons.Default.Warning,
                            contentDescription = "Code diagnostics",
                            tint = if (errorCount > 0) CrimsonError else AmberWarning,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (errorCount > 0) "$errorCount err" else "$warningCount warn",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (errorCount > 0) CrimsonError else AmberWarning,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                }

                IconButton(
                    onClick = onBuildClick,
                    enabled = isCodingActive && activeProject != null && buildState !is BuildState.Building,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("top_build_button")
                ) {
                    if (buildState is BuildState.Building) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = CyanPrimary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Build,
                            contentDescription = "Build APK",
                            tint = if (isCodingActive) CyanPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                FilledTonalButton(
                    onClick = onRunClick,
                    enabled = isCodingActive && activeProject != null,
                    modifier = Modifier
                        .height(40.dp)
                        .testTag("top_run_button"),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = EmeraldSecondary.copy(alpha = 0.22f),
                        contentColor = EmeraldSecondary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Run project",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Run", fontWeight = FontWeight.Bold)
                }
            }
            AnimatedVisibility(visible = buildState is BuildState.Building) {
                val pct = (buildState as? BuildState.Building)?.progressPercent ?: 0
                LinearProgressIndicator(
                    progress = { pct / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = CyanPrimary,
                    trackColor = IdeSurfaceElevated
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(IdeBorder)
            )
        }
    }
}

@Composable
fun BottomApkActionBar(
    isCodingActive: Boolean,
    latestArtifact: ApkArtifact?,
    buildState: BuildState,
    isDownloading: Boolean,
    hasActiveProject: Boolean,
    onBuildClick: (BuildType) -> Unit,
    onDownloadClick: (ApkArtifact) -> Unit,
    onInstallClick: (ApkArtifact) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = IdeSurfaceElevated,
        modifier = modifier
            .fillMaxWidth()
            .border(width = 1.dp, color = IdeBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (latestArtifact != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "APK ready",
                            tint = EmeraldSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column {
                            Text(
                                text = latestArtifact.fileName,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = buildString {
                                    append(IdeViewModel.formatSize(latestArtifact.sizeBytes))
                                    append(" • ")
                                    append(latestArtifact.buildType.label)
                                    if (latestArtifact.downloadedDisplayPath != null) {
                                        append(" • Saved to Downloads")
                                    }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = {
                        if (latestArtifact != null) {
                            onDownloadClick(latestArtifact)
                        } else {
                            onBuildClick(BuildType.DEBUG)
                        }
                    },
                    enabled = (latestArtifact != null || (isCodingActive && hasActiveProject)) && !isDownloading && buildState !is BuildState.Building,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("bottom_download_apk_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyanPrimary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    if (isDownloading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(
                            imageVector = if (latestArtifact != null) Icons.Default.Download else Icons.Default.Build,
                            contentDescription = "Download APK",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (latestArtifact != null) "DOWNLOAD APK" else "BUILD & DOWNLOAD APK",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (latestArtifact != null) {
                    OutlinedButton(
                        onClick = { onInstallClick(latestArtifact) },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("bottom_install_apk_button"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.InstallMobile,
                            contentDescription = "Install APK",
                            tint = EmeraldSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "INSTALL",
                            color = EmeraldSecondary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun InstallPermissionDialog(
    onGrantClick: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.Security,
                contentDescription = "Install permission",
                tint = CyanPrimary
            )
        },
        title = {
            Text("Allow APK Installation")
        },
        text = {
            Text(
                "Android requires permission to install apps compiled by ForgeIDE. Tap 'Open Settings' to enable 'Allow from this source', then return and tap INSTALL."
            )
        },
        confirmButton = {
            Button(
                onClick = onGrantClick,
                modifier = Modifier.testTag("grant_install_permission_button")
            ) {
                Text("Open Settings")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
