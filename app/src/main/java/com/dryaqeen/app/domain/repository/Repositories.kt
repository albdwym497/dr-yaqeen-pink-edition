package com.dryaqeen.app.domain.repository

import com.dryaqeen.app.core.common.AppResult
import com.dryaqeen.app.domain.model.AcademicYear
import com.dryaqeen.app.domain.model.AiExplanation
import com.dryaqeen.app.domain.model.AnnotationItem
import com.dryaqeen.app.domain.model.AudioAnchor
import com.dryaqeen.app.domain.model.AudioRecording
import com.dryaqeen.app.domain.model.DictionaryEntry
import com.dryaqeen.app.domain.model.DocumentItem
import com.dryaqeen.app.domain.model.DocumentPage
import com.dryaqeen.app.domain.model.Flashcard
import com.dryaqeen.app.domain.model.FlashcardWithSchedule
import com.dryaqeen.app.domain.model.Folder
import com.dryaqeen.app.domain.model.InkStrokeRecord
import com.dryaqeen.app.domain.model.McqQuestion
import com.dryaqeen.app.domain.model.RecentFileEntry
import com.dryaqeen.app.domain.model.ReviewRating
import com.dryaqeen.app.domain.model.ReviewSchedule
import com.dryaqeen.app.domain.model.SearchResult
import com.dryaqeen.app.domain.model.SideMarginConfig
import com.dryaqeen.app.domain.model.Subject
import com.dryaqeen.app.domain.model.SummaryNote
import com.dryaqeen.app.domain.model.UserSettings
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val userSettings: Flow<UserSettings>
    suspend fun updateSettings(settings: UserSettings)
    suspend fun saveApiKey(apiKey: String): AppResult<Unit>
    suspend fun getApiKey(): String?
    suspend fun clearApiKey(): AppResult<Unit>
    suspend fun hasApiKey(): Boolean
    suspend fun exportBackupJson(): AppResult<String>
}

interface LibraryRepository {
    fun observeYears(): Flow<List<AcademicYear>>
    fun observeSubjects(): Flow<List<Subject>>
    fun observeFolders(subjectId: Long): Flow<List<Folder>>
    fun observeDocuments(subjectId: Long? = null, folderId: Long? = null): Flow<List<DocumentItem>>
    fun observeFavorites(): Flow<List<DocumentItem>>
    fun observeRecentFiles(limit: Int = 10): Flow<List<RecentFileEntry>>
    suspend fun addAcademicYear(name: String, semester: String): Long
    suspend fun addSubject(yearId: Long, nameEn: String, nameAr: String, colorHex: Long): Long
    suspend fun renameSubject(subjectId: Long, nameEn: String, nameAr: String)
    suspend fun deleteSubject(subjectId: Long)
    suspend fun addFolder(subjectId: Long, name: String, category: String, parentId: Long? = null): Long
    suspend fun renameFolder(folderId: Long, newName: String)
    suspend fun deleteFolder(folderId: Long)
    suspend fun moveDocument(documentId: Long, targetSubjectId: Long, targetFolderId: Long?)
    suspend fun toggleFavorite(documentId: Long)
    suspend fun renameDocument(documentId: Long, newTitle: String)
    suspend fun deleteDocument(documentId: Long)
    suspend fun importDocumentFromUri(uriString: String, subjectId: Long, folderId: Long?): AppResult<DocumentItem>
    suspend fun recordRecentOpen(documentId: Long)
    suspend fun searchOffline(query: String): List<SearchResult>
}

