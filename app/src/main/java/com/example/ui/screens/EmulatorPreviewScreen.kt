package com.example.ui.screens

import android.annotation.SuppressLint
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.model.PreviewDevice
import com.example.model.PreviewOrientation
import com.example.model.ProjectSummary
import com.example.ui.PreviewRuntimePayload
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.EmeraldSecondary
import com.example.ui.theme.IdeBackground
import com.example.ui.theme.IdeBorder
import com.example.ui.theme.IdeSurface
import com.example.ui.theme.IdeSurfaceElevated
import com.example.ui.theme.JetBrainsMonoFamily

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun EmulatorPreviewScreen(
    activeProject: ProjectSummary?,
    device: PreviewDevice,
    orientation: PreviewOrientation,
    payload: PreviewRuntimePayload,
    previewLogs: List<String>,
    isRunning: Boolean,
    onSelectDevice: (PreviewDevice) -> Unit,
    onToggleOrientation: () -> Unit,
    onRun: () -> Unit,
    onStop: () -> Unit,
    onConsoleLog: (String) -> Unit,
    onOpenEditor: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(IdeBackground)
    ) {
        // Emulator Control Bar
        Surface(color = IdeSurface, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Live App & Game Emulator",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val dims = if (orientation == PreviewOrientation.PORTRAIT) {
                            "${device.widthDp} × ${device.heightDp} dp (Portrait)"
                        } else {
                            "${device.heightDp} × ${device.widthDp} dp (Landscape)"
                        }
                        Text(
                            text = "${activeProject?.name ?: "No project"} • $dims",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onToggleOrientation,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("preview_rotate_btn")
                        ) {
                            Icon(Icons.Default.ScreenRotation, contentDescription = "Rotate orientation", tint = CyanPrimary)
                        }
                        IconButton(
                            onClick = onRun,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("preview_reload_btn")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Reload preview", tint = CyanPrimary)
                        }
                        if (isRunning) {
                            IconButton(
                                onClick = onStop,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("preview_stop_btn")
                            ) {
                                Icon(Icons.Default.Stop, contentDescription = "Stop preview", tint = CrimsonError)
                            }
                        } else {
                            Button(
                                onClick = onRun,
                                modifier = Modifier
                                    .height(40.dp)
                                    .testTag("preview_run_btn"),
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldSecondary)
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Run", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PreviewDevice.entries) { d ->
                        FilterChip(
                            selected = d == device,
                            onClick = { onSelectDevice(d) },
                            label = { Text(d.label) }
                        )
                    }
                }
            }
        }

        // Device Frame Viewport
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(12.dp),
            contentAlignment = Alignment.Center
        ) {
            val targetAspect = if (orientation == PreviewOrientation.PORTRAIT) {
                device.widthDp.toFloat() / device.heightDp.toFloat()
            } else {
                device.heightDp.toFloat() / device.widthDp.toFloat()
            }
            val frameWidth = if (maxWidth / maxHeight > targetAspect) {
                (maxHeight * targetAspect).coerceAtMost(maxWidth)
            } else {
                maxWidth
            }

            Box(
                modifier = Modifier
                    .widthIn(max = frameWidth)
                    .aspectRatio(targetAspect)
                    .clip(RoundedCornerShape(22.dp))
                    .background(IdeSurfaceElevated)
                    .border(3.dp, IdeBorder, RoundedCornerShape(22.dp))
            ) {
                when {
                    activeProject == null -> {
                        Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                            Text("Generate or open an app to preview.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    payload.errorMessage != null -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(CrimsonContainer.copy(alpha = 0.35f))
                                .padding(18.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = CrimsonError, modifier = Modifier.size(40.dp))
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Build / Runtime Error",
                                style = MaterialTheme.typography.titleMedium,
                                color = CrimsonError,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = payload.errorMessage,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(onClick = onOpenEditor) {
                                Text("Fix in Editor")
                            }
                        }
                    }
                    !isRunning -> {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("Emulator Stopped", style = MaterialTheme.typography.titleMedium)
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(onClick = onRun) { Text("Launch ${activeProject.name}") }
                        }
                    }
                    payload.pythonOutput.isNotEmpty() -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(IdeBackground)
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            item {
                                Text(
                                    text = "Python Runtime Output",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CyanPrimary
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                            items(payload.pythonOutput) { line ->
                                Text(
                                    text = line,
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EmeraldSecondary
                                )
                            }
                        }
                    }
                    payload.htmlContent != null -> {
                        val htmlData = payload.htmlContent
                        val rev = payload.revision
                        AndroidView(
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    settings.javaScriptEnabled = true
                                    settings.domStorageEnabled = true
                                    webViewClient = WebViewClient()
                                    webChromeClient = object : WebChromeClient() {
                                        override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                                            consoleMessage?.let {
                                                onConsoleLog("[${it.messageLevel()}] L${it.lineNumber()}: ${it.message()}")
                                            }
                                            return true
                                        }
                                    }
                                    tag = rev
                                    loadDataWithBaseURL("https://forgeide.local/", htmlData, "text/html", "UTF-8", null)
                                }
                            },
                            update = { webView ->
                                if (webView.tag != rev) {
                                    webView.tag = rev
                                    webView.loadDataWithBaseURL("https://forgeide.local/", htmlData, "text/html", "UTF-8", null)
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }

        // Runtime Logcat Strip
        if (previewLogs.isNotEmpty()) {
            Surface(
                color = IdeSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(86.dp)
                    .border(1.dp, IdeBorder)
            ) {
                LazyColumn(
                    contentPadding = PaddingValues(8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(previewLogs.takeLast(8)) { log ->
                        Text(
                            text = log,
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
