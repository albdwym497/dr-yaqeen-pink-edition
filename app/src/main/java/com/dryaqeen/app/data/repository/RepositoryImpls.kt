package com.dryaqeen.app.data.repository

import android.net.Uri
import com.dryaqeen.app.core.ai.GeminiClient
import com.dryaqeen.app.core.common.AppDispatchers
import com.dryaqeen.app.core.common.AppResult
import com.dryaqeen.app.core.common.ErrorCode
import com.dryaqeen.app.core.common.FileStorageManager
import com.dryaqeen.app.core.database.AcademicYearEntity
import com.dryaqeen.app.core.database.AiDao
import com.dryaqeen.app.core.database.AiExplanationEntity
import com.dryaqeen.app.core.database.DictionaryDao
import com.dryaqeen.app.core.database.FlashcardDao
import com.dryaqeen.app.core.database.FolderEntity
import com.dryaqeen.app.core.database.LibraryDao
import com.dryaqeen.app.core.database.MedicalDiagramEntity
import com.dryaqeen.app.core.database.ReaderDao
import com.dryaqeen.app.core.database.RecentFileEntity
import com.dryaqeen.app.core.database.SubjectEntity
import com.dryaqeen.app.core.document.DocumentProcessor
import com.dryaqeen.app.core.security.SecureApiKeyStore
import com.dryaqeen.app.data.local.UserPreferencesDataStore
import com.dryaqeen.app.data.mapper.toDomain
import com.dryaqeen.app.data.mapper.toEntity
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
import com.dryaqeen.app.domain.model.FsrsEngine
import com.dryaqeen.app.domain.model.InkStrokeRecord
import com.dryaqeen.app.domain.model.McqQuestion
import com.dryaqeen.app.domain.model.MorphologyAnalyzer
import com.dryaqeen.app.domain.model.RecentFileEntry
import com.dryaqeen.app.domain.model.ReviewRating
import com.dryaqeen.app.domain.model.ReviewSchedule
import com.dryaqeen.app.domain.model.SearchResult
import com.dryaqeen.app.domain.model.SideMarginConfig
import com.dryaqeen.app.domain.model.Subject
import com.dryaqeen.app.domain.model.SummaryNote
import com.dryaqeen.app.domain.model.UserSettings
import com.dryaqeen.app.domain.repository.AiRepository
import com.dryaqeen.app.domain.repository.DictionaryRepository
import com.dryaqeen.app.domain.repository.FlashcardRepository
import com.dryaqeen.app.domain.repository.LibraryRepository
import com.dryaqeen.app.domain.repository.ReaderRepository
import com.dryaqeen.app.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
private data class BackupSnapshot(
    val exportedAt: Long,
    val subjectsCount: Int,
    val documentsCount: Int,
    val summariesCount: Int,
    val flashcardsCount: Int,
    val subjectNotesCount: Int = 0,
    val dailyTasksCount: Int = 0,
    val favoriteAdhkarCount: Int = 0,
    val note: String = "لا يتضمن النسخ الاحتياطي مفتاح Gemini API لحماية الأمان.",
    val summaries: List<BackupSummary>,
    val flashcards: List<BackupCard>,
    val subjectNotes: List<BackupNote> = emptyList(),
    val dailyTasks: List<BackupTask> = emptyList(),
    val favoriteAdhkar: List<BackupDhikr> = emptyList(),
)

@Serializable
private data class BackupSummary(val title: String, val excerpt: String, val explanation: String, val clinical: String, val source: String)

@Serializable
private data class BackupCard(val topic: String, val front: String, val back: String)

@Serializable
private data class BackupNote(val subjectId: Long, val title: String, val body: String, val pageNumber: Int?)

@Serializable
private data class BackupTask(val title: String, val dueEpochDay: Long, val isCompleted: Boolean)

