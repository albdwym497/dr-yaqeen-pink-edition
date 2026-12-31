package com.dryaqeen.app.presentation.library

import android.content.Context
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dryaqeen.app.core.audio.LectureAudioPlayer
import com.dryaqeen.app.core.audio.PlaybackState
import com.dryaqeen.app.core.common.AppResult
import com.dryaqeen.app.core.common.FileStorageManager
import com.dryaqeen.app.core.ink.AppTextureBitmapStore
import com.dryaqeen.app.domain.model.AudioRecording
import com.dryaqeen.app.domain.model.DocumentItem
import com.dryaqeen.app.domain.model.FlashcardWithSchedule
import com.dryaqeen.app.domain.model.Folder
import com.dryaqeen.app.domain.model.LectureProgress
import com.dryaqeen.app.domain.model.LectureStatus
import com.dryaqeen.app.domain.model.McqQuestion
import com.dryaqeen.app.domain.model.Subject
import com.dryaqeen.app.domain.model.SubjectNote
import com.dryaqeen.app.domain.model.SummaryNote
import com.dryaqeen.app.domain.repository.AiRepository
import com.dryaqeen.app.domain.repository.AssistantRepository
import com.dryaqeen.app.domain.repository.FlashcardRepository
import com.dryaqeen.app.domain.repository.LibraryRepository
import com.dryaqeen.app.domain.repository.ReaderRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.FileOutputStream
import javax.inject.Inject

data class SubjectDetailUiState(
    val subject: Subject? = null,
    val folders: List<Folder> = emptyList(),
    val selectedFolderId: Long? = null,
    val documents: List<DocumentItem> = emptyList(),
    val progressMap: Map<Long, LectureProgress> = emptyMap(),
    val notes: List<SubjectNote> = emptyList(),
    val summaries: List<SummaryNote> = emptyList(),
    val recordings: List<AudioRecording> = emptyList(),
    val flashcards: List<FlashcardWithSchedule> = emptyList(),
    val mcqs: List<McqQuestion> = emptyList(),
    val averageProgressPercent: Int = 0,
    val completedCount: Int = 0,
    val lastStudiedTitle: String? = null,
    val lastStudiedPage: Int = 0,
    val lastStudiedAt: Long? = null,
    val isImporting: Boolean = false,
    val playbackState: PlaybackState = PlaybackState(),
    val statusMessage: String? = null,
)

/**
 * Strictly subject-isolated workspace ViewModel.
 * Every list (documents, folders, notes, summaries, recordings, flashcards, MCQs) is scoped
 * exclusively to [subjectId] so Anatomy data never mixes with Physiology or any other subject.
 */
