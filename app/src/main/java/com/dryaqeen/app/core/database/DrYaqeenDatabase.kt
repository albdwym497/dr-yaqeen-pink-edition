package com.dryaqeen.app.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        UserSettingsEntity::class,
        AcademicYearEntity::class,
        SubjectEntity::class,
        FolderEntity::class,
        DocumentEntity::class,
        DocumentPageEntity::class,
        AnnotationEntity::class,
        InkStrokeEntity::class,
        SideMarginEntity::class,
        AudioRecordingEntity::class,
        AudioAnchorEntity::class,
        AiExplanationEntity::class,
        MedicalDiagramEntity::class,
        SummaryEntity::class,
        FlashcardEntity::class,
        ReviewScheduleEntity::class,
        McqQuestionEntity::class,
        MedicalDictionaryEntity::class,
        RecentFileEntity::class,
        // v2 Personal Study Assistant tables
        SemesterEntity::class,
        SubjectNoteEntity::class,
        LectureProgressEntity::class,
        StudySessionEntity::class,
        WeeklyScheduleEntity::class,
        StudyPlanEntity::class,
        DailyTaskEntity::class,
        CalendarEventEntity::class,
        AdhkarEntity::class,
        WelcomeMessageEntity::class,
        AchievementEntity::class,
        // v3 Cloud Sync & Conflict Resolution tables
        SyncQueueEntity::class,
        SyncConflictEntity::class,
        CloudAccountEntity::class,
        // v4 Smart Reminders & Sync Audit Log
        StudyReminderEntity::class,
        SyncLogEntity::class,
    ],
    version = 4,
    exportSchema = true,
)
abstract class DrYaqeenDatabase : RoomDatabase() {
    abstract fun settingsDao(): SettingsDao
    abstract fun libraryDao(): LibraryDao
    abstract fun readerDao(): ReaderDao
    abstract fun aiDao(): AiDao
    abstract fun flashcardDao(): FlashcardDao
    abstract fun dictionaryDao(): DictionaryDao
    abstract fun assistantDao(): AssistantDao
    abstract fun syncDao(): SyncDao

