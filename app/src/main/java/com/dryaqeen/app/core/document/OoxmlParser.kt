package com.dryaqeen.app.core.document

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.zip.ZipFile
import kotlin.math.max
import kotlin.math.min

data class ConvertedPageInfo(
    val pageIndex: Int,
    val widthPx: Int,
    val heightPx: Int,
    val imagePath: String,
    val extractedText: String,
    val hasEmbeddedImages: Boolean,
)

data class OoxmlConversionResult(
    val pages: List<ConvertedPageInfo>,
    val note: String,
)

/**
 * Pure local OOXML converter for DOCX and PPTX files (no cloud service).
 * Extracts text, headings, colors, bold/italic styling, tables, shapes, and embedded images,
 * then renders annotatable bitmap pages while saving extracted text for offline search.
 *
 * Known limitation: complex desktop Office features (SmartArt, animations, 3D charts,
 * embedded Excel plots, proprietary fonts) may differ visually from Microsoft Office.
 */
object OoxmlParser {

    data class TextRun(
        val text: String,
        val isBold: Boolean = false,
        val isItalic: Boolean = false,
        val colorHex: Int = Color.parseColor("#1D2A2E"),
        val fontSizePx: Float = 26f,
    )

    sealed interface DocBlock {
        data class Paragraph(
            val runs: List<TextRun>,
            val isHeading: Boolean = false,
            val headingLevel: Int = 0,
            val alignment: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
        ) : DocBlock

        data class Table(
            val rows: List<List<String>>,
        ) : DocBlock

        data class EmbeddedImage(
            val entryPath: String,
        ) : DocBlock
    }

    data class SlideElement(
        val leftFrac: Float,
        val topFrac: Float,
        val widthFrac: Float,
        val heightFrac: Float,
        val fillColor: Int? = null,
        val borderColor: Int? = null,
        val textRuns: List<TextRun> = emptyList(),
        val tableRows: List<List<String>> = emptyList(),
        val imageEntryPath: String? = null,
    )

    data class SlideModel(
        val slideNumber: Int,
        val backgroundColor: Int = Color.WHITE,
        val elements: List<SlideElement>,
    )

    fun convertDocx(docxFile: File, outputDir: File): OoxmlConversionResult {
        outputDir.mkdirs()
        ZipFile(docxFile).use { zip ->
            val rels = parseRelationships(zip, "word/_rels/document.xml.rels", "word/")
            val docEntry = zip.getEntry("word/document.xml")
                ?: throw IllegalArgumentException("ملف DOCX غير صالح: لم يُعثر على word/document.xml")
            val blocks = zip.getInputStream(docEntry).use { parseDocxBody(it, rels) }
            val pages = renderDocxBlocksToPages(blocks, zip, outputDir)
            return OoxmlConversionResult(
                pages = pages,
                note = "تم التحويل محلياً من DOCX (النصوص، العناوين، الألوان، الجداول، والصور). قد تختلف التنسيقات المتقدمة مثل SmartArt والخطوط المخصصة عن Microsoft Word.",
            )
        }
    }

    fun convertPptx(pptxFile: File, outputDir: File): OoxmlConversionResult {
        outputDir.mkdirs()
        ZipFile(pptxFile).use { zip ->
            val slideEntries = zip.entries().asSequence()
                .filter { it.name.matches(Regex("""ppt/slides/slide\d+\.xml""")) }
                .sortedBy {
                    Regex("""slide(\d+)\.xml""").find(it.name)?.groupValues?.get(1)?.toIntOrNull() ?: 0
                }
                .toList()

            if (slideEntries.isEmpty()) {
                throw IllegalArgumentException("ملف PPTX غير صالح: لا توجد شرائح داخل ppt/slides/")
            }

            val (slideW, slideH) = parsePresentationSize(zip)
            val pages = mutableListOf<ConvertedPageInfo>()

            slideEntries.forEachIndexed { idx, entry ->
                val relPath = entry.name.replace("ppt/slides/", "ppt/slides/_rels/") + ".rels"
                val rels = parseRelationships(zip, relPath, "ppt/slides/")
                val model = zip.getInputStream(entry).use { parsePptxSlide(it, idx + 1, slideW, slideH, rels) }
                val outFile = File(outputDir, "page_${idx}.png")
                val text = renderSlideToBitmap(model, zip, outFile)
                pages += ConvertedPageInfo(
                    pageIndex = idx,
                    widthPx = SLIDE_CANVAS_W,
                    heightPx = SLIDE_CANVAS_H,
                    imagePath = outFile.absolutePath,
                    extractedText = text,
                    hasEmbeddedImages = model.elements.any { it.imageEntryPath != null },
                )
            }

            return OoxmlConversionResult(
                pages = pages,
                note = "تم التحويل محلياً من PPTX (${pages.size} شريحة). يحافظ على النصوص والألوان والأشكال والجداول والصور؛ قد تختلف التأثيرات الحركية والرسوم البيانية ثلاثية الأبعاد عن PowerPoint.",
            )
        }
    }