interface ReaderRepository {
    suspend fun getDocument(documentId: Long): DocumentItem?
    fun observePages(documentId: Long): Flow<List<DocumentPage>>
    suspend fun getPages(documentId: Long): List<DocumentPage>
    suspend fun updateLastReadPage(documentId: Long, pageIndex: Int)
    suspend fun getStrokesForPage(pageId: Long): List<InkStrokeRecord>
    suspend fun replaceStrokesForPage(pageId: Long, isSideMargin: Boolean, strokes: List<InkStrokeRecord>)
    suspend fun getAnnotationsForPage(pageId: Long): List<AnnotationItem>
    suspend fun saveAnnotation(annotation: AnnotationItem): Long
    suspend fun updateAnnotation(annotation: AnnotationItem)
    suspend fun deleteAnnotation(annotationId: Long)
    suspend fun getSideMargin(pageId: Long): SideMarginConfig
    suspend fun saveSideMargin(config: SideMarginConfig)
    fun observeRecordings(documentId: Long): Flow<List<AudioRecording>>
    suspend fun saveRecording(recording: AudioRecording): Long
    suspend fun deleteRecording(recordingId: Long)
    suspend fun saveAudioAnchor(anchor: AudioAnchor): Long
    suspend fun getAudioAnchor(anchorId: Long): AudioAnchor?
    suspend fun getAnchorsForPage(pageId: Long): List<AudioAnchor>
}

interface AiRepository {
    suspend fun testConnection(): AppResult<String>
    suspend fun diagnoseConnection(overrideKey: String? = null): com.dryaqeen.app.core.ai.GeminiDiagnosticResult
    suspend fun discoverAvailableModels(overrideKey: String? = null): AppResult<Pair<com.dryaqeen.app.core.ai.GeminiApiVersion, List<com.dryaqeen.app.core.ai.DiscoveredModel>>>
    suspend fun runLearningPrompt(
        systemPrompt: String,
        userPrompt: String,
        imagePngBytes: ByteArray? = null,
    ): AppResult<String>
    suspend fun explainSelection(
        selectedText: String,
        imagePngBytes: ByteArray?,
        documentTitle: String,
        pageIndex: Int,
        pageId: Long?,
        subjectId: Long?,
    ): AppResult<AiExplanation>
    suspend fun generateClinicalMcqs(
        sourceText: String,
        subjectId: Long,
        documentId: Long?,
        documentTitle: String,
        count: Int,
    ): AppResult<List<McqQuestion>>
    suspend fun generateFlashcards(
        sourceText: String,
        subjectId: Long,
        topic: String,
        count: Int = 5,
    ): AppResult<List<com.dryaqeen.app.domain.model.Flashcard>>
    suspend fun summarizePdfText(
        documentTitle: String,
        fullExtractedText: String,
    ): AppResult<String>
    suspend fun generateMnemonic(
        topic: String,
        itemsText: String,
        language: String,
    ): AppResult<String>
    fun observeExplanations(): Flow<List<AiExplanation>>
    fun observeSummaries(subjectId: Long? = null): Flow<List<SummaryNote>>
    suspend fun saveSummary(summary: SummaryNote): Long
    suspend fun deleteSummary(summaryId: Long)
    fun observeMcqs(subjectId: Long? = null): Flow<List<McqQuestion>>
    suspend fun saveMcqs(questions: List<McqQuestion>)
    suspend fun deleteMcq(mcqId: Long)
}

interface FlashcardRepository {
    fun observeAllCards(): Flow<List<FlashcardWithSchedule>>
    fun observeDueCards(nowMs: Long = System.currentTimeMillis()): Flow<List<FlashcardWithSchedule>>
    fun observeDueCount(nowMs: Long = System.currentTimeMillis()): Flow<Int>
    suspend fun createCard(card: Flashcard): Long
    suspend fun deleteCard(cardId: Long)
    suspend fun reviewCard(cardId: Long, rating: ReviewRating, nowMs: Long = System.currentTimeMillis()): ReviewSchedule?
}

interface DictionaryRepository {
    fun observeEntries(query: String): Flow<List<DictionaryEntry>>
    suspend fun lookupTerm(term: String): DictionaryEntry
    suspend fun addOrUpdateEntry(entry: DictionaryEntry)
}
