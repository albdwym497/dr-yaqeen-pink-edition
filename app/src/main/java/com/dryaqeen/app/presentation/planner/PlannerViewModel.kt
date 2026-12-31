package com.dryaqeen.app.presentation.planner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dryaqeen.app.domain.model.Achievement
import com.dryaqeen.app.domain.model.CalendarEvent
import com.dryaqeen.app.domain.model.CalendarEventType
import com.dryaqeen.app.domain.model.DailyTask
import com.dryaqeen.app.domain.model.GeneratedPlanResult
import com.dryaqeen.app.domain.model.StudyPlan
import com.dryaqeen.app.domain.model.StudyPlannerEngine
import com.dryaqeen.app.domain.model.Subject
import com.dryaqeen.app.domain.model.SubjectPlanInput
import com.dryaqeen.app.domain.model.TaskType
import com.dryaqeen.app.domain.model.WeeklyScheduleItem
import com.dryaqeen.app.domain.repository.AssistantRepository
import com.dryaqeen.app.domain.repository.LibraryRepository
import com.dryaqeen.app.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class PlannerUiState(
    val subjects: List<Subject> = emptyList(),
    val tasks: List<DailyTask> = emptyList(),
    val scheduleItems: List<WeeklyScheduleItem> = emptyList(),
    val calendarEvents: List<CalendarEvent> = emptyList(),
    val achievements: List<Achievement> = emptyList(),
    val selectedDayEpoch: Long = LocalDate.now().toEpochDay(),
    val previewPlan: GeneratedPlanResult? = null,
    val pomodoroFocusMinutes: Int = 25,
    val pomodoroBreakMinutes: Int = 5,
    val pomodoroRemainingSec: Int = 25 * 60,
    val pomodoroRunning: Boolean = false,
    val pomodoroIsBreak: Boolean = false,
    val pomodoroSubjectId: Long? = null,
    val statusMessage: String? = null,
)

