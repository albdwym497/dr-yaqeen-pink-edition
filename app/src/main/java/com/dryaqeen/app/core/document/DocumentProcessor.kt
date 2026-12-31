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
 * Universal Document Engine orchestrating SAF imports, preserving original files untouched,
 * creating local annotatable page representations (PDF, DOCX, PPTX, TXT, PNG/JPG/JPEG),
 * and extracting text for offline search.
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
        runCatching {
            // Try taking persistable read permission for SAF documents
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }

            val fileName = queryDisplayName(uri) ?: "lecture_${System.currentTimeMillis()}"
            val mimeType = context.contentResolver.getType(uri) ?: guessMimeFromName(fileName)
            val docType = resolveDocumentType(mimeType, fileName)
            val ext = fileName.substringAfterLast('.', docType.extension)

            val originalFile = storage.newDocumentFile(ext)
            val inputStream = context.contentResolver.openInputStream(uri)
                ?: return@withContext AppResult.Error(
                    "تعذر فتح الملف المحدد. تحققي من صلاحية الوصول.",
                    code = ErrorCode.PERMISSION_DENIED,
                )
            inputStream.use { input ->
                FileOutputStream(originalFile).use { output -> input.copyTo(output) }
            }

            val hash = storage.sha256(originalFile)
            val title = fileName.substringBeforeLast('.').ifBlank { fileName }
            val tempPagesDir = storage.documentPagesDir(System.currentTimeMillis())

            val (pages, note) = when (docType) {
                DocumentType.PDF -> {
                    val pdfMeta = pdfEngine.inspectPdf(originalFile)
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
                DocumentType.DOCX -> {
                    val conv = OoxmlParser.convertDocx(originalFile, tempPagesDir)
                    conv.pages.map {
                        DocumentPage(0, 0, it.pageIndex, it.widthPx, it.heightPx, it.imagePath, it.extractedText, it.hasEmbeddedImages)
                    } to conv.note
                }
                DocumentType.PPTX -> {
                    val conv = OoxmlParser.convertPptx(originalFile, tempPagesDir)
                    conv.pages.map {
                        DocumentPage(0, 0, it.pageIndex, it.widthPx, it.heightPx, it.imagePath, it.extractedText, it.hasEmbeddedImages)
                    } to conv.note
                }
                DocumentType.TXT -> {
                    val txtPages = renderTextFileToPages(originalFile, tempPagesDir)
                    txtPages to "تم تحويل الملف النصي إلى صفحات محلية قابلة للكتابة والبحث."
                }
                DocumentType.IMAGE -> {
                    val (w, h, scaledPath) = prepareImagePage(originalFile, tempPagesDir)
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
                    ) to "صورة محاضرة/ممسوحة ضوئياً؛ استخدمي Point to Explain لتشغيل OCR محلي للغة الإنجليزية أو Gemini للصور العربية."
                }
            }

            if (pages.isEmpty()) {
                return@withContext AppResult.Error(
                    "لم تُستخرج أي صفحات من الملف المحدد.",
                    code = ErrorCode.INVALID_FORMAT,
                )
            }

            val doc = DocumentItem(
                subjectId = subjectId,
                folderId = folderId,
                title = title,
                originalFileName = fileName,
                mimeType = mimeType,
                documentType = docType,
                originalPath = originalFile.absolutePath,
                sourceUri = uri.toString(),
                fileHash = hash,
                pageCount = pages.size,
                lastReadPage = 0,
                conversionNote = note,
            )
            AppResult.Success(ImportedDocumentBundle(document = doc, pages = pages))
        }.getOrElse { ex ->
            AppResult.Error(
                "فشل استيراد المستند: ${ex.localizedMessage ?: "صيغة غير مدعومة أو ملف تالف."}",
                cause = ex,
                code = ErrorCode.INVALID_FORMAT,
            )
        }
    }

    private fun renderTextFileToPages(txtFile: File, outputDir: File): List<DocumentPage> {
        outputDir.mkdirs()
        val content = txtFile.readText(Charsets.UTF_8).ifBlank { "(ملف فارغ)" }
        val chunks = content.chunked(1800)
        val w = OoxmlParser.DOC_CANVAS_W
        val h = OoxmlParser.DOC_CANVAS_H
        val margin = 80f
        val tp = TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1D2A2E")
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
            DocumentPage(0, 0, idx, w, h, file.absolutePath, chunk, false)
        }
    }

    private fun prepareImagePage(imageFile: File, outputDir: File): Triple<Int, Int, String> {
        outputDir.mkdirs()
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(imageFile.absolutePath, bounds)
        val maxDim = 2048
        var sample = 1
        while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = BitmapFactory.decodeFile(imageFile.absolutePath, opts)
            ?: throw IllegalArgumentException("تعذر قراءة الصورة المحددة.")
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

    private fun guessMimeFromName(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
        "pdf" -> "application/pdf"
        "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
        "txt" -> "text/plain"
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        else -> "application/octet-stream"
    }

    private fun resolveDocumentType(mime: String, fileName: String): DocumentType {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return when {
            mime == "application/pdf" || ext == "pdf" -> DocumentType.PDF
            mime.contains("wordprocessingml") || ext == "docx" -> DocumentType.DOCX
            mime.contains("presentationml") || ext == "pptx" -> DocumentType.PPTX
            mime.startsWith("text/") || ext == "txt" -> DocumentType.TXT
            mime.startsWith("image/") || ext in setOf("png", "jpg", "jpeg", "webp") -> DocumentType.IMAGE
            else -> throw IllegalArgumentException("صيغة الملف غير مدعومة: $ext")
        }
    }
}
