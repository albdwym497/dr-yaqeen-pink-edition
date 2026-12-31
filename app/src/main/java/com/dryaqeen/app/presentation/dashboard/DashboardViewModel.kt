package com.dryaqeen.app.presentation.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dryaqeen.app.domain.model.DailyTask
import com.dryaqeen.app.domain.model.DhikrItem
import com.dryaqeen.app.domain.model.DocumentItem
import com.dryaqeen.app.domain.model.LectureProgress
import com.dryaqeen.app.domain.model.MessageSlot
import com.dryaqeen.app.domain.model.ProgressOverview
import com.dryaqeen.app.domain.model.RecentFileEntry
import com.dryaqeen.app.domain.model.Subject
import com.dryaqeen.app.domain.model.TaskType
import com.dryaqeen.app.domain.model.WelcomeMessage
import com.dryaqeen.app.domain.model.WelcomeMessageEngine
import com.dryaqeen.app.domain.repository.AiRepository
import com.dryaqeen.app.domain.repository.AssistantRepository
import com.dryaqeen.app.domain.repository.FlashcardRepository
import com.dryaqeen.app.domain.repository.LibraryRepository
import com.dryaqeen.app.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class ResumeBannerInfo(
    val documentId: Long,
    val subjectNameAr: String,
    val subjectNameEn: String,
    val documentTitle: String,
    val pageNumber: Int,
    val totalPages: Int,
)

