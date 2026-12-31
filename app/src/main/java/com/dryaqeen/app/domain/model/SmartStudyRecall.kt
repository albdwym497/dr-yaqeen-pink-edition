package com.dryaqeen.app.domain.model

/**
 * Pure Kotlin offline active-recall & cloze-deletion helpers powering the Smart Immersive Reader
 * even when Gemini AI is offline or not yet configured.
 */
object SmartStudyRecall {

    data class ClozePrompt(
        val maskedText: String,
        val hiddenAnswers: List<String>,
    )

    fun buildClozeDeletion(rawText: String, maxBlanks: Int = 4): ClozePrompt {
        val clean = rawText.trim().replace(Regex("\\s+"), " ")
        if (clean.length < 12) return ClozePrompt(clean, emptyList())

        val words = clean.split(" ")
        val candidates = words.mapIndexedNotNull { idx, w ->
            val stripped = w.trim('.', ',', ':', ';', '(', ')', '،', '؛')
            val isGoodTerm = stripped.length >= 5 &&
                stripped.lowercase() !in setOf("which", "there", "their", "about", "because", "between", "through")
            if (isGoodTerm) idx to stripped else null
        }

        val step = (candidates.size / maxBlanks.coerceAtLeast(1)).coerceAtLeast(1)
        val chosen = candidates.filterIndexed { i, _ -> i % step == 0 }.take(maxBlanks)
        val chosenIdx = chosen.map { it.first }.toSet()

        val masked = words.mapIndexed { i, w ->
            if (i in chosenIdx) "_______" else w
        }.joinToString(" ")

        return ClozePrompt(
            maskedText = masked,
            hiddenAnswers = chosen.map { it.second },
        )
    }

    fun extractKeySentences(rawText: String, maxItems: Int = 5): List<String> {
        val sentences = rawText.split(Regex("[.!\n؟]+"))
            .map { it.trim() }
            .filter { it.length >= 18 }
        return sentences.take(maxItems)
    }
}
