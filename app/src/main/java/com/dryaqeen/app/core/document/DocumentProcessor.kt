package com.dryaqeen.app.core.document

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import android.provider.OpenableColumns
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.dryaqeen.app.core.common.AppResult
import com.dryaqeen.app.core.common.ErrorCode
import com.dryaqeen.app.core.common.FileStorageManager
import com.dryaqeen.app.domain.model.DocumentItem
import com.dryaqeen.app.domain.model.DocumentPage
import com.dryaqeen.app.domain.model.DocumentType
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton

data class ImportedDocumentBundle(
    val document: DocumentItem,
    val pages: List<DocumentPage>,
)

/**
 * Universal Document Engine orchestrating SAF and external intent imports, preserving original
 * files untouched, detecting real format via magic bytes (even when Android reports
 * `application/octet-stream`), creating local annotatable page representations
 * (PDF, DOC, DOCX, PPT, PPTX, TXT, PNG, JPG, JPEG, WebP), and extracting text for offline search.
 */
@Singleton
class DocumentProcessor @Inject constructor(
    @ApplicationContext private val context: Context,
    private val storage: FileStorageManager,
    private val pdfEngine: PdfEngine,
) {
    suspend fun importFromUri(
        uri: Uri,
        subjectId: Long,
        folderId: Long?,
    ): AppResult<ImportedDocumentBundle> = withContext(Dispatchers.IO) {
        var copiedFile: File? = null
        var tempPagesDir: File? = null
        try {
            // Best-effort persistable permission (external ACTION_VIEW/SEND intents may throw SecurityException)
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }

            val rawDisplayName = queryDisplayName(uri)
                ?: uri.lastPathSegment?.substringAfterLast('/')
                ?: "lecture_${System.currentTimeMillis()}"
            val sanitizedName = rawDisplayName.ifBlank { "lecture_${System.currentTimeMillis()}" }
            val reportedMime = runCatching { context.contentResolver.getType(uri) }.getOrNull()
                ?.takeIf { it.isNotBlank() }

            // Copy bytes FIRST so magic-byte sniffing works even when OEM pickers omit MIME/extension
            val initialExt = sanitizedName.substringAfterLast('.', "").lowercase()
                .takeIf { it.isNotBlank() && it.length <= 5 && it.all(Char::isLetterOrDigit) }
                ?: "bin"
            val stagingFile = storage.newDocumentFile(initialExt)
            copiedFile = stagingFile

            val inputStream = runCatching { context.contentResolver.openInputStream(uri) }.getOrNull()
                ?: return@withContext cleanupAndError(
                    stagingFile,
                    null,
                    "تعذر قراءة الملف المحدد. قد تكون صلاحية الوصول غير متوفرة أو الملف محفوظاً في سحابة غير متصلة.",
                    ErrorCode.PERMISSION_DENIED,
                )

            val bytesCopied = inputStream.use { input ->
                FileOutputStream(stagingFile).use { output -> input.copyTo(output) }
            }

            if (bytesCopied <= 0L || stagingFile.length() == 0L) {
                return@withContext cleanupAndError(
                    stagingFile,
                    null,
                    "الملف المحدد فارغ (0 بايت) ولا يمكن استيراده.",
                    ErrorCode.INVALID_FORMAT,
                )
            }

            val detection = DocumentTypeSniffer.detect(
                file = stagingFile,
                mimeType = reportedMime,
                fileName = sanitizedName,
            ) ?: return@withContext cleanupAndError(
                stagingFile,
                null,
                "صيغة الملف غير مدعومة ($sanitizedName). الصيغ المدعومة: PDF, DOC, DOCX, PPT, PPTX, TXT, PNG, JPG, JPEG, WebP.",
                ErrorCode.INVALID_FORMAT,
            )

            // Ensure stored copy has the detected extension for clarity
            val finalFile = if (initialExt != detection.extensionHint) {
                val renamed = storage.newDocumentFile(detection.extensionHint)
                if (stagingFile.renameTo(renamed)) {
                    copiedFile = renamed
                    renamed
                } else {
                    stagingFile
                }
            } else {
                stagingFile
            }

            val docType = detection.type
            val resolvedMime = reportedMime?.takeUnless { it == "application/octet-stream" }
                ?: guessMimeFromExt(detection.extensionHint)
            val hash = storage.sha256(finalFile)
            val title = sanitizedName.substringBeforeLast('.').ifBlank { sanitizedName }
            val pagesDir = storage.documentPagesDir(System.currentTimeMillis())
            tempPagesDir = pagesDir

            val (pages, note) = when {
                detection.isLegacyBinaryOffice -> {
                    val extracted = DocumentTypeSniffer.extractLegacyReadableText(finalFile)
                    if (extracted.isBlank()) {
                        return@withContext cleanupAndError(
                            finalFile,
                            pagesDir,
                            "ملف Office قديم (${detection.extensionHint.uppercase()}) مشفّر أو لا يحتوي نصاً قابلاً للاستخراج محلياً. يُرجى حفظه بصيغة DOCX أو PPTX أو PDF ثم إعادة استيراده.",
                            ErrorCode.INVALID_FORMAT,
                        )
                    }
                    val legacyPages = renderPlainTextToPages(extracted, pagesDir)
                    legacyPages to "ملف ${detection.extensionHint.uppercase()} قديم: تم استخراج النص المقروء محلياً كصفحات قابلة للكتابة والبحث. للحصول على الجداول والصور والتنسيق الأصلي، احفظيه بصيغة ${if (docType == DocumentType.PPTX) "PPTX" else "DOCX"} أو PDF."
                }
                docType == DocumentType.PDF -> {
                    val pdfMeta = pdfEngine.inspectPdf(finalFile)
                    val mapped = pdfMeta.map {
                        DocumentPage(
                            documentId = 0,
                            pageIndex = it.pageIndex,
                            widthPx = it.widthPx,
                            heightPx = it.heightPx,
                            cachedImagePath = null,
                            extractedText = it.extractedText,
                            hasEmbeddedImages = false,
                        )
                    }
                    mapped to null
                }
                docType == DocumentType.DOCX -> {
                    val conv = OoxmlParser.convertDocx(finalFile, pagesDir)
                    conv.pages.map {
                        DocumentPage(
                            documentId = 0,
                            pageIndex = it.pageIndex,
                            widthPx = it.widthPx,
                            heightPx = it.heightPx,
                            cachedImagePath = it.imagePath,
                            extractedText = it.extractedText,
                            hasEmbeddedImages = it.hasEmbeddedImages,
                        )
                    } to conv.note
                }
                docType == DocumentType.PPTX -> {
                    val conv = OoxmlParser.convertPptx(finalFile, pagesDir)
                    conv.pages.map {
                        DocumentPage(
                            documentId = 0,
                            pageIndex = it.pageIndex,
                            widthPx = it.widthPx,
                            heightPx = it.heightPx,
                            cachedImagePath = it.imagePath,
                            extractedText = it.extractedText,
                            hasEmbeddedImages = it.hasEmbeddedImages,
                        )
                    } to conv.note
                }
                docType == DocumentType.TXT -> {
                    val content = finalFile.readText(Charsets.UTF_8)
                    val txtPages = renderPlainTextToPages(content, pagesDir)
                    txtPages to "تم تحويل الملف النصي إلى صفحات محلية قابلة للكتابة والبحث."
                }
                docType == DocumentType.IMAGE -> {
                    val (w, h, scaledPath) = prepareImagePage(finalFile, pagesDir)
                    listOf(
                        DocumentPage(
                            documentId = 0,
                            pageIndex = 0,
                            widthPx = w,
                            heightPx = h,
                            cachedImagePath = scaledPath,
                            extractedText = "",
                            hasEmbeddedImages = true,
                        ),
                    ) to "صورة محاضرة/ممسوحة ضوئياً؛ استخدمي Point to Explain لتشغيل OCR محلي للإنجليزية أو Gemini للصور العربية."
                }
                else -> return@withContext cleanupAndError(
                    finalFile,
                    pagesDir,
                    "صيغة الملف غير مدعومة.",
                    ErrorCode.INVALID_FORMAT,
                )
            }

            if (pages.isEmpty()) {
                return@withContext cleanupAndError(
                    finalFile,
                    pagesDir,
                    "لم تُستخرج أي صفحات من الملف المحدد. قد يكون الملف تالفاً أو محمياً بكلمة مرور.",
                    ErrorCode.INVALID_FORMAT,
                )
            }

            val finalDisplayName = if (sanitizedName.contains('.')) {
                sanitizedName
            } else {
                "$sanitizedName.${detection.extensionHint}"
            }

            val doc = DocumentItem(
                subjectId = subjectId,
                folderId = folderId,
                title = title,
                originalFileName = finalDisplayName,
                mimeType = resolvedMime,
                documentType = docType,
                originalPath = finalFile.absolutePath,
                sourceUri = uri.toString(),
                fileHash = hash,
                pageCount = pages.size,
                lastReadPage = 0,
                conversionNote = note,
            )
            AppResult.Success(ImportedDocumentBundle(document = doc, pages = pages))
        } catch (se: SecurityException) {
            cleanupAndError(
                copiedFile,
                tempPagesDir,
                "لا توجد صلاحية لقراءة هذا الملف. يرجى اختياره من مدير الملفات أو نافذة استيراد الملفات.",
                ErrorCode.PERMISSION_DENIED,
                se,
            )
        } catch (oom: OutOfMemoryError) {
            cleanupAndError(
                copiedFile,
                tempPagesDir,
                "حجم الملف أو دقة الصفحات كبيرة جداً بالنسبة للذاكرة المتاحة.",
                ErrorCode.IO,
                oom,
            )
        } catch (ex: Throwable) {
            cleanupAndError(
                copiedFile,
                tempPagesDir,
                "تعذر فتح الملف المحدد: ${ex.localizedMessage ?: "صيغة غير مدعومة أو ملف تالف."}",
                ErrorCode.INVALID_FORMAT,
                ex,
            )
        }
    }

    private fun cleanupAndError(
        file: File?,
        pagesDir: File?,
        message: String,
        code: ErrorCode,
        cause: Throwable? = null,
    ): AppResult.Error {
        runCatching { file?.delete() }
        runCatching { pagesDir?.deleteRecursively() }
        return AppResult.Error(messageAr = message, cause = cause, code = code)
    }

    private fun renderPlainTextToPages(rawContent: String, outputDir: File): List<DocumentPage> {
        outputDir.mkdirs()
        val content = rawContent.ifBlank { "(ملف فارغ)" }
        val chunks = content.chunked(1800)
        val w = OoxmlParser.DOC_CANVAS_W
        val h = OoxmlParser.DOC_CANVAS_H
        val margin = 80f
        val tp = TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#49313D")
            textSize = 26f
        }
        return chunks.mapIndexed { idx, chunk ->
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            canvas.drawColor(Color.WHITE)
            val layout = StaticLayout.Builder.obtain(
                chunk,
                0,
                chunk.length,
                tp,
                (w - margin * 2).toInt(),
            ).setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(8f, 1.25f)
                .build()
            canvas.save()
            canvas.translate(margin, margin)
            layout.draw(canvas)
            canvas.restore()
            val file = File(outputDir, "page_$idx.png")
            FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 90, it) }
            bmp.recycle()
            DocumentPage(
                documentId = 0,
                pageIndex = idx,
                widthPx = w,
                heightPx = h,
                cachedImagePath = file.absolutePath,
                extractedText = chunk,
                hasEmbeddedImages = false,
            )
        }
    }

    private fun prepareImagePage(imageFile: File, outputDir: File): Triple<Int, Int, String> {
        outputDir.mkdirs()
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(imageFile.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw IllegalArgumentException("ملف الصورة تالف أو غير صالح للقراءة.")
        }
        val maxDim = 2048
        var sample = 1
        while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = BitmapFactory.decodeFile(imageFile.absolutePath, opts)
            ?: throw IllegalArgumentException("تعذر فك ترميز الصورة المحددة.")
        val out = File(outputDir, "page_0.png")
        FileOutputStream(out).use { bmp.compress(Bitmap.CompressFormat.PNG, 95, it) }
        val w = bmp.width
        val h = bmp.height
        bmp.recycle()
        return Triple(w, h, out.absolutePath)
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    }.getOrNull()

    private fun guessMimeFromExt(ext: String): String = when (ext.lowercase()) {
        "pdf" -> "application/pdf"
        "doc" -> "application/msword"
        "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        "ppt" -> "application/vnd.ms-powerpoint"
        "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
        "txt" -> "text/plain"
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        "webp" -> "image/webp"
        else -> "application/octet-stream"
    }
}
