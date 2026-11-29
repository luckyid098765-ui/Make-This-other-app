package com.example.engine.editor

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import com.example.model.CodeLanguage
import com.example.ui.theme.EditorBracketMatch
import com.example.ui.theme.EditorMatchHighlight
import com.example.ui.theme.SyntaxAnnotation
import com.example.ui.theme.SyntaxAttribute
import com.example.ui.theme.SyntaxComment
import com.example.ui.theme.SyntaxDefault
import com.example.ui.theme.SyntaxFunction
import com.example.ui.theme.SyntaxKeyword
import com.example.ui.theme.SyntaxNumber
import com.example.ui.theme.SyntaxString
import com.example.ui.theme.SyntaxTag
import com.example.ui.theme.SyntaxType

object SyntaxHighlighter {

    private val kotlinKeywords = setOf(
        "package", "import", "class", "interface", "object", "fun", "val", "var",
        "override", "private", "public", "protected", "internal", "open", "abstract",
        "sealed", "data", "enum", "companion", "init", "if", "else", "when", "for",
        "while", "do", "return", "break", "continue", "try", "catch", "finally",
        "throw", "null", "true", "false", "this", "super", "is", "as", "in", "by",
        "suspend", "inline", "const", "lateinit", "apply", "let", "run", "also"
    )

    private val javaKeywords = setOf(
        "package", "import", "public", "private", "protected", "class", "interface",
        "extends", "implements", "static", "final", "void", "int", "long", "double",
        "float", "boolean", "char", "byte", "new", "return", "if", "else", "switch",
        "case", "default", "for", "while", "do", "break", "continue", "try", "catch",
        "finally", "throw", "throws", "null", "true", "false", "this", "super"
    )

    private val jsKeywords = setOf(
        "const", "let", "var", "function", "return", "if", "else", "for", "while",
        "switch", "case", "break", "continue", "try", "catch", "throw", "new",
        "class", "extends", "import", "export", "default", "async", "await",
        "true", "false", "null", "undefined", "this", "typeof", "document", "window"
    )

    private val pythonKeywords = setOf(
        "def", "class", "if", "elif", "else", "for", "while", "break", "continue",
        "return", "import", "from", "as", "try", "except", "finally", "raise",
        "with", "pass", "lambda", "yield", "and", "or", "not", "in", "is",
        "True", "False", "None", "print", "range", "len", "self"
    )

    fun highlight(
        code: String,
        language: CodeLanguage,
        searchQuery: String = "",
        caseSensitive: Boolean = false,
        bracketPair: Pair<Int, Int>? = null
    ): AnnotatedString {
        if (code.isEmpty()) return AnnotatedString("")

        return buildAnnotatedString {
            append(code)
            addStyle(SpanStyle(color = SyntaxDefault), 0, code.length)

            when (language) {
                CodeLanguage.XML, CodeLanguage.HTML -> highlightMarkup(code)
                CodeLanguage.CSS -> highlightCss(code)
                CodeLanguage.JSON -> highlightJson(code)
                CodeLanguage.PYTHON -> highlightCStyleOrPython(code, pythonKeywords, hashComments = true)
                CodeLanguage.KOTLIN, CodeLanguage.GRADLE -> highlightCStyleOrPython(code, kotlinKeywords, hashComments = false)
                CodeLanguage.JAVA -> highlightCStyleOrPython(code, javaKeywords, hashComments = false)
                CodeLanguage.JAVASCRIPT -> highlightCStyleOrPython(code, jsKeywords, hashComments = false)
                CodeLanguage.MARKDOWN -> highlightMarkdown(code)
                CodeLanguage.TEXT -> Unit
            }

            if (searchQuery.isNotEmpty()) {
                var idx = code.indexOf(searchQuery, 0, ignoreCase = !caseSensitive)
                while (idx >= 0) {
                    addStyle(SpanStyle(background = EditorMatchHighlight), idx, idx + searchQuery.length)
                    idx = code.indexOf(searchQuery, idx + searchQuery.length.coerceAtLeast(1), ignoreCase = !caseSensitive)
                }
            }

            if (bracketPair != null) {
                val (openIdx, closeIdx) = bracketPair
                if (openIdx in code.indices) {
                    addStyle(SpanStyle(background = EditorBracketMatch, fontWeight = FontWeight.Bold), openIdx, openIdx + 1)
                }
                if (closeIdx in code.indices) {
                    addStyle(SpanStyle(background = EditorBracketMatch, fontWeight = FontWeight.Bold), closeIdx, closeIdx + 1)
                }
            }
        }
    }