    fun parseDocxBody(input: InputStream, rels: Map<String, String>): List<DocBlock> {
        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }
        val parser = factory.newPullParser()
        parser.setInput(input, "UTF-8")

        val blocks = mutableListOf<DocBlock>()
        var inParagraph = false
        var inRun = false
        var inTable = false
        var inTableRow = false
        var inTableCell = false
        var inText = false

        var currentRuns = mutableListOf<TextRun>()
        var currentHeading = 0
        var currentBold = false
        var currentItalic = false
        var currentColor = Color.parseColor("#1D2A2E")
        var currentSizePx = 26f
        var currentAlignment = Layout.Alignment.ALIGN_NORMAL

        val tableRows = mutableListOf<List<String>>()
        var currentRow = mutableListOf<String>()
        val cellText = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            val tag = parser.name?.substringAfter(':')
            when (event) {
                XmlPullParser.START_TAG -> when (tag) {
                    "tbl" -> {
                        inTable = true
                        tableRows.clear()
                    }
                    "tr" -> if (inTable) {
                        inTableRow = true
                        currentRow = mutableListOf()
                    }
                    "tc" -> if (inTableRow) {
                        inTableCell = true
                        cellText.setLength(0)
                    }
                    "p" -> if (!inTableCell) {
                        inParagraph = true
                        currentRuns = mutableListOf()
                        currentHeading = 0
                        currentAlignment = Layout.Alignment.ALIGN_NORMAL
                    }
                    "pStyle" -> if (inParagraph) {
                        val valAttr = parser.getAttributeValue(null, "w:val")
                            ?: parser.getAttributeValue(null, "val") ?: ""
                        currentHeading = when {
                            valAttr.contains("Title", true) -> 1
                            valAttr.contains("Heading1", true) -> 1
                            valAttr.contains("Heading2", true) -> 2
                            valAttr.contains("Heading3", true) -> 3
                            else -> 0
                        }
                    }
                    "jc" -> if (inParagraph) {
                        val align = parser.getAttributeValue(null, "w:val")
                            ?: parser.getAttributeValue(null, "val") ?: ""
                        currentAlignment = when (align) {
                            "center" -> Layout.Alignment.ALIGN_CENTER
                            "right", "end" -> Layout.Alignment.ALIGN_OPPOSITE
                            else -> Layout.Alignment.ALIGN_NORMAL
                        }
                    }
                    "r" -> {
                        inRun = true
                        currentBold = currentHeading > 0
                        currentItalic = false
                        currentColor = if (currentHeading == 1) Color.parseColor("#1E555B") else Color.parseColor("#1D2A2E")
                        currentSizePx = when (currentHeading) {
                            1 -> 42f
                            2 -> 34f
                            3 -> 30f
                            else -> 25f
                        }
                    }
                    "b" -> if (inRun) currentBold = true
                    "i" -> if (inRun) currentItalic = true
                    "color" -> if (inRun) {
                        val hex = parser.getAttributeValue(null, "w:val")
                            ?: parser.getAttributeValue(null, "val")
                        parseHexColor(hex)?.let { currentColor = it }
                    }
                    "sz" -> if (inRun && currentHeading == 0) {
                        val halfPts = (parser.getAttributeValue(null, "w:val")
                            ?: parser.getAttributeValue(null, "val"))?.toFloatOrNull()
                        if (halfPts != null && halfPts > 8f) {
                            currentSizePx = (halfPts * 1.15f).coerceIn(18f, 52f)
                        }
                    }
                    "t" -> inText = true
                    "br" -> if (inTableCell) cellText.append("\n") else if (inRun) {
                        currentRuns += TextRun("\n", currentBold, currentItalic, currentColor, currentSizePx)
                    }
                    "blip" -> {
                        val embedId = parser.getAttributeValue(null, "r:embed")
                            ?: parser.getAttributeValue(null, "embed")
                        val target = embedId?.let { rels[it] }
                        if (target != null && !inTableCell) {
                            blocks += DocBlock.EmbeddedImage(target)
                        }
                    }
                }
                XmlPullParser.TEXT -> if (inText) {
                    val txt = parser.text ?: ""
                    if (inTableCell) {
                        cellText.append(txt)
                    } else if (inRun && txt.isNotEmpty()) {
                        currentRuns += TextRun(txt, currentBold, currentItalic, currentColor, currentSizePx)
                    }
                }
                XmlPullParser.END_TAG -> when (tag) {
                    "t" -> inText = false
                    "r" -> inRun = false
                    "p" -> if (inTableCell) {
                        if (cellText.isNotEmpty() && !cellText.endsWith("\n")) cellText.append(" ")
                    } else if (inParagraph) {
                        inParagraph = false
                        if (currentRuns.any { it.text.isNotBlank() }) {
                            blocks += DocBlock.Paragraph(
                                runs = currentRuns.toList(),
                                isHeading = currentHeading > 0,
                                headingLevel = currentHeading,
                                alignment = currentAlignment,
                            )
                        }
                    }
                    "tc" -> if (inTableCell) {
                        inTableCell = false
                        currentRow += cellText.toString().trim()
                    }
                    "tr" -> if (inTableRow) {
                        inTableRow = false
                        if (currentRow.isNotEmpty()) tableRows += currentRow.toList()
                    }
                    "tbl" -> if (inTable) {
                        inTable = false
                        if (tableRows.isNotEmpty()) blocks += DocBlock.Table(tableRows.toList())
                    }
                }
            }
            event = parser.next()
        }
        return blocks
    }

    fun parsePptxSlide(
        input: InputStream,
        slideNumber: Int,
        slideW: Float,
        slideH: Float,
        rels: Map<String, String>,
    ): SlideModel {
        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }
        val parser = factory.newPullParser()
        parser.setInput(input, "UTF-8")

        val elements = mutableListOf<SlideElement>()
        var bgColor = Color.WHITE
        var inBg = false
        var inShape = false
        var inPic = false
        var inGraphicFrame = false
        var inSpPr = false
        var inSolidFill = false
        var inLine = false
        var inRun = false
        var inText = false
        var inTbl = false
        var inTr = false
        var inTc = false

        var x = 0.05f
        var y = 0.05f
        var w = 0.9f
        var h = 0.2f
        var fillColor: Int? = null
        var borderColor: Int? = null
        val runs = mutableListOf<TextRun>()
        var runBold = false
        var runItalic = false
        var runColor = Color.parseColor("#1D2A2E")
        var runSize = 26f
        val tblRows = mutableListOf<List<String>>()
        var tblRow = mutableListOf<String>()
        val cellSb = StringBuilder()
        var picPath: String? = null

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            val tag = parser.name?.substringAfter(':')
            when (event) {
                XmlPullParser.START_TAG -> when (tag) {
                    "bg" -> inBg = true
                    "sp" -> {
                        inShape = true
                        x = 0.06f; y = 0.08f; w = 0.88f; h = 0.2f
                        fillColor = null; borderColor = null
                        runs.clear()
                    }
                    "pic" -> {
                        inPic = true
                        x = 0.1f; y = 0.25f; w = 0.5f; h = 0.5f
                        picPath = null
                    }
                    "graphicFrame" -> {
                        inGraphicFrame = true
                        x = 0.06f; y = 0.22f; w = 0.88f; h = 0.6f
                        tblRows.clear()
                    }
                    "spPr" -> inSpPr = true
                    "ln" -> if (inSpPr) inLine = true
                    "solidFill" -> inSolidFill = true
                    "srgbClr" -> if (inSolidFill) {
                        val hex = parser.getAttributeValue(null, "val")
                        val parsed = parseHexColor(hex)
                        if (parsed != null) {
                            when {
                                inBg -> bgColor = parsed
                                inRun -> runColor = parsed
                                inLine && inSpPr -> borderColor = parsed
                                inSpPr -> fillColor = parsed
                            }
                        }
                    }
                    "off" -> if (inSpPr || inGraphicFrame) {
                        val rawX = parser.getAttributeValue(null, "x")?.toFloatOrNull()
                        val rawY = parser.getAttributeValue(null, "y")?.toFloatOrNull()
                        if (rawX != null && slideW > 0f) x = (rawX / slideW).coerceIn(0f, 0.96f)
                        if (rawY != null && slideH > 0f) y = (rawY / slideH).coerceIn(0f, 0.96f)
                    }
                    "ext" -> if (inSpPr || inGraphicFrame) {
                        val rawCx = parser.getAttributeValue(null, "cx")?.toFloatOrNull()
                        val rawCy = parser.getAttributeValue(null, "cy")?.toFloatOrNull()
                        if (rawCx != null && slideW > 0f) w = (rawCx / slideW).coerceIn(0.04f, 1f - x)
                        if (rawCy != null && slideH > 0f) h = (rawCy / slideH).coerceIn(0.04f, 1f - y)
                    }
                    "r" -> if (inShape && !inTbl) {
                        inRun = true
                        runBold = false; runItalic = false
                        runColor = Color.parseColor("#1D2A2E"); runSize = 26f
                    }
                    "rPr" -> if (inRun) {
                        val sz = parser.getAttributeValue(null, "sz")?.toFloatOrNull()
                        if (sz != null && sz > 100f) {
                            // OOXML uses hundredths of a point
                            runSize = (sz / 100f * 1.45f).coerceIn(18f, 64f)
                        }
                        if (parser.getAttributeValue(null, "b") == "1") runBold = true
                        if (parser.getAttributeValue(null, "i") == "1") runItalic = true
                    }
                    "t" -> inText = true
                    "p" -> if (inShape && !inTbl && runs.isNotEmpty() && !runs.last().text.endsWith("\n")) {
                        runs += TextRun("\n", false, false, runColor, runSize)
                    }
                    "blip" -> if (inPic) {
                        val embedId = parser.getAttributeValue(null, "r:embed")
                            ?: parser.getAttributeValue(null, "embed")
                        picPath = embedId?.let { rels[it] }
                    }
                    "tbl" -> if (inGraphicFrame) {
                        inTbl = true
                        tblRows.clear()
                    }
                    "tr" -> if (inTbl) {
                        inTr = true
                        tblRow = mutableListOf()
                    }
                    "tc" -> if (inTr) {
                        inTc = true
                        cellSb.setLength(0)
                    }
                }
                XmlPullParser.TEXT -> if (inText) {
                    val txt = parser.text ?: ""
                    if (inTc) {
                        cellSb.append(txt)
                    } else if (inRun && txt.isNotEmpty()) {
                        runs += TextRun(txt, runBold, runItalic, runColor, runSize)
                    }
                }
                XmlPullParser.END_TAG -> when (tag) {
                    "t" -> inText = false
                    "r" -> inRun = false
                    "solidFill" -> inSolidFill = false
                    "ln" -> inLine = false
                    "spPr" -> inSpPr = false
                    "bg" -> inBg = false
                    "tc" -> if (inTc) {
                        inTc = false
                        tblRow += cellSb.toString().trim()
                    }
                    "tr" -> if (inTr) {
                        inTr = false
                        if (tblRow.isNotEmpty()) tblRows += tblRow.toList()
                    }
                    "tbl" -> inTbl = false
                    "sp" -> {
                        inShape = false
                        if (runs.any { it.text.isNotBlank() } || fillColor != null || borderColor != null) {
                            elements += SlideElement(
                                leftFrac = x, topFrac = y, widthFrac = w, heightFrac = h,
                                fillColor = fillColor, borderColor = borderColor,
                                textRuns = runs.toList(),
                            )
                        }
                    }
                    "pic" -> {
                        inPic = false
                        if (picPath != null) {
                            elements += SlideElement(
                                leftFrac = x, topFrac = y, widthFrac = w, heightFrac = h,
                                imageEntryPath = picPath,
                            )
                        }
                    }
                    "graphicFrame" -> {
                        inGraphicFrame = false
                        if (tblRows.isNotEmpty()) {
                            elements += SlideElement(
                                leftFrac = x, topFrac = y, widthFrac = w, heightFrac = h,
                                tableRows = tblRows.toList(),
                            )
                        }
                    }
                }
            }
            event = parser.next()
        }
        return SlideModel(slideNumber = slideNumber, backgroundColor = bgColor, elements = elements)
    }

    private fun renderDocxBlocksToPages(
        blocks: List<DocBlock>,
        zip: ZipFile,
        outputDir: File,
    ): List<ConvertedPageInfo> {
        val pageW = DOC_CANVAS_W
        val pageH = DOC_CANVAS_H
        val margin = 84f
        val contentW = (pageW - margin * 2).toInt()
        val pages = mutableListOf<ConvertedPageInfo>()

        var bitmap = Bitmap.createBitmap(pageW, pageH, Bitmap.Config.ARGB_8888)
        var canvas = Canvas(bitmap).apply { drawColor(Color.WHITE) }
        var cursorY = margin
        val pageText = StringBuilder()
        var pageHasImage = false

        fun flushPage() {
            val idx = pages.size
            val file = File(outputDir, "page_$idx.png")
            FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 92, it) }
            bitmap.recycle()
            pages += ConvertedPageInfo(
                pageIndex = idx,
                widthPx = pageW,
                heightPx = pageH,
                imagePath = file.absolutePath,
                extractedText = pageText.toString().trim(),
                hasEmbeddedImages = pageHasImage,
            )
            pageText.setLength(0)
            pageHasImage = false
            bitmap = Bitmap.createBitmap(pageW, pageH, Bitmap.Config.ARGB_8888)
            canvas = Canvas(bitmap).apply { drawColor(Color.WHITE) }
            cursorY = margin
        }

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5D6")
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        val headerBgPaint = Paint().apply { color = Color.parseColor("#E6F0F0") }

        for (block in blocks) {
            when (block) {
                is DocBlock.Paragraph -> {
                    val fullText = block.runs.joinToString("") { it.text }
                    val primaryRun = block.runs.firstOrNull() ?: TextRun(fullText)
                    val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = primaryRun.colorHex
                        textSize = primaryRun.fontSizePx
                        typeface = when {
                            primaryRun.isBold && primaryRun.isItalic -> Typeface.create(Typeface.DEFAULT, Typeface.BOLD_ITALIC)
                            primaryRun.isBold -> Typeface.DEFAULT_BOLD
                            primaryRun.isItalic -> Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
                            else -> Typeface.DEFAULT
                        }
                    }
                    val layout = StaticLayout.Builder.obtain(fullText, 0, fullText.length, tp, contentW)
                        .setAlignment(block.alignment)
                        .setLineSpacing(6f, 1.2f)
                        .build()
                    val needed = layout.height + if (block.isHeading) 28f else 18f
                    if (cursorY + needed > pageH - margin && cursorY > margin + 40f) {
                        flushPage()
                    }
                    canvas.save()
                    canvas.translate(margin, cursorY)
                    layout.draw(canvas)
                    canvas.restore()
                    cursorY += needed
                    pageText.append(fullText).append("\n")
                }

                is DocBlock.Table -> {
                    val cols = block.rows.maxOfOrNull { it.size } ?: 1
                    val colW = contentW.toFloat() / max(cols, 1)
                    val cellPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.parseColor("#1D2A2E")
                        textSize = 21f
                    }
                    block.rows.forEachIndexed { rIdx, row ->
                        val rowH = 54f
                        if (cursorY + rowH > pageH - margin && cursorY > margin + 40f) {
                            flushPage()
                        }
                        if (rIdx == 0) {
                            canvas.drawRect(margin, cursorY, margin + contentW, cursorY + rowH, headerBgPaint)
                        }
                        row.forEachIndexed { cIdx, cell ->
                            val left = margin + cIdx * colW
                            canvas.drawRect(left, cursorY, left + colW, cursorY + rowH, borderPaint)
                            val clipped = if (cell.length > 36) cell.take(35) + "…" else cell
                            canvas.drawText(clipped, left + 10f, cursorY + 34f, cellPaint)
                            pageText.append(cell).append(" | ")
                        }
                        pageText.append("\n")
                        cursorY += rowH
                    }
                    cursorY += 20f
                }

                is DocBlock.EmbeddedImage -> {
                    val entry = zip.getEntry(block.entryPath) ?: continue
                    val decoded = zip.getInputStream(entry).use { decodeScaledBitmap(it, contentW, 700) } ?: continue
                    val ratio = min(contentW.toFloat() / decoded.width, 620f / decoded.height).coerceAtMost(1.8f)
                    val drawW = decoded.width * ratio
                    val drawH = decoded.height * ratio
                    if (cursorY + drawH > pageH - margin && cursorY > margin + 40f) {
                        flushPage()
                    }
                    val left = margin + (contentW - drawW) / 2f
                    canvas.drawBitmap(decoded, null, RectF(left, cursorY, left + drawW, cursorY + drawH), null)
                    decoded.recycle()
                    cursorY += drawH + 24f
                    pageHasImage = true
                }
            }
        }

        if (pages.isEmpty() || pageText.isNotEmpty() || pageHasImage || cursorY > margin) {
            flushPage()
        } else {
            bitmap.recycle()
        }
        return pages
    }

    private fun renderSlideToBitmap(model: SlideModel, zip: ZipFile, outFile: File): String {
        val bitmap = Bitmap.createBitmap(SLIDE_CANVAS_W, SLIDE_CANVAS_H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(model.backgroundColor)
        val textCollector = StringBuilder()

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 3f }
        val cellTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1D2A2E")
            textSize = 22f
        }

        for (el in model.elements) {
            val rect = RectF(
                el.leftFrac * SLIDE_CANVAS_W,
                el.topFrac * SLIDE_CANVAS_H,
                (el.leftFrac + el.widthFrac) * SLIDE_CANVAS_W,
                (el.topFrac + el.heightFrac) * SLIDE_CANVAS_H,
            )
            el.fillColor?.let {
                fillPaint.color = it
                canvas.drawRoundRect(rect, 12f, 12f, fillPaint)
            }
            el.borderColor?.let {
                strokePaint.color = it
                canvas.drawRoundRect(rect, 12f, 12f, strokePaint)
            }
            el.imageEntryPath?.let { path ->
                val entry = zip.getEntry(path)
                if (entry != null) {
                    val bmp = zip.getInputStream(entry).use {
                        decodeScaledBitmap(it, rect.width().toInt().coerceAtLeast(100), rect.height().toInt().coerceAtLeast(100))
                    }
                    if (bmp != null) {
                        canvas.drawBitmap(bmp, null, rect, null)
                        bmp.recycle()
                    }
                }
            }
            if (el.textRuns.isNotEmpty()) {
                val combined = el.textRuns.joinToString("") { it.text }.trim()
                if (combined.isNotEmpty()) {
                    val first = el.textRuns.first()
                    val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = first.colorHex
                        textSize = first.fontSizePx
                        typeface = if (first.isBold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                    }
                    val availW = (rect.width() - 24f).toInt().coerceAtLeast(120)
                    val layout = StaticLayout.Builder.obtain(combined, 0, combined.length, tp, availW)
                        .setLineSpacing(4f, 1.15f)
                        .build()
                    canvas.save()
                    canvas.translate(rect.left + 12f, rect.top + 10f)
                    layout.draw(canvas)
                    canvas.restore()
                    textCollector.append(combined).append("\n")
                }
            }
            if (el.tableRows.isNotEmpty()) {
                val rows = el.tableRows
                val cols = rows.maxOfOrNull { it.size } ?: 1
                val cellW = rect.width() / max(cols, 1)
                val cellH = (rect.height() / max(rows.size, 1)).coerceAtLeast(42f)
                strokePaint.color = Color.parseColor("#CBD5D6")
                rows.forEachIndexed { r, row ->
                    row.forEachIndexed { c, value ->
                        val cr = RectF(rect.left + c * cellW, rect.top + r * cellH, rect.left + (c + 1) * cellW, rect.top + (r + 1) * cellH)
                        if (r == 0) {
                            fillPaint.color = Color.parseColor("#E6F0F0")
                            canvas.drawRect(cr, fillPaint)
                        }
                        canvas.drawRect(cr, strokePaint)
                        canvas.drawText(value.take(28), cr.left + 8f, cr.centerY() + 8f, cellTextPaint)
                        textCollector.append(value).append(" | ")
                    }
                    textCollector.append("\n")
                }
            }
        }

        // Subtle slide badge
        val badgePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#7A8A8E")
            textSize = 18f
        }
        canvas.drawText("Slide ${model.slideNumber}", SLIDE_CANVAS_W - 110f, SLIDE_CANVAS_H - 22f, badgePaint)

        FileOutputStream(outFile).use { bitmap.compress(Bitmap.CompressFormat.PNG, 92, it) }
        bitmap.recycle()
        return textCollector.toString().trim()
    }

    private fun parseRelationships(zip: ZipFile, relPath: String, baseDir: String): Map<String, String> {
        val entry = zip.getEntry(relPath) ?: return emptyMap()
        val map = mutableMapOf<String, String>()
        zip.getInputStream(entry).use { input ->
            val parser = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }.newPullParser()
            parser.setInput(input, "UTF-8")
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && parser.name?.substringAfter(':') == "Relationship") {
                    val id = parser.getAttributeValue(null, "Id")
                    val target = parser.getAttributeValue(null, "Target")
                    if (id != null && target != null && !target.startsWith("http")) {
                        val normalized = if (target.startsWith("../")) {
                            File(baseDir, target).canonicalPath.removePrefix(File(".").canonicalPath + "/")
                        } else {
                            (baseDir + target).replace("//", "/")
                        }
                        map[id] = normalizeZipPath(normalized)
                    }
                }
                event = parser.next()
            }
        }
        return map
    }

    private fun normalizeZipPath(raw: String): String {
        val parts = ArrayDeque<String>()
        raw.split('/').forEach { segment ->
            when {
                segment.isEmpty() || segment == "." -> Unit
                segment == ".." -> if (parts.isNotEmpty()) parts.removeLast()
                else -> parts.addLast(segment)
            }
        }
        return parts.joinToString("/")
    }

    private fun parsePresentationSize(zip: ZipFile): Pair<Float, Float> {
        val entry = zip.getEntry("ppt/presentation.xml") ?: return 12192000f to 6858000f
        zip.getInputStream(entry).use { input ->
            val parser = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }.newPullParser()
            parser.setInput(input, "UTF-8")
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && parser.name?.substringAfter(':') == "sldSz") {
                    val cx = parser.getAttributeValue(null, "cx")?.toFloatOrNull() ?: 12192000f
                    val cy = parser.getAttributeValue(null, "cy")?.toFloatOrNull() ?: 6858000f
                    return cx to cy
                }
                event = parser.next()
            }
        }
        return 12192000f to 6858000f
    }

    private fun parseHexColor(raw: String?): Int? {
        if (raw.isNullOrBlank() || raw.equals("auto", true)) return null
        val clean = raw.removePrefix("#")
        return if (clean.length == 6) {
            runCatching { Color.parseColor("#$clean") }.getOrNull()
        } else {
            null
        }
    }

    private fun decodeScaledBitmap(stream: InputStream, reqW: Int, reqH: Int): Bitmap? {
        val bytes = stream.readBytes()
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > reqW * 2 || bounds.outHeight / sample > reqH * 2) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }

    const val DOC_CANVAS_W = 1240
    const val DOC_CANVAS_H = 1754
    const val SLIDE_CANVAS_W = 1600
    const val SLIDE_CANVAS_H = 900
}
