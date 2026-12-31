package com.dryaqeen.app.domain.model

enum class SyncState(val labelAr: String) {
    NOT_CONFIGURED("غير مرتبط بـ Firebase بعد"),
    SYNCED("متزامن"),
    SYNCING("جارٍ المزامنة…"),
    PENDING_UPLOAD("بانتظار الرفع"),
    OFFLINE("دون اتصال"),
    SYNC_FAILED("فشلت المزامنة"),
}

enum class ConflictResolutionChoice {
    KEEP_LOCAL,
    KEEP_REMOTE,
    KEEP_BOTH_COPY,
}

data class SyncQueueItem(
    val id: Long = 0,
    val accountUid: String,
    val entityType: String, // DOCUMENT, NOTE, SUMMARY, TASK, SCHEDULE, FLASHCARD, SETTINGS
    val entityId: Long,
    val operation: String,  // UPSERT, DELETE, UPLOAD_FILE
    val localVersion: Int = 1,
    val state: SyncState = SyncState.PENDING_UPLOAD,
    val payloadSummary: String,
    val lastError: String? = null,
    val retryCount: Int = 0,
    val updatedAt: Long = System.currentTimeMillis(),
)

data class SyncConflict(
    val id: Long = 0,
    val accountUid: String,
    val entityType: String,
    val entityId: Long,
    val localVersion: Int,
    val remoteVersion: Int,
    val localDeviceId: String,
    val remoteDeviceId: String,
    val localUpdatedAt: Long,
    val remoteUpdatedAt: Long,
    val localPreview: String,
    val remotePreview: String,
    val resolved: Boolean = false,
)

data class CloudAccountInfo(
    val uid: String,
    val email: String,
    val displayName: String,
    val isActive: Boolean = false,
    val lastSyncAt: Long? = null,
)