    private fun AnnotatedString.Builder.highlightCStyleOrPython(
        code: String,
        keywords: Set<String>,
        hashComments: Boolean
    ) {
        val commentPattern = if (hashComments) """#[^\n]*""" else """//[^\n]*|/\*[\s\S]*?\*/"""
        val tokenRegex = Regex(
            """($commentPattern)|("(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*')|(@[A-Za-z_][A-Za-z0-9_]*)|\b(\d+(?:\.\d+)?[fFL]?)\b|\b([A-Za-z_][A-Za-z0-9_]*)\b"""
        )
        tokenRegex.findAll(code).forEach { m ->
            val start = m.range.first
            val end = m.range.last + 1
            when {
                m.groups[1] != null -> addStyle(SpanStyle(color = SyntaxComment), start, end)
                m.groups[2] != null -> addStyle(SpanStyle(color = SyntaxString), start, end)
                m.groups[3] != null -> addStyle(SpanStyle(color = SyntaxAnnotation), start, end)
                m.groups[4] != null -> addStyle(SpanStyle(color = SyntaxNumber), start, end)
                m.groups[5] != null -> {
                    val word = m.value
                    when {
                        word in keywords -> addStyle(SpanStyle(color = SyntaxKeyword, fontWeight = FontWeight.Medium), start, end)
                        word.first().isUpperCase() -> addStyle(SpanStyle(color = SyntaxType), start, end)
                        end < code.length && code[end] == '(' -> addStyle(SpanStyle(color = SyntaxFunction), start, end)
                    }
                }
            }
        }
    }

    private fun AnnotatedString.Builder.highlightMarkup(code: String) {
        val regex = Regex("""(<!--[\s\S]*?-->)|(</?[A-Za-z0-9_.:-]+)|([A-Za-z0-9_:-]+(?=\s*=))|("(?:\\.|[^"\\])*")""")
        regex.findAll(code).forEach { m ->
            val start = m.range.first
            val end = m.range.last + 1
            when {
                m.groups[1] != null -> addStyle(SpanStyle(color = SyntaxComment), start, end)
                m.groups[2] != null -> addStyle(SpanStyle(color = SyntaxTag, fontWeight = FontWeight.Medium), start, end)
                m.groups[3] != null -> addStyle(SpanStyle(color = SyntaxAttribute), start, end)
                m.groups[4] != null -> addStyle(SpanStyle(color = SyntaxString), start, end)
            }
        }
    }

    private fun AnnotatedString.Builder.highlightCss(code: String) {
        val regex = Regex("""(/\*[\s\S]*?\*/)|([.#]?[A-Za-z_-][A-Za-z0-9_-]*(?=\s*\{))|([A-Za-z-]+(?=\s*:))|("(?:\\.|[^"\\])*"|#[0-9a-fA-F]{3,8}|\b\d+(?:px|em|rem|%|vh|vw)?\b)""")
        regex.findAll(code).forEach { m ->
            val start = m.range.first
            val end = m.range.last + 1
            when {
                m.groups[1] != null -> addStyle(SpanStyle(color = SyntaxComment), start, end)
                m.groups[2] != null -> addStyle(SpanStyle(color = SyntaxTag), start, end)
                m.groups[3] != null -> addStyle(SpanStyle(color = SyntaxAttribute), start, end)
                m.groups[4] != null -> addStyle(SpanStyle(color = SyntaxNumber), start, end)
            }
        }
    }

    private fun AnnotatedString.Builder.highlightJson(code: String) {
        val regex = Regex("""("(?:\\.|[^"\\])*"(?=\s*:))|("(?:\\.|[^"\\])*")|\b(true|false|null)\b|\b(-?\d+(?:\.\d+)?)\b""")
        regex.findAll(code).forEach { m ->
            val start = m.range.first
            val end = m.range.last + 1
            when {
                m.groups[1] != null -> addStyle(SpanStyle(color = SyntaxAttribute), start, end)
                m.groups[2] != null -> addStyle(SpanStyle(color = SyntaxString), start, end)
                m.groups[3] != null -> addStyle(SpanStyle(color = SyntaxKeyword), start, end)
                m.groups[4] != null -> addStyle(SpanStyle(color = SyntaxNumber), start, end)
            }
        }
    }