@Serializable
private data class BackupDhikr(val category: String, val text: String, val source: String)

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    private val preferences: UserPreferencesDataStore,
    private val apiKeyStore: SecureApiKeyStore,
    private val libraryDao: LibraryDao,
    private val aiDao: AiDao,
    private val flashcardDao: FlashcardDao,
    private val assistantDao: com.dryaqeen.app.core.database.AssistantDao,
    private val storage: FileStorageManager,
    private val dispatchers: AppDispatchers,
) : SettingsRepository {

    override val userSettings: Flow<UserSettings> = preferences.settingsFlow

    override suspend fun updateSettings(settings: UserSettings) = withContext(dispatchers.io) {
        preferences.save(settings)
    }

    override suspend fun saveApiKey(apiKey: String): AppResult<Unit> = withContext(dispatchers.io) {
        apiKeyStore.saveKey(apiKey)
    }

    override suspend fun getApiKey(): String? = withContext(dispatchers.io) {
        apiKeyStore.getKey()
    }

    override suspend fun clearApiKey(): AppResult<Unit> = withContext(dispatchers.io) {
        apiKeyStore.clearKey()
    }

    override suspend fun hasApiKey(): Boolean = withContext(dispatchers.io) {
        apiKeyStore.hasKey()
    }

    override suspend fun exportBackupJson(): AppResult<String> = withContext(dispatchers.io) {
        runCatching {
            val subjects = libraryDao.getAllSubjectsOnce()
            val docs = libraryDao.getAllDocumentsOnce()
            val summaries = aiDao.getAllSummariesOnce()
            val cards = flashcardDao.getAllCardsOnce()
            val notes = assistantDao.getAllNotesOnce()
            val tasks = assistantDao.getAllTasksOnce()
            val favAdhkar = assistantDao.getFavoriteAdhkarOnce()
            val snapshot = BackupSnapshot(
                exportedAt = System.currentTimeMillis(),
                subjectsCount = subjects.size,
                documentsCount = docs.size,
                summariesCount = summaries.size,
                flashcardsCount = cards.size,
                subjectNotesCount = notes.size,
                dailyTasksCount = tasks.size,
                favoriteAdhkarCount = favAdhkar.size,
                summaries = summaries.map {
                    BackupSummary(it.title, it.selectedExcerpt, it.explanationBody, it.clinicalCorrelation, "${it.documentTitle} p.${it.pageNumber}")
                },
                flashcards = cards.map { BackupCard(it.topic, it.front, it.back) },
                subjectNotes = notes.map { BackupNote(it.subjectId, it.title, it.bodyText, it.pageNumber) },
                dailyTasks = tasks.map { BackupTask(it.title, it.dueEpochDay, it.isCompleted) },
                favoriteAdhkar = favAdhkar.map { BackupDhikr(it.category, it.arabicText, it.sourceCitation) },
            )
            val file = storage.newBackupFile()
            file.writeText(Json { prettyPrint = true }.encodeToString(snapshot), Charsets.UTF_8)
            file.absolutePath
        }.fold(
            onSuccess = { AppResult.Success(it) },
            onFailure = { AppResult.Error("تعذر تصدير النسخة الاحتياطية.", it, ErrorCode.IO) },
        )
    }
}

