package com.dryaqeen.app.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AssistantDao {
    // Semesters
    @Query("SELECT * FROM semesters ORDER BY id ASC")
    fun observeSemesters(): Flow<List<SemesterEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSemester(entity: SemesterEntity): Long

    // Subject Notes (strictly isolated by subject_id)
    @Query("SELECT * FROM subject_notes WHERE subject_id = :subjectId ORDER BY updatedAt DESC")
    fun observeNotesForSubject(subjectId: Long): Flow<List<SubjectNoteEntity>>

    @Query("SELECT * FROM subject_notes WHERE isFavorite = 1 ORDER BY updatedAt DESC")
    fun observeFavoriteNotes(): Flow<List<SubjectNoteEntity>>

    @Query("SELECT COUNT(*) FROM subject_notes WHERE subject_id = :subjectId")
    fun observeNotesCount(subjectId: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM subject_notes")
    suspend fun countAllNotes(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNote(note: SubjectNoteEntity): Long

    @Query("DELETE FROM subject_notes WHERE id = :id")
    suspend fun deleteNote(id: Long)

    // Lecture Progress & Study Sessions
    @Query("SELECT * FROM lecture_progress")
    fun observeAllProgress(): Flow<List<LectureProgressEntity>>

    @Query("SELECT * FROM lecture_progress WHERE subject_id = :subjectId")
    fun observeProgressBySubject(subjectId: Long): Flow<List<LectureProgressEntity>>

    @Query("SELECT * FROM lecture_progress WHERE document_id = :documentId LIMIT 1")
    suspend fun getProgress(documentId: Long): LectureProgressEntity?

    @Query("SELECT * FROM lecture_progress WHERE status = 'IN_PROGRESS' ORDER BY lastStudiedAt DESC")
    fun observeIncompleteLectures(): Flow<List<LectureProgressEntity>>

    @Query("SELECT * FROM lecture_progress WHERE lastStudiedAt IS NOT NULL ORDER BY lastStudiedAt DESC LIMIT 1")
    fun observeLastStudiedProgress(): Flow<LectureProgressEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgress(entity: LectureProgressEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(entity: StudySessionEntity): Long

    @Query("SELECT * FROM study_sessions ORDER BY started_at DESC")
    fun observeSessions(): Flow<List<StudySessionEntity>>

    @Query("SELECT COALESCE(SUM(durationSeconds), 0) FROM study_sessions WHERE started_at >= :sinceMs")
    fun observeStudySecondsSince(sinceMs: Long): Flow<Long>

    @Query("SELECT COALESCE(SUM(durationSeconds), 0) FROM study_sessions")
    fun observeTotalStudySeconds(): Flow<Long>

    // Weekly Schedule & Study Plans
    @Query("SELECT * FROM weekly_schedule_items ORDER BY day_of_week ASC, sortOrder ASC, startTime ASC")
    fun observeWeeklySchedule(): Flow<List<WeeklyScheduleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertScheduleItem(item: WeeklyScheduleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertScheduleItems(items: List<WeeklyScheduleEntity>)

    @Update
    suspend fun updateScheduleItem(item: WeeklyScheduleEntity)

    @Query("DELETE FROM weekly_schedule_items WHERE id = :id")
    suspend fun deleteScheduleItem(id: Long)

    @Query("DELETE FROM weekly_schedule_items")
    suspend fun clearWeeklySchedule()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudyPlan(plan: StudyPlanEntity): Long

    @Query("SELECT * FROM study_plans ORDER BY createdAt DESC")
    fun observeStudyPlans(): Flow<List<StudyPlanEntity>>

    // Daily Tasks
    @Query("SELECT * FROM daily_tasks ORDER BY isCompleted ASC, priority ASC, due_epoch_day ASC")
    fun observeAllTasks(): Flow<List<DailyTaskEntity>>

    @Query("SELECT * FROM daily_tasks WHERE due_epoch_day = :epochDay ORDER BY isCompleted ASC, priority ASC")
    fun observeTasksForDay(epochDay: Long): Flow<List<DailyTaskEntity>>

    @Query("SELECT COUNT(*) FROM daily_tasks WHERE isCompleted = 1")
    suspend fun countCompletedTasks(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTask(task: DailyTaskEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTasks(tasks: List<DailyTaskEntity>)

    @Query("DELETE FROM daily_tasks WHERE id = :id")
    suspend fun deleteTask(id: Long)

    // Calendar Events
    @Query("SELECT * FROM calendar_events ORDER BY epoch_day ASC")
    fun observeCalendarEvents(): Flow<List<CalendarEventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCalendarEvent(event: CalendarEventEntity): Long

    @Query("DELETE FROM calendar_events WHERE id = :id")
    suspend fun deleteCalendarEvent(id: Long)

    // Adhkar (Daily Spiritual Corner)
    @Query("SELECT * FROM adhkar_items ORDER BY category ASC, id ASC")
    fun observeAdhkar(): Flow<List<AdhkarEntity>>

    @Query("SELECT COUNT(*) FROM adhkar_items")
    suspend fun countAdhkar(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAdhkar(items: List<AdhkarEntity>)

    @Query("UPDATE adhkar_items SET isFavorite = NOT isFavorite WHERE id = :id")
    suspend fun toggleAdhkarFavorite(id: Long)

    @Query("UPDATE adhkar_items SET completedCountToday = :count, lastCompletedDay = :day WHERE id = :id")
    suspend fun updateAdhkarProgress(id: Long, count: Int, day: Long)

    // Welcome Messages
    @Query("SELECT * FROM welcome_messages ORDER BY slot ASC, id ASC")
    fun observeWelcomeMessages(): Flow<List<WelcomeMessageEntity>>

    @Query("SELECT COUNT(*) FROM welcome_messages")
    suspend fun countWelcomeMessages(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWelcomeMessages(items: List<WelcomeMessageEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWelcomeMessage(item: WelcomeMessageEntity): Long

    @Query("DELETE FROM welcome_messages WHERE id = :id")
    suspend fun deleteWelcomeMessage(id: Long)

    // Achievements
    @Query("SELECT * FROM achievements ORDER BY unlockedAt IS NULL ASC, id ASC")
    fun observeAchievements(): Flow<List<AchievementEntity>>

    @Query("SELECT COUNT(*) FROM achievements")
    suspend fun countAchievements(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAchievements(items: List<AchievementEntity>)

    @Query("UPDATE achievements SET unlockedAt = :timestamp WHERE key = :key AND unlockedAt IS NULL")
    suspend fun unlockAchievement(key: String, timestamp: Long = System.currentTimeMillis())

    @Query("SELECT * FROM subject_notes ORDER BY updatedAt DESC")
    suspend fun getAllNotesOnce(): List<SubjectNoteEntity>

    @Query("SELECT * FROM daily_tasks ORDER BY due_epoch_day ASC")
    suspend fun getAllTasksOnce(): List<DailyTaskEntity>

    @Query("SELECT * FROM adhkar_items WHERE isFavorite = 1")
    suspend fun getFavoriteAdhkarOnce(): List<AdhkarEntity>
}
