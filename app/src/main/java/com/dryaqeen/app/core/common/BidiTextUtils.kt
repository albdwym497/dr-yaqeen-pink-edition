package com.dryaqeen.app.core.common

/**
 * Utilities for safely mixing Arabic (RTL) prose with English medical terms,
 * abbreviations, numbers, units, and equations (LTR) using Unicode directional isolates.
 */
object BidiTextUtils {
    private const val LRI = '\u2066' // Left-to-Right Isolate
    private const val RLI = '\u2067' // Right-to-Left Isolate
    private const val PDI = '\u2069' // Pop Directional Isolate

    private val ltrSegmentRegex = Regex(
        """([A-Za-z][A-Za-z0-9\-/+.,'()]*(\s+[A-Za-z0-9\-/+.,'()%]+)*|\d+(?:\.\d+)?\s*(?:mg/dL|mmol/L|mEq/L|g/dL|mmHg|kg/m²|kg/m2|mL/min(?:/1\.73m²)?|mOsm/kg|bpm|°C|%|cm|kg|g|mg|μg|mcg|IU/L|U/L|×10\^?\d+/L)?)""",
    )

    private val arabicCharRegex = Regex("""[\u0600-\u06FF\u0750-\u077F\u08A0-\u08FF]""")

    /**
     * Wraps an English medical term or formula in Unicode LRI...PDI isolates
     * so surrounding Arabic punctuation, parentheses, and numbers stay ordered.
     */
    fun isolateLtr(text: String): String {
        if (text.isBlank()) return text
        if (text.startsWith(LRI) && text.endsWith(PDI)) return text
        return "$LRI$text$PDI"
    }

    /**
     * Wraps an Arabic segment in Unicode RLI...PDI isolates when embedded in LTR text.
     */
    fun isolateRtl(text: String): String {
        if (text.isBlank()) return text
        if (text.startsWith(RLI) && text.endsWith(PDI)) return text
        return "$RLI$text$PDI"
    }

    /**
     * Detects whether text contains Arabic script characters.
     */
    fun containsArabic(text: String): Boolean = arabicCharRegex.containsMatchIn(text)

    /**
     * Formats mixed Arabic-English medical text by isolating embedded Latin terms
     * and clinical units so parentheses, slashes, and numerals do not flip.
     */
    fun formatMixedMedicalText(input: String): String {
        if (input.isBlank() || !containsArabic(input)) return input
        return ltrSegmentRegex.replace(input) { match ->
            val segment = match.value
            val hasLetter = segment.any { it in 'A'..'Z' || it in 'a'..'z' }
            val hasUnitOrOperator = segment.contains('/') || segment.contains('%') || segment.contains('²')
            if (hasLetter || hasUnitOrOperator) {
                isolateLtr(segment)
            } else {
                segment
            }
        }
    }

    /**
     * Formats milliseconds into mm:ss or hh:mm:ss for audio sync UI.
     */
    fun formatDurationMs(durationMs: Long): String {
        val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0) {
            "%02d:%02d:%02d".format(hours, minutes, seconds)
        } else {
            "%02d:%02d".format(minutes, seconds)
        }
    }
}