@Singleton
class LibraryRepositoryImpl @Inject constructor(
    private val dao: LibraryDao,
    private val aiDao: AiDao,
    private val docProcessor: DocumentProcessor,
    private val storage: FileStorageManager,
    private val dispatchers: AppDispatchers,
) : LibraryRepository {

    override fun observeYears(): Flow<List<AcademicYear>> =
        dao.observeYears().map { list -> list.map { it.toDomain() } }

    override fun observeSubjects(): Flow<List<Subject>> =
        dao.observeSubjects().map { list -> list.map { it.toDomain() } }

    override fun observeFolders(subjectId: Long): Flow<List<Folder>> =
        dao.observeFolders(subjectId).map { list -> list.map { it.toDomain() } }

    override fun observeDocuments(subjectId: Long?, folderId: Long?): Flow<List<DocumentItem>> = when {
        subjectId != null && folderId != null -> dao.observeDocumentsByFolder(subjectId, folderId)
        subjectId != null -> dao.observeDocumentsBySubject(subjectId)
        else -> dao.observeAllDocuments()
    }.map { list -> list.map { it.toDomain() } }

    override fun observeFavorites(): Flow<List<DocumentItem>> =
        dao.observeFavorites().map { list -> list.map { it.toDomain() } }

    override fun observeRecentFiles(limit: Int): Flow<List<RecentFileEntry>> = combine(
        dao.observeRecents(limit),
        dao.observeAllDocuments(),
        dao.observeSubjects(),
    ) { recents, docs, subjects ->
        val docMap = docs.associateBy { it.id }
        val subjMap = subjects.associateBy { it.id }
        recents.mapNotNull { r ->
            val doc = docMap[r.documentId] ?: return@mapNotNull null
            val subjName = subjMap[doc.subjectId]?.nameAr ?: ""
            RecentFileEntry(doc.toDomain(), subjName, r.openedAt)
        }
    }

    override suspend fun addAcademicYear(name: String, semester: String): Long = withContext(dispatchers.io) {
        dao.insertYear(AcademicYearEntity(name = name.trim(), semester = semester.trim()))
    }

    override suspend fun addSubject(yearId: Long, nameEn: String, nameAr: String, colorHex: Long): Long =
        withContext(dispatchers.io) {
            dao.insertSubject(SubjectEntity(yearId = yearId, nameEn = nameEn.trim(), nameAr = nameAr.trim(), colorHex = colorHex))
        }

    override suspend fun renameSubject(subjectId: Long, nameEn: String, nameAr: String) = withContext(dispatchers.io) {
        dao.renameSubject(subjectId, nameEn.trim(), nameAr.trim())
    }

    override suspend fun deleteSubject(subjectId: Long) = withContext(dispatchers.io) {
        dao.deleteSubject(subjectId)
    }

    override suspend fun addFolder(subjectId: Long, name: String, category: String, parentId: Long?): Long =
        withContext(dispatchers.io) {
            dao.insertFolder(FolderEntity(subjectId = subjectId, parentId = parentId, name = name.trim(), category = category))
        }

    override suspend fun renameFolder(folderId: Long, newName: String) = withContext(dispatchers.io) {
        dao.renameFolder(folderId, newName.trim())
    }

    override suspend fun deleteFolder(folderId: Long) = withContext(dispatchers.io) {
        dao.deleteFolder(folderId)
    }

    override suspend fun moveDocument(documentId: Long, targetSubjectId: Long, targetFolderId: Long?) =
        withContext(dispatchers.io) {
            dao.moveDocument(documentId, targetSubjectId, targetFolderId)
        }

    override suspend fun toggleFavorite(documentId: Long) = withContext(dispatchers.io) {
        dao.toggleFavorite(documentId)
    }

    override suspend fun renameDocument(documentId: Long, newTitle: String) = withContext(dispatchers.io) {
        dao.renameDocument(documentId, newTitle.trim())
    }

    override suspend fun deleteDocument(documentId: Long) = withContext(dispatchers.io) {
        val doc = dao.getDocumentById(documentId)
        val pages = dao.getPagesOnce(documentId)
        dao.deleteDocument(documentId)
        storage.deleteSafely(doc?.originalPath)
        pages.forEach { storage.deleteSafely(it.cachedImagePath) }
    }

    override suspend fun importDocumentFromUri(
        uriString: String,
        subjectId: Long,
        folderId: Long?,
    ): AppResult<DocumentItem> = withContext(dispatchers.io) {
        when (val result = docProcessor.importFromUri(Uri.parse(uriString), subjectId, folderId)) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                val bundle = result.value
                val docId = dao.insertDocument(bundle.document.toEntity())
                dao.insertPages(bundle.pages.map { it.toEntity(docId) })
                dao.upsertRecent(RecentFileEntity(documentId = docId, openedAt = System.currentTimeMillis()))
                AppResult.Success(bundle.document.copy(id = docId))
            }
        }
    }

    override suspend fun recordRecentOpen(documentId: Long) = withContext(dispatchers.io) {
        dao.upsertRecent(RecentFileEntity(documentId = documentId, openedAt = System.currentTimeMillis()))
    }

    override suspend fun searchOffline(query: String): List<SearchResult> = withContext(dispatchers.io) {
        val q = query.trim()
        if (q.length < 2) return@withContext emptyList()

        val pageHits = dao.searchPages(q).map { row ->
            val idx = row.extractedText.indexOf(q, ignoreCase = true).coerceAtLeast(0)
            val start = (idx - 45).coerceAtLeast(0)
            val end = (idx + q.length + 75).coerceAtMost(row.extractedText.length)
            val snippet = if (row.extractedText.isNotEmpty()) {
                row.extractedText.substring(start, end).replace('\n', ' ').trim()
            } else {
                row.documentTitle
            }
            SearchResult(
                documentId = row.documentId,
                documentTitle = row.documentTitle,
                pageId = row.pageId,
                pageIndex = row.pageIndex,
                snippet = snippet,
                charOffset = idx,
                source = "document_page",
            )
        }

        val summaryHits = aiDao.searchSummaries(q).map { s ->
            SearchResult(
                documentId = 0,
                documentTitle = s.title,
                pageId = 0,
                pageIndex = (s.pageNumber - 1).coerceAtLeast(0),
                snippet = s.explanationBody.take(120),
                charOffset = 0,
                source = "summary_note",
            )
        }

        pageHits + summaryHits
    }
}

