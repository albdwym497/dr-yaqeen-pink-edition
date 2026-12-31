package com.dryaqeen.app.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SettingsDao {
    @Query("SELECT * FROM user_settings WHERE id = 1")
    fun observeSettings(): Flow<UserSettingsEntity?>

    @Query("SELECT * FROM user_settings WHERE id = 1")
    suspend fun getSettings(): UserSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: UserSettingsEntity)

    @Query("UPDATE user_settings SET aiModel = :modelId WHERE id = 1")
    suspend fun updateAiModel(modelId: String)
}

@Dao
interface LibraryDao {
    @Query("SELECT * FROM academic_years ORDER BY sortOrder ASC, id ASC")
    fun observeYears(): Flow<List<AcademicYearEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertYear(year: AcademicYearEntity): Long

    @Query("SELECT COUNT(*) FROM academic_years")
    suspend fun countYears(): Int

    @Query("SELECT * FROM subjects ORDER BY isDefault DESC, id ASC")
    fun observeSubjects(): Flow<List<SubjectEntity>>

    @Query("SELECT * FROM subjects WHERE id = :id")
    suspend fun getSubjectById(id: Long): SubjectEntity?

    @Query("SELECT * FROM subjects ORDER BY isDefault DESC, id ASC")
    suspend fun getAllSubjectsOnce(): List<SubjectEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubject(subject: SubjectEntity): Long

    @Query("UPDATE subjects SET nameEn = :nameEn, nameAr = :nameAr WHERE id = :id")
    suspend fun renameSubject(id: Long, nameEn: String, nameAr: String)

    @Query("DELETE FROM subjects WHERE id = :id")
    suspend fun deleteSubject(id: Long)

    @Query("SELECT * FROM folders WHERE subject_id = :subjectId ORDER BY category ASC, name ASC")
    fun observeFolders(subjectId: Long): Flow<List<FolderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFolder(folder: FolderEntity): Long

    @Query("UPDATE folders SET name = :newName WHERE id = :id")
    suspend fun renameFolder(id: Long, newName: String)

    @Query("DELETE FROM folders WHERE id = :id")
    suspend fun deleteFolder(id: Long)

