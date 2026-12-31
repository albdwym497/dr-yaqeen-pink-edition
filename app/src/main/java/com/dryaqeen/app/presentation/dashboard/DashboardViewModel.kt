package com.dryaqeen.app.presentation.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dryaqeen.app.domain.model.RecentFileEntry
import com.dryaqeen.app.domain.model.StudyTask
import com.dryaqeen.app.domain.model.Subject
import com.dryaqeen.app.domain.repository.AiRepository
import com.dryaqeen.app.domain.repository.FlashcardRepository
import com.dryaqeen.app.domain.repository.LibraryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

data class DashboardUiState(
    val recentFiles: List<RecentFileEntry> = emptyList(),
    val subjects: List<Subject> = emptyList(),
    val totalDocuments: Int = 0,
    val totalSummaries: Int = 0,
    val totalFlashcards: Int = 0,
    val dueReviewsToday: Int = 0,
    val studyTasks: List<StudyTask> = emptyList(),
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val libraryRepo: LibraryRepository,
    private val aiRepo: AiRepository,
    private val flashcardRepo: FlashcardRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    init {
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
                val docs = values[2] as List<Any>
                @Suppress("UNCHECKED_CAST")
                val summaries = values[3] as List<Any>
                @Suppress("UNCHECKED_CAST")
                val cards = values[4] as List<Any>
                val due = values[5] as Int
                _uiState.value.copy(
                    recentFiles = recents,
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
    }

    fun addStudyTask(title: String, subjectName: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        val newTask = StudyTask(
            id = UUID.randomUUID().toString(),
            title = clean,
            subjectName = subjectName.trim().ifBlank { "عام" },
        )
        _uiState.update { it.copy(studyTasks = it.studyTasks + newTask) }
    }

    fun toggleTask(id: String) {
        _uiState.update { st ->
            st.copy(
                studyTasks = st.studyTasks.map { t ->
                    if (t.id == id) t.copy(isCompleted = !t.isCompleted) else t
                },
            )
        }
    }

    fun removeTask(id: String) {
        _uiState.update { st ->
            st.copy(studyTasks = st.studyTasks.filterNot { it.id == id })
        }
    }
}
