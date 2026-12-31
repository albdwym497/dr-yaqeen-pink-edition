package com.dryaqeen.app.core.ai

/**
 * Splits long extracted PDF/document text into bounded chunks preserving paragraph
 * and sentence boundaries so Gemini summarization stays safely within token budgets.
 */
object PdfTextChunker {
    const val DEFAULT_MAX_CHARS_PER_CHUNK = 6_000
    const val DEFAULT_MAX_CHUNKS = 8

    fun chunkText(
        rawText: String,
        maxCharsPerChunk: Int = DEFAULT_MAX_CHARS_PER_CHUNK,
        maxChunks: Int = DEFAULT_MAX_CHUNKS,
    ): List<String> {
        val cleaned = rawText
            .replace("\r\n", "\n")
            .replace(Regex("[ \t]+"), " ")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
        if (cleaned.isEmpty()) return emptyList()
        if (maxCharsPerChunk <= 0 || maxChunks <= 0) return emptyList()
        if (cleaned.length <= maxCharsPerChunk) return listOf(cleaned)

        val chunks = mutableListOf<String>()
        var start = 0
        while (start < cleaned.length && chunks.size < maxChunks) {
            val hardEnd = (start + maxCharsPerChunk).coerceAtMost(cleaned.length)
            if (hardEnd == cleaned.length) {
                chunks += cleaned.substring(start).trim()
                break
            }
            // Prefer splitting at paragraph, newline, or sentence end inside the second half of the window.
            val minSplit = start + (maxCharsPerChunk / 2)
            val slice = cleaned.substring(start, hardEnd)
            val bestBreak = maxOf(
                slice.lastIndexOf("\n\n"),
                slice.lastIndexOf('\n'),
                slice.lastIndexOf(". "),
                slice.lastIndexOf("؟ "),
                slice.lastIndexOf("، "),
                slice.lastIndexOf(' '),
            )
            val splitAt = if (bestBreak >= (minSplit - start)) {
                start + bestBreak + 1
            } else {
                hardEnd
            }
            val piece = cleaned.substring(start, splitAt).trim()
            if (piece.isNotEmpty()) chunks += piece
            start = splitAt
        }
        return chunks
    }
}
