package com.dryaqeen.app.data.repository

import com.dryaqeen.app.core.common.AppDispatchers
import com.dryaqeen.app.core.database.AchievementEntity
import com.dryaqeen.app.core.database.AdhkarEntity
import com.dryaqeen.app.core.database.AssistantDao
import com.dryaqeen.app.core.database.CalendarEventEntity
import com.dryaqeen.app.core.database.DailyTaskEntity
import com.dryaqeen.app.core.database.LectureProgressEntity
import com.dryaqeen.app.core.database.LibraryDao
import com.dryaqeen.app.core.database.SemesterEntity
import com.dryaqeen.app.core.database.StudyPlanEntity
import com.dryaqeen.app.core.database.StudySessionEntity
import com.dryaqeen.app.core.database.SubjectNoteEntity
import com.dryaqeen.app.core.database.WeeklyScheduleEntity
import com.dryaqeen.app.core.database.WelcomeMessageEntity
import com.dryaqeen.app.domain.model.Achievement
import com.dryaqeen.app.domain.model.CalendarEvent
import com.dryaqeen.app.domain.model.CalendarEventType
import com.dryaqeen.app.domain.model.DailyTask
import com.dryaqeen.app.domain.model.DhikrCategory
import com.dryaqeen.app.domain.model.DhikrItem
import com.dryaqeen.app.domain.model.LectureProgress
import com.dryaqeen.app.domain.model.LectureStatus
import com.dryaqeen.app.domain.model.MessageSlot
import com.dryaqeen.app.domain.model.ProgressOverview
import com.dryaqeen.app.domain.model.Semester
import com.dryaqeen.app.domain.model.StudyPlan
import com.dryaqeen.app.domain.model.StudySession
import com.dryaqeen.app.domain.model.SubjectNote
import com.dryaqeen.app.domain.model.TaskType
import com.dryaqeen.app.domain.model.WeeklyScheduleItem
import com.dryaqeen.app.domain.model.WelcomeMessage
import com.dryaqeen.app.domain.repository.AssistantRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AssistantRepositoryImpl @Inject constructor(
    private val dao: AssistantDao,
    private val libraryDao: LibraryDao,
    private val dispatchers: AppDispatchers,
) : AssistantRepository {

    private val json = Json { ignoreUnknownKeys = true }

    // Semesters
    override fun observeSemesters(): Flow<List<Semester>> =
        dao.observeSemesters().map { list -> list.map { it.toDomain() } }

    override suspend fun addSemester(yearId: Long, name: String): Long = withContext(dispatchers.io) {
        dao.insertSemester(SemesterEntity(yearId = yearId, name = name.trim(), isActive = true))
    }

    // Subject Notes (strictly isolated by subjectId)
    override fun observeNotesForSubject(subjectId: Long): Flow<List<SubjectNote>> =
        dao.observeNotesForSubject(subjectId).map { list -> list.map { it.toDomain() } }

    override fun observeFavoriteNotes(): Flow<List<SubjectNote>> =
        dao.observeFavoriteNotes().map { list -> list.map { it.toDomain() } }

    override fun observeNotesCount(subjectId: Long): Flow<Int> =
        dao.observeNotesCount(subjectId)

    override suspend fun saveNote(note: SubjectNote): Long = withContext(dispatchers.io) {
        val now = System.currentTimeMillis()
        val id = dao.upsertNote(
            SubjectNoteEntity(
                id = note.id,
                subjectId = note.subjectId,
                documentId = note.documentId,
                pageNumber = note.pageNumber,
                title = note.title.trim().ifBlank { "ملاحظة جديدة" },
                bodyText = note.bodyText,
                strokesJson = note.strokesJson,
                imagePathsJson = json.encodeToString(note.imagePaths),
                aiExcerpt = note.aiExcerpt,
                isFavorite = note.isFavorite,
                createdAt = if (note.id == 0L) now else note.createdAt,
                updatedAt = now,
            ),
        )
        evaluateAndUnlockAchievements()
        id
    }

    override suspend fun deleteNote(noteId: Long) = withContext(dispatchers.io) {
        dao.deleteNote(noteId)
    }

    // Lecture Progress & Study Sessions
    override fun observeAllProgress(): Flow<List<LectureProgress>> =
        dao.observeAllProgress().map { list -> list.map { it.toDomain() } }

    override fun observeProgressBySubject(subjectId: Long): Flow<List<LectureProgress>> =
        dao.observeProgressBySubject(subjectId).map { list -> list.map { it.toDomain() } }

    override fun observeIncompleteLectures(): Flow<List<LectureProgress>> =
        dao.observeIncompleteLectures().map { list -> list.map { it.toDomain() } }

    override fun observeLastStudiedProgress(): Flow<LectureProgress?> =
        dao.observeLastStudiedProgress().map { it?.toDomain() }

    override fun observeProgressOverview(): Flow<ProgressOverview> {
        val today = LocalDate.now()
        val todayEpochDay = today.toEpochDay()
        val todayStartMs = today.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val weekStartMs = today.minusDays(6).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

        return combine(
            libraryDao.observeAllDocuments(),
            dao.observeAllProgress(),
            dao.observeStudySecondsSince(todayStartMs),
            dao.observeStudySecondsSince(weekStartMs),
            dao.observeTotalStudySeconds(),
        ) { docs, progresses, todaySec, weekSec, totalSec ->
            val pMap = progresses.associateBy { it.documentId }
            var completed = 0
            var inProgress = 0
            var notStarted = 0
            docs.forEach { d ->
                when (pMap[d.id]?.status) {
                    LectureStatus.COMPLETED.name -> completed++
                    LectureStatus.IN_PROGRESS.name -> inProgress++
                    else -> notStarted++
                }
            }
            ProgressOverview(
                completedLectures = completed,
                inProgressLectures = inProgress,
                notStartedLectures = notStarted,
                todayStudyMinutes = (todaySec / 60L).toInt(),
                weekStudyMinutes = (weekSec / 60L).toInt(),
                totalStudyMinutes = (totalSec / 60L).toInt(),
            )
        }.combine(dao.observeAllTasks()) { base, tasks ->
            val todayTasks = tasks.filter { it.dueEpochDay == todayEpochDay }
            val completedToday = todayTasks.count { it.isCompleted }
            val pending = tasks.count { !it.isCompleted }
            val pct = if (todayTasks.isEmpty()) 0 else (completedToday * 100) / todayTasks.size
            val completedReviews = tasks.count { it.isCompleted && (it.taskType == TaskType.REVIEW.name || it.taskType == TaskType.FLASHCARDS.name) }
            base.copy(
                completedReviews = completedReviews,
                pendingTasks = pending,
                todayCompletionPercent = pct,
            )
        }
    }

    override suspend fun getProgress(documentId: Long): LectureProgress? = withContext(dispatchers.io) {
        dao.getProgress(documentId)?.toDomain()
    }

    /**
     * Records a page visit WITHOUT ever auto-marking a lecture as COMPLETED.
     * Completion is an explicit student decision so progress metrics remain truthful.
     */
    override suspend fun recordPageVisit(
        documentId: Long,
        subjectId: Long,
        pageIndex: Int,
        totalPages: Int,
    ) = withContext(dispatchers.io) {
        val safeTotal = totalPages.coerceAtLeast(1)
        val safePage = pageIndex.coerceIn(0, safeTotal - 1)
        val existing = dao.getProgress(documentId)
        val reachedPct = (((safePage + 1).toFloat() / safeTotal.toFloat()) * 100f).toInt().coerceIn(0, 99)
        val keepCompleted = existing?.status == LectureStatus.COMPLETED.name
        val status = if (keepCompleted) LectureStatus.COMPLETED.name else LectureStatus.IN_PROGRESS.name
        val pct = if (keepCompleted) 100 else maxOf(existing?.progressPercent ?: 0, reachedPct)

        dao.upsertProgress(
            LectureProgressEntity(
                documentId = documentId,
                subjectId = subjectId,
                status = status,
                lastPageIndex = safePage,
                totalPages = safeTotal,
                progressPercent = pct,
                totalStudySeconds = existing?.totalStudySeconds ?: 0L,
                lastStudiedAt = System.currentTimeMillis(),
                isBookmarkedIncomplete = !keepCompleted,
            ),
        )
    }

    override suspend fun setLectureStatus(
        documentId: Long,
        subjectId: Long,
        status: LectureStatus,
        pageIndex: Int,
        totalPages: Int,
    ) = withContext(dispatchers.io) {
        val safeTotal = totalPages.coerceAtLeast(1)
        val safePage = pageIndex.coerceIn(0, safeTotal - 1)
        val existing = dao.getProgress(documentId)
        val pct = when (status) {
            LectureStatus.COMPLETED -> 100
            LectureStatus.NOT_STARTED -> 0
            LectureStatus.IN_PROGRESS -> (((safePage + 1).toFloat() / safeTotal.toFloat()) * 100f).toInt().coerceIn(1, 99)
        }
        dao.upsertProgress(
            LectureProgressEntity(
                documentId = documentId,
                subjectId = subjectId,
                status = status.name,
                lastPageIndex = safePage,
                totalPages = safeTotal,
                progressPercent = pct,
                totalStudySeconds = existing?.totalStudySeconds ?: 0L,
                lastStudiedAt = System.currentTimeMillis(),
                isBookmarkedIncomplete = status == LectureStatus.IN_PROGRESS,
            ),
        )
        evaluateAndUnlockAchievements()
    }

    override suspend fun logStudySession(
        subjectId: Long?,
        documentId: Long?,
        durationSeconds: Long,
        sessionType: String,
        startedAt: Long,
        endedAt: Long,
    ): Long = withContext(dispatchers.io) {
        if (durationSeconds <= 0L) return@withContext 0L
        val id = dao.insertSession(
            StudySessionEntity(
                subjectId = subjectId,
                documentId = documentId,
                durationSeconds = durationSeconds,
                sessionType = sessionType,
                startedAt = startedAt,
                endedAt = endedAt,
            ),
        )
        if (documentId != null) {
            val existing = dao.getProgress(documentId)
            if (existing != null) {
                dao.upsertProgress(existing.copy(totalStudySeconds = existing.totalStudySeconds + durationSeconds))
            }
        }
        evaluateAndUnlockAchievements()
        id
    }

    override fun observeSessions(): Flow<List<StudySession>> =
        dao.observeSessions().map { list -> list.map { it.toDomain() } }

    // Weekly Schedule & Study Plans
    override fun observeWeeklySchedule(): Flow<List<WeeklyScheduleItem>> =
        dao.observeWeeklySchedule().map { list -> list.map { it.toDomain() } }

    override suspend fun saveScheduleItem(item: WeeklyScheduleItem): Long = withContext(dispatchers.io) {
        dao.insertScheduleItem(item.toEntity())
    }

    override suspend fun updateScheduleItem(item: WeeklyScheduleItem) = withContext(dispatchers.io) {
        dao.updateScheduleItem(item.toEntity())
    }

    override suspend fun deleteScheduleItem(itemId: Long) = withContext(dispatchers.io) {
        dao.deleteScheduleItem(itemId)
    }

    override suspend fun replaceWeeklySchedule(items: List<WeeklyScheduleItem>) = withContext(dispatchers.io) {
        dao.clearWeeklySchedule()
        dao.insertScheduleItems(items.map { it.toEntity() })
    }

    override suspend fun saveStudyPlan(
        plan: StudyPlan,
        generatedTasks: List<DailyTask>,
        generatedSchedule: List<WeeklyScheduleItem>,
    ) = withContext(dispatchers.io) {
        dao.insertStudyPlan(
            StudyPlanEntity(
                name = plan.name,
                deadlineEpochDay = plan.deadlineEpochDay,
                dailyHours = plan.dailyHours,
                breakMinutes = plan.breakMinutes,
                createdAt = System.currentTimeMillis(),
            ),
        )
        if (generatedTasks.isNotEmpty()) {
            dao.insertTasks(generatedTasks.map { it.toEntity() })
        }
        if (generatedSchedule.isNotEmpty()) {
            dao.clearWeeklySchedule()
            dao.insertScheduleItems(generatedSchedule.map { it.toEntity() })
        }
    }

    override fun observeStudyPlans(): Flow<List<StudyPlan>> =
        dao.observeStudyPlans().map { list -> list.map { it.toDomain() } }

    // Daily Tasks
    override fun observeAllTasks(): Flow<List<DailyTask>> =
        dao.observeAllTasks().map { list -> list.map { it.toDomain() } }

    override fun observeTasksForDay(epochDay: Long): Flow<List<DailyTask>> =
        dao.observeTasksForDay(epochDay).map { list -> list.map { it.toDomain() } }

    override suspend fun saveTask(task: DailyTask): Long = withContext(dispatchers.io) {
        val id = dao.upsertTask(task.toEntity())
        evaluateAndUnlockAchievements()
        id
    }

    override suspend fun deleteTask(taskId: Long) = withContext(dispatchers.io) {
        dao.deleteTask(taskId)
    }

    override suspend fun toggleTaskCompleted(task: DailyTask) = withContext(dispatchers.io) {
        val nowCompleted = !task.isCompleted
        dao.upsertTask(
            task.copy(
                isCompleted = nowCompleted,
                completedAt = if (nowCompleted) System.currentTimeMillis() else null,
            ).toEntity(),
        )
        evaluateAndUnlockAchievements()
    }

    // Calendar Events
    override fun observeCalendarEvents(): Flow<List<CalendarEvent>> =
        dao.observeCalendarEvents().map { list -> list.map { it.toDomain() } }

    override suspend fun saveCalendarEvent(event: CalendarEvent): Long = withContext(dispatchers.io) {
        dao.upsertCalendarEvent(event.toEntity())
    }

    override suspend fun deleteCalendarEvent(eventId: Long) = withContext(dispatchers.io) {
        dao.deleteCalendarEvent(eventId)
    }

    // Daily Spiritual Corner («زاد يومك»)
    override fun observeAdhkar(): Flow<List<DhikrItem>> {
        val today = LocalDate.now().toEpochDay()
        return dao.observeAdhkar().map { list ->
            list.map { e ->
                val countToday = if (e.lastCompletedDay == today) e.completedCountToday else 0
                DhikrItem(
                    id = e.id,
                    category = runCatching { DhikrCategory.valueOf(e.category) }.getOrDefault(DhikrCategory.DUA),
                    arabicText = e.arabicText,
                    sourceCitation = e.sourceCitation,
                    authenticityNote = e.authenticityNote,
                    repeatCount = e.repeatCount,
                    completedCountToday = countToday,
                    isFavorite = e.isFavorite,
                    isCustom = e.isCustom,
                )
            }
        }
    }

    override suspend fun toggleAdhkarFavorite(id: Long) = withContext(dispatchers.io) {
        dao.toggleAdhkarFavorite(id)
    }

    override suspend fun incrementAdhkarCount(id: Long, currentCount: Int, repeatTarget: Int) = withContext(dispatchers.io) {
        val next = if (currentCount >= repeatTarget) 0 else currentCount + 1
        dao.updateAdhkarProgress(id, next, LocalDate.now().toEpochDay())
    }

    // Welcome Messages
    override fun observeWelcomeMessages(): Flow<List<WelcomeMessage>> =
        dao.observeWelcomeMessages().map { list -> list.map { it.toDomain() } }

    override suspend fun saveWelcomeMessage(
        slot: MessageSlot,
        text: String,
        enabled: Boolean,
        id: Long,
        isCustom: Boolean,
    ): Long = withContext(dispatchers.io) {
        dao.upsertWelcomeMessage(
            WelcomeMessageEntity(
                id = id,
                slot = slot.name,
                text = text.trim(),
                enabled = enabled,
                isCustom = isCustom,
            ),
        )
    }

    override suspend fun toggleWelcomeMessage(message: WelcomeMessage) = withContext(dispatchers.io) {
        dao.upsertWelcomeMessage(
            WelcomeMessageEntity(
                id = message.id,
                slot = message.slot.name,
                text = message.text,
                enabled = !message.enabled,
                isCustom = message.isCustom,
            ),
        )
        Unit
    }

    override suspend fun deleteWelcomeMessage(id: Long) = withContext(dispatchers.io) {
        dao.deleteWelcomeMessage(id)
    }

    // Achievements
    override fun observeAchievements(): Flow<List<Achievement>> =
        dao.observeAchievements().map { list -> list.map { it.toDomain() } }

    override suspend fun evaluateAndUnlockAchievements() = withContext(dispatchers.io) {
        val progressList = dao.observeAllProgress().first()
        val completedCount = progressList.count { it.status == LectureStatus.COMPLETED.name }
        val notesCount = dao.countAllNotes()
        val allTasks = dao.observeAllTasks().first()
        val completedTasks = allTasks.count { it.isCompleted }
        val completedReviews = allTasks.count {
            it.isCompleted && (it.taskType == TaskType.REVIEW.name || it.taskType == TaskType.FLASHCARDS.name)
        }
        val sessions = dao.observeSessions().first()
        val totalMinutes = sessions.sumOf { it.durationSeconds } / 60L
        val hasPomodoro = sessions.any { it.sessionType == "POMODORO" }
        val distinctDays = sessions.map { it.startedAt / 86_400_000L }.toSet().size
        val subjects = libraryDao.getAllSubjectsOnce()
        val anatomyIds = subjects.filter { it.nameEn.contains("anatomy", true) || it.nameAr.contains("تشريح") }.map { it.id }.toSet()
        val exploredAnatomy = progressList.any { it.subjectId in anatomyIds }

        if (completedCount >= 1) dao.unlockAchievement("first_lecture")
        if (completedCount >= 5) dao.unlockAchievement("five_lectures")
        if (notesCount >= 1) dao.unlockAchievement("first_note")
        if (exploredAnatomy) dao.unlockAchievement("anatomy_explorer")
        if (hasPomodoro) dao.unlockAchievement("first_focus")
        if (totalMinutes >= 60L) dao.unlockAchievement("hour_study")
        if (completedReviews >= 5) dao.unlockAchievement("revision_master")
        if (completedTasks >= 10) dao.unlockAchievement("ten_tasks")
        if (distinctDays >= 3) dao.unlockAchievement("study_streak")
    }

    // Mappers
    private fun SemesterEntity.toDomain() = Semester(id, yearId, name, isActive)

    private fun SubjectNoteEntity.toDomain() = SubjectNote(
        id = id,
        subjectId = subjectId,
        documentId = documentId,
        pageNumber = pageNumber,
        title = title,
        bodyText = bodyText,
        strokesJson = strokesJson,
        imagePaths = runCatching { json.decodeFromString<List<String>>(imagePathsJson) }.getOrDefault(emptyList()),
        aiExcerpt = aiExcerpt,
        isFavorite = isFavorite,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

    private fun LectureProgressEntity.toDomain() = LectureProgress(
        documentId = documentId,
        subjectId = subjectId,
        status = runCatching { LectureStatus.valueOf(status) }.getOrDefault(LectureStatus.NOT_STARTED),
        lastPageIndex = lastPageIndex,
        totalPages = totalPages,
        progressPercent = progressPercent,
        totalStudySeconds = totalStudySeconds,
        lastStudiedAt = lastStudiedAt,
        isBookmarkedIncomplete = isBookmarkedIncomplete,
    )

    private fun StudySessionEntity.toDomain() = StudySession(id, subjectId, documentId, durationSeconds, sessionType, startedAt, endedAt)

    private fun WeeklyScheduleEntity.toDomain() = WeeklyScheduleItem(id, dayOfWeek, subjectId, documentId, title, startTime, endTime, durationMinutes, breakMinutes, itemType, sortOrder)
    private fun WeeklyScheduleItem.toEntity() = WeeklyScheduleEntity(id, dayOfWeek, subjectId, documentId, title, startTime, endTime, durationMinutes, breakMinutes, itemType, sortOrder)

    private fun StudyPlanEntity.toDomain() = StudyPlan(id, name, deadlineEpochDay, dailyHours, breakMinutes, createdAt)

    private fun DailyTaskEntity.toDomain() = DailyTask(
        id = id,
        subjectId = subjectId,
        documentId = documentId,
        title = title,
        taskType = runCatching { TaskType.valueOf(taskType) }.getOrDefault(TaskType.LECTURE),
        priority = priority,
        dueEpochDay = dueEpochDay,
        estimatedMinutes = estimatedMinutes,
        actualMinutes = actualMinutes,
        isCompleted = isCompleted,
        reminderEnabled = reminderEnabled,
        completedAt = completedAt,
        createdAt = createdAt,
    )

    private fun DailyTask.toEntity() = DailyTaskEntity(
        id = id,
        subjectId = subjectId,
        documentId = documentId,
        title = title.trim(),
        taskType = taskType.name,
        priority = priority,
        dueEpochDay = dueEpochDay,
        estimatedMinutes = estimatedMinutes,
        actualMinutes = actualMinutes,
        isCompleted = isCompleted,
        reminderEnabled = reminderEnabled,
        completedAt = completedAt,
        createdAt = createdAt,
    )

    private fun CalendarEventEntity.toDomain() = CalendarEvent(
        id = id,
        subjectId = subjectId,
        title = title,
        eventType = runCatching { CalendarEventType.valueOf(eventType) }.getOrDefault(CalendarEventType.REVISION),
        epochDay = epochDay,
        notes = notes,
    )

    private fun CalendarEvent.toEntity() = CalendarEventEntity(
        id = id,
        subjectId = subjectId,
        title = title.trim(),
        eventType = eventType.name,
        epochDay = epochDay,
        notes = notes,
    )

    private fun WelcomeMessageEntity.toDomain() = WelcomeMessage(
        id = id,
        slot = runCatching { MessageSlot.valueOf(slot) }.getOrDefault(MessageSlot.MORNING),
        text = text,
        enabled = enabled,
        isCustom = isCustom,
    )

    private fun AchievementEntity.toDomain() = Achievement(key, titleAr, descriptionAr, unlockedAt)
}
