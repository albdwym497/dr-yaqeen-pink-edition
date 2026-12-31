package com.dryaqeen.app.core.document

import com.dryaqeen.app.domain.model.DocumentType
import java.io.File
import java.util.zip.ZipFile

/**
 * Robust document format detector combining magic-byte sniffing, ZIP/OOXML entry inspection,
 * MIME type matching, and file extension fallback. Prevents import failures when Android
 * file managers report `application/octet-stream` or strip extensions from Downloads/WhatsApp.
 */
object DocumentTypeSniffer {

    data class DetectionResult(
        val type: DocumentType,
        val isLegacyBinaryOffice: Boolean = false,
        val extensionHint: String = type.extension,
    )

    fun detect(
        file: File,
        mimeType: String?,
        fileName: String?,
    ): DetectionResult? {
        if (!file.exists() || file.length() == 0L) return null

        val header = ByteArray(16)
        val readCount = file.inputStream().use { it.read(header) }
        val ext = fileName?.substringAfterLast('.', "")?.lowercase().orEmpty()
        val mime = mimeType?.lowercase().orEmpty()

        // 1. Magic byte detection (most trustworthy)
        if (readCount >= 4) {
            // %PDF
            if (header[0] == 0x25.toByte() && header[1] == 0x50.toByte() &&
                header[2] == 0x44.toByte() && header[3] == 0x46.toByte()
            ) {
                return DetectionResult(DocumentType.PDF, extensionHint = "pdf")
            }
            // PNG: 89 50 4E 47
            if (header[0] == 0x89.toByte() && header[1] == 0x50.toByte() &&
                header[2] == 0x4E.toByte() && header[3] == 0x47.toByte()
            ) {
                return DetectionResult(DocumentType.IMAGE, extensionHint = "png")
            }
            // JPEG: FF D8 FF
            if (header[0] == 0xFF.toByte() && header[1] == 0xD8.toByte() && header[2] == 0xFF.toByte()) {
                return DetectionResult(DocumentType.IMAGE, extensionHint = "jpg")
            }
            // WebP: RIFF....WEBP
            if (readCount >= 12 &&
                header[0] == 'R'.code.toByte() && header[1] == 'I'.code.toByte() &&
                header[2] == 'F'.code.toByte() && header[3] == 'F'.code.toByte() &&
                header[8] == 'W'.code.toByte() && header[9] == 'E'.code.toByte() &&
                header[10] == 'B'.code.toByte() && header[11] == 'P'.code.toByte()
            ) {
                return DetectionResult(DocumentType.IMAGE, extensionHint = "webp")
            }
            // ZIP container (DOCX / PPTX)
            if (header[0] == 0x50.toByte() && header[1] == 0x4B.toByte() &&
                (header[2] == 0x03.toByte() || header[2] == 0x05.toByte())
            ) {
                runCatching {
                    ZipFile(file).use { zip ->
                        if (zip.getEntry("word/document.xml") != null) {
                            return DetectionResult(DocumentType.DOCX, extensionHint = "docx")
                        }
                        if (zip.getEntry("ppt/presentation.xml") != null) {
                            return DetectionResult(DocumentType.PPTX, extensionHint = "pptx")
                        }
                    }
                }
            }
            // Legacy OLE2 Compound Binary (.doc / .ppt)
            if (readCount >= 8 &&
                header[0] == 0xD0.toByte() && header[1] == 0xCF.toByte() &&
                header[2] == 0x11.toByte() && header[3] == 0xE0.toByte()
            ) {
                return when {
                    ext == "ppt" || mime.contains("ms-powerpoint") ->
                        DetectionResult(DocumentType.PPTX, isLegacyBinaryOffice = true, extensionHint = "ppt")
                    else ->
                        DetectionResult(DocumentType.DOCX, isLegacyBinaryOffice = true, extensionHint = "doc")
                }
            }
        }

        // 2. Fallback to MIME / extension
        return when {
            mime == "application/pdf" || mime == "application/x-pdf" || ext == "pdf" ->
                DetectionResult(DocumentType.PDF, extensionHint = "pdf")
            mime.contains("wordprocessingml") || ext == "docx" ->
                DetectionResult(DocumentType.DOCX, extensionHint = "docx")
            mime.contains("msword") || ext == "doc" ->
                DetectionResult(DocumentType.DOCX, isLegacyBinaryOffice = true, extensionHint = "doc")
            mime.contains("presentationml") || ext == "pptx" ->
                DetectionResult(DocumentType.PPTX, extensionHint = "pptx")
            mime.contains("ms-powerpoint") || ext == "ppt" ->
                DetectionResult(DocumentType.PPTX, isLegacyBinaryOffice = true, extensionHint = "ppt")
            mime.startsWith("image/") || ext in setOf("png", "jpg", "jpeg", "webp") ->
                DetectionResult(DocumentType.IMAGE, extensionHint = ext.ifBlank { "png" })
            mime.startsWith("text/") || ext == "txt" ->
                DetectionResult(DocumentType.TXT, extensionHint = "txt")
            looksLikeUtf8Text(header, readCount) ->
                DetectionResult(DocumentType.TXT, extensionHint = "txt")
            else -> null
        }
    }

    private fun looksLikeUtf8Text(sample: ByteArray, length: Int): Boolean {
        if (length <= 0) return false
        for (i in 0 until length) {
            val b = sample[i].toInt() and 0xFF
            if (b == 0) return false
        }
        return true
    }

    /**
     * Best-effort readable text extraction for legacy OLE2 .doc/.ppt binary files
     * so students can still view extracted lecture notes locally while advised to
     * save as DOCX/PPTX/PDF for complete layout fidelity.
     */
    fun extractLegacyReadableText(file: File): String {
        val bytes = file.readBytes()
        val found = StringBuilder()
        val current = StringBuilder()
        // Scan ASCII/Latin printable runs (len >= 5)
        for (b in bytes) {
            val c = b.toInt() and 0xFF
            if (c in 32..126 || c == 10 || c == 13) {
                current.append(c.toChar())
            } else {
                if (current.length >= 8) {
                    val text = current.toString().trim()
                    if (text.any { it.isLetter() } && !text.startsWith("Microsoft", true)) {
                        found.append(text).append('\n')
                    }
                }
                current.setLength(0)
            }
            if (found.length > 18_000) break
        }
        if (current.length >= 8 && found.length <= 18_000) {
            found.append(current.toString().trim())
        }
        return found.toString().trim()
    }
}