@HiltViewModel
class PlannerViewModel @Inject constructor(
    private val assistantRepo: AssistantRepository,
    private val libraryRepo: LibraryRepository,
    private val settingsRepo: SettingsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PlannerUiState())
    val uiState: StateFlow<PlannerUiState> = _uiState.asStateFlow()

    private var timerJob: Job? = null
    private var focusStartedMs: Long = 0L

    init {
        viewModelScope.launch {
            libraryRepo.observeSubjects().collect { s ->
                _uiState.update { it.copy(subjects = s) }
            }
        }
        viewModelScope.launch {
            assistantRepo.observeAllTasks().collect { t ->
                _uiState.update { it.copy(tasks = t) }
            }
        }
        viewModelScope.launch {
            assistantRepo.observeWeeklySchedule().collect { w ->
                _uiState.update { it.copy(scheduleItems = w) }
            }
        }
        viewModelScope.launch {
            assistantRepo.observeCalendarEvents().collect { e ->
                _uiState.update { it.copy(calendarEvents = e) }
            }
        }
        viewModelScope.launch {
            assistantRepo.observeAchievements().collect { a ->
                _uiState.update { it.copy(achievements = a) }
            }
        }
        viewModelScope.launch {
            settingsRepo.userSettings.collect { cfg ->
                _uiState.update { st ->
                    val newRem = if (!st.pomodoroRunning && !st.pomodoroIsBreak) {
                        cfg.pomodoroFocusMinutes * 60
                    } else st.pomodoroRemainingSec
                    st.copy(
                        pomodoroFocusMinutes = cfg.pomodoroFocusMinutes,
                        pomodoroBreakMinutes = cfg.pomodoroBreakMinutes,
                        pomodoroRemainingSec = newRem,
                    )
                }
            }
        }
    }

    // Daily Tasks
    fun addTask(
        title: String,
        subjectId: Long?,
        type: TaskType,
        priority: Int,
        estimatedMinutes: Int,
        dueEpochDay: Long,
        reminder: Boolean,
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            assistantRepo.saveTask(
                DailyTask(
                    subjectId = subjectId,
                    title = title.trim(),
                    taskType = type,
                    priority = priority,
                    dueEpochDay = dueEpochDay,
                    estimatedMinutes = estimatedMinutes.coerceIn(5, 480),
                    reminderEnabled = reminder,
                ),
            )
            _uiState.update { it.copy(statusMessage = "تمت إضافة المهمة إلى جدولك.") }
        }
    }

    fun toggleTask(task: DailyTask) {
        viewModelScope.launch { assistantRepo.toggleTaskCompleted(task) }
    }

    fun deleteTask(taskId: Long) {
        viewModelScope.launch { assistantRepo.deleteTask(taskId) }
    }

    // Weekly Schedule CRUD + Reorder
    fun addScheduleItem(dayOfWeek: Int, subjectId: Long?, title: String, startTime: String, endTime: String, durationMin: Int) {
        if (title.isBlank()) return
        val existingForDay = _uiState.value.scheduleItems.filter { it.dayOfWeek == dayOfWeek }
        viewModelScope.launch {
            assistantRepo.saveScheduleItem(
                WeeklyScheduleItem(
                    dayOfWeek = dayOfWeek,
                    subjectId = subjectId,
                    title = title.trim(),
                    startTime = startTime.ifBlank { "09:00" },
                    endTime = endTime.ifBlank { "10:00" },
                    durationMinutes = durationMin.coerceIn(10, 300),
                    sortOrder = existingForDay.size,
                ),
            )
        }
    }

    fun moveScheduleItem(item: WeeklyScheduleItem, delta: Int) {
        val sameDay = _uiState.value.scheduleItems
            .filter { it.dayOfWeek == item.dayOfWeek }
            .sortedWith(compareBy({ it.sortOrder }, { it.startTime }))
            .toMutableList()
        val idx = sameDay.indexOfFirst { it.id == item.id }
        val targetIdx = idx + delta
        if (idx < 0 || targetIdx !in sameDay.indices) return
        val swapped = sameDay.removeAt(idx)
        sameDay.add(targetIdx, swapped)
        viewModelScope.launch {
            sameDay.forEachIndexed { order, entry ->
                assistantRepo.updateScheduleItem(entry.copy(sortOrder = order))
            }
        }
    }

    fun deleteScheduleItem(id: Long) {
        viewModelScope.launch { assistantRepo.deleteScheduleItem(id) }
    }

    // Curriculum Auto-Scheduler ("خططي أسبوعك")
    fun previewPlan(
        inputs: List<SubjectPlanInput>,
        daysUntilDeadline: Int,
        availableDays: Set<Int>,
        dailyHours: Float,
        breakMinutes: Int,
    ) {
        val start = LocalDate.now().toEpochDay()
        val deadline = start + daysUntilDeadline.coerceIn(1, 90) - 1
        val result = StudyPlannerEngine.generatePlan(
            inputs = inputs,
            startEpochDay = start,
            deadlineEpochDay = deadline,
            availableDaysOfWeek = availableDays,
            dailyHours = dailyHours,
            breakMinutes = breakMinutes,
        )
        _uiState.update { it.copy(previewPlan = result) }
    }

    fun applyPreviewPlan(planName: String, daysUntilDeadline: Int, dailyHours: Float, breakMinutes: Int) {
        val plan = _uiState.value.previewPlan ?: return
        if (plan.tasks.isEmpty()) return
        val deadline = LocalDate.now().toEpochDay() + daysUntilDeadline.coerceIn(1, 90) - 1
        viewModelScope.launch {
            assistantRepo.saveStudyPlan(
                plan = StudyPlan(
                    name = planName.ifBlank { "خطة أسبوعية" },
                    deadlineEpochDay = deadline,
                    dailyHours = dailyHours,
                    breakMinutes = breakMinutes,
                ),
                generatedTasks = plan.tasks,
                generatedSchedule = plan.scheduleItems,
            )
            _uiState.update {
                it.copy(
                    previewPlan = null,
                    statusMessage = "تم حفظ الخطة (${plan.tasks.size} مهمة) في الجدول الأسبوعي والمهام اليومية.",
                )
            }
        }
    }

    fun clearPreview() {
        _uiState.update { it.copy(previewPlan = null) }
    }

    // Calendar Events
    fun selectCalendarDay(epochDay: Long) {
        _uiState.update { it.copy(selectedDayEpoch = epochDay) }
    }

    fun addCalendarEvent(title: String, subjectId: Long?, type: CalendarEventType, epochDay: Long, notes: String) {
        if (title.isBlank()) return
        viewModelScope.launch {
            assistantRepo.saveCalendarEvent(
                CalendarEvent(
                    subjectId = subjectId,
                    title = title.trim(),
                    eventType = type,
                    epochDay = epochDay,
                    notes = notes.trim(),
                ),
            )
            _uiState.update { it.copy(statusMessage = "تمت إضافة الحدث إلى التقويم.") }
        }
    }

    fun deleteCalendarEvent(id: Long) {
        viewModelScope.launch { assistantRepo.deleteCalendarEvent(id) }
    }

    // Pomodoro Focus Timer
    fun setPomodoroSubject(subjectId: Long?) {
        _uiState.update { it.copy(pomodoroSubjectId = subjectId) }
    }

    fun setPomodoroDurations(focusMin: Int, breakMin: Int) {
        val f = focusMin.coerceIn(10, 90)
        val b = breakMin.coerceIn(3, 30)
        viewModelScope.launch {
            settingsRepo.userSettings.collect { cfg ->
                settingsRepo.updateSettings(cfg.copy(pomodoroFocusMinutes = f, pomodoroBreakMinutes = b))
                return@collect
            }
        }
        _uiState.update {
            it.copy(
                pomodoroFocusMinutes = f,
                pomodoroBreakMinutes = b,
                pomodoroRemainingSec = if (!it.pomodoroRunning) (if (it.pomodoroIsBreak) b else f) * 60 else it.pomodoroRemainingSec,
            )
        }
    }

    fun startOrPausePomodoro() {
        val st = _uiState.value
        if (st.pomodoroRunning) {
            timerJob?.cancel()
            _uiState.update { it.copy(pomodoroRunning = false) }
            return
        }
        if (focusStartedMs == 0L) focusStartedMs = System.currentTimeMillis()
        _uiState.update { it.copy(pomodoroRunning = true) }
        timerJob = viewModelScope.launch {
            while (_uiState.value.pomodoroRunning && _uiState.value.pomodoroRemainingSec > 0) {
                delay(1000L)
                _uiState.update { it.copy(pomodoroRemainingSec = (it.pomodoroRemainingSec - 1).coerceAtLeast(0)) }
            }
            val nowState = _uiState.value
            if (nowState.pomodoroRemainingSec == 0 && nowState.pomodoroRunning) {
                if (!nowState.pomodoroIsBreak) {
                    val ended = System.currentTimeMillis()
                    assistantRepo.logStudySession(
                        subjectId = nowState.pomodoroSubjectId,
                        documentId = null,
                        durationSeconds = nowState.pomodoroFocusMinutes * 60L,
                        sessionType = "POMODORO",
                        startedAt = focusStartedMs.takeIf { it > 0L } ?: (ended - nowState.pomodoroFocusMinutes * 60_000L),
                        endedAt = ended,
                    )
                    focusStartedMs = 0L
                    _uiState.update {
                        it.copy(
                            pomodoroRunning = false,
                            pomodoroIsBreak = true,
                            pomodoroRemainingSec = it.pomodoroBreakMinutes * 60,
                            statusMessage = "أحسنتِ يا دكتورة يقين! تم تسجيل جلسة تركيز (${it.pomodoroFocusMinutes} د). خذي استراحة قصيرة.",
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            pomodoroRunning = false,
                            pomodoroIsBreak = false,
                            pomodoroRemainingSec = it.pomodoroFocusMinutes * 60,
                            statusMessage = "انتهت الاستراحة، جاهزة لجلسة تركيز جديدة؟",
                        )
                    }
                }
            }
        }
    }

    fun resetPomodoro() {
        timerJob?.cancel()
        focusStartedMs = 0L
        _uiState.update {
            it.copy(
                pomodoroRunning = false,
                pomodoroIsBreak = false,
                pomodoroRemainingSec = it.pomodoroFocusMinutes * 60,
            )
        }
    }

    fun clearMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
    }
}
