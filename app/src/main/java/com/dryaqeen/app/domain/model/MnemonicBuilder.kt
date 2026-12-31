package com.dryaqeen.app.domain.model

data class MnemonicResult(
    val title: String,
    val acronym: String,
    val mappedItems: List<Pair<String, String>>, // Letter -> Original item preserved verbatim
    val memorySentence: String,
    val language: String,
    val preservedAllItems: Boolean,
)

/**
 * Deterministic local mnemonic builder that strictly preserves every input item
 * without dropping any medical detail. Can work 100% offline or complement Gemini output.
 */
object MnemonicBuilder {

    fun buildOfflineAcronym(
        title: String,
        rawItems: List<String>,
        language: String = "en",
    ): MnemonicResult {
        val cleaned = rawItems.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleaned.isEmpty()) {
            return MnemonicResult(
                title = title,
                acronym = "",
                mappedItems = emptyList(),
                memorySentence = "",
                language = language,
                preservedAllItems = true,
            )
        }

        val mapped = cleaned.map { item ->
            val firstSignificant = item.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "•"
            firstSignificant to item
        }
        val acronym = mapped.joinToString("-") { it.first }
        val sentence = if (language == "ar") {
            "احفظي (${cleaned.size}) عناصر بالترتيب: " +
                mapped.joinToString(" ← ") { "${it.first}: ${it.second}" }
        } else {
            "Acronym \"$acronym\" covers all ${cleaned.size} items: " +
                mapped.joinToString(" · ") { "${it.first} = ${it.second}" }
        }

        return MnemonicResult(
            title = title.ifBlank { "وسيلة حفظ" },
            acronym = acronym,
            mappedItems = mapped,
            memorySentence = sentence,
            language = language,
            preservedAllItems = mapped.size == cleaned.size,
        )
    }
}
