package com.example.engine.editor

import com.example.model.CodeLanguage

data class CodeSuggestion(
    val label: String,
    val insertText: String,
    val detail: String
)

object AutocompleteEngine {

    private val kotlinSuggestions = listOf(
        CodeSuggestion("override fun onCreate", "override fun onCreate(savedInstanceState: Bundle?) {\n    super.onCreate(savedInstanceState)\n}", "Activity lifecycle"),
        CodeSuggestion("setContentView", "setContentView(R.layout.activity_main)", "Bind XML layout"),
        CodeSuggestion("findViewById", "findViewById<TextView>(R.id.)", "Lookup View"),
        CodeSuggestion("WebView", "val webView = WebView(this).apply {\n    settings.javaScriptEnabled = true\n}", "Embedded WebView"),
        CodeSuggestion("fun ", "fun name() {\n    \n}", "Function declaration"),
        CodeSuggestion("val ", "val name = ", "Immutable variable"),
        CodeSuggestion("var ", "var name = ", "Mutable variable"),
        CodeSuggestion("class ", "class MyClass {\n    \n}", "Class declaration"),
        CodeSuggestion("if ", "if (condition) {\n    \n}", "Conditional"),
        CodeSuggestion("when ", "when (value) {\n    else -> {}\n}", "Pattern branch"),
        CodeSuggestion("Toast.makeText", "Toast.makeText(this, \"Message\", Toast.LENGTH_SHORT).show()", "Android Toast")
    )

    private val xmlSuggestions = listOf(
        CodeSuggestion("<TextView", "<TextView\n    android:layout_width=\"wrap_content\"\n    android:layout_height=\"wrap_content\"\n    android:text=\"Hello\" />", "Text widget"),
        CodeSuggestion("<Button", "<Button\n    android:layout_width=\"wrap_content\"\n    android:layout_height=\"wrap_content\"\n    android:text=\"Click\" />", "Button widget"),
        CodeSuggestion("<LinearLayout", "<LinearLayout\n    android:layout_width=\"match_parent\"\n    android:layout_height=\"wrap_content\"\n    android:orientation=\"vertical\">\n</LinearLayout>", "Container"),
        CodeSuggestion("android:layout_width", "android:layout_width=\"match_parent\"", "Width attribute"),
        CodeSuggestion("android:layout_height", "android:layout_height=\"wrap_content\"", "Height attribute"),
        CodeSuggestion("android:text", "android:text=\"\"", "Label text"),
        CodeSuggestion("android:textColor", "android:textColor=\"#F0F6FC\"", "Hex text color"),
        CodeSuggestion("android:background", "android:background=\"#161B22\"", "Background"),
        CodeSuggestion("android:padding", "android:padding=\"16dp\"", "Inner spacing")
    )

    private val jsHtmlSuggestions = listOf(
        CodeSuggestion("requestAnimationFrame", "requestAnimationFrame(loop);", "60fps game loop"),
        CodeSuggestion("document.getElementById", "document.getElementById('')", "DOM lookup"),
        CodeSuggestion("addEventListener", "addEventListener('pointerdown', (e) => {\n  \n});", "Touch event"),
        CodeSuggestion("ctx.fillRect", "ctx.fillRect(x, y, w, h);", "Canvas draw rect"),
        CodeSuggestion("ctx.fillStyle", "ctx.fillStyle = '#38bdf8';", "Canvas color"),
        CodeSuggestion("function ", "function name() {\n  \n}", "JS function"),
        CodeSuggestion("const ", "const name = ", "Constant"),
        CodeSuggestion("console.log", "console.log();", "Debug log")
    )

    private val pythonSuggestions = listOf(
        CodeSuggestion("def ", "def func_name():\n    pass", "Python function"),
        CodeSuggestion("for i in range", "for i in range(10):\n    print(i)", "Range loop"),
        CodeSuggestion("if __name__", "if __name__ == \"__main__\":\n    ", "Entry point"),
        CodeSuggestion("print(", "print()", "Print output"),
        CodeSuggestion("class ", "class MyObject:\n    def __init__(self):\n        pass", "Python class")
    )

    fun suggest(code: String, cursor: Int, language: CodeLanguage): List<CodeSuggestion> {
        val before = code.substring(0, cursor.coerceIn(0, code.length))
        val prefix = before.takeLastWhile { it.isLetterOrDigit() || it == '_' || it == '<' || it == ':' }
        val pool = when (language) {
            CodeLanguage.KOTLIN, CodeLanguage.JAVA, CodeLanguage.GRADLE -> kotlinSuggestions
            CodeLanguage.XML -> xmlSuggestions
            CodeLanguage.HTML, CodeLanguage.JAVASCRIPT, CodeLanguage.CSS -> jsHtmlSuggestions
            CodeLanguage.PYTHON -> pythonSuggestions
            else -> emptyList()
        }
        if (prefix.isBlank()) return pool.take(6)
        val filtered = pool.filter {
            it.label.contains(prefix, ignoreCase = true) || it.insertText.contains(prefix, ignoreCase = true)
        }
        return if (filtered.isNotEmpty()) filtered.take(8) else pool.take(5)
    }
}