    @Query("SELECT * FROM documents ORDER BY updatedAt DESC")
    fun observeAllDocuments(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE subject_id = :subjectId ORDER BY updatedAt DESC")
    fun observeDocumentsBySubject(subjectId: Long): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE subject_id = :subjectId AND folder_id = :folderId ORDER BY updatedAt DESC")
    fun observeDocumentsByFolder(subjectId: Long, folderId: Long): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE isFavorite = 1 ORDER BY updatedAt DESC")
    fun observeFavorites(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE id = :id")
    suspend fun getDocumentById(id: Long): DocumentEntity?

    @Query("SELECT * FROM documents ORDER BY updatedAt DESC")
    suspend fun getAllDocumentsOnce(): List<DocumentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDocument(doc: DocumentEntity): Long

    @Update
    suspend fun updateDocument(doc: DocumentEntity)

    @Query("UPDATE documents SET subject_id = :subjectId, folder_id = :folderId, updatedAt = :now WHERE id = :docId")
    suspend fun moveDocument(docId: Long, subjectId: Long, folderId: Long?, now: Long = System.currentTimeMillis())

    @Query("UPDATE documents SET isFavorite = NOT isFavorite, updatedAt = :now WHERE id = :docId")
    suspend fun toggleFavorite(docId: Long, now: Long = System.currentTimeMillis())

    @Query("UPDATE documents SET title = :title, updatedAt = :now WHERE id = :docId")
    suspend fun renameDocument(docId: Long, title: String, now: Long = System.currentTimeMillis())

    @Query("UPDATE documents SET lastReadPage = :pageIndex, updatedAt = :now WHERE id = :docId")
    suspend fun updateLastReadPage(docId: Long, pageIndex: Int, now: Long = System.currentTimeMillis())

    @Query("DELETE FROM documents WHERE id = :docId")
    suspend fun deleteDocument(docId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPages(pages: List<DocumentPageEntity>)

    @Query("SELECT * FROM document_pages WHERE document_id = :documentId ORDER BY page_index ASC")
    fun observePages(documentId: Long): Flow<List<DocumentPageEntity>>

    @Query("SELECT * FROM document_pages WHERE document_id = :documentId ORDER BY page_index ASC")
    suspend fun getPagesOnce(documentId: Long): List<DocumentPageEntity>

    @Query(
        """
        SELECT p.id AS pageId, p.document_id AS documentId, d.title AS documentTitle,
               p.page_index AS pageIndex, p.extractedText AS extractedText
        FROM document_pages p
        INNER JOIN documents d ON d.id = p.document_id
        WHERE p.extractedText LIKE '%' || :query || '%'
           OR d.title LIKE '%' || :query || '%'
        LIMIT 80
        """,
    )
    suspend fun searchPages(query: String): List<PageSearchRow>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecent(recent: RecentFileEntity)

    @Query("SELECT * FROM recent_files ORDER BY opened_at DESC LIMIT :limit")
    fun observeRecents(limit: Int): Flow<List<RecentFileEntity>>
}

data class PageSearchRow(
    val pageId: Long,
    val documentId: Long,
    val documentTitle: String,
    val pageIndex: Int,
    val extractedText: String,
)

@Dao
interface ReaderDao {
    @Query("SELECT * FROM ink_strokes WHERE page_id = :pageId ORDER BY createdAt ASC, id ASC")
    suspend fun getStrokesForPage(pageId: Long): List<InkStrokeEntity>

    @Query("DELETE FROM ink_strokes WHERE page_id = :pageId AND is_side_margin = :isSideMargin")
    suspend fun deleteStrokesForPageLayer(pageId: Long, isSideMargin: Boolean)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStrokes(strokes: List<InkStrokeEntity>)

    @Transaction
    suspend fun replaceStrokesForPage(pageId: Long, isSideMargin: Boolean, strokes: List<InkStrokeEntity>) {
        deleteStrokesForPageLayer(pageId, isSideMargin)
        if (strokes.isNotEmpty()) {
            insertStrokes(strokes)
        }
    }

    @Query("SELECT * FROM annotations WHERE page_id = :pageId ORDER BY createdAt ASC")
    suspend fun getAnnotationsForPage(pageId: Long): List<AnnotationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAnnotation(annotation: AnnotationEntity): Long

    @Update
    suspend fun updateAnnotation(annotation: AnnotationEntity)

    @Query("DELETE FROM annotations WHERE id = :id")
    suspend fun deleteAnnotation(id: Long)

    @Query("SELECT * FROM side_margins WHERE page_id = :pageId")
    suspend fun getSideMargin(pageId: Long): SideMarginEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSideMargin(margin: SideMarginEntity)

    @Query("SELECT * FROM audio_recordings WHERE document_id = :documentId ORDER BY createdAt DESC")
    fun observeRecordings(documentId: Long): Flow<List<AudioRecordingEntity>>

    @Query("SELECT * FROM audio_recordings WHERE id = :id")
    suspend fun getRecordingById(id: Long): AudioRecordingEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecording(recording: AudioRecordingEntity): Long

    @Query("DELETE FROM audio_recordings WHERE id = :id")
    suspend fun deleteRecording(id: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAudioAnchor(anchor: AudioAnchorEntity): Long

    @Query("SELECT * FROM audio_anchors WHERE id = :id")
    suspend fun getAudioAnchor(id: Long): AudioAnchorEntity?

    @Query("SELECT * FROM audio_anchors WHERE page_id = :pageId ORDER BY offsetMs ASC")
    suspend fun getAnchorsForPage(pageId: Long): List<AudioAnchorEntity>
}

@Dao
interface AiDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExplanation(entity: AiExplanationEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDiagram(entity: MedicalDiagramEntity): Long

    @Query("SELECT * FROM ai_explanations ORDER BY createdAt DESC")
    fun observeExplanations(): Flow<List<AiExplanationEntity>>

    @Query("SELECT * FROM medical_diagrams WHERE explanation_id = :explanationId LIMIT 1")
    suspend fun getDiagramForExplanation(explanationId: Long): MedicalDiagramEntity?

    @Query("SELECT * FROM summaries ORDER BY createdAt DESC")
    fun observeAllSummaries(): Flow<List<SummaryEntity>>

    @Query("SELECT * FROM summaries WHERE subject_id = :subjectId ORDER BY createdAt DESC")
    fun observeSummariesBySubject(subjectId: Long): Flow<List<SummaryEntity>>

    @Query("SELECT * FROM summaries WHERE title LIKE '%' || :query || '%' OR explanationBody LIKE '%' || :query || '%' OR selectedExcerpt LIKE '%' || :query || '%' LIMIT 50")
    suspend fun searchSummaries(query: String): List<SummaryEntity>

    @Query("SELECT * FROM summaries ORDER BY createdAt DESC")
    suspend fun getAllSummariesOnce(): List<SummaryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSummary(summary: SummaryEntity): Long

    @Query("DELETE FROM summaries WHERE id = :id")
    suspend fun deleteSummary(id: Long)

    @Query("SELECT * FROM mcq_questions ORDER BY createdAt DESC")
    fun observeAllMcqs(): Flow<List<McqQuestionEntity>>

    @Query("SELECT * FROM mcq_questions WHERE subject_id = :subjectId ORDER BY createdAt DESC")
    fun observeMcqsBySubject(subjectId: Long): Flow<List<McqQuestionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMcqs(questions: List<McqQuestionEntity>)

    @Query("DELETE FROM mcq_questions WHERE id = :id")
    suspend fun deleteMcq(id: Long)
}

@Dao
interface FlashcardDao {
    @Query("SELECT * FROM flashcards ORDER BY createdAt DESC")
    fun observeAllCards(): Flow<List<FlashcardEntity>>

    @Query("SELECT * FROM flashcards ORDER BY createdAt DESC")
    suspend fun getAllCardsOnce(): List<FlashcardEntity>

    @Query("SELECT * FROM review_schedules")
    fun observeAllSchedules(): Flow<List<ReviewScheduleEntity>>

    @Query("SELECT COUNT(*) FROM review_schedules WHERE due_at <= :nowMs")
    fun observeDueCount(nowMs: Long): Flow<Int>

    @Query("SELECT * FROM review_schedules WHERE card_id = :cardId")
    suspend fun getSchedule(cardId: Long): ReviewScheduleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCard(card: FlashcardEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSchedule(schedule: ReviewScheduleEntity)

    @Query("DELETE FROM flashcards WHERE id = :cardId")
    suspend fun deleteCard(cardId: Long)
}

@Dao
interface DictionaryDao {
    @Query(
        """
        SELECT * FROM medical_dictionary
        WHERE :query = ''
           OR display_term LIKE '%' || :query || '%'
           OR translationAr LIKE '%' || :query || '%'
           OR definitionAr LIKE '%' || :query || '%'
        ORDER BY display_term ASC
        """,
    )
    fun observeEntries(query: String): Flow<List<MedicalDictionaryEntity>>

    @Query("SELECT * FROM medical_dictionary WHERE term_key = :termKey LIMIT 1")
    suspend fun findByKey(termKey: String): MedicalDictionaryEntity?

    @Query("SELECT COUNT(*) FROM medical_dictionary")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entries: List<MedicalDictionaryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: MedicalDictionaryEntity)
}