    private fun AnnotatedString.Builder.highlightMarkdown(code: String) {
        Regex("""(^#{1,6}\s.*$)|(`[^`]+`)""", RegexOption.MULTILINE).findAll(code).forEach { m ->
            val color: Color = if (m.groups[1] != null) SyntaxKeyword else SyntaxString
            addStyle(SpanStyle(color = color, fontWeight = FontWeight.SemiBold), m.range.first, m.range.last + 1)
        }
    }

    fun findMatchingBracket(text: String, cursor: Int): Pair<Int, Int>? {
        if (text.isEmpty()) return null
        val candidates = listOf(cursor, cursor - 1).filter { it in text.indices }
        val openChars = mapOf('(' to ')', '{' to '}', '[' to ']', '<' to '>')
        val closeChars = mapOf(')' to '(', '}' to '{', ']' to '[', '>' to '<')

        for (pos in candidates) {
            val ch = text[pos]
            if (ch in openChars) {
                val target = openChars.getValue(ch)
                var depth = 0
                for (i in pos until text.length) {
                    if (text[i] == ch) depth++
                    else if (text[i] == target) {
                        depth--
                        if (depth == 0) return pos to i
                    }
                }
            } else if (ch in closeChars) {
                val target = closeChars.getValue(ch)
                var depth = 0
                for (i in pos downTo 0) {
                    if (text[i] == ch) depth++
                    else if (text[i] == target) {
                        depth--
                        if (depth == 0) return i to pos
                    }
                }
            }
        }
        return null
    }

    fun formatCode(code: String, language: CodeLanguage, tabWidth: Int): String {
        val indentUnit = " ".repeat(tabWidth.coerceIn(2, 8))
        return when (language) {
            CodeLanguage.KOTLIN, CodeLanguage.JAVA, CodeLanguage.JAVASCRIPT, CodeLanguage.CSS, CodeLanguage.GRADLE, CodeLanguage.JSON -> {
                val lines = code.lines()
                val out = mutableListOf<String>()
                var depth = 0
                for (raw in lines) {
                    val trimmed = raw.trim()
                    if (trimmed.isEmpty()) {
                        out.add("")
                        continue
                    }
                    if (trimmed.startsWith("}") || trimmed.startsWith("]") || trimmed.startsWith(")")) {
                        depth = (depth - 1).coerceAtLeast(0)
                    }
                    out.add(indentUnit.repeat(depth) + trimmed)
                    val opens = trimmed.count { it == '{' }
                    val closes = trimmed.count { it == '}' }
                    val delta = opens - closes
                    if (trimmed.startsWith("}")) {
                        depth = (depth + delta + 1).coerceAtLeast(0)
                    } else {
                        depth = (depth + delta).coerceAtLeast(0)
                    }
                }
                out.joinToString("\n")
            }
            CodeLanguage.XML, CodeLanguage.HTML -> {
                val lines = code.lines()
                val out = mutableListOf<String>()
                var depth = 0
                for (raw in lines) {
                    val trimmed = raw.trim()
                    if (trimmed.isEmpty()) {
                        out.add("")
                        continue
                    }
                    if (trimmed.startsWith("</")) {
                        depth = (depth - 1).coerceAtLeast(0)
                    }
                    out.add(indentUnit.repeat(depth) + trimmed)
                    val isOpening = trimmed.startsWith("<") &&
                        !trimmed.startsWith("</") &&
                        !trimmed.startsWith("<?") &&
                        !trimmed.startsWith("<!") &&
                        !trimmed.endsWith("/>") &&
                        !trimmed.contains("</")
                    if (isOpening) depth++
                }
                out.joinToString("\n")
            }
            else -> code
        }
    }

    fun computeAutoIndentForNewline(previousText: String, cursor: Int, tabWidth: Int): String {
        val before = previousText.substring(0, cursor.coerceIn(0, previousText.length))
        val lastLine = before.substringAfterLast('\n')
        val leadingSpaces = lastLine.takeWhile { it == ' ' || it == '\t' }
        val trimmed = lastLine.trimEnd()
        val extra = if (trimmed.endsWith("{") || trimmed.endsWith(":") || (trimmed.startsWith("<") && !trimmed.endsWith("/>") && !trimmed.contains("</") && !trimmed.startsWith("</") && !trimmed.startsWith("<?"))) {
            " ".repeat(tabWidth.coerceIn(2, 8))
        } else {
            ""
        }
        return "\n" + leadingSpaces + extra
    }
}
