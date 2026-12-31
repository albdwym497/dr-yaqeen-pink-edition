package com.dryaqeen.app.core.document

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

data class PdfPageMetadata(
    val pageIndex: Int,
    val widthPx: Int,
    val heightPx: Int,
    val extractedText: String,
)

/**
 * Combines native [PdfRenderer] (fast hardware-friendly bitmap rendering) with
 * [PDDocument]/[PDFTextStripper] (offline full-text extraction for PDF search and AI Point-to-Explain).
 */
@Singleton
class PdfEngine @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val renderMutex = Mutex()
    @Volatile
    private var pdfBoxReady = false

    private fun ensurePdfBoxInit() {
        if (!pdfBoxReady) {
            synchronized(this) {
                if (!pdfBoxReady) {
                    PDFBoxResourceLoader.init(context)
                    pdfBoxReady = true
                }
            }
        }
    }

    /**
     * Reads page dimensions and extracts text for every page offline.
     */
    suspend fun inspectPdf(pdfFile: File): List<PdfPageMetadata> = renderMutex.withLock {
        val pageSizes = mutableListOf<Pair<Int, Int>>()
        ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
            PdfRenderer(fd).use { renderer ->
                for (i in 0 until renderer.pageCount) {
                    renderer.openPage(i).use { page ->
                        pageSizes += (page.width.coerceAtLeast(1) to page.height.coerceAtLeast(1))
                    }
                }
            }
        }

        val texts = runCatching {
            ensurePdfBoxInit()
            PDDocument.load(pdfFile).use { doc ->
                val stripper = PDFTextStripper()
                (1..doc.numberOfPages).map { p ->
                    stripper.startPage = p
                    stripper.endPage = p
                    runCatching { stripper.getText(doc).orEmpty().trim() }.getOrDefault("")
                }
            }
        }.getOrDefault(List(pageSizes.size) { "" })

        pageSizes.mapIndexed { idx, (w, h) ->
            PdfPageMetadata(
                pageIndex = idx,
                widthPx = w,
                heightPx = h,
                extractedText = texts.getOrElse(idx) { "" },
            )
        }
    }

    /**
     * Renders a single PDF page onto a white background Bitmap scaled safely to [maxDimensionPx].
     */
    suspend fun renderPage(
        pdfFile: File,
        pageIndex: Int,
        maxDimensionPx: Int = 1800,
    ): Bitmap? = renderMutex.withLock {
        if (!pdfFile.exists()) return@withLock null
        runCatching {
            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                PdfRenderer(fd).use { renderer ->
                    if (pageIndex !in 0 until renderer.pageCount) return@use null
                    renderer.openPage(pageIndex).use { page ->
                        val longest = maxOf(page.width, page.height, 1)
                        val scale = (maxDimensionPx.toFloat() / longest.toFloat()).coerceIn(0.5f, 3.0f)
                        val bmpW = (page.width * scale).toInt().coerceAtLeast(1)
                        val bmpH = (page.height * scale).toInt().coerceAtLeast(1)
                        val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                        Canvas(bitmap).drawColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmap
                    }
                }
            }
        }.getOrNull()
    }
}
