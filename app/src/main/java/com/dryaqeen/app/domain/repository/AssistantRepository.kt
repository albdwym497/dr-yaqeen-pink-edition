package com.dryaqeen.app.domain.repository

import com.dryaqeen.app.domain.model.Achievement
import com.dryaqeen.app.domain.model.CalendarEvent
import com.dryaqeen.app.domain.model.DailyTask
import com.dryaqeen.app.domain.model.DhikrItem
import com.dryaqeen.app.domain.model.LectureProgress
import com.dryaqeen.app.domain.model.LectureStatus
import com.dryaqeen.app.domain.model.MessageSlot
import com.dryaqeen.app.domain.model.ProgressOverview
import com.dryaqeen.app.domain.model.Semester
import com.dryaqeen.app.domain.model.StudyPlan
import com.dryaqeen.app.domain.model.StudySession
import com.dryaqeen.app.domain.model.SubjectNote
import com.dryaqeen.app.domain.model.WeeklyScheduleItem
import com.dryaqeen.app.domain.model.WelcomeMessage
import kotlinx.coroutines.flow.Flow

interface AssistantRepository {
    // Semesters
    fun observeSemesters(): Flow<List<Semester>>
    suspend fun addSemester(yearId: Long, name: String): Long

    // Per-Subject Independent Notes
    fun observeNotesForSubject(subjectId: Long): Flow<List<SubjectNote>>
    fun observeFavoriteNotes(): Flow<List<SubjectNote>>
    fun observeNotesCount(subjectId: Long): Flow<Int>
    suspend fun saveNote(note: SubjectNote): Long
    suspend fun deleteNote(noteId: Long)

    // Lecture Progress & Study Sessions
    fun observeAllProgress(): Flow<List<LectureProgress>>
    fun observeProgressBySubject(subjectId: Long): Flow<List<LectureProgress>>
    fun observeIncompleteLectures(): Flow<List<LectureProgress>>
    fun observeLastStudiedProgress(): Flow<LectureProgress?>
    fun observeProgressOverview(): Flow<ProgressOverview>
    suspend fun getProgress(documentId: Long): LectureProgress?
    suspend fun recordPageVisit(
        documentId: Long,
        subjectId: Long,
        pageIndex: Int,
        totalPages: Int,
    )
    suspend fun setLectureStatus(
        documentId: Long,
        subjectId: Long,
        status: LectureStatus,
        pageIndex: Int,
        totalPages: Int,
    )
    suspend fun logStudySession(
        subjectId: Long?,
        documentId: Long?,
        durationSeconds: Long,
        sessionType: String,
        startedAt: Long,
        endedAt: Long,
    ): Long
    fun observeSessions(): Flow<List<StudySession>>

    // Weekly Schedule & Study Plans
    fun observeWeeklySchedule(): Flow<List<WeeklyScheduleItem>>
    suspend fun saveScheduleItem(item: WeeklyScheduleItem): Long
    suspend fun updateScheduleItem(item: WeeklyScheduleItem)
    suspend fun deleteScheduleItem(itemId: Long)
    suspend fun replaceWeeklySchedule(items: List<WeeklyScheduleItem>)
    suspend fun saveStudyPlan(plan: StudyPlan, generatedTasks: List<DailyTask>, generatedSchedule: List<WeeklyScheduleItem>)
    fun observeStudyPlans(): Flow<List<StudyPlan>>

    // Daily Tasks
    fun observeAllTasks(): Flow<List<DailyTask>>
    fun observeTasksForDay(epochDay: Long): Flow<List<DailyTask>>
    suspend fun saveTask(task: DailyTask): Long
    suspend fun deleteTask(taskId: Long)
    suspend fun toggleTaskCompleted(task: DailyTask)

    // Calendar Events
    fun observeCalendarEvents(): Flow<List<CalendarEvent>>
    suspend fun saveCalendarEvent(event: CalendarEvent): Long
    suspend fun deleteCalendarEvent(eventId: Long)

    // Daily Spiritual Corner («زاد يومك»)
    fun observeAdhkar(): Flow<List<DhikrItem>>
    suspend fun toggleAdhkarFavorite(id: Long)
    suspend fun incrementAdhkarCount(id: Long, currentCount: Int, repeatTarget: Int)

    // Welcome Messages
    fun observeWelcomeMessages(): Flow<List<WelcomeMessage>>
    suspend fun saveWelcomeMessage(slot: MessageSlot, text: String, enabled: Boolean, id: Long = 0, isCustom: Boolean = true): Long
    suspend fun toggleWelcomeMessage(message: WelcomeMessage)
    suspend fun deleteWelcomeMessage(id: Long)

    // Achievements
    fun observeAchievements(): Flow<List<Achievement>>
    suspend fun evaluateAndUnlockAchievements()
}
