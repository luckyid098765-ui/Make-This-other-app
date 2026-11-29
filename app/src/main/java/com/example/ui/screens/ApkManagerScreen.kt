package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.ApkArtifact
import com.example.model.BuildType
import com.example.ui.IdeViewModel
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSecondary
import com.example.ui.theme.IdeBackground
import com.example.ui.theme.IdeBorder
import com.example.ui.theme.IdeSurface
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.VioletTertiary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ApkManagerScreen(
    artifacts: List<ApkArtifact>,
    lastDownloadedSummary: String?,
    apkReadyHeadline: String?,
    onBuildNewDebug: () -> Unit,
    onDownloadApk: (ApkArtifact) -> Unit,
    onInstallApk: (ApkArtifact) -> Unit,
    onDeleteArtifact: (ApkArtifact) -> Unit,
    modifier: Modifier = Modifier
) {
    val dateFmt = remember { SimpleDateFormat("MMM dd, HH:mm:ss", Locale.US) }
    val verifiedArtifacts = remember(artifacts) { artifacts.filter { it.existsOnDisk() } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(IdeBackground)
    ) {
        Surface(color = IdeSurface, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "APK Downloads & History",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${verifiedArtifacts.size} verified APK(s) ready on device",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = onBuildNewDebug,
                    modifier = Modifier
                        .height(44.dp)
                        .testTag("downloads_build_apk_btn")
                ) {
                    Text("Build Debug APK")
                }
            }
        }

        if (apkReadyHeadline != null && verifiedArtifacts.isNotEmpty()) {
            val topArtifact = verifiedArtifacts.first()
            Surface(
                color = EmeraldContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .border(1.dp, EmeraldSecondary, RoundedCornerShape(14.dp))
                    .testTag("downloads_apk_ready_banner")
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldSecondary)
                        Text(
                            text = "APK BUILD SUCCESSFUL – READY TO DOWNLOAD!",
                            style = MaterialTheme.typography.titleSmall,
                            color = EmeraldSecondary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "Direct APK File: ${topArtifact.fileName} (${IdeViewModel.formatSize(topArtifact.sizeBytes)})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onDownloadApk(topArtifact) },
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("direct_download_apk_btn"),
                            colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("DOWNLOAD APK NOW", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { onInstallApk(topArtifact) },
                            modifier = Modifier
                                .height(46.dp)
                                .testTag("direct_install_apk_btn")
                        ) {
                            Icon(Icons.Default.InstallMobile, contentDescription = null, tint = EmeraldSecondary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("INSTALL", color = EmeraldSecondary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        if (lastDownloadedSummary != null) {
            Surface(
                color = EmeraldSecondary.copy(alpha = 0.14f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp)
                    .border(1.dp, EmeraldSecondary, RoundedCornerShape(10.dp))
            ) {
                Text(
                    text = "Saved: $lastDownloadedSummary",
                    style = MaterialTheme.typography.bodySmall,
                    color = EmeraldSecondary,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        if (artifacts.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(24.dp)
                ) {
                    Icon(Icons.Default.Android, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(48.dp))
                    Text("No Verified APKs Yet", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Generate an app on Home or tap Build Debug APK. Download links only appear once a real APK file is compiled and verified.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(artifacts, key = { it.id }) { art ->
                    val fileExists = art.existsOnDisk()
                    Surface(
                        color = IdeSurface,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, IdeBorder, RoundedCornerShape(14.dp))
                            .testTag("apk_card_${art.id}")
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Android,
                                    contentDescription = null,
                                    tint = if (art.buildType == BuildType.RELEASE) VioletTertiary else EmeraldSecondary,
                                    modifier = Modifier.size(28.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = art.fileName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${art.packageName} • v${art.versionName} (${art.buildType.label})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteArtifact(art) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete APK", tint = MaterialTheme.colorScheme.error)
                                }
                            }

                            Text(
                                text = "Size: ${IdeViewModel.formatSize(art.sizeBytes)} • Built: ${dateFmt.format(Date(art.createdAt))}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "SHA-256: ${art.sha256.take(32)}...",
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            art.downloadedDisplayPath?.let { path ->
                                Text(
                                    text = "Downloads: $path",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldSecondary
                                )
                            }

                            if (fileExists) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { onDownloadApk(art) },
                                        modifier = Modifier.weight(1f).height(48.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary)
                                    ) {
                                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("DOWNLOAD APK", fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = { onInstallApk(art) },
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Icon(Icons.Default.InstallMobile, contentDescription = null, tint = EmeraldSecondary, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("INSTALL", color = EmeraldSecondary, fontWeight = FontWeight.Bold)
                                    }
                                }
                            } else {
                                Surface(
                                    color = CrimsonContainer.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = CrimsonError, modifier = Modifier.size(16.dp))
                                        Text(
                                            text = "APK file no longer exists on disk. Rebuild to regenerate.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CrimsonError
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
