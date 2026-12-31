package com.dryaqeen.app

import com.dryaqeen.app.core.document.DocumentTypeSniffer
import com.dryaqeen.app.domain.model.DocumentType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class DocumentTypeSnifferTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun detectsPdfByMagicBytesEvenWithOctetStreamAndNoExtension() {
        val file = tempFolder.newFile("downloaded_file")
        file.writeBytes("%PDF-1.7\n1 0 obj\n<<>>\nendobj\n".toByteArray())

        val result = DocumentTypeSniffer.detect(file, "application/octet-stream", "downloaded_file")
        assertNotNull(result)
        assertEquals(DocumentType.PDF, result!!.type)
        assertEquals("pdf", result.extensionHint)
        assertFalse(result.isLegacyBinaryOffice)
    }

    @Test
    fun detectsDocxAndPptxByOoxmlZipEntries() {
        val docx = tempFolder.newFile("lecture_notes.bin")
        createZip(docx, "word/document.xml", "<w:document/>")
        val docxRes = DocumentTypeSniffer.detect(docx, "application/octet-stream", "lecture_notes.bin")
        assertEquals(DocumentType.DOCX, docxRes?.type)
        assertEquals("docx", docxRes?.extensionHint)
        assertFalse(docxRes!!.isLegacyBinaryOffice)

        val pptx = tempFolder.newFile("anatomy_slides.bin")
        createZip(pptx, "ppt/presentation.xml", "<p:presentation/>")
        val pptxRes = DocumentTypeSniffer.detect(pptx, null, "anatomy_slides.bin")
        assertEquals(DocumentType.PPTX, pptxRes?.type)
        assertEquals("pptx", pptxRes?.extensionHint)
        assertFalse(pptxRes!!.isLegacyBinaryOffice)
    }

    @Test
    fun detectsLegacyOle2DocAndExtractsReadableText() {
        val doc = tempFolder.newFile("old_lecture.doc")
        val header = byteArrayOf(
            0xD0.toByte(), 0xCF.toByte(), 0x11.toByte(), 0xE0.toByte(),
            0xA1.toByte(), 0xB1.toByte(), 0x1A.toByte(), 0xE1.toByte(),
        )
        val body = "\u0000\u0000Brachial plexus anatomy overview\u0000\u0000".toByteArray()
        doc.writeBytes(header + body)

        val res = DocumentTypeSniffer.detect(doc, "application/msword", "old_lecture.doc")
        assertNotNull(res)
        assertTrue(res!!.isLegacyBinaryOffice)
        assertEquals("doc", res.extensionHint)
        val text = DocumentTypeSniffer.extractLegacyReadableText(doc)
        assertTrue(text.contains("Brachial plexus anatomy overview"))
    }

    @Test
    fun detectsImagesPngJpegWebp() {
        val png = tempFolder.newFile("histo.unknown")
        png.writeBytes(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A))
        assertEquals("png", DocumentTypeSniffer.detect(png, "application/octet-stream", "histo.unknown")?.extensionHint)

        val jpg = tempFolder.newFile("xray.unknown")
        jpg.writeBytes(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte()))
        assertEquals("jpg", DocumentTypeSniffer.detect(jpg, null, "xray.unknown")?.extensionHint)

        val webp = tempFolder.newFile("slide.unknown")
        webp.writeBytes("RIFF\u0000\u0000\u0000\u0000WEBP".toByteArray())
        assertEquals("webp", DocumentTypeSniffer.detect(webp, null, "slide.unknown")?.extensionHint)
    }

    @Test
    fun detectsUtf8TextAndRejectsEmptyOrUnknownBinary() {
        val txt = tempFolder.newFile("notes.txt")
        txt.writeText("Cardiac cycle phases: systole and diastole.")
        assertEquals(DocumentType.TXT, DocumentTypeSniffer.detect(txt, "text/plain", "notes.txt")?.type)

        val empty = tempFolder.newFile("empty.pdf")
        assertNull(DocumentTypeSniffer.detect(empty, "application/pdf", "empty.pdf"))

        val unknownBin = tempFolder.newFile("archive.xyz")
        unknownBin.writeBytes(byteArrayOf(0x00, 0x01, 0x02, 0x03, 0x00, 0xFF.toByte()))
        assertNull(DocumentTypeSniffer.detect(unknownBin, "application/octet-stream", "archive.xyz"))
    }

    private fun createZip(file: File, entryName: String, content: String) {
        ZipOutputStream(FileOutputStream(file)).use { zip ->
            zip.putNextEntry(ZipEntry(entryName))
            zip.write(content.toByteArray())
            zip.closeEntry()
        }
    }
}