@Singleton
class ReaderRepositoryImpl @Inject constructor(
    private val libraryDao: LibraryDao,
    private val readerDao: ReaderDao,
    private val storage: FileStorageManager,
    private val dispatchers: AppDispatchers,
) : ReaderRepository {

    override suspend fun getDocument(documentId: Long): DocumentItem? = withContext(dispatchers.io) {
        libraryDao.getDocumentById(documentId)?.toDomain()
    }

    override fun observePages(documentId: Long): Flow<List<DocumentPage>> =
        libraryDao.observePages(documentId).map { list -> list.map { it.toDomain() } }

    override suspend fun getPages(documentId: Long): List<DocumentPage> = withContext(dispatchers.io) {
        libraryDao.getPagesOnce(documentId).map { it.toDomain() }
    }

    override suspend fun updateLastReadPage(documentId: Long, pageIndex: Int) = withContext(dispatchers.io) {
        libraryDao.updateLastReadPage(documentId, pageIndex)
    }

    override suspend fun getStrokesForPage(pageId: Long): List<InkStrokeRecord> = withContext(dispatchers.io) {
        readerDao.getStrokesForPage(pageId).map { it.toDomain() }
    }

    override suspend fun replaceStrokesForPage(pageId: Long, isSideMargin: Boolean, strokes: List<InkStrokeRecord>) =
        withContext(dispatchers.io) {
            readerDao.replaceStrokesForPage(pageId, isSideMargin, strokes.map { it.toEntity() })
        }

    override suspend fun getAnnotationsForPage(pageId: Long): List<AnnotationItem> = withContext(dispatchers.io) {
        readerDao.getAnnotationsForPage(pageId).map { it.toDomain() }
    }

    override suspend fun saveAnnotation(annotation: AnnotationItem): Long = withContext(dispatchers.io) {
        readerDao.insertAnnotation(annotation.toEntity())
    }

    override suspend fun updateAnnotation(annotation: AnnotationItem) = withContext(dispatchers.io) {
        readerDao.updateAnnotation(annotation.toEntity())
    }

    override suspend fun deleteAnnotation(annotationId: Long) = withContext(dispatchers.io) {
        readerDao.deleteAnnotation(annotationId)
    }

    override suspend fun getSideMargin(pageId: Long): SideMarginConfig = withContext(dispatchers.io) {
        readerDao.getSideMargin(pageId)?.toDomain() ?: SideMarginConfig(pageId = pageId)
    }

    override suspend fun saveSideMargin(config: SideMarginConfig) = withContext(dispatchers.io) {
        readerDao.upsertSideMargin(config.toEntity())
    }

    override fun observeRecordings(documentId: Long): Flow<List<AudioRecording>> =
        readerDao.observeRecordings(documentId).map { list -> list.map { it.toDomain() } }

    override suspend fun saveRecording(recording: AudioRecording): Long = withContext(dispatchers.io) {
        readerDao.insertRecording(recording.toEntity())
    }

    override suspend fun deleteRecording(recordingId: Long) = withContext(dispatchers.io) {
        val existing = readerDao.getRecordingById(recordingId)
        readerDao.deleteRecording(recordingId)
        storage.deleteSafely(existing?.filePath)
    }

    override suspend fun saveAudioAnchor(anchor: AudioAnchor): Long = withContext(dispatchers.io) {
        readerDao.insertAudioAnchor(anchor.toEntity())
    }

    override suspend fun getAudioAnchor(anchorId: Long): AudioAnchor? = withContext(dispatchers.io) {
        readerDao.getAudioAnchor(anchorId)?.toDomain()
    }

    override suspend fun getAnchorsForPage(pageId: Long): List<AudioAnchor> = withContext(dispatchers.io) {
        readerDao.getAnchorsForPage(pageId).map { it.toDomain() }
    }
}

