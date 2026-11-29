package com.example.engine.editor

import android.util.Xml
import com.example.model.CodeLanguage
import com.example.model.DiagnosticItem
import com.example.model.DiagnosticSeverity
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader

object CodeAnalyzer {

    fun analyzeFile(relativePath: String, content: String): List<DiagnosticItem> {
        val language = CodeLanguage.fromFileName(relativePath)
        val diagnostics = mutableListOf<DiagnosticItem>()

        when (language) {
            CodeLanguage.XML -> diagnostics.addAll(analyzeXml(relativePath, content))
            CodeLanguage.JSON -> diagnostics.addAll(analyzeJson(relativePath, content))
            CodeLanguage.KOTLIN, CodeLanguage.JAVA, CodeLanguage.JAVASCRIPT, CodeLanguage.CSS, CodeLanguage.GRADLE -> {
                diagnostics.addAll(analyzeBracesAndStrings(relativePath, content, language))
            }
            CodeLanguage.PYTHON -> diagnostics.addAll(analyzePython(relativePath, content))
            CodeLanguage.HTML -> diagnostics.addAll(analyzeHtml(relativePath, content))
            else -> Unit
        }
        return diagnostics
    }

    fun validateProject(files: List<Pair<String, String>>): List<DiagnosticItem> {
        val allDiagnostics = mutableListOf<DiagnosticItem>()
        val manifestPair = files.firstOrNull { it.first.endsWith("AndroidManifest.xml") }
        if (manifestPair == null && files.any { it.first.contains("build.gradle") }) {
            allDiagnostics.add(
                DiagnosticItem(
                    filePath = "app/src/main/AndroidManifest.xml",
                    line = 1,
                    column = 1,
                    severity = DiagnosticSeverity.WARNING,
                    message = "No AndroidManifest.xml found in Gradle project.",
                    suggestion = "Add app/src/main/AndroidManifest.xml if building a custom manifest."
                )
            )
        } else if (manifestPair != null) {
            val mText = manifestPair.second
            if (!mText.contains("<application")) {
                allDiagnostics.add(
                    DiagnosticItem(
                        filePath = manifestPair.first,
                        line = 1,
                        column = 1,
                        severity = DiagnosticSeverity.ERROR,
                        message = "AndroidManifest.xml is missing <application> tag.",
                        suggestion = "Add an <application android:label=\"@string/app_name\"> block."
                    )
                )
            }
            if (!mText.contains("<activity")) {
                allDiagnostics.add(
                    DiagnosticItem(
                        filePath = manifestPair.first,
                        line = 1,
                        column = 1,
                        severity = DiagnosticSeverity.WARNING,
                        message = "No <activity> launcher entry declared in AndroidManifest.xml.",
                        suggestion = "Declare <activity android:name=\".MainActivity\" android:exported=\"true\">."
                    )
                )
            }
        }

        files.forEach { (path, content) ->
            allDiagnostics.addAll(analyzeFile(path, content))
        }
        return allDiagnostics
    }

