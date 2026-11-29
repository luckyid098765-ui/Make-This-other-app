package com.example.engine.runtime

import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader

data class PreviewXmlNode(
    val tag: String,
    val id: String?,
    val text: String?,
    val hint: String?,
    val orientation: String,
    val backgroundHex: String?,
    val textColorHex: String?,
    val textSizeSp: Float,
    val paddingDp: Float,
    val gravityCenter: Boolean,
    val children: List<PreviewXmlNode>
)

object AndroidXmlPreviewParser {

    fun parseResources(stringsXml: String?, colorsXml: String?): Pair<Map<String, String>, Map<String, String>> {
        val strings = mutableMapOf<String, String>()
        val colors = mutableMapOf<String, String>()

        if (!stringsXml.isNullOrBlank()) {
            runCatching {
                val p = Xml.newPullParser()
                p.setInput(StringReader(stringsXml))
                var ev = p.eventType
                while (ev != XmlPullParser.END_DOCUMENT) {
                    if (ev == XmlPullParser.START_TAG && p.name == "string") {
                        val name = p.getAttributeValue(null, "name")
                        val value = p.nextText()
                        if (name != null) strings[name] = value
                    }
                    ev = p.next()
                }
            }
        }

        if (!colorsXml.isNullOrBlank()) {
            runCatching {
                val p = Xml.newPullParser()
                p.setInput(StringReader(colorsXml))
                var ev = p.eventType
                while (ev != XmlPullParser.END_DOCUMENT) {
                    if (ev == XmlPullParser.START_TAG && p.name == "color") {
                        val name = p.getAttributeValue(null, "name")
                        val value = p.nextText()
                        if (name != null) colors[name] = value
                    }
                    ev = p.next()
                }
            }
        }
        return strings to colors
    }

    fun parseLayout(
        layoutXml: String,
        strings: Map<String, String>,
        colors: Map<String, String>
    ): Result<PreviewXmlNode> = runCatching {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(layoutXml))
        var event = parser.eventType
        while (event != XmlPullParser.START_TAG && event != XmlPullParser.END_DOCUMENT) {
            event = parser.next()
        }
        if (event != XmlPullParser.START_TAG) {
            throw IllegalStateException("No root XML view tag found in layout.")
        }
        readElement(parser, strings, colors)
    }

    private fun readElement(
        parser: XmlPullParser,
        strings: Map<String, String>,
        colors: Map<String, String>
    ): PreviewXmlNode {
        val tag = parser.name.substringAfterLast('.')
        var id: String? = null
        var text: String? = null
        var hint: String? = null
        var orientation = "vertical"
        var bg: String? = null
        var textColor: String? = null
        var textSize = 15f
        var padding = 0f
        var gravityCenter = false

        for (i in 0 until parser.attributeCount) {
            val attr = parser.getAttributeName(i)
            val rawVal = parser.getAttributeValue(i)
            when {
                attr.endsWith("id") -> id = rawVal.substringAfterLast('/')
                attr.endsWith("text") -> text = resolveString(rawVal, strings)
                attr.endsWith("hint") -> hint = resolveString(rawVal, strings)
                attr.endsWith("orientation") -> orientation = rawVal
                attr.endsWith("background") -> bg = resolveColor(rawVal, colors)
                attr.endsWith("textColor") -> textColor = resolveColor(rawVal, colors)
                attr.endsWith("textSize") -> textSize = rawVal.replace(Regex("[^0-9.]"), "").toFloatOrNull() ?: 15f
                attr.endsWith("padding") -> padding = rawVal.replace(Regex("[^0-9.]"), "").toFloatOrNull() ?: 0f
                attr.endsWith("gravity") -> gravityCenter = rawVal.contains("center")
            }
        }

        val children = mutableListOf<PreviewXmlNode>()
        var event = parser.next()
        while (event != XmlPullParser.END_TAG && event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) {
                children.add(readElement(parser, strings, colors))
            }
            event = parser.next()
        }

        return PreviewXmlNode(
            tag = tag,
            id = id,
            text = text,
            hint = hint,
            orientation = orientation,
            backgroundHex = bg,
            textColorHex = textColor,
            textSizeSp = textSize,
            paddingDp = padding,
            gravityCenter = gravityCenter,
            children = children
        )
    }

    private fun resolveString(value: String, strings: Map<String, String>): String {
        if (value.startsWith("@string/")) {
            val key = value.removePrefix("@string/")
            return strings[key] ?: value
        }
        return value
    }

    private fun resolveColor(value: String, colors: Map<String, String>): String? {
        if (value.startsWith("@color/")) {
            val key = value.removePrefix("@color/")
            return colors[key]
        }
        return if (value.startsWith("#")) value else null
    }

    fun renderNodeToHtml(node: PreviewXmlNode, appName: String): String {
        val bodyHtml = nodeToHtml(node)
        return """
            <!DOCTYPE html>
            <html>
            <head>
              <meta name="viewport" content="width=device-width, initial-scale=1.0">
              <style>
                * { box-sizing: border-box; margin: 0; padding: 0; font-family: system-ui, sans-serif; }
                body { background: #0d1117; color: #f0f6fc; min-height: 100vh; }
                button { border: none; border-radius: 10px; padding: 12px 20px; font-weight: 700; cursor: pointer; }
                input { border: 1px solid #30363d; border-radius: 8px; padding: 10px; background: #161b22; color: #f0f6fc; }
              </style>
            </head>
            <body>
              $bodyHtml
              <script>
                document.querySelectorAll('button').forEach(btn => {
                  btn.addEventListener('click', () => {
                    const t = document.getElementById('tvTitle') || document.querySelector('[data-tv]');
                    if (t) t.textContent = '$appName • Action Executed!';
                  });
                });
              </script>
            </body>
            </html>
        """.trimIndent()
    }

    private fun nodeToHtml(node: PreviewXmlNode): String {
        val style = buildString {
            node.backgroundHex?.let { append("background:$it;") }
            node.textColorHex?.let { append("color:$it;") }
            append("font-size:${node.textSizeSp}px;")
            if (node.paddingDp > 0) append("padding:${node.paddingDp}px;")
            if (node.gravityCenter) append("align-items:center;justify-content:center;text-align:center;")
        }
        return when (node.tag) {
            "LinearLayout", "FrameLayout", "RelativeLayout", "ConstraintLayout", "ScrollView" -> {
                val dir = if (node.orientation == "horizontal") "row" else "column"
                val inner = node.children.joinToString("\n") { nodeToHtml(it) }
                "<div style=\"display:flex;flex-direction:$dir;gap:10px;min-height:100vh;$style\">$inner</div>"
            }
            "TextView" -> {
                val idAttr = node.id?.let { "id=\"$it\" " } ?: ""
                "<div ${idAttr}data-tv=\"1\" style=\"$style\">${escapeHtml(node.text ?: "")}</div>"
            }
            "Button" -> {
                val idAttr = node.id?.let { "id=\"$it\" " } ?: ""
                "<button $idAttr style=\"$style\">${escapeHtml(node.text ?: "Button")}</button>"
            }
            "EditText" -> {
                val idAttr = node.id?.let { "id=\"$it\" " } ?: ""
                "<input $idAttr value=\"${escapeHtml(node.text ?: "")}\" placeholder=\"${escapeHtml(node.hint ?: "")}\" style=\"$style\" />"
            }
            else -> node.children.joinToString("\n") { nodeToHtml(it) }
        }
    }

    private fun escapeHtml(s: String): String =
        s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
}
