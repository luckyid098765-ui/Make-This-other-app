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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import com.example.model.BuildMode
import com.example.model.IdeSettings
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.IdeBackground
import com.example.ui.theme.IdeBorder
import com.example.ui.theme.IdeSurface

@Composable
fun SettingsScreen(
    settings: IdeSettings,
    onUpdateSettings: ((IdeSettings) -> IdeSettings) -> Unit,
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
            Text("IDE & Build Settings", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)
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

        // Troubleshooting & Stability Guide
        item {
            Surface(
                color = IdeSurface,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, IdeBorder, RoundedCornerShape(14.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Troubleshooting & Device Tips", style = MaterialTheme.typography.titleMedium, color = CyanPrimary)
                    Text(
                        text = "• Install blocked: Enable 'Allow from this source' in Android Settings when prompted by the INSTALL button.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "• XML or syntax errors: Open the Diagnostics badge in the Editor toolbar to jump directly to the failing line.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "• Full native Gradle/Kotlin dependencies: Switch Build Engine to Remote Cloud Gradle and point to your Gradle build endpoint.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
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