@HiltViewModel
class SubjectDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    @ApplicationContext private val context: Context,
    private val libraryRepo: LibraryRepository,
    private val assistantRepo: AssistantRepository,
    private val aiRepo: AiRepository,
    private val readerRepo: ReaderRepository,
    private val flashcardRepo: FlashcardRepository,
    private val storage: FileStorageManager,
    private val audioPlayer: LectureAudioPlayer,
    val textureStore: AppTextureBitmapStore,
) : ViewModel() {

    val subjectId: Long = savedStateHandle.get<Long>("subjectId") ?: 0L

    private val _uiState = MutableStateFlow(SubjectDetailUiState())
    val uiState: StateFlow<SubjectDetailUiState> = _uiState.asStateFlow()

    private val recordingJobs = mutableMapOf<Long, Job>()
    private val recordingsByDoc = mutableMapOf<Long, List<AudioRecording>>()

    init {
        viewModelScope.launch {
            libraryRepo.observeSubjects().collect { list ->
                _uiState.update { it.copy(subject = list.firstOrNull { s -> s.id == subjectId }) }
            }
        }
        viewModelScope.launch {
            libraryRepo.observeFolders(subjectId).collect { folders ->
                _uiState.update { it.copy(folders = folders) }
            }
        }
        viewModelScope.launch {
            combine(
                libraryRepo.observeDocuments(subjectId = subjectId),
                assistantRepo.observeProgressBySubject(subjectId),
            ) { docs, progressList -> docs to progressList }.collect { (docs, progressList) ->
                val pMap = progressList.associateBy { it.documentId }
                val completed = docs.count { pMap[it.id]?.status == LectureStatus.COMPLETED }
                val avgPct = if (docs.isEmpty()) 0 else {
                    docs.sumOf { d ->
                        when (pMap[d.id]?.status) {
                            LectureStatus.COMPLETED -> 100
                            LectureStatus.IN_PROGRESS -> pMap[d.id]?.progressPercent ?: 0
                            else -> 0
                        }
                    } / docs.size
                }
                val lastDoc = docs.maxByOrNull { pMap[it.id]?.lastStudiedAt ?: 0L }
                    ?.takeIf { (pMap[it.id]?.lastStudiedAt ?: 0L) > 0L }

                // Keep audio recordings scoped to this subject's documents
                docs.forEach { d ->
                    if (!recordingJobs.containsKey(d.id)) {
                        recordingJobs[d.id] = viewModelScope.launch {
                            readerRepo.observeRecordings(d.id).collect { list ->
                                recordingsByDoc[d.id] = list
                                _uiState.update {
                                    it.copy(recordings = recordingsByDoc.values.flatten().sortedByDescending { r -> r.createdAt })
                                }
                            }
                        }
                    }
                }

                _uiState.update {
                    it.copy(
                        documents = docs,
                        progressMap = pMap,
                        completedCount = completed,
                        averageProgressPercent = avgPct,
                        lastStudiedTitle = lastDoc?.title,
                        lastStudiedPage = lastDoc?.let { d -> pMap[d.id]?.lastPageIndex ?: d.lastReadPage } ?: 0,
                        lastStudiedAt = lastDoc?.let { d -> pMap[d.id]?.lastStudiedAt },
                    )
                }
            }
        }
        viewModelScope.launch {
            assistantRepo.observeNotesForSubject(subjectId).collect { notes ->
                _uiState.update { it.copy(notes = notes) }
            }
        }
        viewModelScope.launch {
            aiRepo.observeSummaries(subjectId = subjectId).collect { summaries ->
                _uiState.update { it.copy(summaries = summaries) }
            }
        }
        viewModelScope.launch {
            flashcardRepo.observeAllCards().collect { all ->
                _uiState.update { it.copy(flashcards = all.filter { c -> c.card.subjectId == subjectId }) }
            }
        }
        viewModelScope.launch {
            aiRepo.observeMcqs(subjectId = subjectId).collect { mcqs ->
                _uiState.update { it.copy(mcqs = mcqs) }
            }
        }
        viewModelScope.launch {
            audioPlayer.state.collect { pb ->
                _uiState.update { it.copy(playbackState = pb) }
            }
        }
    }

    fun selectFolder(folderId: Long?) {
        _uiState.update { it.copy(selectedFolderId = folderId) }
    }

    fun addFolder(name: String, category: String = "lecture") {
        if (name.isBlank()) return
        viewModelScope.launch {
            libraryRepo.addFolder(subjectId, name, category)
            _uiState.update { it.copy(statusMessage = "تم إنشاء مجلد \"$name\" داخل المادة.") }
        }
    }

    fun importFileToSubject(uriString: String) {
        _uiState.update { it.copy(isImporting = true) }
        viewModelScope.launch {
            when (val res = libraryRepo.importDocumentFromUri(uriString, subjectId, _uiState.value.selectedFolderId)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(isImporting = false, statusMessage = "تم استيراد \"${res.value.title}\" (${res.value.pageCount} صفحة).")
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(isImporting = false, statusMessage = res.messageAr)
                }
            }
        }
    }

    fun setDocumentStatus(doc: DocumentItem, status: LectureStatus) {
        viewModelScope.launch {
            val existingPage = _uiState.value.progressMap[doc.id]?.lastPageIndex ?: doc.lastReadPage
            assistantRepo.setLectureStatus(doc.id, subjectId, status, existingPage, doc.pageCount.coerceAtLeast(1))
        }
    }

    fun toggleFavoriteDocument(docId: Long) {
        viewModelScope.launch { libraryRepo.toggleFavorite(docId) }
    }

    fun deleteDocument(docId: Long) {
        viewModelScope.launch { libraryRepo.deleteDocument(docId) }
    }

    fun saveNote(
        id: Long,
        title: String,
        bodyText: String,
        strokesJson: String,
        imagePaths: List<String>,
        aiExcerpt: String,
        documentId: Long?,
        pageNumber: Int?,
        isFavorite: Boolean,
    ) {
        viewModelScope.launch {
            assistantRepo.saveNote(
                SubjectNote(
                    id = id,
                    subjectId = subjectId,
                    documentId = documentId,
                    pageNumber = pageNumber,
                    title = title,
                    bodyText = bodyText,
                    strokesJson = strokesJson,
                    imagePaths = imagePaths,
                    aiExcerpt = aiExcerpt,
                    isFavorite = isFavorite,
                ),
            )
            _uiState.update { it.copy(statusMessage = "تم حفظ الملاحظة داخل المادة بنجاح.") }
        }
    }

    suspend fun copyNoteImageToStorage(uriString: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val out = storage.newSnippetFile()
            context.contentResolver.openInputStream(Uri.parse(uriString))?.use { input ->
                FileOutputStream(out).use { output -> input.copyTo(output) }
            } ?: return@runCatching null
            out.absolutePath
        }.getOrNull()
    }

    fun toggleNoteFavorite(note: SubjectNote) {
        viewModelScope.launch {
            assistantRepo.saveNote(note.copy(isFavorite = !note.isFavorite))
        }
    }

    fun deleteNote(noteId: Long) {
        viewModelScope.launch { assistantRepo.deleteNote(noteId) }
    }

    fun playRecording(recording: AudioRecording) {
        val pb = _uiState.value.playbackState
        if (pb.filePath == recording.filePath && pb.isPlaying) {
            audioPlayer.togglePlayPause()
        } else {
            audioPlayer.playOrSeek(recording.id, recording.filePath, 0L)
        }
    }

    fun clearMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    override fun onCleared() {
        super.onCleared()
        audioPlayer.release()
    }
}