    companion object {
        const val DATABASE_NAME = "dr_yaqeen.db"

        /**
         * Safe non-destructive migration v1 -> v2 preserving all existing subjects,
         * documents, strokes, annotations, recordings, summaries, flashcards, and MCQs.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `semesters` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `year_id` INTEGER NOT NULL,
                        `name` TEXT NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        FOREIGN KEY(`year_id`) REFERENCES `academic_years`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_semesters_year_id` ON `semesters` (`year_id`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `subject_notes` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `subject_id` INTEGER NOT NULL,
                        `document_id` INTEGER,
                        `pageNumber` INTEGER,
                        `title` TEXT NOT NULL,
                        `bodyText` TEXT NOT NULL,
                        `strokesJson` TEXT NOT NULL,
                        `imagePathsJson` TEXT NOT NULL,
                        `aiExcerpt` TEXT NOT NULL,
                        `isFavorite` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        FOREIGN KEY(`subject_id`) REFERENCES `subjects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_subject_notes_subject_id` ON `subject_notes` (`subject_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_subject_notes_document_id` ON `subject_notes` (`document_id`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `lecture_progress` (
                        `document_id` INTEGER NOT NULL,
                        `subject_id` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `lastPageIndex` INTEGER NOT NULL,
                        `totalPages` INTEGER NOT NULL,
                        `progressPercent` INTEGER NOT NULL,
                        `totalStudySeconds` INTEGER NOT NULL,
                        `lastStudiedAt` INTEGER,
                        `isBookmarkedIncomplete` INTEGER NOT NULL,
                        PRIMARY KEY(`document_id`),
                        FOREIGN KEY(`document_id`) REFERENCES `documents`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_lecture_progress_subject_id` ON `lecture_progress` (`subject_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_lecture_progress_status` ON `lecture_progress` (`status`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `study_sessions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `subject_id` INTEGER,
                        `document_id` INTEGER,
                        `durationSeconds` INTEGER NOT NULL,
                        `sessionType` TEXT NOT NULL,
                        `started_at` INTEGER NOT NULL,
                        `endedAt` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_study_sessions_subject_id` ON `study_sessions` (`subject_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_study_sessions_document_id` ON `study_sessions` (`document_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_study_sessions_started_at` ON `study_sessions` (`started_at`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `weekly_schedule_items` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `day_of_week` INTEGER NOT NULL,
                        `subject_id` INTEGER,
                        `document_id` INTEGER,
                        `title` TEXT NOT NULL,
                        `startTime` TEXT NOT NULL,
                        `endTime` TEXT NOT NULL,
                        `durationMinutes` INTEGER NOT NULL,
                        `breakMinutes` INTEGER NOT NULL,
                        `itemType` TEXT NOT NULL,
                        `sortOrder` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_weekly_schedule_items_day_of_week` ON `weekly_schedule_items` (`day_of_week`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_weekly_schedule_items_subject_id` ON `weekly_schedule_items` (`subject_id`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `study_plans` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `deadlineEpochDay` INTEGER NOT NULL,
                        `dailyHours` REAL NOT NULL,
                        `breakMinutes` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `daily_tasks` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `subject_id` INTEGER,
                        `document_id` INTEGER,
                        `title` TEXT NOT NULL,
                        `taskType` TEXT NOT NULL,
                        `priority` INTEGER NOT NULL,
                        `due_epoch_day` INTEGER NOT NULL,
                        `estimatedMinutes` INTEGER NOT NULL,
                        `actualMinutes` INTEGER NOT NULL,
                        `isCompleted` INTEGER NOT NULL,
                        `reminderEnabled` INTEGER NOT NULL,
                        `completedAt` INTEGER,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_daily_tasks_due_epoch_day` ON `daily_tasks` (`due_epoch_day`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_daily_tasks_subject_id` ON `daily_tasks` (`subject_id`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `calendar_events` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `subject_id` INTEGER,
                        `title` TEXT NOT NULL,
                        `eventType` TEXT NOT NULL,
                        `epoch_day` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_calendar_events_epoch_day` ON `calendar_events` (`epoch_day`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_calendar_events_subject_id` ON `calendar_events` (`subject_id`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `adhkar_items` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `category` TEXT NOT NULL,
                        `arabicText` TEXT NOT NULL,
                        `sourceCitation` TEXT NOT NULL,
                        `authenticityNote` TEXT NOT NULL,
                        `repeatCount` INTEGER NOT NULL,
                        `completedCountToday` INTEGER NOT NULL,
                        `isFavorite` INTEGER NOT NULL,
                        `isCustom` INTEGER NOT NULL,
                        `lastCompletedDay` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `welcome_messages` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `slot` TEXT NOT NULL,
                        `text` TEXT NOT NULL,
                        `enabled` INTEGER NOT NULL,
                        `isCustom` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `achievements` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `key` TEXT NOT NULL,
                        `titleAr` TEXT NOT NULL,
                        `descriptionAr` TEXT NOT NULL,
                        `unlockedAt` INTEGER
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_achievements_key` ON `achievements` (`key`)")
            }
        }

        /**
         * Safe non-destructive migration v2 -> v3 adding offline-first Cloud Sync queue,
         * multi-device conflict tracking, and isolated Google account records.
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sync_queue` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `account_uid` TEXT NOT NULL,
                        `entityType` TEXT NOT NULL,
                        `entityId` INTEGER NOT NULL,
                        `operation` TEXT NOT NULL,
                        `localVersion` INTEGER NOT NULL,
                        `state` TEXT NOT NULL,
                        `payloadSummary` TEXT NOT NULL,
                        `lastError` TEXT,
                        `retryCount` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sync_queue_account_uid` ON `sync_queue` (`account_uid`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sync_queue_state` ON `sync_queue` (`state`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sync_conflicts` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `account_uid` TEXT NOT NULL,
                        `entityType` TEXT NOT NULL,
                        `entityId` INTEGER NOT NULL,
                        `localVersion` INTEGER NOT NULL,
                        `remoteVersion` INTEGER NOT NULL,
                        `localDeviceId` TEXT NOT NULL,
                        `remoteDeviceId` TEXT NOT NULL,
                        `localUpdatedAt` INTEGER NOT NULL,
                        `remoteUpdatedAt` INTEGER NOT NULL,
                        `localPreview` TEXT NOT NULL,
                        `remotePreview` TEXT NOT NULL,
                        `resolved` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sync_conflicts_account_uid` ON `sync_conflicts` (`account_uid`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sync_conflicts_resolved` ON `sync_conflicts` (`resolved`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cloud_accounts` (
                        `uid` TEXT NOT NULL,
                        `email` TEXT NOT NULL,
                        `displayName` TEXT NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `lastSyncAt` INTEGER,
                        PRIMARY KEY(`uid`)
                    )
                    """.trimIndent(),
                )
            }
        }

        /**
         * Safe non-destructive migration v3 -> v4 adding actionable smart study reminders
         * and persistent cloud sync audit logs.
         */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `study_reminders` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `body` TEXT NOT NULL,
                        `subjectId` INTEGER,
                        `documentId` INTEGER,
                        `triggerAtMillis` INTEGER NOT NULL,
                        `leadMinutes` INTEGER NOT NULL,
                        `quietHoursRespected` INTEGER NOT NULL,
                        `soundEnabled` INTEGER NOT NULL,
                        `isCompleted` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_study_reminders_triggerAtMillis` ON `study_reminders` (`triggerAtMillis`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_study_reminders_isCompleted` ON `study_reminders` (`isCompleted`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sync_log` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `accountUid` TEXT NOT NULL,
                        `action` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `detailAr` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sync_log_timestamp` ON `sync_log` (`timestamp`)")
            }
        }

        val ALL_MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)

        val DURABILITY_CALLBACK = object : Callback() {
            override fun onOpen(db: SupportSQLiteDatabase) {
                super.onOpen(db)
                db.setForeignKeyConstraintsEnabled(true)
                db.enableWriteAheadLogging()
            }
        }
    }
}
