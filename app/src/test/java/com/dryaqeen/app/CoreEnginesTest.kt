package com.dryaqeen.app

import com.dryaqeen.app.core.ai.SvgSanitizer
import com.dryaqeen.app.core.common.BidiTextUtils
import com.dryaqeen.app.core.ink.Point2D
import com.dryaqeen.app.core.ink.ShapeRecognizer
import com.dryaqeen.app.domain.model.MnemonicBuilder
import com.dryaqeen.app.domain.model.MorphologyAnalyzer
import com.dryaqeen.app.domain.model.MorphologyConfidence
import com.dryaqeen.app.domain.model.ShapeType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class CoreEnginesTest {

    @Test
    fun svgSanitizer_blocksScriptsEventHandlersAndExternalUrls() {
        val malicious = """
            <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 600 320" onload="alert(1)">
                <script>alert('xss')</script>
                <foreignObject><body xmlns="http://www.w3.org/1999/xhtml">bad</body></foreignObject>
                <image href="https://evil.example/a.png" width="10" height="10"/>
                <rect x="20" y="20" width="120" height="60" fill="#2C6E75" onclick="steal()"/>
                <text x="80" y="55" fill="white">Heart</text>
            </svg>
        """.trimIndent()
        val result = SvgSanitizer.sanitize(malicious)
        assertNotNull(result.svg)
        val safe = result.svg!!
        assertFalse(safe.contains("script", ignoreCase = true))
        assertFalse(safe.contains("foreignObject", ignoreCase = true))
        assertFalse(safe.contains("onload", ignoreCase = true))
        assertFalse(safe.contains("onclick", ignoreCase = true))
        assertFalse(safe.contains("evil.example", ignoreCase = true))
        assertTrue(safe.contains("<rect"))
        assertTrue(safe.contains("Heart"))
        assertTrue(result.strippedItemsCount >= 4)
    }

    @Test
    fun svgSanitizer_rejectsIncompleteContent() {
        val res = SvgSanitizer.sanitize("<div>not an svg</div>")
        assertNull(res.svg)
    }

    @Test
    fun shapeRecognizer_detectsLineAndCircle() {
        val line = (0..10).map { i -> Point2D(i * 20f, 50f + (if (i % 2 == 0) 1f else -1f)) }
        assertEquals(ShapeType.LINE, ShapeRecognizer.recognize(line)?.type)

        val circle = (0..24).map { i ->
            val a = 2.0 * PI * i / 24.0
            Point2D(200f + 80f * cos(a).toFloat(), 200f + 80f * sin(a).toFloat())
        }
        assertEquals(ShapeType.CIRCLE, ShapeRecognizer.recognize(circle)?.type)
    }

    @Test
    fun morphologyAnalyzer_distinguishesHeuristicFromUnknown() {
        val (parts, conf) = MorphologyAnalyzer.analyzeHeuristic("pericarditis")
        assertEquals(MorphologyConfidence.HEURISTIC, conf)
        assertTrue(parts.any { it.role == "Prefix" && it.text.startsWith("peri") })
        assertTrue(parts.any { it.role == "Suffix" && it.text.endsWith("itis") })

        val (empty, unk) = MorphologyAnalyzer.analyzeHeuristic("xzyq")
        assertEquals(MorphologyConfidence.UNKNOWN, unk)
        assertTrue(empty.isEmpty())
    }

    @Test
    fun bidiUtils_isolatesEnglishTermsAndFormatsDuration() {
        val mixed = BidiTextUtils.formatMixedMedicalText("يظهر في مرض Pericarditis ارتفاع قطعة ST")
        assertTrue(mixed.contains('\u2066'))
        assertTrue(mixed.contains('\u2069'))
        assertEquals("02:05", BidiTextUtils.formatDurationMs(125_000L))
        assertEquals("01:01:01", BidiTextUtils.formatDurationMs(3_661_000L))
    }

    @Test
    fun mnemonicBuilder_preservesEveryItem() {
        val items = listOf("Methanol", "Uremia", "DKA", "Propylene glycol", "Isoniazid", "Lactic acidosis")
        val res = MnemonicBuilder.buildOfflineAcronym("High AG", items, "en")
        assertTrue(res.preservedAllItems)
        assertEquals(items.size, res.mappedItems.size)
        assertEquals("M-U-D-P-I-L", res.acronym)
    }
}