data class DashboardUiState(
    val welcomeMessagesEnabled: Boolean = true,
    val greetingSlot: MessageSlot = MessageSlot.MORNING,
    val greetingText: String = WelcomeMessageEngine.defaultSlotMessage(MessageSlot.MORNING),
    val allWelcomeMessages: List<WelcomeMessage> = emptyList(),
    val greetingRotation: Int = 0,
    val adhkar: List<DhikrItem> = emptyList(),
    val activeDhikrIndex: Int = 0,
    val showFavoriteAdhkarOnly: Boolean = false,
    val resumeInfo: ResumeBannerInfo? = null,
    val recentFiles: List<RecentFileEntry> = emptyList(),
    val favoriteDocs: List<DocumentItem> = emptyList(),
    val incompleteLectures: List<Pair<DocumentItem, LectureProgress>> = emptyList(),
    val subjects: List<Subject> = emptyList(),
    val todayTasks: List<DailyTask> = emptyList(),
    val overview: ProgressOverview = ProgressOverview(),
    val totalDocuments: Int = 0,
    val totalSummaries: Int = 0,
    val totalFlashcards: Int = 0,
    val dueReviewsToday: Int = 0,
    val upcomingEvents: List<com.dryaqeen.app.domain.model.CalendarEvent> = emptyList(),
    val tipOffset: Int = 0,
    val suggestedPlan: com.dryaqeen.app.domain.model.DailyPlanSuggestion? = null,
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val libraryRepo: LibraryRepository,
    private val aiRepo: AiRepository,
    private val flashcardRepo: FlashcardRepository,
    private val assistantRepo: AssistantRepository,
    private val settingsRepo: SettingsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            settingsRepo.userSettings.collect { cfg ->
                _uiState.update { it.copy(welcomeMessagesEnabled = cfg.welcomeMessagesEnabled) }
            }
        }
        viewModelScope.launch {
            assistantRepo.observeWelcomeMessages().collect { msgs ->
                val (slot, text) = WelcomeMessageEngine.currentGreeting(msgs, rotationOffset = _uiState.value.greetingRotation)
                _uiState.update {
                    it.copy(allWelcomeMessages = msgs, greetingSlot = slot, greetingText = text)
                }
            }
        }
        viewModelScope.launch {
            assistantRepo.observeAdhkar().collect { list ->
                val daySeed = LocalDate.now().toEpochDay().toInt().coerceAtLeast(0)
                val initialIdx = if (list.isNotEmpty()) daySeed % list.size else 0
                _uiState.update { st ->
                    st.copy(
                        adhkar = list,
                        activeDhikrIndex = if (st.adhkar.isEmpty()) initialIdx else st.activeDhikrIndex.coerceIn(0, (list.size - 1).coerceAtLeast(0)),
                    )
                }
            }
        }
        viewModelScope.launch {
            combine(
                libraryRepo.observeRecentFiles(limit = 6),
                libraryRepo.observeSubjects(),
                libraryRepo.observeDocuments(),
                aiRepo.observeSummaries(),
                flashcardRepo.observeAllCards(),
                flashcardRepo.observeDueCount(),
            ) { values ->
                @Suppress("UNCHECKED_CAST")
                val recents = values[0] as List<RecentFileEntry>
                @Suppress("UNCHECKED_CAST")
                val subjects = values[1] as List<Subject>
                @Suppress("UNCHECKED_CAST")
                val docs = values[2] as List<DocumentItem>
                @Suppress("UNCHECKED_CAST")
                val summaries = values[3] as List<Any>
                @Suppress("UNCHECKED_CAST")
                val cards = values[4] as List<Any>
                val due = values[5] as Int
                _uiState.value.copy(
                    recentFiles = recents,
                    favoriteDocs = docs.filter { it.isFavorite },
                    subjects = subjects,
                    totalDocuments = docs.size,
                    totalSummaries = summaries.size,
                    totalFlashcards = cards.size,
                    dueReviewsToday = due,
                )
            }.collect { updated ->
                _uiState.value = updated
            }
        }
        viewModelScope.launch {
            combine(
                libraryRepo.observeDocuments(),
                libraryRepo.observeSubjects(),
                assistantRepo.observeLastStudiedProgress(),
                assistantRepo.observeIncompleteLectures(),
            ) { docs, subjects, lastProg, incompleteList ->
                val docMap = docs.associateBy { it.id }
                val subjMap = subjects.associateBy { it.id }
                val resume = lastProg?.let { p ->
                    val d = docMap[p.documentId] ?: return@let null
                    val s = subjMap[d.subjectId]
                    ResumeBannerInfo(
                        documentId = d.id,
                        subjectNameAr = s?.nameAr ?: "",
                        subjectNameEn = s?.nameEn ?: "",
                        documentTitle = d.title,
                        pageNumber = p.lastPageIndex + 1,
                        totalPages = d.pageCount.coerceAtLeast(1),
                    )
                }
                val incompletePairs = incompleteList.mapNotNull { p ->
                    docMap[p.documentId]?.let { d -> d to p }
                }
                resume to incompletePairs
            }.collect { (resume, incomplete) ->
                _uiState.update { it.copy(resumeInfo = resume, incompleteLectures = incomplete) }
            }
        }
        viewModelScope.launch {
            assistantRepo.observeTasksForDay(LocalDate.now().toEpochDay()).collect { tasks ->
                _uiState.update { it.copy(todayTasks = tasks) }
            }
        }
        viewModelScope.launch {
            assistantRepo.observeProgressOverview().collect { ov ->
                _uiState.update { it.copy(overview = ov) }
            }
        }
        viewModelScope.launch {
            assistantRepo.observeCalendarEvents().collect { evts ->
                _uiState.update { it.copy(upcomingEvents = evts) }
            }
        }
    }

    fun nextTip() {
        _uiState.update { it.copy(tipOffset = it.tipOffset + 1) }
    }

    fun buildWhatToStudyToday() {
        val st = _uiState.value
        val plan = com.dryaqeen.app.domain.model.WhatShouldIStudyEngine.buildTodayPlan(
            todayTasks = st.todayTasks,
            incompleteLectures = st.incompleteLectures,
            upcomingExams = st.upcomingEvents,
            dueFlashcardsCount = st.dueReviewsToday,
            todayEpochDay = LocalDate.now().toEpochDay(),
        )
        _uiState.update { it.copy(suggestedPlan = plan) }
    }

    fun dismissSuggestedPlan() {
        _uiState.update { it.copy(suggestedPlan = null) }
    }

    fun nextGreeting() {
        val nextOffset = _uiState.value.greetingRotation + 1
        val (slot, text) = WelcomeMessageEngine.currentGreeting(_uiState.value.allWelcomeMessages, rotationOffset = nextOffset)
        _uiState.update { it.copy(greetingRotation = nextOffset, greetingSlot = slot, greetingText = text) }
    }

    fun nextDhikr() {
        val list = visibleAdhkar()
        if (list.isEmpty()) return
        _uiState.update { it.copy(activeDhikrIndex = (it.activeDhikrIndex + 1) % list.size) }
    }

    fun toggleShowFavoriteAdhkar() {
        _uiState.update { it.copy(showFavoriteAdhkarOnly = !it.showFavoriteAdhkarOnly, activeDhikrIndex = 0) }
    }

    fun toggleDhikrFavorite(item: DhikrItem) {
        viewModelScope.launch { assistantRepo.toggleAdhkarFavorite(item.id) }
    }

    fun incrementDhikrCount(item: DhikrItem) {
        viewModelScope.launch { assistantRepo.incrementAdhkarCount(item.id, item.completedCountToday, item.repeatCount) }
    }

    private fun visibleAdhkar(): List<DhikrItem> =
        if (_uiState.value.showFavoriteAdhkarOnly) _uiState.value.adhkar.filter { it.isFavorite }
        else _uiState.value.adhkar

    fun addTodayTask(title: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            assistantRepo.saveTask(
                DailyTask(
                    title = clean,
                    taskType = TaskType.LECTURE,
                    priority = 2,
                    dueEpochDay = LocalDate.now().toEpochDay(),
                    estimatedMinutes = 45,
                ),
            )
        }
    }

    fun toggleTask(task: DailyTask) {
        viewModelScope.launch { assistantRepo.toggleTaskCompleted(task) }
    }

    fun removeTask(taskId: Long) {
        viewModelScope.launch { assistantRepo.deleteTask(taskId) }
    }
}
