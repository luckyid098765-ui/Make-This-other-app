package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.CodeLanguage
import com.example.model.ProjectNode
import com.example.model.ProjectSummary
import com.example.ui.IdeViewModel
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.EmeraldSecondary
import com.example.ui.theme.IdeBackground
import com.example.ui.theme.IdeBorder
import com.example.ui.theme.IdeSurface
import com.example.ui.theme.IdeSurfaceElevated
import com.example.ui.theme.VioletTertiary

private data class FlattenedTreeRow(
    val node: ProjectNode,
    val depth: Int
)

@Composable
fun ProjectExplorerScreen(
    activeProject: ProjectSummary?,
    fileTree: List<ProjectNode>,
    activeFilePath: String?,
    onOpenFile: (String) -> Unit,
    onCreateNode: (parentRelPath: String, name: String, isDir: Boolean) -> Unit,
    onRenameNode: (relPath: String, newName: String) -> Unit,
    onDeleteNode: (relPath: String) -> Unit,
    onExportZipClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (activeProject == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(IdeBackground),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.FolderOpen, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(48.dp))
                Text("Waiting for Your Code...", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                Text("Paste your code on the Home tab and tap Start Coding.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        return
    }

    var searchQuery by remember { mutableStateOf("") }
    val expandedFolders = remember(activeProject.id) {
        mutableStateMapOf(
            "app" to true,
            "app/src" to true,
            "app/src/main" to true,
            "app/src/main/java" to true,
            "app/src/main/res" to true,
            "app/src/main/assets" to true
        )
    }

    var createDialogState by remember { mutableStateOf<Pair<String, Boolean>?>(null) } // parentPath, isDir
    var renameTarget by remember { mutableStateOf<ProjectNode?>(null) }
    var deleteTarget by remember { mutableStateOf<ProjectNode?>(null) }

    val rows = remember(fileTree, expandedFolders.toMap(), searchQuery) {
        val list = mutableListOf<FlattenedTreeRow>()
        fun walk(nodes: List<ProjectNode>, depth: Int) {
            for (n in nodes) {
                val matches = searchQuery.isBlank() ||
                    n.name.contains(searchQuery, ignoreCase = true) ||
                    n.relativePath.contains(searchQuery, ignoreCase = true)
                if (n.isDirectory) {
                    val isExp = searchQuery.isNotBlank() || (expandedFolders[n.relativePath] ?: false)
                    if (searchQuery.isBlank() || hasMatchingDescendant(n, searchQuery)) {
                        list.add(FlattenedTreeRow(n, depth))
                        if (isExp) walk(n.children, depth + 1)
                    }
                } else if (matches) {
                    list.add(FlattenedTreeRow(n, depth))
                }
            }
        }
        walk(fileTree, 0)
        list
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(IdeBackground)
    ) {
        // Explorer Toolbar
        Surface(color = IdeSurface, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Project Explorer",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${activeProject.fileCount} files • ${IdeViewModel.formatSize(activeProject.sizeBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilledTonalButton(
                            onClick = { createDialogState = "" to false },
                            modifier = Modifier
                                .height(40.dp)
                                .testTag("explorer_new_file_btn")
                        ) {
                            Icon(Icons.Default.NoteAdd, contentDescription = "New File", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("File")
                        }
                        OutlinedButton(
                            onClick = { createDialogState = "" to true },
                            modifier = Modifier
                                .height(40.dp)
                                .testTag("explorer_new_folder_btn")
                        ) {
                            Icon(Icons.Default.CreateNewFolder, contentDescription = "New Folder", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Folder")
                        }
                        IconButton(
                            onClick = onExportZipClick,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("explorer_export_zip_btn")
                        ) {
                            Icon(Icons.Default.Archive, contentDescription = "Export Project ZIP", tint = CyanPrimary)
                        }
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Filter files & folders...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("explorer_search_input")
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = 8.dp, horizontal = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items(rows, key = { it.node.relativePath }) { row ->
                val node = row.node
                val isSelected = node.relativePath == activeFilePath
                val isExpanded = expandedFolders[node.relativePath] ?: false

                Surface(
                    color = if (isSelected) IdeSurfaceElevated else Color.Transparent,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (isSelected) Modifier.border(1.dp, CyanPrimary.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                            else Modifier
                        )
                        .clickable {
                            if (node.isDirectory) {
                                expandedFolders[node.relativePath] = !isExpanded
                            } else {
                                onOpenFile(node.relativePath)
                            }
                        }
                        .testTag("explorer_item_${node.name}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = (8 + row.depth * 16).dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (node.isDirectory) {
                            Icon(
                                imageVector = if (isExpanded) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = if (isExpanded) Icons.Default.FolderOpen else Icons.Default.Folder,
                                contentDescription = "Folder",
                                tint = AmberWarning,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Spacer(modifier = Modifier.width(22.dp))
                            val lang = CodeLanguage.fromFileName(node.name)
                            val tint = when (lang) {
                                CodeLanguage.KOTLIN -> VioletTertiary
                                CodeLanguage.JAVA -> AmberWarning
                                CodeLanguage.XML, CodeLanguage.HTML -> EmeraldSecondary
                                CodeLanguage.JAVASCRIPT, CodeLanguage.PYTHON -> CyanPrimary
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Icon(
                                imageVector = if (lang == CodeLanguage.TEXT || lang == CodeLanguage.MARKDOWN) Icons.Default.Description else Icons.Default.Code,
                                contentDescription = lang.displayName,
                                tint = tint,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = node.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!node.isDirectory) {
                                Text(
                                    text = IdeViewModel.formatSize(node.sizeBytes),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (node.isDirectory) {
                            IconButton(
                                onClick = { createDialogState = node.relativePath to false },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(Icons.Default.NoteAdd, contentDescription = "Add file inside ${node.name}", tint = CyanPrimary, modifier = Modifier.size(18.dp))
                            }
                        }
                        IconButton(
                            onClick = { renameTarget = node },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(Icons.Default.DriveFileRenameOutline, contentDescription = "Rename ${node.name}", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = { deleteTarget = node },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete ${node.name}", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }

    createDialogState?.let { (parentPath, isDir) ->
        var name by remember { mutableStateOf(if (isDir) "new_folder" else "NewFile.kt") }
        AlertDialog(
            onDismissRequest = { createDialogState = null },
            title = { Text(if (isDir) "Create Folder" else "Create File") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (parentPath.isBlank()) "Location: / (project root)" else "Location: /$parentPath",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(if (isDir) "Folder name" else "File name (e.g. Game.kt, main.py)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateNode(parentPath, name, isDir)
                        if (parentPath.isNotBlank()) expandedFolders[parentPath] = true
                        createDialogState = null
                    },
                    enabled = name.isNotBlank()
                ) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { createDialogState = null }) { Text("Cancel") } }
        )
    }

    renameTarget?.let { target ->
        var newName by remember { mutableStateOf(target.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename ${target.name}") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("New name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRenameNode(target.relativePath, newName)
                        renameTarget = null
                    },
                    enabled = newName.isNotBlank()
                ) { Text("Rename") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete ${target.name}?") },
            text = { Text("This permanently removes '${target.relativePath}' from disk.") },
            confirmButton = {
                Button(onClick = {
                    onDeleteNode(target.relativePath)
                    deleteTarget = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } }
        )
    }
}

private fun hasMatchingDescendant(node: ProjectNode, query: String): Boolean {
    if (node.name.contains(query, ignoreCase = true)) return true
    return node.children.any { hasMatchingDescendant(it, query) }
}
