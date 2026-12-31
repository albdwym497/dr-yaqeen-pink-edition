package com.dryaqeen.app.core.common

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.security.MessageDigest
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages app-private internal storage directories for original documents,
 * rendered page caches, audio recordings, cropped AI snippets, diagrams, and exports.
 * Large binaries live here; Room stores only lightweight file paths and metadata.
 */
@Singleton
class FileStorageManager @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    val documentsDir: File get() = ensureDir("documents")
    val pagesDir: File get() = ensureDir("pages")
    val audioDir: File get() = ensureDir("audio")
    val diagramsDir: File get() = ensureDir("diagrams")
    val snippetsDir: File get() = ensureDir("snippets")
    val exportsDir: File get() = ensureDir("exports")
    val backupsDir: File get() = ensureDir("backups")

    private fun ensureDir(name: String): File {
        val dir = File(context.filesDir, name)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun newDocumentFile(extension: String): File {
        val safeExt = extension.lowercase().replace(Regex("[^a-z0-9]"), "").ifBlank { "bin" }
        return File(documentsDir, "doc_${UUID.randomUUID()}.$safeExt")
    }

    fun documentPagesDir(documentId: Long): File {
        val dir = File(pagesDir, "doc_$documentId")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun newAudioFile(documentId: Long): File =
        File(audioDir, "lecture_${documentId}_${System.currentTimeMillis()}.m4a")

    fun newDiagramFile(extension: String = "svg"): File =
        File(diagramsDir, "diagram_${UUID.randomUUID()}.$extension")

    fun newSnippetFile(): File =
        File(snippetsDir, "snippet_${UUID.randomUUID()}.png")

    fun newExportFile(name: String, extension: String = "png"): File {
        val clean = name.replace(Regex("[^A-Za-z0-9_\\-\u0600-\u06FF]"), "_").take(40)
        return File(exportsDir, "${clean}_${System.currentTimeMillis()}.$extension")
    }

    fun newBackupFile(): File =
        File(backupsDir, "dryaqeen_backup_${System.currentTimeMillis()}.json")

    fun deleteSafely(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching {
            val file = File(path)
            if (file.exists()) {
                if (file.isDirectory) file.deleteRecursively() else file.delete()
            }
        }
    }

    fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { stream ->
            val buffer = ByteArray(8192)
            while (true) {
                val read = stream.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
