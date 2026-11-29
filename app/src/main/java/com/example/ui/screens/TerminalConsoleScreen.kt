package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.ApkArtifact
import com.example.model.BuildState
import com.example.model.BuildType
import com.example.model.ProjectSummary
import com.example.model.TerminalEntry
import com.example.model.TerminalLevel
import com.example.ui.IdeViewModel
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSecondary
import com.example.ui.theme.IdeBackground
import com.example.ui.theme.IdeBorder
import com.example.ui.theme.IdeSurface
import com.example.ui.theme.IdeSurfaceElevated
import com.example.ui.theme.JetBrainsMonoFamily

@Composable
fun TerminalConsoleScreen(
    activeProject: ProjectSummary?,
    selectedBuildType: BuildType,
    buildState: BuildState,
    buildLogs: List<String>,
    terminalLogs: List<TerminalEntry>,
    onSelectBuildType: (BuildType) -> Unit,
    onStartBuild: (BuildType) -> Unit,
    onCancelBuild: () -> Unit,
    onDownloadApk: (ApkArtifact) -> Unit,
    onInstallApk: (ApkArtifact) -> Unit,
    onRunTerminalCommand: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedSubTab by remember { mutableIntStateOf(0) } // 0 = Build Console, 1 = Terminal

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(IdeBackground)
    ) {
        TabRow(selectedTabIndex = selectedSubTab, containerColor = IdeSurface) {
            Tab(
                selected = selectedSubTab == 0,
                onClick = { selectedSubTab = 0 },
                text = { Text("Build Console") },
                icon = { Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
            Tab(
                selected = selectedSubTab == 1,
                onClick = { selectedSubTab = 1 },
                text = { Text("Terminal") },
                icon = { Icon(Icons.Default.Terminal, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
        }

        if (selectedSubTab == 0) {
            BuildConsolePane(
                activeProject = activeProject,
                selectedBuildType = selectedBuildType,
                buildState = buildState,
                buildLogs = buildLogs,
                onSelectBuildType = onSelectBuildType,
                onStartBuild = onStartBuild,
                onCancelBuild = onCancelBuild,
                onDownloadApk = onDownloadApk,
                onInstallApk = onInstallApk,
                modifier = Modifier.weight(1f)
            )
        } else {
            InteractiveTerminalPane(
                terminalLogs = terminalLogs,
                onRunCommand = onRunTerminalCommand,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun BuildConsolePane(
    activeProject: ProjectSummary?,
    selectedBuildType: BuildType,
    buildState: BuildState,
    buildLogs: List<String>,
    onSelectBuildType: (BuildType) -> Unit,
    onStartBuild: (BuildType) -> Unit,
    onCancelBuild: () -> Unit,
    onDownloadApk: (ApkArtifact) -> Unit,
    onInstallApk: (ApkArtifact) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Build Controls Card
        Surface(
            color = IdeSurface,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, IdeBorder, RoundedCornerShape(14.dp))
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Android APK Builder",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        BuildType.entries.forEach { bt ->
                            FilterChip(
                                selected = selectedBuildType == bt,
                                onClick = { onSelectBuildType(bt) },
                                label = { Text(bt.label) }
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onStartBuild(selectedBuildType) },
                        enabled = activeProject != null && buildState !is BuildState.Building,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("console_build_apk_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary)
                    ) {
                        Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("BUILD ${selectedBuildType.label.uppercase()} APK", fontWeight = FontWeight.Bold)
                    }

                    if (buildState is BuildState.Building) {
                        OutlinedButton(
                            onClick = onCancelBuild,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("console_cancel_build_btn")
                        ) {
                            Icon(Icons.Default.Cancel, contentDescription = "Cancel build", tint = CrimsonError)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Cancel", color = CrimsonError)
                        }
                    }
                }

                if (buildState is BuildState.Building) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(buildState.currentStep, style = MaterialTheme.typography.bodySmall, color = CyanPrimary)
                            Text("${buildState.progressPercent}%", style = MaterialTheme.typography.labelMedium, color = CyanPrimary)
                        }
                        LinearProgressIndicator(
                            progress = { buildState.progressPercent / 100f },
                            modifier = Modifier.fillMaxWidth().height(6.dp),
                            color = CyanPrimary,
                            trackColor = IdeSurfaceElevated
                        )
                    }
                }
            }
        }

        // Build Result Status Card
        when (buildState) {
            is BuildState.Success -> {
                if (buildState.artifact.existsOnDisk()) {
                    Surface(
                        color = EmeraldContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, EmeraldSecondary, RoundedCornerShape(14.dp))
                            .testTag("build_success_banner")
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldSecondary)
                                Column {
                                    Text(
                                        text = "APK BUILD SUCCESSFUL – READY TO DOWNLOAD!",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = EmeraldSecondary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Pushed to Downloads tab and verified on disk.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        Text(
                            text = "${buildState.artifact.fileName} • ${IdeViewModel.formatSize(buildState.artifact.sizeBytes)} • Built in ${buildState.durationMs}ms",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onDownloadApk(buildState.artifact) },
                                modifier = Modifier.weight(1f).height(44.dp)
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Download APK")
                            }
                            OutlinedButton(
                                onClick = { onInstallApk(buildState.artifact) },
                                modifier = Modifier.height(44.dp)
                            ) {
                                Icon(Icons.Default.InstallMobile, contentDescription = null, tint = EmeraldSecondary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Install", color = EmeraldSecondary)
                            }
                        }
                    }
                }
                }
            }

            is BuildState.Failed -> {
                Surface(
                    color = CrimsonContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, CrimsonError, RoundedCornerShape(14.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Error, contentDescription = null, tint = CrimsonError)
                            Text(buildState.errorTitle, style = MaterialTheme.typography.titleMedium, color = CrimsonError, fontWeight = FontWeight.Bold)
                        }
                        Text(buildState.errorDetails, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                        Text("Tip: ${buildState.troubleshootingHint}", style = MaterialTheme.typography.labelSmall, color = AmberWarning)
                    }
                }
            }

            else -> Unit
        }

        // Build Logs Output
        Text("Build Output Logs", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Surface(
            color = IdeSurface,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .border(1.dp, IdeBorder, RoundedCornerShape(12.dp))
        ) {
            LazyColumn(
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (buildLogs.isEmpty()) {
                    item {
                        Text(
                            text = if (activeProject == null) {
                                "Waiting for Your Code... Paste code on Home and tap Start Coding."
                            } else {
                                "Tap BUILD APK to compile AndroidManifest, resources.arsc, classes.dex, and assets."
                            },
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                items(buildLogs) { line ->
                    val color = when {
                        line.contains("FAILED") || line.contains("ERROR") -> CrimsonError
                        line.contains("SUCCESSFUL") || line.contains("[DONE]") -> EmeraldSecondary
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                    Text(
                        text = line,
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = color
                    )
                }
            }
        }
    }
}

@Composable
private fun InteractiveTerminalPane(
    terminalLogs: List<TerminalEntry>,
    onRunCommand: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var commandText by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val quickCmds = listOf("help", "ls", "validate", "info", "build debug", "clear")
            items(quickCmds) { cmd ->
                AssistChip(
                    onClick = { onRunCommand(cmd) },
                    label = { Text(cmd, fontFamily = JetBrainsMonoFamily) }
                )
            }
        }

        Surface(
            color = IdeSurface,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .border(1.dp, IdeBorder, RoundedCornerShape(12.dp))
        ) {
            LazyColumn(
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(terminalLogs, key = { it.id }) { entry ->
                    val color = when (entry.level) {
                        TerminalLevel.COMMAND -> CyanPrimary
                        TerminalLevel.SUCCESS -> EmeraldSecondary
                        TerminalLevel.WARNING -> AmberWarning
                        TerminalLevel.ERROR -> CrimsonError
                        TerminalLevel.OUTPUT -> MaterialTheme.colorScheme.onSurface
                    }
                    Text(
                        text = "[${entry.timestamp}] ${entry.text}",
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = color
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = commandText,
                onValueChange = { commandText = it },
                placeholder = { Text("Enter command (e.g. help, validate, python scripts/helper.py)...") },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("terminal_command_input")
            )
            IconButton(
                onClick = {
                    if (commandText.isNotBlank()) {
                        onRunCommand(commandText)
                        commandText = ""
                    }
                },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("terminal_send_btn")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Execute command", tint = CyanPrimary)
            }
        }
    }
}