@Singleton
class AiRepositoryImpl @Inject constructor(
    @dagger.hilt.android.qualifiers.ApplicationContext private val context: android.content.Context,
    private val geminiClient: GeminiClient,
    private val apiKeyStore: SecureApiKeyStore,
    private val preferences: UserPreferencesDataStore,
    private val aiDao: AiDao,
    private val dispatchers: AppDispatchers,
) : AiRepository {
    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }

    private fun resolveProvider(settings: UserSettings): com.dryaqeen.app.core.ai.AIProvider =
        geminiClient

    override suspend fun testConnection(): AppResult<String> = withContext(dispatchers.io) {
        val diag = diagnoseConnection(null)
        if (diag.isSuccess) {
            AppResult.Success("متصل وموثق بـ ${diag.modelUsed} عبر Gemini Developer API ${diag.apiVersionUsed} (${diag.latencyMs} ms)")
        } else {
            AppResult.Error(diag.errorDetailAr ?: diag.status.labelAr, code = ErrorCode.NETWORK_UNAVAILABLE)
        }
    }

    override suspend fun diagnoseConnection(overrideKey: String?): com.dryaqeen.app.core.ai.GeminiDiagnosticResult =
        withContext(dispatchers.io) {
            val settings = preferences.settingsFlow.first()
            val provider = resolveProvider(settings)
            val key = overrideKey?.takeIf { it.isNotBlank() } ?: apiKeyStore.getKey()
            val result = provider.diagnoseConnection(key, settings, autoDiscoverOn404 = true)
            // Persist ONLY verified models / fallback / discovered live models — NEVER wipe API key!
            if (result.isSuccess || result.discoveredModels.isNotEmpty() || !result.resolvedPrimaryModel.isNullOrBlank()) {
                val updatedModelsJson = if (result.discoveredModels.isNotEmpty()) {
                    json.encodeToString(result.discoveredModels)
                } else {
                    settings.discoveredModelsJson
                }
                val newPrimary = when {
                    result.isSuccess && result.modelUsed.isNotBlank() ->
                        com.dryaqeen.app.core.ai.GeminiConfig.migratePrimaryModel(result.modelUsed)
                    !result.resolvedPrimaryModel.isNullOrBlank() ->
                        com.dryaqeen.app.core.ai.GeminiConfig.migratePrimaryModel(result.resolvedPrimaryModel)
                    else -> settings.aiModel
                }
                val newFallback = result.resolvedFallbackModel
                    ?.takeIf { it.isNotBlank() }
                    ?.let { com.dryaqeen.app.core.ai.GeminiConfig.migrateFallbackModel(it) }
                    ?: settings.aiFallbackModel
                preferences.save(
                    settings.copy(
                        aiModel = newPrimary,
                        aiFallbackModel = newFallback,
                        aiApiVersion = com.dryaqeen.app.core.ai.GeminiConfig.API_VERSION,
                        aiProviderType = "GEMINI_DEVELOPER_API",
                        discoveredModelsJson = updatedModelsJson,
                        // Never show CONNECTED unless a real reply succeeded!
                        lastVerifiedModelAt = if (result.isSuccess) System.currentTimeMillis() else 0L,
                    ),
                )
            }
            result
        }

    override suspend fun discoverAvailableModels(
        overrideKey: String?,
    ): AppResult<Pair<com.dryaqeen.app.core.ai.GeminiApiVersion, List<com.dryaqeen.app.core.ai.DiscoveredModel>>> =
        withContext(dispatchers.io) {
            val settings = preferences.settingsFlow.first()
            val provider = resolveProvider(settings)
            val key = overrideKey?.takeIf { it.isNotBlank() } ?: apiKeyStore.getKey()
            val res = provider.discoverModels(key, settings, tryFallbackVersion = false)
            if (res is AppResult.Success) {
                val (ver, models) = res.value
                val (primary, fallback) = com.dryaqeen.app.core.ai.SmartModelSelector.resolvePrimaryAndFallback(
                    liveModels = models,
                    preferredPrimary = com.dryaqeen.app.core.ai.GeminiConfig.DEFAULT_PRIMARY_MODEL,
                    preferredFallback = com.dryaqeen.app.core.ai.GeminiConfig.DEFAULT_FALLBACK_MODEL,
                )
                val keepCurrent = models.any { it.id.equals(settings.aiModel, ignoreCase = true) }
                val resolvedPrimary = if (keepCurrent) settings.aiModel else (primary?.id ?: com.dryaqeen.app.core.ai.GeminiConfig.DEFAULT_PRIMARY_MODEL)
                val resolvedFallback = fallback?.id ?: com.dryaqeen.app.core.ai.GeminiConfig.DEFAULT_FALLBACK_MODEL
                preferences.save(
                    settings.copy(
                        aiApiVersion = ver.pathSegment,
                        aiProviderType = "GEMINI_DEVELOPER_API",
                        aiModel = resolvedPrimary,
                        aiFallbackModel = resolvedFallback,
                        discoveredModelsJson = json.encodeToString(models),
                    ),
                )
            }
            res
        }

    override suspend fun runLearningPrompt(
        systemPrompt: String,
        userPrompt: String,
        imagePngBytes: ByteArray?,
    ): AppResult<String> = withContext(dispatchers.io) {
        val settings = preferences.settingsFlow.first()
        val provider = resolveProvider(settings)
        val key = apiKeyStore.getKey()
        val kind = if (imagePngBytes != null) {
            com.dryaqeen.app.core.ai.AiTaskKind.VISION_IMAGE
        } else {
            com.dryaqeen.app.core.ai.AiTaskKind.CHAT_EXPLAIN
        }
        provider.generateText(key, settings, systemPrompt, userPrompt, kind, imagePngBytes)
    }

    override suspend fun explainSelection(
        selectedText: String,
        imagePngBytes: ByteArray?,
        documentTitle: String,
        pageIndex: Int,
        pageId: Long?,
        subjectId: Long?,
    ): AppResult<AiExplanation> = withContext(dispatchers.io) {
        val settings = preferences.settingsFlow.first()
        val key = apiKeyStore.getKey()
        val result = geminiClient.explainSelection(
            apiKey = key,
            settings = settings,
            selectedText = selectedText,
            imagePngBytes = imagePngBytes,
            documentTitle = documentTitle,
            pageIndex = pageIndex,
            pageId = pageId,
            subjectId = subjectId,
        )
        if (result is AppResult.Success) {
            val exp = result.value
            val expId = aiDao.insertExplanation(
                AiExplanationEntity(
                    pageId = exp.pageId,
                    subjectId = exp.subjectId,
                    documentTitle = exp.documentTitle,
                    pageNumber = exp.pageNumber,
                    selectedText = exp.selectedText,
                    medicalExplanationAr = exp.medicalExplanationAr,
                    clinicalCorrelationAr = exp.clinicalCorrelationAr,
                    certaintyNoteAr = exp.certaintyNoteAr,
                    referencesJson = json.encodeToString(exp.references),
                ),
            )
            val savedDiagram = exp.diagram?.let { diag ->
                val diagId = aiDao.insertDiagram(
                    MedicalDiagramEntity(
                        explanationId = expId,
                        diagramType = diag.diagramType,
                        title = diag.title,
                        svgContent = diag.svgContent,
                        localImagePath = diag.localImagePath,
                        disclaimer = diag.disclaimer,
                    ),
                )
                diag.copy(id = diagId, explanationId = expId)
            }
            AppResult.Success(exp.copy(id = expId, diagram = savedDiagram))
        } else {
            result
        }
    }

    override suspend fun generateClinicalMcqs(
        sourceText: String,
        subjectId: Long,
        documentId: Long?,
        documentTitle: String,
        count: Int,
    ): AppResult<List<McqQuestion>> = withContext(dispatchers.io) {
        val settings = preferences.settingsFlow.first()
        val key = apiKeyStore.getKey()
        val res = geminiClient.generateClinicalMcqs(key, settings, sourceText, subjectId, documentId, documentTitle, count)
        if (res is AppResult.Success) {
            aiDao.insertMcqs(res.value.map { it.toEntity() })
        }
        res
    }

    override suspend fun generateFlashcards(
        sourceText: String,
        subjectId: Long,
        topic: String,
        count: Int,
    ): AppResult<List<Flashcard>> = withContext(dispatchers.io) {
        val settings = preferences.settingsFlow.first()
        val key = apiKeyStore.getKey()
        geminiClient.generateFlashcards(key, settings, sourceText, subjectId, topic, count)
    }

    override suspend fun summarizePdfText(
        documentTitle: String,
        fullExtractedText: String,
    ): AppResult<String> = withContext(dispatchers.io) {
        val settings = preferences.settingsFlow.first()
        val key = apiKeyStore.getKey()
        geminiClient.summarizePdfText(key, settings, documentTitle, fullExtractedText)
    }

    override suspend fun generateMnemonic(
        topic: String,
        itemsText: String,
        language: String,
    ): AppResult<String> = withContext(dispatchers.io) {
        val settings = preferences.settingsFlow.first()
        val key = apiKeyStore.getKey()
        geminiClient.generateMnemonic(key, settings, topic, itemsText, language)
    }

    override fun observeExplanations(): Flow<List<AiExplanation>> =
        aiDao.observeExplanations().map { list ->
            list.map { e ->
                val diag = aiDao.getDiagramForExplanation(e.id)?.toDomain()
                e.toDomain(diag)
            }
        }

    override fun observeSummaries(subjectId: Long?): Flow<List<SummaryNote>> =
        (if (subjectId != null) aiDao.observeSummariesBySubject(subjectId) else aiDao.observeAllSummaries())
            .map { list -> list.map { it.toDomain() } }

    override suspend fun saveSummary(summary: SummaryNote): Long = withContext(dispatchers.io) {
        aiDao.insertSummary(summary.toEntity())
    }

    override suspend fun deleteSummary(summaryId: Long) = withContext(dispatchers.io) {
        aiDao.deleteSummary(summaryId)
    }

    override fun observeMcqs(subjectId: Long?): Flow<List<McqQuestion>> =
        (if (subjectId != null) aiDao.observeMcqsBySubject(subjectId) else aiDao.observeAllMcqs())
            .map { list -> list.map { it.toDomain() } }

    override suspend fun saveMcqs(questions: List<McqQuestion>) = withContext(dispatchers.io) {
        aiDao.insertMcqs(questions.map { it.toEntity() })
    }

    override suspend fun deleteMcq(mcqId: Long) = withContext(dispatchers.io) {
        aiDao.deleteMcq(mcqId)
    }
}

