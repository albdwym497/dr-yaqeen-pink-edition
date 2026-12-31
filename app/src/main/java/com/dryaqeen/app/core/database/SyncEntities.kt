package com.dryaqeen.app.core.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "sync_queue",
    indices = [Index("account_uid"), Index("state")],
)
data class SyncQueueEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "account_uid") val accountUid: String,
    val entityType: String,
    val entityId: Long,
    val operation: String,
    val localVersion: Int = 1,
    val state: String = "PENDING_UPLOAD",
    val payloadSummary: String,
    val lastError: String? = null,
    val retryCount: Int = 0,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "sync_conflicts",
    indices = [Index("account_uid"), Index("resolved")],
)
data class SyncConflictEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "account_uid") val accountUid: String,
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

@Entity(tableName = "cloud_accounts")
data class CloudAccountEntity(
    @PrimaryKey val uid: String,
    val email: String,
    val displayName: String,
    val isActive: Boolean = false,
    val lastSyncAt: Long? = null,
)

@Entity(
    tableName = "study_reminders",
    indices = [Index("triggerAtMillis"), Index("isCompleted")],
)
data class StudyReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val body: String,
    val subjectId: Long? = null,
    val documentId: Long? = null,
    val triggerAtMillis: Long,
    val leadMinutes: Int = 10,
    val quietHoursRespected: Boolean = true,
    val soundEnabled: Boolean = true,
    val isCompleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "sync_log",
    indices = [Index("timestamp")],
)
data class SyncLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val accountUid: String,
    val action: String,
    val status: String,
    val detailAr: String,
    val timestamp: Long = System.currentTimeMillis(),
)

