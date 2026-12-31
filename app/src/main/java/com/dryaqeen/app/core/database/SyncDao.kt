package com.dryaqeen.app.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SyncDao {
    @Query("SELECT * FROM sync_queue ORDER BY updatedAt DESC")
    fun observeQueue(): Flow<List<SyncQueueEntity>>

    @Query("SELECT COUNT(*) FROM sync_queue WHERE state IN ('PENDING_UPLOAD', 'SYNC_FAILED')")
    fun observePendingCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(item: SyncQueueEntity): Long

    @Query("UPDATE sync_queue SET state = :state, lastError = :error, retryCount = retryCount + 1, updatedAt = :now WHERE id = :id")
    suspend fun updateState(id: Long, state: String, error: String?, now: Long = System.currentTimeMillis())

    @Query("DELETE FROM sync_queue WHERE account_uid = :uid")
    suspend fun clearQueueForAccount(uid: String)

    @Query("SELECT * FROM sync_conflicts WHERE resolved = 0 ORDER BY localUpdatedAt DESC")
    fun observeOpenConflicts(): Flow<List<SyncConflictEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertConflict(conflict: SyncConflictEntity): Long

    @Query("UPDATE sync_conflicts SET resolved = 1 WHERE id = :id")
    suspend fun markConflictResolved(id: Long)

    @Query("SELECT * FROM cloud_accounts ORDER BY isActive DESC, email ASC")
    fun observeAccounts(): Flow<List<CloudAccountEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAccount(account: CloudAccountEntity)

    @Query("DELETE FROM cloud_accounts WHERE uid = :uid")
    suspend fun deleteAccount(uid: String)

    // v4 Smart Reminders
    @Query("SELECT * FROM study_reminders ORDER BY isCompleted ASC, triggerAtMillis ASC")
    fun observeReminders(): Flow<List<StudyReminderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReminder(reminder: StudyReminderEntity): Long

    @Query("UPDATE study_reminders SET isCompleted = :completed WHERE id = :id")
    suspend fun markReminderCompleted(id: Long, completed: Boolean)

    @Query("DELETE FROM study_reminders WHERE id = :id")
    suspend fun deleteReminder(id: Long)

    // v4 Sync Audit Log
    @Query("SELECT * FROM sync_log ORDER BY timestamp DESC LIMIT 100")
    fun observeSyncLogs(): Flow<List<SyncLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSyncLog(entry: SyncLogEntity): Long

    @Query("DELETE FROM sync_log")
    suspend fun clearSyncLogs()
}
