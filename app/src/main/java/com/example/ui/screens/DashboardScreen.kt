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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.ApkArtifact
import com.example.model.ProjectSummary
import com.example.ui.IdeViewModel
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.EmeraldSecondary
import com.example.ui.theme.IdeBackground
import com.example.ui.theme.IdeBorder
import com.example.ui.theme.IdeSurface
import com.example.ui.theme.IdeSurfaceElevated
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.VioletTertiary

@Composable
fun DashboardScreen(
    projects: List<ProjectSummary>,
    activeProject: ProjectSummary?,
    artifacts: List<ApkArtifact>,
    isCodingActive: Boolean,
    manualCodeInput: String,
    manualFileName: String,
    manualProjectName: String,
    onManualCodeChange: (String) -> Unit,
    onManualFileNameChange: (String) -> Unit,
    onManualProjectNameChange: (String) -> Unit,
    onStartCoding: () -> Unit,
    onDeactivateCoding: () -> Unit,
    onOpenProject: (ProjectSummary) -> Unit,
    onDeleteProject: (ProjectSummary) -> Unit,
    onImportZipClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current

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
                    contentDescription = "ForgeIDE Manual Coding Studio",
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
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(if (isCodingActive) EmeraldSecondary else AmberWarning)
                        )
                        Text(
                            text = if (isCodingActive) "MANUAL CODING MODE • ACTIVE" else "MANUAL CODING MODE • STANDBY",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isCodingActive) EmeraldSecondary else AmberWarning,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Column {
                        Text(
                            text = if (isCodingActive) "Workspace Ready: ${activeProject?.name ?: "Active"}" else "Waiting for Your Code...",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.testTag("manual_waiting_status_text")
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "No automatic or fake code is generated. Paste your code below and click Start Coding.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Manual Coding Input Card
        item {
            Surface(
                color = IdeSurface,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = 1.dp,
                        color = if (manualCodeInput.isNotBlank()) CyanPrimary else IdeBorder,
                        shape = RoundedCornerShape(16.dp)
                    )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(
                                imageVector = if (manualCodeInput.isBlank() && !isCodingActive) Icons.Default.Lock else Icons.Default.Code,
                                contentDescription = null,
                                tint = if (manualCodeInput.isNotBlank()) CyanPrimary else AmberWarning
                            )
                            Text(
                                text = "Manual Code Input Box",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(
                                onClick = {
                                    clipboard.getText()?.text?.let { onManualCodeChange(it) }
                                },
                                modifier = Modifier.testTag("manual_paste_btn")
                            ) {
                                Icon(Icons.Default.ContentPaste, contentDescription = "Paste code", modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Paste")
                            }
                            if (manualCodeInput.isNotEmpty()) {
                                IconButton(
                                    onClick = { onManualCodeChange("") },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear pasted code")
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = manualProjectName,
                            onValueChange = onManualProjectNameChange,
                            label = { Text("Project Name") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("manual_project_name_input")
                        )
                        OutlinedTextField(
                            value = manualFileName,
                            onValueChange = onManualFileNameChange,
                            label = { Text("File Name (e.g. Main.kt, index.html)") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("manual_file_name_input")
                        )
                    }

                    OutlinedTextField(
                        value = manualCodeInput,
                        onValueChange = onManualCodeChange,
                        placeholder = {
                            Text(
                                text = "Waiting for Your Code...\nPaste your Kotlin, Java, XML, HTML, CSS, JavaScript, or Python code here.",
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.bodySmall
                            )
                        },
                        textStyle = TextStyle(
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        minLines = 8,
                        maxLines = 14,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("manual_code_input_box")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onStartCoding,
                            enabled = manualCodeInput.isNotBlank(),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("start_coding_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldSecondary,
                                contentColor = IdeBackground,
                                disabledContainerColor = IdeSurfaceElevated,
                                disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Start Coding", fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = onImportZipClick,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("dashboard_import_zip_btn"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Import ZIP")
                        }
                    }

                    if (isCodingActive) {
                        OutlinedButton(
                            onClick = onDeactivateCoding,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .testTag("reset_manual_mode_button")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Reset to Waiting Mode")
                        }
                    }
                }
            }
        }

        // Studio Quick Metrics
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile("State", if (isCodingActive) "Active" else "Waiting", if (isCodingActive) EmeraldSecondary else AmberWarning, Modifier.weight(1f))
                MetricTile("Workspaces", "${projects.size}", CyanPrimary, Modifier.weight(1f))
                MetricTile("Built APKs", "${artifacts.size}", VioletTertiary, Modifier.weight(1f))
            }
        }

        // Existing Saved User Workspaces
        if (projects.isNotEmpty()) {
            item {
                Text(
                    text = "Saved Code Workspaces",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            items(projects, key = { it.id }) { proj ->
                val isActive = activeProject?.id == proj.id && isCodingActive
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
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = proj.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (isActive) {
                                    Text(
                                        text = "ACTIVE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldSecondary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Text(
                                text = "${proj.packageName} • ${proj.fileCount} file(s) • ${IdeViewModel.formatSize(proj.sizeBytes)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { onOpenProject(proj) }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.FolderOpen, contentDescription = "Open workspace", tint = CyanPrimary)
                        }
                        IconButton(onClick = { onDeleteProject(proj) }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete workspace", tint = MaterialTheme.colorScheme.error)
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
