package com.dryaqeen.app.presentation.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dryaqeen.app.core.common.AppResult
import com.dryaqeen.app.domain.model.AcademicYear
import com.dryaqeen.app.domain.model.DocumentItem
import com.dryaqeen.app.domain.model.Folder
import com.dryaqeen.app.domain.model.SearchResult
import com.dryaqeen.app.domain.model.Subject
import com.dryaqeen.app.domain.repository.LibraryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LibraryUiState(
    val years: List<AcademicYear> = emptyList(),
    val subjects: List<Subject> = emptyList(),
    val folders: List<Folder> = emptyList(),
    val documents: List<DocumentItem> = emptyList(),
    val selectedSubjectId: Long? = null,
    val selectedFolderId: Long? = null,
    val favoritesOnly: Boolean = false,
    val searchQuery: String = "",
    val searchResults: List<SearchResult> = emptyList(),
    val isImporting: Boolean = false,
    val statusMessage: String? = null,
)

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val repo: LibraryRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LibraryUiState())
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    private var docsJob: Job? = null
    private var foldersJob: Job? = null
    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            repo.observeYears().collect { years ->
                _uiState.update { it.copy(years = years) }
            }
        }
        viewModelScope.launch {
            repo.observeSubjects().collect { subjects ->
                _uiState.update { it.copy(subjects = subjects) }
            }
        }
        refreshDocuments()
    }

    fun selectSubject(subjectId: Long?) {
        _uiState.update { it.copy(selectedSubjectId = subjectId, selectedFolderId = null, favoritesOnly = false) }
        foldersJob?.cancel()
        if (subjectId != null) {
            foldersJob = viewModelScope.launch {
                repo.observeFolders(subjectId).collect { list ->
                    _uiState.update { it.copy(folders = list) }
                }
            }
        } else {
            _uiState.update { it.copy(folders = emptyList()) }
        }
        refreshDocuments()
    }

    fun selectFolder(folderId: Long?) {
        _uiState.update { it.copy(selectedFolderId = folderId, favoritesOnly = false) }
        refreshDocuments()
    }

    fun toggleFavoritesFilter() {
        _uiState.update { it.copy(favoritesOnly = !it.favoritesOnly) }
        refreshDocuments()
    }

    private fun refreshDocuments() {
        docsJob?.cancel()
        val st = _uiState.value
        val flow = if (st.favoritesOnly) {
            repo.observeFavorites()
        } else {
            repo.observeDocuments(st.selectedSubjectId, st.selectedFolderId)
        }
        docsJob = viewModelScope.launch {
            flow.collect { docs -> _uiState.update { it.copy(documents = docs) } }
        }
    }

    fun importUri(uriString: String) {
        val targetSubject = _uiState.value.selectedSubjectId ?: _uiState.value.subjects.firstOrNull()?.id
        if (targetSubject == null) {
            _uiState.update { it.copy(statusMessage = "أضيفي مادة دراسية أولاً.") }
            return
        }
        _uiState.update { it.copy(isImporting = true) }
        viewModelScope.launch {
            when (val res = repo.importDocumentFromUri(uriString, targetSubject, _uiState.value.selectedFolderId)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(isImporting = false, statusMessage = "تم استيراد \"${res.value.title}\" (${res.value.pageCount} صفحة) بنجاح.")
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(isImporting = false, statusMessage = res.messageAr)
                }
            }
        }
    }

    fun addSubject(nameAr: String, nameEn: String, colorHex: Long = 0xFFD96B98L) {
        val yearId = _uiState.value.years.firstOrNull()?.id ?: return
        if (nameAr.isBlank() && nameEn.isBlank()) return
        viewModelScope.launch {
            repo.addSubject(yearId, nameEn.ifBlank { nameAr }, nameAr.ifBlank { nameEn }, colorHex)
        }
    }

    fun addFolder(name: String, category: String = "lecture") {
        val subjectId = _uiState.value.selectedSubjectId ?: return
        if (name.isBlank()) return
        viewModelScope.launch {
            repo.addFolder(subjectId, name, category)
        }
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