@Singleton
class FlashcardRepositoryImpl @Inject constructor(
    private val dao: FlashcardDao,
    private val dispatchers: AppDispatchers,
) : FlashcardRepository {

    override fun observeAllCards(): Flow<List<FlashcardWithSchedule>> = combine(
        dao.observeAllCards(),
        dao.observeAllSchedules(),
    ) { cards, schedules ->
        val map = schedules.associateBy { it.cardId }
        cards.map { c ->
            val sch = map[c.id]?.toDomain() ?: FsrsEngine.initialSchedule(c.id)
            FlashcardWithSchedule(c.toDomain(), sch)
        }
    }

    override fun observeDueCards(nowMs: Long): Flow<List<FlashcardWithSchedule>> =
        observeAllCards().map { list -> list.filter { it.schedule.dueAt <= nowMs } }

    override fun observeDueCount(nowMs: Long): Flow<Int> =
        dao.observeDueCount(nowMs)

    override suspend fun createCard(card: Flashcard): Long = withContext(dispatchers.io) {
        val cardId = dao.insertCard(card.toEntity())
        val initSchedule = FsrsEngine.initialSchedule(cardId)
        dao.upsertSchedule(initSchedule.toEntity())
        cardId
    }

    override suspend fun deleteCard(cardId: Long) = withContext(dispatchers.io) {
        dao.deleteCard(cardId)
    }

    override suspend fun reviewCard(
        cardId: Long,
        rating: ReviewRating,
        nowMs: Long,
    ): ReviewSchedule? = withContext(dispatchers.io) {
        val current = dao.getSchedule(cardId)?.toDomain() ?: FsrsEngine.initialSchedule(cardId, nowMs)
        val updated = FsrsEngine.review(current, rating, nowMs)
        dao.upsertSchedule(updated.toEntity())
        updated
    }
}

