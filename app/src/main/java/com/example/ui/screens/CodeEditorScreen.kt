package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.FindReplace
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.editor.AutocompleteEngine
import com.example.engine.editor.SyntaxHighlighter
import com.example.model.DiagnosticItem
import com.example.model.DiagnosticSeverity
import com.example.model.IdeSettings
import com.example.model.OpenFileTab
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.EditorGutterBg
import com.example.ui.theme.IdeBackground
import com.example.ui.theme.IdeBorder
import com.example.ui.theme.IdeSurface
import com.example.ui.theme.IdeSurfaceElevated
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.TextMuted

@Composable
fun CodeEditorScreen(
    openTabs: List<OpenFileTab>,
    activeTab: OpenFileTab?,
    diagnostics: List<DiagnosticItem>,
    settings: IdeSettings,
    showDiagnosticsDrawer: Boolean,
    onAutoFix: () -> Unit,
    onToggleDiagnosticsDrawer: () -> Unit,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onOpenFile: (String) -> Unit,
    onContentChange: (String) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onFormat: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    var showFindReplace by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }
    var caseSensitive by remember { mutableStateOf(false) }
    var currentMatchIndex by remember { mutableIntStateOf(0) }

    if (activeTab == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(IdeBackground)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "No File Open",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Select a file from the Files tab or generate an app on Home to inspect and edit its source code.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    var textFieldValue by remember(activeTab.relativePath) {
        mutableStateOf(TextFieldValue(text = activeTab.content, selection = TextRange(0)))
    }

    // Sync external content updates (Undo / Redo / Format) into TextFieldValue
    LaunchedEffect(activeTab.content) {
        if (textFieldValue.text != activeTab.content) {
            val safePos = textFieldValue.selection.start.coerceIn(0, activeTab.content.length)
            textFieldValue = TextFieldValue(activeTab.content, TextRange(safePos))
        }
    }

    val bracketPair = remember(textFieldValue.text, textFieldValue.selection.start) {
        SyntaxHighlighter.findMatchingBracket(textFieldValue.text, textFieldValue.selection.start)
    }

    val matches = remember(textFieldValue.text, searchQuery, caseSensitive) {
        if (searchQuery.isEmpty()) emptyList()
        else {
            val found = mutableListOf<IntRange>()
            var idx = textFieldValue.text.indexOf(searchQuery, 0, ignoreCase = !caseSensitive)
            while (idx >= 0) {
                found.add(idx until (idx + searchQuery.length))
                idx = textFieldValue.text.indexOf(searchQuery, idx + searchQuery.length.coerceAtLeast(1), ignoreCase = !caseSensitive)
            }
            found
        }
    }

    val suggestions = remember(textFieldValue.text, textFieldValue.selection.start, activeTab.language) {
        AutocompleteEngine.suggest(textFieldValue.text, textFieldValue.selection.start, activeTab.language)
    }

    val fileDiagnostics = remember(diagnostics, activeTab.relativePath) {
        diagnostics.filter { it.filePath == activeTab.relativePath }
    }
    val errorLines = remember(fileDiagnostics) {
        fileDiagnostics.filter { it.severity == DiagnosticSeverity.ERROR }.map { it.line }.toSet()
    }

    val visualTransformation = remember(activeTab.language, searchQuery, caseSensitive, bracketPair) {
        VisualTransformation { annotated ->
            val highlighted = SyntaxHighlighter.highlight(
                code = annotated.text,
                language = activeTab.language,
                searchQuery = searchQuery,
                caseSensitive = caseSensitive,
                bracketPair = bracketPair
            )
            TransformedText(highlighted, OffsetMapping.Identity)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(IdeBackground)
    ) {
        // Open File Tabs Strip
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .background(IdeSurface),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(openTabs, key = { it.relativePath }) { tab ->
                val selected = tab.relativePath == activeTab.relativePath
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) IdeSurfaceElevated else IdeBackground)
                        .border(1.dp, if (selected) CyanPrimary else IdeBorder, RoundedCornerShape(8.dp))
                        .clickable { onSelectTab(tab.relativePath) }
                        .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (tab.isDirty) "• ${tab.fileName}" else tab.fileName,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) CyanPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(
                        onClick = { onCloseTab(tab.relativePath) },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close ${tab.fileName}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }

        // Editor Action Toolbar
        Surface(color = IdeSurfaceElevated, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onUndo,
                    enabled = activeTab.undoStack.isNotEmpty(),
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("editor_undo_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo")
                }
                IconButton(
                    onClick = onRedo,
                    enabled = activeTab.redoStack.isNotEmpty(),
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("editor_redo_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo")
                }
                IconButton(
                    onClick = {
                        val sel = textFieldValue.selection
                        val toCopy = if (sel.collapsed) textFieldValue.text else textFieldValue.text.substring(sel.min, sel.max)
                        clipboard.setText(AnnotatedString(toCopy))
                    },
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("editor_copy_btn")
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy")
                }
                IconButton(
                    onClick = {
                        val pasteText = clipboard.getText()?.text ?: return@IconButton
                        val next = insertAtSelection(textFieldValue, pasteText)
                        textFieldValue = next
                        onContentChange(next.text)
                    },
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("editor_paste_btn")
                ) {
                    Icon(Icons.Default.ContentPaste, contentDescription = "Paste")
                }
                IconButton(
                    onClick = onFormat,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("editor_format_btn")
                ) {
                    Icon(Icons.Default.AutoFixHigh, contentDescription = "Format Code", tint = CyanPrimary)
                }
                IconButton(
                    onClick = { showFindReplace = !showFindReplace },
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("editor_find_btn")
                ) {
                    Icon(
                        Icons.Default.FindReplace,
                        contentDescription = "Find and Replace",
                        tint = if (showFindReplace) CyanPrimary else MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(
                    onClick = onSave,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("editor_save_btn")
                ) {
                    Icon(Icons.Default.Save, contentDescription = "Save file")
                }
                Spacer(modifier = Modifier.width(6.dp))
                TextButton(
                    onClick = onToggleDiagnosticsDrawer,
                    modifier = Modifier.testTag("editor_diagnostics_btn")
                ) {
                    val errCount = diagnostics.count { it.severity == DiagnosticSeverity.ERROR }
                    val warnCount = diagnostics.count { it.severity == DiagnosticSeverity.WARNING }
                    Icon(
                        imageVector = if (errCount > 0) Icons.Default.Error else Icons.Default.Warning,
                        contentDescription = null,
                        tint = if (errCount > 0) CrimsonError else if (warnCount > 0) AmberWarning else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "$errCount E / $warnCount W",
                        color = if (errCount > 0) CrimsonError else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (diagnostics.any { it.severity == DiagnosticSeverity.ERROR }) {
                    TextButton(
                        onClick = onAutoFix,
                        modifier = Modifier.testTag("editor_autofix_btn")
                    ) {
                        Text("Auto-Fix", color = CyanPrimary, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Find & Replace Panel
        AnimatedVisibility(visible = showFindReplace) {
            Surface(color = IdeSurface, modifier = Modifier.fillMaxWidth().border(1.dp, IdeBorder)) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it; currentMatchIndex = 0 },
                            placeholder = { Text("Find...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("find_input")
                        )
                        Text(
                            text = if (matches.isEmpty()) "0/0" else "${(currentMatchIndex % matches.size) + 1}/${matches.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        IconButton(onClick = {
                            if (matches.isNotEmpty()) {
                                currentMatchIndex = (currentMatchIndex - 1 + matches.size) % matches.size
                                val r = matches[currentMatchIndex]
                                textFieldValue = textFieldValue.copy(selection = TextRange(r.first, r.last + 1))
                            }
                        }) { Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Previous match") }
                        IconButton(onClick = {
                            if (matches.isNotEmpty()) {
                                currentMatchIndex = (currentMatchIndex + 1) % matches.size
                                val r = matches[currentMatchIndex]
                                textFieldValue = textFieldValue.copy(selection = TextRange(r.first, r.last + 1))
                            }
                        }) { Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Next match") }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = replaceQuery,
                            onValueChange = { replaceQuery = it },
                            placeholder = { Text("Replace with...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("replace_input")
                        )
                        TextButton(onClick = {
                            if (matches.isNotEmpty()) {
                                val r = matches[currentMatchIndex % matches.size]
                                val next = textFieldValue.text.replaceRange(r, replaceQuery)
                                textFieldValue = TextFieldValue(next, TextRange(r.first + replaceQuery.length))
                                onContentChange(next)
                            }
                        }) { Text("Replace") }
                        TextButton(onClick = {
                            if (searchQuery.isNotEmpty()) {
                                val next = textFieldValue.text.replace(searchQuery, replaceQuery, ignoreCase = !caseSensitive)
                                textFieldValue = TextFieldValue(next, TextRange(0))
                                onContentChange(next)
                            }
                        }) { Text("All") }
                    }
                }
            }
        }

        // Diagnostics Drawer
        AnimatedVisibility(visible = showDiagnosticsDrawer && diagnostics.isNotEmpty()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 160.dp)
                    .background(CrimsonContainer.copy(alpha = 0.4f))
                    .border(1.dp, IdeBorder),
                contentPadding = PaddingValues(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(diagnostics) { d ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(IdeSurface)
                            .clickable {
                                onOpenFile(d.filePath)
                                val offset = lineStartOffset(activeTab.content, d.line)
                                textFieldValue = textFieldValue.copy(selection = TextRange(offset))
                            }
                            .padding(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = if (d.severity == DiagnosticSeverity.ERROR) Icons.Default.Error else Icons.Default.Warning,
                            contentDescription = null,
                            tint = if (d.severity == DiagnosticSeverity.ERROR) CrimsonError else AmberWarning,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "${d.filePath}:${d.line} — ${d.message}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.SemiBold
                            )
                            d.suggestion?.let {
                                Text(
                                    text = "Fix: $it",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyanPrimary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Code Canvas with Synchronized Line Numbers
        val editorScrollV = rememberScrollState()
        val editorScrollH = rememberScrollState()
        val lineCount = remember(textFieldValue.text) { textFieldValue.text.count { it == '\n' } + 1 }
        val fontSize = settings.editorFontSizeSp.sp
        val lineHeight = (settings.editorFontSizeSp * 1.48f).sp

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(editorScrollV)
            ) {
                if (settings.showLineNumbers) {
                    Column(
                        modifier = Modifier
                            .background(EditorGutterBg)
                            .padding(horizontal = 8.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        for (lineNum in 1..lineCount) {
                            val hasErr = lineNum in errorLines
                            Text(
                                text = lineNum.toString(),
                                style = TextStyle(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = fontSize,
                                    lineHeight = lineHeight,
                                    color = if (hasErr) CrimsonError else TextMuted,
                                    fontWeight = if (hasErr) FontWeight.Bold else FontWeight.Normal
                                )
                            )
                        }
                    }
                    Box(modifier = Modifier.width(1.dp).height((lineCount * 22 + 24).dp).background(IdeBorder))
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .then(if (!settings.wordWrap) Modifier.horizontalScroll(editorScrollH) else Modifier)
                        .padding(12.dp)
                ) {
                    BasicTextField(
                        value = textFieldValue,
                        onValueChange = { incoming ->
                            val processed = applySmartEditing(
                                oldValue = textFieldValue,
                                newValue = incoming,
                                tabWidth = settings.tabWidth
                            )
                            textFieldValue = processed
                            if (processed.text != activeTab.content) {
                                onContentChange(processed.text)
                            }
                        },
                        textStyle = TextStyle(
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = fontSize,
                            lineHeight = lineHeight,
                            color = MaterialTheme.colorScheme.onBackground
                        ),
                        cursorBrush = SolidColor(CyanPrimary),
                        visualTransformation = visualTransformation,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("code_editor_textfield")
                    )
                }
            }
        }

        // Autocomplete & Symbol Bar above Keyboard
        Surface(
            color = IdeSurface,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, IdeBorder)
        ) {
            Column {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(suggestions) { sug ->
                        Surface(
                            color = IdeSurfaceElevated,
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .border(1.dp, CyanPrimary.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                                .clickable {
                                    val next = insertAtSelection(textFieldValue, sug.insertText)
                                    textFieldValue = next
                                    onContentChange(next.text)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(sug.label, style = MaterialTheme.typography.labelMedium, color = CyanPrimary)
                                Text(sug.detail, style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }

                val quickSymbols = listOf("TAB", "{", "}", "(", ")", "[", "]", ";", ":", "=", "\"", "<", ">", "/")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(quickSymbols) { sym ->
                        Surface(
                            color = IdeBackground,
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .border(1.dp, IdeBorder, RoundedCornerShape(6.dp))
                                .clickable {
                                    val insertStr = if (sym == "TAB") " ".repeat(settings.tabWidth) else sym
                                    val next = insertAtSelection(textFieldValue, insertStr)
                                    textFieldValue = next
                                    onContentChange(next.text)
                                }
                        ) {
                            Text(
                                text = sym,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun insertAtSelection(tfv: TextFieldValue, insert: String): TextFieldValue {
    val start = tfv.selection.min.coerceIn(0, tfv.text.length)
    val end = tfv.selection.max.coerceIn(0, tfv.text.length)
    val updated = tfv.text.replaceRange(start, end, insert)
    val newCursor = start + insert.length
    return TextFieldValue(updated, TextRange(newCursor))
}

private fun applySmartEditing(
    oldValue: TextFieldValue,
    newValue: TextFieldValue,
    tabWidth: Int
): TextFieldValue {
    // Detect single newline insertion for auto-indent
    if (newValue.text.length == oldValue.text.length + 1 &&
        newValue.selection.collapsed &&
        newValue.selection.start > 0 &&
        newValue.text[newValue.selection.start - 1] == '\n'
    ) {
        val cursorBeforeNewline = newValue.selection.start - 1
        val indent = SyntaxHighlighter.computeAutoIndentForNewline(oldValue.text, cursorBeforeNewline, tabWidth)
        val extra = indent.removePrefix("\n")
        if (extra.isNotEmpty()) {
            val pos = newValue.selection.start
            val updated = newValue.text.substring(0, pos) + extra + newValue.text.substring(pos)
            return TextFieldValue(updated, TextRange(pos + extra.length))
        }
    }
    return newValue
}

private fun lineStartOffset(text: String, targetLine: Int): Int {
    if (targetLine <= 1) return 0
    var cur = 1
    text.forEachIndexed { idx, c ->
        if (c == '\n') {
            cur++
            if (cur == targetLine) return idx + 1
        }
    }
    return 0
}
