package com.dryaqeen.app.core.ai

import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource
import java.io.StringReader
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory

data class SanitizedSvgResult(
    val svg: String?,
    val rejectedReason: String? = null,
    val strippedItemsCount: Int = 0,
)

/**
 * Strict allowlist sanitizer for AI-generated SVG diagrams using JDK/Android DOM parsing
 * with hardened XXE/DOCTYPE protections.
 * Blocks active elements (<script>, <foreignObject>, <iframe>, <image>, <animate*>),
 * event handler attributes (on*), external URLs (http/https/javascript/data), and CSS injection.
 */
object SvgSanitizer {
    private val allowedTags = setOf(
        "svg", "g", "rect", "circle", "ellipse", "line", "polyline", "polygon",
        "path", "text", "tspan", "title", "desc", "defs", "marker",
    )

    private val allowedAttributes = setOf(
        "xmlns", "width", "height", "viewbox", "x", "y", "x1", "y1", "x2", "y2",
        "cx", "cy", "r", "rx", "ry", "dx", "dy", "points", "d",
        "fill", "fill-opacity", "stroke", "stroke-width", "stroke-opacity",
        "stroke-dasharray", "stroke-linecap", "stroke-linejoin", "opacity",
        "font-size", "font-weight", "font-family", "text-anchor", "dominant-baseline",
        "transform", "id", "markerwidth", "markerheight", "refx", "refy", "orient",
        "marker-end", "marker-start", "preserveaspectratio",
    )

    private val dangerousUrlRegex = Regex(
        """(javascript:|vbscript:|data:|https?:|file:|@import|expression\s*\()""",
        RegexOption.IGNORE_CASE,
    )

    fun sanitize(rawSvg: String?): SanitizedSvgResult {
        if (rawSvg.isNullOrBlank()) {
            return SanitizedSvgResult(null, "محتوى الرسم فارغ")
        }
        val trimmed = rawSvg.trim()
        val start = trimmed.indexOf("<svg", ignoreCase = true)
        val end = trimmed.lastIndexOf("</svg>", ignoreCase = true)
        if (start < 0 || end < start) {
            return SanitizedSvgResult(null, "بنية SVG غير مكتملة")
        }
        val slice = trimmed.substring(start, end + 6)
            .replace(Regex("""<!--.*?-->""", setOf(RegexOption.DOT_MATCHES_ALL)), "")

        var stripped = 0
        return runCatching {
            val dbf = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = false
                isValidating = false
                isExpandEntityReferences = false
                runCatching { setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true) }
                runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
                runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
                runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
                runCatching { setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false) }
            }
            val builder = dbf.newDocumentBuilder()
            val document = builder.parse(InputSource(StringReader(slice)))
            val root = document.documentElement ?: return@runCatching SanitizedSvgResult(null, "عنصر SVG الجذري مفقود")
            if (root.tagName.lowercase().substringAfter(':') != "svg") {
                return@runCatching SanitizedSvgResult(null, "العنصر الجذري ليس svg")
            }

            val out = StringBuilder()
            fun serializeElement(el: Element) {
                val tag = el.tagName.lowercase().substringAfter(':')
                if (tag !in allowedTags) {
                    stripped++
                    return
                }
                out.append("<").append(tag)
                val attrs = el.attributes
                for (i in 0 until attrs.length) {
                    val attr = attrs.item(i)
                    val attrName = attr.nodeName.lowercase()
                    val attrValue = attr.nodeValue ?: ""
                    val isEventHandler = attrName.startsWith("on")
                    val isSafeUrl = !dangerousUrlRegex.containsMatchIn(attrValue) ||
                        (attrName == "xmlns" && attrValue == "http://www.w3.org/2000/svg") ||
                        (attrName in setOf("marker-end", "marker-start") && attrValue.startsWith("url(#"))
                    if (!isEventHandler && attrName in allowedAttributes && isSafeUrl) {
                        out.append(" ").append(attrName).append("=\"")
                            .append(escapeXml(attrValue)).append("\"")
                    } else {
                        stripped++
                    }
                }
                out.append(">")
                val children = el.childNodes
                for (i in 0 until children.length) {
                    val child = children.item(i)
                    when (child.nodeType) {
                        Node.ELEMENT_NODE -> serializeElement(child as Element)
                        Node.TEXT_NODE -> {
                            val txt = child.nodeValue ?: ""
                            if (txt.isNotBlank()) out.append(escapeXml(txt))
                        }
                    }
                }
                out.append("</").append(tag).append(">")
            }

            serializeElement(root)
            val result = out.toString()
            if (!result.startsWith("<svg") || !result.endsWith("</svg>")) {
                SanitizedSvgResult(null, "فشل التحقق من بنية SVG الآمنة", stripped)
            } else {
                SanitizedSvgResult(svg = result, rejectedReason = null, strippedItemsCount = stripped)
            }
        }.getOrElse {
            SanitizedSvgResult(null, "SVG يحتوي على صياغة XML غير صالحة", stripped)
        }
    }

    private fun escapeXml(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}
