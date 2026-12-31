package com.dryaqeen.app.presentation.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dryaqeen.app.core.common.AppResult
import com.dryaqeen.app.domain.model.AcademicYear
import com.dryaqeen.app.domain.model.DocumentItem
import com.dryaqeen.app.domain.model.Folder
import com.dryaqeen.app.domain.model.LectureProgress
import com.dryaqeen.app.domain.model.LectureStatus
import com.dryaqeen.app.domain.model.SearchResult
import com.dryaqeen.app.domain.model.Semester
import com.dryaqeen.app.domain.model.Subject
import com.dryaqeen.app.domain.repository.AssistantRepository
import com.dryaqeen.app.domain.repository.LibraryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SubjectSummaryStats(
    val documentCount: Int = 0,
    val completedCount: Int = 0,
    val inProgressCount: Int = 0,
    val notesCount: Int = 0,
    val averageProgressPercent: Int = 0,
    val lastLectureTitle: String? = null,
    val lastLecturePage: Int = 0,
)

enum class LibraryFilterMode(val labelAr: String) {
    SUBJECTS("المواد الدراسية"),
    ALL_FILES("كل الملفات"),
    INCOMPLETE("قيد الدراسة"),
    FAVORITES("المفضلة"),
}

data class LibraryUiState(
    val years: List<AcademicYear> = emptyList(),
    val semesters: List<Semester> = emptyList(),
    val subjects: List<Subject> = emptyList(),
    val subjectStats: Map<Long, SubjectSummaryStats> = emptyMap(),
    val folders: List<Folder> = emptyList(),
    val documents: List<DocumentItem> = emptyList(),
    val allDocuments: List<DocumentItem> = emptyList(),
    val progressMap: Map<Long, LectureProgress> = emptyMap(),
    val filterMode: LibraryFilterMode = LibraryFilterMode.SUBJECTS,
    val selectedSubjectId: Long? = null,
    val selectedFolderId: Long? = null,
    val searchQuery: String = "",
    val searchResults: List<SearchResult> = emptyList(),
    val isImporting: Boolean = false,
    val lastImportedDocId: Long? = null,
    val statusMessage: String? = null,
)

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val repo: LibraryRepository,
    private val assistantRepo: AssistantRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LibraryUiState())
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    private var foldersJob: Job? = null
    private var searchJob: Job? = null
    private val noteCountsMap = mutableMapOf<Long, Int>()
    private val noteCountJobs = mutableMapOf<Long, Job>()

    init {
        viewModelScope.launch {
            repo.observeYears().collect { years ->
                _uiState.update { it.copy(years = years) }
            }
        }
        viewModelScope.launch {
            assistantRepo.observeSemesters().collect { sems ->
                _uiState.update { it.copy(semesters = sems) }
            }
        }
        viewModelScope.launch {
            combine(
                repo.observeSubjects(),
                repo.observeDocuments(),
                assistantRepo.observeAllProgress(),
            ) { subjects, docs, progressList ->
                Triple(subjects, docs, progressList)
            }.collect { (subjects, docs, progressList) ->
                val pMap = progressList.associateBy { it.documentId }
                subjects.forEach { subj ->
                    if (!noteCountJobs.containsKey(subj.id)) {
                        noteCountJobs[subj.id] = viewModelScope.launch {
                            assistantRepo.observeNotesCount(subj.id).collect { cnt ->
                                noteCountsMap[subj.id] = cnt
                                recomputeStats()
                            }
                        }
                    }
                }
                _uiState.update { state ->
                    state.copy(
                        subjects = subjects,
                        allDocuments = docs,
                        progressMap = pMap,
                    )
                }
                recomputeStats()
                applyFilter()
            }
        }
    }

    private fun recomputeStats() {
        val st = _uiState.value
        val stats = st.subjects.associate { subj ->
            val subjDocs = st.allDocuments.filter { it.subjectId == subj.id }
            val completed = subjDocs.count { st.progressMap[it.id]?.status == LectureStatus.COMPLETED }
            val inProg = subjDocs.count { st.progressMap[it.id]?.status == LectureStatus.IN_PROGRESS }
            val avgPct = if (subjDocs.isEmpty()) 0 else {
                subjDocs.sumOf { d ->
                    when (st.progressMap[d.id]?.status) {
                        LectureStatus.COMPLETED -> 100
                        LectureStatus.IN_PROGRESS -> st.progressMap[d.id]?.progressPercent ?: 0
                        else -> 0
                    }
                } / subjDocs.size
            }
            val latestDoc = subjDocs.maxByOrNull { st.progressMap[it.id]?.lastStudiedAt ?: 0L }
                ?.takeIf { (st.progressMap[it.id]?.lastStudiedAt ?: 0L) > 0L }
            subj.id to SubjectSummaryStats(
                documentCount = subjDocs.size,
                completedCount = completed,
                inProgressCount = inProg,
                notesCount = noteCountsMap[subj.id] ?: 0,
                averageProgressPercent = avgPct,
                lastLectureTitle = latestDoc?.title,
                lastLecturePage = latestDoc?.let { st.progressMap[it.id]?.lastPageIndex ?: it.lastReadPage } ?: 0,
            )
        }
        _uiState.update { it.copy(subjectStats = stats) }
    }

    fun setFilterMode(mode: LibraryFilterMode) {
        _uiState.update { it.copy(filterMode = mode, selectedSubjectId = null, selectedFolderId = null) }
        foldersJob?.cancel()
        applyFilter()
    }

    private fun applyFilter() {
        val st = _uiState.value
        val filtered = when (st.filterMode) {
            LibraryFilterMode.FAVORITES -> st.allDocuments.filter { it.isFavorite }
            LibraryFilterMode.INCOMPLETE -> st.allDocuments.filter {
                st.progressMap[it.id]?.status == LectureStatus.IN_PROGRESS
            }
            else -> st.allDocuments
        }
        _uiState.update { it.copy(documents = filtered) }
    }

    fun importUri(uriString: String, targetSubjectId: Long? = null, targetFolderId: Long? = null) {
        val targetSubject = targetSubjectId
            ?: _uiState.value.selectedSubjectId
            ?: _uiState.value.subjects.firstOrNull()?.id
        if (targetSubject == null) {
            _uiState.update { it.copy(statusMessage = "أضيفي مادة دراسية أولاً.") }
            return
        }
        _uiState.update { it.copy(isImporting = true) }
        viewModelScope.launch {
            when (val res = repo.importDocumentFromUri(uriString, targetSubject, targetFolderId)) {
                is AppResult.Success -> {
                    val subjName = _uiState.value.subjects.firstOrNull { it.id == targetSubject }?.nameAr ?: ""
                    _uiState.update {
                        it.copy(
                            isImporting = false,
                            lastImportedDocId = res.value.id,
                            statusMessage = "تم استيراد \"${res.value.title}\" (${res.value.pageCount} صفحة) إلى $subjName.",
                        )
                    }
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(isImporting = false, statusMessage = res.messageAr)
                }
            }
        }
    }

    fun clearLastImportedDoc() {
        _uiState.update { it.copy(lastImportedDocId = null) }
    }

    fun addSubject(nameAr: String, nameEn: String, colorHex: Long = 0xFFD96B98L) {
        val yearId = _uiState.value.years.firstOrNull()?.id ?: return
        if (nameAr.isBlank() && nameEn.isBlank()) return
        viewModelScope.launch {
            repo.addSubject(yearId, nameEn.ifBlank { nameAr }, nameAr.ifBlank { nameEn }, colorHex)
        }
    }

    fun renameSubject(subjectId: Long, nameAr: String, nameEn: String) {
        if (nameAr.isBlank() && nameEn.isBlank()) return
        viewModelScope.launch {
            repo.renameSubject(subjectId, nameEn.ifBlank { nameAr }, nameAr.ifBlank { nameEn })
        }
    }

    fun deleteSubject(subjectId: Long) {
        viewModelScope.launch { repo.deleteSubject(subjectId) }
    }

    fun addSemester(name: String) {
        val yearId = _uiState.value.years.firstOrNull()?.id ?: return
        if (name.isBlank()) return
        viewModelScope.launch { assistantRepo.addSemester(yearId, name) }
    }

    fun renameDocument(docId: Long, newTitle: String) {
        if (newTitle.isBlank()) return
        viewModelScope.launch { repo.renameDocument(docId, newTitle) }
    }

    fun moveDocument(docId: Long, targetSubjectId: Long) {
        viewModelScope.launch { repo.moveDocument(docId, targetSubjectId, null) }
    }

    fun toggleFavorite(docId: Long) {
        viewModelScope.launch { repo.toggleFavorite(docId) }
    }

    fun deleteDocument(docId: Long) {
        viewModelScope.launch { repo.deleteDocument(docId) }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        searchJob?.cancel()
        if (query.trim().length < 2) {
            _uiState.update { it.copy(searchResults = emptyList()) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(250)
            val hits = repo.searchOffline(query)
            _uiState.update { it.copy(searchResults = hits) }
        }
    }

    fun clearMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }
}