    private fun analyzeXml(path: String, content: String): List<DiagnosticItem> {
        if (content.isBlank()) {
            return listOf(
                DiagnosticItem(
                    filePath = path,
                    line = 1,
                    column = 1,
                    severity = DiagnosticSeverity.ERROR,
                    message = "XML file is empty.",
                    suggestion = "Add a valid root XML element."
                )
            )
        }
        return try {
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            parser.setInput(StringReader(content))
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                event = parser.next()
            }
            emptyList()
        } catch (e: Exception) {
            val line = Regex("""line:?\s*(\d+)""", RegexOption.IGNORE_CASE)
                .find(e.message ?: "")?.groupValues?.get(1)?.toIntOrNull() ?: 1
            listOf(
                DiagnosticItem(
                    filePath = path,
                    line = line,
                    column = 1,
                    severity = DiagnosticSeverity.ERROR,
                    message = "XML Parse Error: ${e.message ?: "Malformed XML syntax"}",
                    suggestion = "Check opening/closing tags and quoted attribute values."
                )
            )
        }
    }

    private fun analyzeJson(path: String, content: String): List<DiagnosticItem> {
        val trimmed = content.trim()
        if (trimmed.isEmpty()) return emptyList()
        return try {
            if (trimmed.startsWith("[")) JSONArray(trimmed) else JSONObject(trimmed)
            emptyList()
        } catch (e: Exception) {
            listOf(
                DiagnosticItem(
                    filePath = path,
                    line = 1,
                    column = 1,
                    severity = DiagnosticSeverity.ERROR,
                    message = "Invalid JSON: ${e.message}",
                    suggestion = "Ensure keys are double-quoted and trailing commas are removed."
                )
            )
        }
    }

    private fun analyzeBracesAndStrings(
        path: String,
        content: String,
        language: CodeLanguage
    ): List<DiagnosticItem> {
        val diagnostics = mutableListOf<DiagnosticItem>()
        val stack = ArrayDeque<Triple<Char, Int, Int>>()
        var line = 1
        var col = 1
        var inString: Char? = null
        var inLineComment = false
        var inBlockComment = false
        var i = 0

        while (i < content.length) {
            val c = content[i]
            val next = content.getOrNull(i + 1)

            if (c == '\n') {
                if (inString != null) {
                    diagnostics.add(
                        DiagnosticItem(
                            filePath = path,
                            line = line,
                            column = col,
                            severity = DiagnosticSeverity.ERROR,
                            message = "Unclosed string literal ($inString) before end of line.",
                            suggestion = "Add closing $inString quote on line $line."
                        )
                    )
                    inString = null
                }
                inLineComment = false
                line++
                col = 1
                i++
                continue
            }

            if (inLineComment) {
                col++; i++; continue
            }
            if (inBlockComment) {
                if (c == '*' && next == '/') {
                    inBlockComment = false
                    col += 2; i += 2; continue
                }
                col++; i++; continue
            }
            if (inString != null) {
                if (c == '\\') {
                    col += 2; i += 2; continue
                }
                if (c == inString) inString = null
                col++; i++; continue
            }

            if (c == '/' && next == '/') {
                inLineComment = true; col += 2; i += 2; continue
            }
            if (c == '/' && next == '*') {
                inBlockComment = true; col += 2; i += 2; continue
            }
            if (c == '"' || c == '\'') {
                inString = c; col++; i++; continue
            }

            when (c) {
                '(', '{', '[' -> stack.addLast(Triple(c, line, col))
                ')', '}', ']' -> {
                    val expected = when (c) {
                        ')' -> '('
                        '}' -> '{'
                        else -> '['
                    }
                    if (stack.isEmpty()) {
                        diagnostics.add(
                            DiagnosticItem(
                                filePath = path,
                                line = line,
                                column = col,
                                severity = DiagnosticSeverity.ERROR,
                                message = "Unexpected closing '$c' with no matching '$expected'.",
                                suggestion = "Remove extra '$c' or add opening '$expected'."
                            )
                        )
                    } else {
                        val top = stack.removeLast()
                        if (top.first != expected) {
                            diagnostics.add(
                                DiagnosticItem(
                                    filePath = path,
                                    line = line,
                                    column = col,
                                    severity = DiagnosticSeverity.ERROR,
                                    message = "Mismatched '$c': expected closing for '${top.first}' opened on line ${top.second}.",
                                    suggestion = "Match '${top.first}' with its proper closing delimiter."
                                )
                            )
                        }
                    }
                }
            }
            col++
            i++
        }

        if (inBlockComment) {
            diagnostics.add(
                DiagnosticItem(
                    filePath = path,
                    line = line,
                    column = col,
                    severity = DiagnosticSeverity.ERROR,
                    message = "Unclosed block comment /* ... */.",
                    suggestion = "Add closing */ at the end of the comment."
                )
            )
        }
        while (stack.isNotEmpty()) {
            val unclosed = stack.removeLast()
            diagnostics.add(
                DiagnosticItem(
                    filePath = path,
                    line = unclosed.second,
                    column = unclosed.third,
                    severity = DiagnosticSeverity.ERROR,
                    message = "Unclosed '${unclosed.first}' opened on line ${unclosed.second}.",
                    suggestion = "Add matching closing bracket."
                )
            )
        }

        if (language == CodeLanguage.JAVA) {
            content.lines().forEachIndexed { idx, raw ->
                val t = raw.trim()
                if (t.isNotEmpty() &&
                    !t.startsWith("//") && !t.startsWith("/*") && !t.startsWith("*") &&
                    !t.startsWith("@") &&
                    !t.endsWith(";") && !t.endsWith("{") && !t.endsWith("}") &&
                    !t.startsWith("if") && !t.startsWith("else") && !t.startsWith("for") &&
                    !t.startsWith("while") && !t.startsWith("public class") && !t.startsWith("class")
                ) {
                    diagnostics.add(
                        DiagnosticItem(
                            filePath = path,
                            line = idx + 1,
                            column = raw.length,
                            severity = DiagnosticSeverity.WARNING,
                            message = "Possible missing semicolon ';' in Java statement.",
                            suggestion = "Append ';' at the end of line ${idx + 1}."
                        )
                    )
                }
            }
        }
        return diagnostics
    }

    private fun analyzePython(path: String, content: String): List<DiagnosticItem> {
        val diagnostics = mutableListOf<DiagnosticItem>()
        content.lines().forEachIndexed { idx, raw ->
            val trimmed = raw.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) return@forEachIndexed
            if (raw.contains('\t') && raw.startsWith(" ")) {
                diagnostics.add(
                    DiagnosticItem(
                        filePath = path,
                        line = idx + 1,
                        column = 1,
                        severity = DiagnosticSeverity.WARNING,
                        message = "Mixed tabs and spaces in Python indentation.",
                        suggestion = "Use spaces consistently."
                    )
                )
            }
            if ((trimmed.startsWith("def ") || trimmed.startsWith("class ") ||
                    trimmed.startsWith("if ") || trimmed.startsWith("elif ") ||
                    trimmed.startsWith("for ") || trimmed.startsWith("while ") ||
                    trimmed == "else") && !trimmed.endsWith(":")) {
                diagnostics.add(
                    DiagnosticItem(
                        filePath = path,
                        line = idx + 1,
                        column = raw.length,
                        severity = DiagnosticSeverity.ERROR,
                        message = "Expected ':' at end of Python block header.",
                        suggestion = "Add ':' at the end of line ${idx + 1}."
                    )
                )
            }
        }
        return diagnostics
    }

    private fun analyzeHtml(path: String, content: String): List<DiagnosticItem> {
        val diagnostics = mutableListOf<DiagnosticItem>()
        val openScripts = Regex("<script\\b", RegexOption.IGNORE_CASE).findAll(content).count()
        val closeScripts = Regex("</script>", RegexOption.IGNORE_CASE).findAll(content).count()
        if (openScripts != closeScripts) {
            diagnostics.add(
                DiagnosticItem(
                    filePath = path,
                    line = 1,
                    column = 1,
                    severity = DiagnosticSeverity.ERROR,
                    message = "Mismatched <script> tags ($openScripts opening vs $closeScripts closing).",
                    suggestion = "Ensure every <script> tag has a closing </script> tag."
                )
            )
        }
        val scriptMatch = Regex("<script[^>]*>([\\s\\S]*?)</script>", RegexOption.IGNORE_CASE).find(content)
        if (scriptMatch != null) {
            diagnostics.addAll(
                analyzeBracesAndStrings(path, scriptMatch.groupValues[1], CodeLanguage.JAVASCRIPT)
            )
        }
        return diagnostics
    }
}
