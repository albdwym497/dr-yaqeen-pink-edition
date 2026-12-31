package com.dryaqeen.app.core.document

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

data class IncomingFileEvent(
    val uriString: String,
    val displayName: String,
    val mimeType: String?,
    val action: String, // "VIEW" or "SEND"
    val receivedAt: Long = System.currentTimeMillis(),
)

/**
 * Coordinates external files opened via Android's "Open with" (ACTION_VIEW) or Share sheet
 * (ACTION_SEND) between MainActivity and the Compose navigation host so Dr. Yaqeen can prompt
 * for the target Subject/Folder, save cleanly into Room, and open immediately in the Reader.
 */
@Singleton
class IncomingFileHandler @Inject constructor() {
    private val _pendingFile = MutableStateFlow<IncomingFileEvent?>(null)
    val pendingFile: StateFlow<IncomingFileEvent?> = _pendingFile.asStateFlow()

    fun enqueue(event: IncomingFileEvent) {
        _pendingFile.value = event
    }

    fun consume() {
        _pendingFile.value = null
    }
}