@Singleton
class DictionaryRepositoryImpl @Inject constructor(
    private val dao: DictionaryDao,
    private val dispatchers: AppDispatchers,
) : DictionaryRepository {

    override fun observeEntries(query: String): Flow<List<DictionaryEntry>> =
        dao.observeEntries(query.trim()).map { list -> list.map { it.toDomain() } }

    override suspend fun lookupTerm(term: String): DictionaryEntry = withContext(dispatchers.io) {
        val key = term.trim().lowercase().replace(Regex("[^a-z\\-\\s]"), "")
        val verified = dao.findByKey(key)?.toDomain()
        if (verified != null) return@withContext verified

        val (parts, confidence) = MorphologyAnalyzer.analyzeHeuristic(key)
        DictionaryEntry(
            termKey = key.ifBlank { term },
            displayTerm = term.trim(),
            translationAr = "غير مسجل بعد في القاموس المحلي",
            pronunciation = "",
            definitionAr = "يمكنك إضافة هذا المصطلح وتعريفه إلى القاموس المحلي أو استخدام المساعد الذكي Point to Explain.",
            parts = parts,
            similarTerms = emptyList(),
            confidence = confidence,
            category = "Custom / Unindexed",
        )
    }

    override suspend fun addOrUpdateEntry(entry: DictionaryEntry) = withContext(dispatchers.io) {
        dao.upsert(entry.toEntity())
    }
}
