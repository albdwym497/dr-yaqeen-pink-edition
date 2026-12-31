package com.dryaqeen.app.core.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "semesters",
    foreignKeys = [
        ForeignKey(
            entity = AcademicYearEntity::class,
            parentColumns = ["id"],
            childColumns = ["year_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("year_id")],
)
data class SemesterEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "year_id") val yearId: Long,
    val name: String,
    val isActive: Boolean = true,
)

@Entity(
    tableName = "subject_notes",
    foreignKeys = [
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["subject_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("subject_id"), Index("document_id")],
)
data class SubjectNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "subject_id") val subjectId: Long,
    @ColumnInfo(name = "document_id") val documentId: Long? = null,
    val pageNumber: Int? = null,
    val title: String,
    val bodyText: String,
    val strokesJson: String = "[]",
    val imagePathsJson: String = "[]",
    val aiExcerpt: String = "",
    val isFavorite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "lecture_progress",
    foreignKeys = [
        ForeignKey(
            entity = DocumentEntity::class,
            parentColumns = ["id"],
            childColumns = ["document_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("subject_id"), Index("status")],
)
data class LectureProgressEntity(
    @PrimaryKey @ColumnInfo(name = "document_id") val documentId: Long,
    @ColumnInfo(name = "subject_id") val subjectId: Long,
    val status: String = "NOT_STARTED",
    val lastPageIndex: Int = 0,
    val totalPages: Int = 1,
    val progressPercent: Int = 0,
    val totalStudySeconds: Long = 0L,
    val lastStudiedAt: Long? = null,
    val isBookmarkedIncomplete: Boolean = false,
)

@Entity(
    tableName = "study_sessions",
    indices = [Index("subject_id"), Index("document_id"), Index("started_at")],
)
data class StudySessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "subject_id") val subjectId: Long? = null,
    @ColumnInfo(name = "document_id") val documentId: Long? = null,
    val durationSeconds: Long,
    val sessionType: String = "READING",
    @ColumnInfo(name = "started_at") val startedAt: Long,
    val endedAt: Long,
)

@Entity(
    tableName = "weekly_schedule_items",
    indices = [Index("day_of_week"), Index("subject_id")],
)
data class WeeklyScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "day_of_week") val dayOfWeek: Int,
    @ColumnInfo(name = "subject_id") val subjectId: Long? = null,
    @ColumnInfo(name = "document_id") val documentId: Long? = null,
    val title: String,
    val startTime: String = "09:00",
    val endTime: String = "10:00",
    val durationMinutes: Int = 60,
    val breakMinutes: Int = 10,
    val itemType: String = "LECTURE",
    val sortOrder: Int = 0,
)

@Entity(tableName = "study_plans")
data class StudyPlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val deadlineEpochDay: Long,
    val dailyHours: Float,
    val breakMinutes: Int,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "daily_tasks",
    indices = [Index("due_epoch_day"), Index("subject_id")],
)
data class DailyTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "subject_id") val subjectId: Long? = null,
    @ColumnInfo(name = "document_id") val documentId: Long? = null,
    val title: String,
    val taskType: String = "LECTURE",
    val priority: Int = 2,
    @ColumnInfo(name = "due_epoch_day") val dueEpochDay: Long,
    val estimatedMinutes: Int = 45,
    val actualMinutes: Int = 0,
    val isCompleted: Boolean = false,
    val reminderEnabled: Boolean = false,
    val completedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "calendar_events",
    indices = [Index("epoch_day"), Index("subject_id")],
)
data class CalendarEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "subject_id") val subjectId: Long? = null,
    val title: String,
    val eventType: String = "REVISION",
    @ColumnInfo(name = "epoch_day") val epochDay: Long,
    val notes: String = "",
)

@Entity(tableName = "adhkar_items")
data class AdhkarEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String,
    val arabicText: String,
    val sourceCitation: String,
    val authenticityNote: String,
    val repeatCount: Int = 1,
    val completedCountToday: Int = 0,
    val isFavorite: Boolean = false,
    val isCustom: Boolean = false,
    val lastCompletedDay: Long = 0L,
)

@Entity(tableName = "welcome_messages")
data class WelcomeMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val slot: String,
    val text: String,
    val enabled: Boolean = true,
    val isCustom: Boolean = false,
)

@Entity(
    tableName = "achievements",
    indices = [Index(value = ["key"], unique = true)],
)
data class AchievementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val key: String,
    val titleAr: String,
    val descriptionAr: String,
    val unlockedAt: Long? = null,
)
