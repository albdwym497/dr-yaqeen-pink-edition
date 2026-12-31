package com.dryaqeen.app.presentation.reader

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Matrix as AndroidMatrix
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntSize
import androidx.ink.brush.Brush
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import androidx.ink.strokes.MutableStrokeInputBatch
import androidx.ink.strokes.Stroke
import androidx.ink.strokes.StrokeInput
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dryaqeen.app.core.ai.OcrEngine
import com.dryaqeen.app.core.audio.LectureAudioPlayer
import com.dryaqeen.app.core.audio.LectureAudioRecorder
import com.dryaqeen.app.core.audio.PlaybackState
import com.dryaqeen.app.core.audio.RecordingState
import com.dryaqeen.app.core.common.AppResult
import com.dryaqeen.app.core.common.FileStorageManager
import com.dryaqeen.app.core.document.PdfEngine
import com.dryaqeen.app.core.document.SmartDarkFilter
import com.dryaqeen.app.core.ink.AppTextureBitmapStore
import com.dryaqeen.app.core.ink.BrushFactory
import com.dryaqeen.app.core.ink.InkSerializer
import com.dryaqeen.app.core.ink.PartialStrokeEraser
import com.dryaqeen.app.core.ink.Point2D
import com.dryaqeen.app.core.ink.RecognizedShape
import com.dryaqeen.app.core.ink.ShapeRecognizer
import com.dryaqeen.app.domain.model.AiExplanation
import com.dryaqeen.app.domain.model.AnnotationItem
import com.dryaqeen.app.domain.model.AudioAnchor
import com.dryaqeen.app.domain.model.AudioRecording
import com.dryaqeen.app.domain.model.DocumentItem
import com.dryaqeen.app.domain.model.DocumentPage
import com.dryaqeen.app.domain.model.DocumentType
import com.dryaqeen.app.domain.model.EraserMode
import com.dryaqeen.app.domain.model.InkStrokeRecord
import com.dryaqeen.app.domain.model.InputPolicy
import com.dryaqeen.app.domain.model.LectureStatus
import com.dryaqeen.app.domain.model.MessageSlot
import com.dryaqeen.app.domain.model.NightModePreset
import com.dryaqeen.app.domain.model.ReadingViewMode
import com.dryaqeen.app.domain.model.SideMarginConfig
import com.dryaqeen.app.domain.model.SideMarginStyle
import com.dryaqeen.app.domain.model.StylusTool
import com.dryaqeen.app.domain.model.SummaryNote
import com.dryaqeen.app.domain.repository.AiRepository
import com.dryaqeen.app.domain.repository.AssistantRepository
import com.dryaqeen.app.domain.repository.LibraryRepository
import com.dryaqeen.app.domain.repository.ReaderRepository
import com.dryaqeen.app.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import javax.inject.Inject

data class StrokeWithAnchor(
    val stroke: Stroke,
    val toolType: String,
    val audioAnchorId: Long? = null,
    val groupId: String = "",
)

data class PendingAiRequest(
    val selectedText: String,
    val imageBytes: ByteArray?,
    val ocrNoteAr: String?,
    val modelName: String,
)

data class PendingShapeSnap(
    val recognized: RecognizedShape,
    val originalStroke: Stroke,
    val snappedStroke: Stroke,
)

enum class ReaderStudyMode(val labelAr: String) {
    READING("قراءة"),
    ANNOTATION("تدوين"),
    FOCUS("تركيز"),
    AI_LEARNING("تعلّم ذكي"),
    REVISION("مراجعة"),
    PRESENTATION("عرض"),
}

data class ReaderUiState(
    val isLoading: Boolean = true,
    val document: DocumentItem? = null,
    val pages: List<DocumentPage> = emptyList(),
    val allDocuments: List<DocumentItem> = emptyList(),
    val splitSecondDocument: DocumentItem? = null,
    val splitSecondBitmap: Bitmap? = null,
    val currentPageIndex: Int = 0,
    val currentPageBitmap: Bitmap? = null,
    val secondSideBySideBitmap: Bitmap? = null,
    val viewMode: ReadingViewMode = ReadingViewMode.SINGLE_PAGE,
    val studyMode: ReaderStudyMode = ReaderStudyMode.ANNOTATION,
    val nightModePreset: NightModePreset = NightModePreset.ORIGINAL,
    val nightIntensity: Float = 0.85f,
    val preserveMedicalImages: Boolean = true,
    val activeTool: StylusTool = StylusTool.PEN,
    val eraserMode: EraserMode = EraserMode.STROKE,
    val inputPolicy: InputPolicy = InputPolicy.STYLUS_DRAW_FINGER_PAN,
    val inkRenderMode: com.dryaqeen.app.domain.model.InkRenderMode = com.dryaqeen.app.domain.model.InkRenderMode.CANVAS_STABLE,
    val brushColor: Color = Color(0xFF49313D),
    val brushSize: Float = 4.5f,
    val brushOpacity: Float = 1f,
    val shapeSnapEnabled: Boolean = true,
    val strokes: List<Stroke> = emptyList(),
    val marginStrokes: List<Stroke> = emptyList(),
    val annotations: List<AnnotationItem> = emptyList(),
    val sideMargin: SideMarginConfig = SideMarginConfig(pageId = 0),
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val laserTrail: List<Offset> = emptyList(),
    val pendingShapeSnap: PendingShapeSnap? = null,
    val recordings: List<AudioRecording> = emptyList(),
    val activeRecordingId: Long? = null,
    val recordingState: RecordingState = RecordingState.IDLE,
    val recordingElapsedMs: Long = 0L,
    val playbackState: PlaybackState = PlaybackState(),
    val pendingAiRequest: PendingAiRequest? = null,
    val isAiLoading: Boolean = false,
    val activeExplanation: AiExplanation? = null,
    val statusMessage: String? = null,
    val lectureStatus: LectureStatus = LectureStatus.NOT_STARTED,
    val pageRotationDeg: Float = 0f,
    val fitWidthMode: Boolean = false,
    val displayMode: com.dryaqeen.app.domain.model.DisplayMode = com.dryaqeen.app.domain.model.DisplayMode.AUTO,
    val clipboardAnnotation: AnnotationItem? = null,
    val resumePagePromptIndex: Int? = null,
    val showCelebration: Boolean = false,
    val celebrationMessage: String = "",
    val celebrationSoundEnabled: Boolean = true,
    val understandingLoading: Boolean = false,
    val understandingTitle: String? = null,
    val understandingBody: String? = null,
)

@HiltViewModel
class ReaderViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val readerRepo: ReaderRepository,
    private val libraryRepo: LibraryRepository,
    private val aiRepo: AiRepository,
    private val settingsRepo: SettingsRepository,
    private val assistantRepo: AssistantRepository,
    private val pdfEngine: PdfEngine,
    private val ocrEngine: OcrEngine,
    private val recorder: LectureAudioRecorder,
    private val player: LectureAudioPlayer,
    private val storage: FileStorageManager,
    val textureStore: AppTextureBitmapStore,
) : ViewModel() {

    private val documentId: Long = savedStateHandle.get<Long>("documentId") ?: 0L
    private val initialPageArg: Int = savedStateHandle.get<Int>("pageIndex") ?: -1
    private var sessionStartMs: Long = System.currentTimeMillis()
    private var lastFlushedMs: Long = System.currentTimeMillis()

    private val _uiState = MutableStateFlow(ReaderUiState())
    val uiState: StateFlow<ReaderUiState> = _uiState.asStateFlow()

    private val _currentBrush = MutableStateFlow(
        BrushFactory.createBrush(StylusTool.PEN, Color(0xFF49313D), 4.5f),
    )
    val currentBrush: StateFlow<Brush> = _currentBrush.asStateFlow()
    fun getCurrentBrush(): Brush = _currentBrush.value

    // Linear undo/redo snapshot stacks for main page strokes (immutable Stroke refs)
    private val history = mutableListOf<List<StrokeWithAnchor>>()
    private var historyIndex = -1
    private val maxHistorySize = 50
    private var marginStrokeEntries = mutableListOf<StrokeWithAnchor>()

    private var prevEraserPt: Pair<Float, Float>? = null
    private var prevMarginEraserPt: Pair<Float, Float>? = null
    private var mainCanvasSize: IntSize = IntSize(1000, 1400)
    private var laserJob: Job? = null
    private var timerJob: Job? = null
    private var aiJob: Job? = null

    init {
        viewModelScope.launch {
            val settings = settingsRepo.userSettings.first()
            _uiState.update {
                it.copy(
                    nightModePreset = settings.nightModePreset,
                    nightIntensity = settings.nightModeIntensity,
                    inputPolicy = settings.inputPolicy,
                    inkRenderMode = settings.inkRenderMode,
                    shapeSnapEnabled = settings.shapeSnapEnabled,
                    brushColor = Color(settings.defaultBrushColor),
                    brushSize = settings.defaultBrushSize,
                    displayMode = settings.displayMode,
                    celebrationSoundEnabled = settings.celebrationSoundEnabled,
                )
            }
            rebuildBrush()
            loadDocument()
        }
        viewModelScope.launch {
            settingsRepo.userSettings.collect { s ->
                _uiState.update {
                    it.copy(
                        inkRenderMode = s.inkRenderMode,
                        shapeSnapEnabled = s.shapeSnapEnabled,
                    )
                }
            }
        }
        viewModelScope.launch {
            libraryRepo.observeDocuments().collect { docs ->
                _uiState.update { it.copy(allDocuments = docs) }
            }
        }
        viewModelScope.launch {
            readerRepo.observeRecordings(documentId).collect { list ->
                _uiState.update { it.copy(recordings = list) }
            }
        }
        viewModelScope.launch {
            recorder.state.collect { st ->
                _uiState.update { it.copy(recordingState = st) }
                if (st == RecordingState.RECORDING) startTimerLoop() else timerJob?.cancel()
            }
        }
        viewModelScope.launch {
            player.state.collect { pb ->
                _uiState.update { it.copy(playbackState = pb) }
            }
        }
    }

    private suspend fun loadDocument() {
        val doc = readerRepo.getDocument(documentId)
        if (doc == null) {
            _uiState.update { it.copy(isLoading = false, statusMessage = "المستند غير موجود.") }
            return
        }
        val pages = readerRepo.getPages(documentId)
        libraryRepo.recordRecentOpen(documentId)
        sessionStartMs = System.currentTimeMillis()
        lastFlushedMs = sessionStartMs
        val existingProgress = assistantRepo.getProgress(documentId)
        val savedResume = existingProgress?.lastPageIndex?.takeIf { it > 0 && it in pages.indices }
            ?: doc.lastReadPage.takeIf { it > 0 && it in pages.indices }
        val targetPage = when {
            initialPageArg in pages.indices -> initialPageArg
            existingProgress != null && existingProgress.lastPageIndex in pages.indices -> existingProgress.lastPageIndex
            doc.lastReadPage in pages.indices -> doc.lastReadPage
            else -> 0
        }
        assistantRepo.recordPageVisit(documentId, doc.subjectId, targetPage, pages.size.coerceAtLeast(1))
        _uiState.update {
            it.copy(
                document = doc,
                pages = pages,
                currentPageIndex = targetPage,
                lectureStatus = existingProgress?.status ?: LectureStatus.IN_PROGRESS,
                resumePagePromptIndex = savedResume,
                isLoading = false,
            )
        }
        if (pages.isNotEmpty()) {
            loadPage(targetPage)
        }
    }

    fun goToPage(index: Int) {
        val state = _uiState.value
        val pages = state.pages
        val doc = state.document ?: return
        if (index !in pages.indices) return
        viewModelScope.launch {
            readerRepo.updateLastReadPage(documentId, index)
            assistantRepo.recordPageVisit(documentId, doc.subjectId, index, pages.size.coerceAtLeast(1))
            flushReadingSessionDelta()
            loadPage(index)
        }
    }

    fun toggleLectureCompleted() {
        val state = _uiState.value
        val doc = state.document ?: return
        val newStatus = if (state.lectureStatus == LectureStatus.COMPLETED) {
            LectureStatus.IN_PROGRESS
        } else {
            LectureStatus.COMPLETED
        }
        viewModelScope.launch {
            flushReadingSessionDelta()
            assistantRepo.setLectureStatus(
                documentId = doc.id,
                subjectId = doc.subjectId,
                status = newStatus,
                pageIndex = state.currentPageIndex,
                totalPages = state.pages.size.coerceAtLeast(1),
            )
            val encouragement = if (newStatus == LectureStatus.COMPLETED) {
                val msgs = assistantRepo.observeWelcomeMessages().first()
                    .filter { it.enabled && it.slot == MessageSlot.LECTURE_COMPLETED }
                msgs.firstOrNull()?.text ?: "أحسنتِ يا دكتورة المستقبل، محاضرة أخرى أصبحت وراءك."
            } else {
                "تمت إعادة المحاضرة إلى حالة: قيد الدراسة."
            }
            _uiState.update {
                it.copy(
                    lectureStatus = newStatus,
                    statusMessage = if (newStatus == LectureStatus.COMPLETED) null else encouragement,
                    showCelebration = newStatus == LectureStatus.COMPLETED,
                    celebrationMessage = if (newStatus == LectureStatus.COMPLETED) {
                        "يا أميرة، أنهيتِ محاضرة «${doc.title}»!\n$encouragement"
                    } else "",
                )
            }
        }
    }

    fun dismissCelebration() {
        _uiState.update { it.copy(showCelebration = false) }
    }

    fun dismissResumeBanner() {
        _uiState.update { it.copy(resumePagePromptIndex = null) }
    }

    fun jumpToResumePage() {
        val target = _uiState.value.resumePagePromptIndex ?: return
        _uiState.update { it.copy(resumePagePromptIndex = null) }
        goToPage(target)
    }

    fun setStudyMode(mode: ReaderStudyMode) {
        _uiState.update { it.copy(studyMode = mode) }
        when (mode) {
            ReaderStudyMode.READING, ReaderStudyMode.PRESENTATION -> selectTool(StylusTool.POINTER)
            ReaderStudyMode.ANNOTATION -> selectTool(StylusTool.PEN)
            ReaderStudyMode.REVISION -> selectTool(StylusTool.HIGHLIGHTER)
            else -> Unit
        }
    }

    fun clearUnderstandingResult() {
        _uiState.update { it.copy(understandingTitle = null, understandingBody = null, understandingLoading = false) }
    }

    fun runPageUnderstandingTool(action: String, termA: String = "", termB: String = "") {
        val page = _uiState.value.pages.getOrNull(_uiState.value.currentPageIndex) ?: return
        val docTitle = _uiState.value.document?.title.orEmpty()
        val pageText = page.extractedText.trim()

        val (titleAr, userPrompt) = when (action) {
            "explain" -> "شرح الصفحة ببساطة" to "اشرح محتوى هذه الصفحة الطبية بأسلوب تدريجي واضح للطالبة مع الحفاظ على المصطلحات الإنجليزية:\n$pageText"
            "summarize" -> "ملخص الصفحة" to "لخّص هذه الصفحة في نقاط مرتبة وسريعة للمراجعة:\n$pageText"
            "keypoints" -> "أهم النقاط" to "استخرج أهم النقاط الأساسية التي لا يجب إغفالها من هذه الصفحة:\n$pageText"
            "terms" -> "توضيح المصطلحات" to "استخرج المصطلحات الطبية الإنجليزية في هذه الصفحة مع ترجمتها العربية وشرح معناها باختصار:\n$pageText"
            "clinical" -> "الربط السريري" to "اربط محتوى هذه الصفحة بحالة سريرية تعليمية مبسطة مع تنويه أنها للتعلم فقط:\n$pageText"
            "diagram" -> "مخطط نصي مبسط" to "أنشئ مخططاً نصياً متسلسلاً بالأسهم لتوضيح الفكرة الرئيسية في هذه الصفحة:\n$pageText"
            "quiz" -> "اختبرني في هذه الصفحة" to "أنشئ 3 أسئلة سريعة (USMLE-style أو استرجاع نشط) من هذه الصفحة مع الإجابة والشرح:\n$pageText"
            "memorize" -> "ما الذي يجب حفظه؟" to "حدد ما يجب حفظه بدقة وما يكفي فهمه منطقياً من هذه الصفحة:\n$pageText"
            "compare" -> "مقارنة بين مصطلحين" to "قارن بين المصطلحين التاليين ($termA) و($termB) في جدول نصي واضح للفروقات الأساسية."
            "cloze" -> "استرجاع نشط (Cloze Deletion)" to ""
            else -> "ملخص الصفحة" to "لخّص هذه الصفحة:\n$pageText"
        }

        // Pure offline Cloze Deletion — works immediately with zero API key
        if (action == "cloze") {
            val source = pageText.ifBlank { "لا يوجد نص مستخرج لهذه الصفحة. استخدمي ميزة التأشير بالقلم لإرسال صورة الصفحة إلى Gemini." }
            val cloze = com.dryaqeen.app.domain.model.SmartStudyRecall.buildClozeDeletion(source, maxBlanks = 5)
            val body = if (cloze.hiddenAnswers.isEmpty()) {
                source
            } else {
                "أكملي الفراغات من ذاكرتك:\n\n${cloze.maskedText}\n\n—\nالكلمات المخفية:\n• ${cloze.hiddenAnswers.joinToString("\n• ")}"
            }
            _uiState.update { it.copy(understandingTitle = titleAr, understandingBody = body, understandingLoading = false) }
            return
        }

        if (pageText.isBlank() && action != "compare") {
            _uiState.update {
                it.copy(
                    understandingTitle = titleAr,
                    understandingBody = "لم يُستخرج نص تلقائياً من هذه الصفحة (قد تكون صورة ممسوحة ضوئياً). استخدمي أيقونة «تأشير بالقلم» لإرسال جزء مصوّر من الصفحة لـ Gemini.",
                    understandingLoading = false,
                )
            }
            return
        }

        _uiState.update { it.copy(understandingLoading = true, understandingTitle = titleAr, understandingBody = null) }
        viewModelScope.launch {
            val res = if (action == "summarize") {
                aiRepo.summarizePdfText(documentTitle = "$docTitle — صفحة ${page.pageIndex + 1}", fullExtractedText = pageText)
            } else {
                val sys = "You are Dr. Yaqeen's medical study tutor. Answer concisely in clear Arabic while preserving exact English medical terminology. Remind briefly that AI explanations should be verified with standard medical textbooks. Source: $docTitle p.${page.pageIndex + 1}."
                aiRepo.runLearningPrompt(sys, userPrompt)
            }
            when (res) {
                is AppResult.Success -> _uiState.update {
                    it.copy(understandingLoading = false, understandingBody = res.value)
                }
                is AppResult.Error -> {
                    // Honest offline fallback ONLY for summarize/keypoints
                    val fallback = if (action == "summarize" || action == "keypoints") {
                        val lines = com.dryaqeen.app.domain.model.SmartStudyRecall.extractKeySentences(pageText, 5)
                        if (lines.isNotEmpty()) {
                            "تعذر الاتصال بـ Gemini (${res.messageAr}).\n\nملخص محلي سريع مستخرج بدون إنترنت:\n• ${lines.joinToString("\n• ")}"
                        } else res.messageAr
                    } else {
                        res.messageAr
                    }
                    _uiState.update { it.copy(understandingLoading = false, understandingBody = fallback) }
                }
            }
        }
    }

    fun flushReadingSessionAndLeave(onDone: () -> Unit) {
        viewModelScope.launch {
            flushReadingSessionDelta()
            onDone()
        }
    }

    private suspend fun flushReadingSessionDelta() {
        val doc = _uiState.value.document ?: return
        val now = System.currentTimeMillis()
        val deltaSec = ((now - lastFlushedMs) / 1000L).coerceIn(0L, 4 * 3600L)
        if (deltaSec >= 5L) {
            lastFlushedMs = now
            assistantRepo.logStudySession(
                subjectId = doc.subjectId,
                documentId = doc.id,
                durationSeconds = deltaSec,
                sessionType = "READING",
                startedAt = now - deltaSec * 1000L,
                endedAt = now,
            )
        }
    }

    private suspend fun loadPage(pageIndex: Int) {
        val doc = _uiState.value.document ?: return
        val pages = _uiState.value.pages
        val page = pages.getOrNull(pageIndex) ?: return

        val mainRecords = readerRepo.getStrokesForPage(page.id)
        val mainLoaded = mainRecords.filter { !it.isSideMargin }.mapNotNull { rec ->
            InkSerializer.deserialize(rec.serializedPayload)?.let { d ->
                StrokeWithAnchor(d.stroke, rec.toolType, rec.audioAnchorId ?: d.audioAnchorId, d.groupId)
            }
        }
        val marginLoaded = mainRecords.filter { it.isSideMargin }.mapNotNull { rec ->
            InkSerializer.deserialize(rec.serializedPayload)?.let { d ->
                StrokeWithAnchor(d.stroke, rec.toolType, rec.audioAnchorId ?: d.audioAnchorId, d.groupId)
            }
        }
        val annotations = readerRepo.getAnnotationsForPage(page.id)
        val sideMargin = readerRepo.getSideMargin(page.id)

        history.clear()
        history.add(mainLoaded)
        historyIndex = 0
        marginStrokeEntries = marginLoaded.toMutableList()

        val bitmap = renderPageBitmap(doc, page)
        val secondBitmap = if (_uiState.value.viewMode == ReadingViewMode.SIDE_BY_SIDE && pageIndex + 1 in pages.indices) {
            renderPageBitmap(doc, pages[pageIndex + 1])
        } else {
            null
        }

        _uiState.update {
            it.copy(
                currentPageIndex = pageIndex,
                currentPageBitmap = bitmap,
                secondSideBySideBitmap = secondBitmap,
                strokes = mainLoaded.map { e -> e.stroke },
                marginStrokes = marginLoaded.map { e -> e.stroke },
                annotations = annotations,
                sideMargin = sideMargin,
                canUndo = false,
                canRedo = false,
                pendingShapeSnap = null,
            )
        }
    }

    private suspend fun renderPageBitmap(doc: DocumentItem, page: DocumentPage): Bitmap? =
        withContext(Dispatchers.IO) {
            val base = when {
                !page.cachedImagePath.isNullOrBlank() && File(page.cachedImagePath).exists() ->
                    BitmapFactory.decodeFile(page.cachedImagePath)
                doc.documentType == DocumentType.PDF ->
                    pdfEngine.renderPage(File(doc.originalPath), page.pageIndex, maxDimensionPx = 1700)
                else -> null
            } ?: return@withContext null

            val state = _uiState.value
            if (state.nightModePreset == NightModePreset.ORIGINAL) {
                base
            } else {
                val filtered = SmartDarkFilter.applyPreset(
                    source = base,
                    preset = state.nightModePreset,
                    intensity = state.nightIntensity,
                    preserveMedicalImages = state.preserveMedicalImages,
                )
                if (filtered !== base) base.recycle()
                filtered
            }
        }

    fun updateCanvasSize(size: IntSize) {
        if (size.width > 0 && size.height > 0) mainCanvasSize = size
    }

    fun setViewMode(mode: ReadingViewMode) {
        _uiState.update { it.copy(viewMode = mode) }
        viewModelScope.launch {
            val doc = _uiState.value.document ?: return@launch
            val pages = _uiState.value.pages
            val nextIdx = _uiState.value.currentPageIndex + 1
            val secondBmp = if (mode == ReadingViewMode.SIDE_BY_SIDE && nextIdx in pages.indices) {
                renderPageBitmap(doc, pages[nextIdx])
            } else {
                null
            }
            _uiState.update { it.copy(secondSideBySideBitmap = secondBmp) }
        }
    }

    fun openSplitSecondDocument(doc: DocumentItem) {
        viewModelScope.launch {
            val pages = readerRepo.getPages(doc.id)
            val bmp = pages.firstOrNull()?.let { renderPageBitmap(doc, it) }
            _uiState.update {
                it.copy(
                    splitSecondDocument = doc,
                    splitSecondBitmap = bmp,
                    viewMode = ReadingViewMode.SPLIT_DOCUMENT,
                )
            }
        }
    }

    fun setNightMode(preset: NightModePreset, intensity: Float = _uiState.value.nightIntensity) {
        _uiState.update { it.copy(nightModePreset = preset, nightIntensity = intensity.coerceIn(0.35f, 1f)) }
        viewModelScope.launch {
            val current = _uiState.value
            val doc = current.document ?: return@launch
            val page = current.pages.getOrNull(current.currentPageIndex) ?: return@launch
            val bmp = renderPageBitmap(doc, page)
            _uiState.update { it.copy(currentPageBitmap = bmp) }
            val s = settingsRepo.userSettings.first()
            settingsRepo.updateSettings(s.copy(nightModePreset = preset, nightModeIntensity = intensity))
        }
    }

    fun togglePreserveMedicalImages() {
        _uiState.update { it.copy(preserveMedicalImages = !it.preserveMedicalImages) }
        setNightMode(_uiState.value.nightModePreset, _uiState.value.nightIntensity)
    }

    fun selectTool(tool: StylusTool) {
        _uiState.update { it.copy(activeTool = tool, pendingShapeSnap = null) }
        rebuildBrush()
    }

    fun setEraserMode(mode: EraserMode) {
        _uiState.update { it.copy(eraserMode = mode) }
    }

    fun setInputPolicy(policy: InputPolicy) {
        _uiState.update { it.copy(inputPolicy = policy) }
        viewModelScope.launch {
            val s = settingsRepo.userSettings.first()
            settingsRepo.updateSettings(s.copy(inputPolicy = policy))
        }
    }

    fun updateBrushSettings(color: Color? = null, size: Float? = null, opacity: Float? = null) {
        _uiState.update {
            it.copy(
                brushColor = color ?: it.brushColor,
                brushSize = (size ?: it.brushSize).coerceIn(1.5f, 36f),
                brushOpacity = (opacity ?: it.brushOpacity).coerceIn(0.15f, 1f),
            )
        }
        rebuildBrush()
    }

    private fun rebuildBrush() {
        val st = _uiState.value
        val opacity = if (st.activeTool == StylusTool.HIGHLIGHTER && st.brushOpacity > 0.6f) {
            BrushFactory.HIGHLIGHTER_ALPHA
        } else if (st.activeTool == StylusTool.PENCIL && st.brushOpacity > 0.9f) {
            BrushFactory.PENCIL_ALPHA
        } else {
            st.brushOpacity
        }
        _currentBrush.value = BrushFactory.createBrush(
            tool = st.activeTool,
            color = st.brushColor,
            size = st.brushSize,
            opacityOverride = opacity,
        )
    }

    fun onMainStrokesFinished(finished: List<Stroke>) {
        if (finished.isEmpty()) return
        val currentPage = _uiState.value.pages.getOrNull(_uiState.value.currentPageIndex) ?: return
        viewModelScope.launch {
            val anchorId = if (_uiState.value.recordingState == RecordingState.RECORDING && _uiState.value.activeRecordingId != null) {
                readerRepo.saveAudioAnchor(
                    AudioAnchor(
                        recordingId = _uiState.value.activeRecordingId!!,
                        pageId = currentPage.id,
                        offsetMs = recorder.currentElapsedMs(),
                        strokeGroupId = UUID.randomUUID().toString(),
                    ),
                )
            } else {
                null
            }

            val groupId = UUID.randomUUID().toString()
            val wrapped = finished.map {
                StrokeWithAnchor(it, _uiState.value.activeTool.name, anchorId, groupId)
            }
            val currentList = history.getOrElse(historyIndex) { emptyList() }
            pushHistory(currentList + wrapped)

            // Check Shape Snap for single finished non-highlighter stroke
            if (_uiState.value.shapeSnapEnabled && finished.size == 1 && _uiState.value.activeTool != StylusTool.HIGHLIGHTER) {
                val orig = finished.first()
                maybeDetectShape(orig)
            }
            persistMainStrokes()
        }
    }

    private fun maybeDetectShape(stroke: Stroke) {
        val pts = mutableListOf<Point2D>()
        val scratch = StrokeInput()
        for (i in 0 until stroke.inputs.size) {
            stroke.inputs.populate(i, scratch)
            pts += Point2D(scratch.x, scratch.y)
        }
        val recognized = ShapeRecognizer.recognize(pts) ?: return
        if (recognized.vertices.size < 2) return
        val batch = MutableStrokeInputBatch()
        val firstInput = StrokeInput().also { stroke.inputs.populate(0, it) }
        recognized.vertices.forEachIndexed { idx, p ->
            batch.add(
                type = firstInput.toolType,
                x = p.x,
                y = p.y,
                elapsedTimeMillis = idx * 8L,
                pressure = 0.5f,
            )
        }
        val snapped = Stroke(brush = stroke.brush, inputs = batch.toImmutable())
        _uiState.update { it.copy(pendingShapeSnap = PendingShapeSnap(recognized, stroke, snapped)) }
    }

    fun acceptShapeSnap() {
        val pending = _uiState.value.pendingShapeSnap ?: return
        val cur = history.getOrElse(historyIndex) { emptyList() }
        val updated = cur.map { item ->
            if (item.stroke === pending.originalStroke) item.copy(stroke = pending.snappedStroke) else item
        }
        pushHistory(updated)
        _uiState.update { it.copy(pendingShapeSnap = null) }
        viewModelScope.launch { persistMainStrokes() }
    }

    fun dismissShapeSnap() {
        _uiState.update { it.copy(pendingShapeSnap = null) }
    }

    private fun pushHistory(entries: List<StrokeWithAnchor>) {
        if (historyIndex < history.size - 1) {
            history.subList(historyIndex + 1, history.size).clear()
        }
        history.add(entries)
        historyIndex++
        while (history.size > maxHistorySize) {
            history.removeAt(0)
            historyIndex--
        }
        _uiState.update {
            it.copy(
                strokes = entries.map { e -> e.stroke },
                canUndo = historyIndex > 0,
                canRedo = historyIndex < history.size - 1,
            )
        }
    }

    fun undo() {
        if (historyIndex <= 0) return
        historyIndex--
        val entries = history[historyIndex]
        _uiState.update {
            it.copy(
                strokes = entries.map { e -> e.stroke },
                canUndo = historyIndex > 0,
                canRedo = historyIndex < history.size - 1,
            )
        }
        viewModelScope.launch { persistMainStrokes() }
    }

    fun redo() {
        if (historyIndex >= history.size - 1) return
        historyIndex++
        val entries = history[historyIndex]
        _uiState.update {
            it.copy(
                strokes = entries.map { e -> e.stroke },
                canUndo = historyIndex > 0,
                canRedo = historyIndex < history.size - 1,
            )
        }
        viewModelScope.launch { persistMainStrokes() }
    }

    fun startErase(isMargin: Boolean = false) {
        if (isMargin) prevMarginEraserPt = null else prevEraserPt = null
    }

    fun eraseAt(x: Float, y: Float, isMargin: Boolean = false) {
        if (isMargin) {
            val prev = prevMarginEraserPt
            prevMarginEraserPt = x to y
            if (prev == null) return
            val strokesBefore = marginStrokeEntries.map { it.stroke }
            val after = applyEraser(strokesBefore, prev.first, prev.second, x, y)
            if (after !== strokesBefore) {
                marginStrokeEntries = after.map { StrokeWithAnchor(it, "PEN") }.toMutableList()
                _uiState.update { it.copy(marginStrokes = after) }
            }
        } else {
            val prev = prevEraserPt
            prevEraserPt = x to y
            if (prev == null) return
            val currentEntries = history.getOrElse(historyIndex) { emptyList() }
            val strokesBefore = currentEntries.map { it.stroke }
            val after = applyEraser(strokesBefore, prev.first, prev.second, x, y)
            if (after !== strokesBefore) {
                val anchorByStroke = currentEntries.associate { it.stroke to it }
                val wrapped = after.map { s ->
                    anchorByStroke[s] ?: StrokeWithAnchor(s, _uiState.value.activeTool.name)
                }
                pushHistory(wrapped)
            }
        }
    }

    fun endErase(isMargin: Boolean = false) {
        if (isMargin) {
            prevMarginEraserPt = null
            viewModelScope.launch { persistMarginStrokes() }
        } else {
            prevEraserPt = null
            viewModelScope.launch { persistMainStrokes() }
        }
    }

    private fun applyEraser(
        strokes: List<Stroke>,
        x0: Float,
        y0: Float,
        x1: Float,
        y1: Float,
    ): List<Stroke> = when (_uiState.value.eraserMode) {
        EraserMode.STROKE -> PartialStrokeEraser.eraseWholeStrokes(strokes, x0, y0, x1, y1, padding = 32f)
        EraserMode.SEGMENT -> PartialStrokeEraser.eraseSegments(strokes, x0, y0, x1, y1, radius = 24f)
    }

    fun onMarginStrokesFinished(finished: List<Stroke>) {
        marginStrokeEntries.addAll(finished.map { StrokeWithAnchor(it, _uiState.value.activeTool.name) })
        _uiState.update { it.copy(marginStrokes = marginStrokeEntries.map { e -> e.stroke }) }
        viewModelScope.launch { persistMarginStrokes() }
    }

    fun onLaserUpdate(points: List<Offset>) {
        laserJob?.cancel()
        _uiState.update { it.copy(laserTrail = points) }
        if (points.isNotEmpty()) {
            laserJob = viewModelScope.launch {
                delay(1500)
                _uiState.update { it.copy(laserTrail = emptyList()) }
            }
        }
    }

    fun onPointerTap(offset: Offset) {
        val currentEntries = history.getOrElse(historyIndex) { emptyList() }
        val hit = currentEntries.lastOrNull { entry ->
            val box = entry.stroke.shape.computeBoundingBox() ?: return@lastOrNull false
            offset.x in (box.xMin - 24f)..(box.xMax + 24f) &&
                offset.y in (box.yMin - 24f)..(box.yMax + 24f)
        }
        val anchorId = hit?.audioAnchorId ?: return
        viewModelScope.launch {
            val anchor = readerRepo.getAudioAnchor(anchorId) ?: return@launch
            val rec = _uiState.value.recordings.firstOrNull { it.id == anchor.recordingId } ?: return@launch
            val ok = player.playOrSeek(rec.id, rec.filePath, anchor.offsetMs)
            if (ok) {
                _uiState.update { it.copy(statusMessage = "تم الانتقال إلى الثانية ${anchor.offsetMs / 1000} من التسجيل.") }
            }
        }
    }

    // Side Margin controls
    fun toggleSideMargin() {
        val current = _uiState.value.sideMargin
        val updated = current.copy(isExpanded = !current.isExpanded)
        _uiState.update { it.copy(sideMargin = updated) }
        viewModelScope.launch { readerRepo.saveSideMargin(updated) }
    }

    fun updateSideMarginWidth(deltaDp: Float) {
        val current = _uiState.value.sideMargin
        val nextW = (current.widthDp + deltaDp).coerceIn(180f, 520f)
        val updated = current.copy(widthDp = nextW)
        _uiState.update { it.copy(sideMargin = updated) }
    }

    fun commitSideMarginConfig(style: SideMarginStyle? = null) {
        val current = _uiState.value.sideMargin
        val updated = if (style != null) current.copy(style = style) else current
        _uiState.update { it.copy(sideMargin = updated) }
        viewModelScope.launch { readerRepo.saveSideMargin(updated) }
    }

    // Audio Recording controls
    fun startRecording() {
        when (val res = recorder.start(documentId)) {
            is AppResult.Error -> _uiState.update { it.copy(statusMessage = res.messageAr) }
            is AppResult.Success -> {
                viewModelScope.launch {
                    val recId = readerRepo.saveRecording(
                        AudioRecording(
                            documentId = documentId,
                            title = "تسجيل ${_uiState.value.recordings.size + 1}",
                            filePath = res.value.absolutePath,
                            durationMs = 0L,
                        ),
                    )
                    _uiState.update { it.copy(activeRecordingId = recId, statusMessage = "بدأ التسجيل الصوتي المتزامن مع الكتابة.") }
                }
            }
        }
    }

    fun pauseOrResumeRecording() {
        if (_uiState.value.recordingState == RecordingState.RECORDING) {
            recorder.pause()
        } else if (_uiState.value.recordingState == RecordingState.PAUSED) {
            recorder.resume()
        }
    }

    fun stopRecording() {
        val activeId = _uiState.value.activeRecordingId
        when (val res = recorder.stop()) {
            is AppResult.Error -> _uiState.update { it.copy(statusMessage = res.messageAr) }
            is AppResult.Success -> {
                viewModelScope.launch {
                    if (activeId != null) {
                        val existing = _uiState.value.recordings.firstOrNull { it.id == activeId }
                        if (existing != null) {
                            readerRepo.saveRecording(existing.copy(durationMs = res.value.durationMs))
                        }
                    }
                    _uiState.update { it.copy(activeRecordingId = null, recordingElapsedMs = 0L, statusMessage = "تم حفظ التسجيل الصوتي محلياً.") }
                }
            }
        }
    }

    fun playRecording(recording: AudioRecording, seekMs: Long = 0L) {
        player.playOrSeek(recording.id, recording.filePath, seekMs)
    }

    fun togglePlayback() {
        player.togglePlayPause()
    }

    private fun startTimerLoop() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                _uiState.update { it.copy(recordingElapsedMs = recorder.currentElapsedMs()) }
                player.refreshPosition()
                delay(300)
            }
        }
    }

    // AI Point-to-Explain workflow (Selection -> Local Text/OCR -> Consent Gate -> Gemini -> Panel)
    fun triggerPointToExplain(regionRect: Rect?) {
        val page = _uiState.value.pages.getOrNull(_uiState.value.currentPageIndex) ?: return
        val baseBmp = _uiState.value.currentPageBitmap
        viewModelScope.launch {
            val settings = settingsRepo.userSettings.first()
            val snippetBmp = if (baseBmp != null && regionRect != null) cropBitmap(baseBmp, regionRect) else null
            val pngBytes = snippetBmp?.let { bmp ->
                ByteArrayOutputStream().use { out ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 90, out)
                    out.toByteArray()
                }
            }
            var text = page.extractedText.take(1600)
            var ocrNote: String? = null
            if (snippetBmp != null) {
                val ocr = ocrEngine.extractTextOffline(snippetBmp)
                if (ocr.extractedText.isNotBlank()) {
                    text = ocr.extractedText
                }
                ocrNote = ocr.noteAr
                snippetBmp.recycle()
            }
            _uiState.update {
                it.copy(
                    pendingAiRequest = PendingAiRequest(
                        selectedText = text,
                        imageBytes = pngBytes,
                        ocrNoteAr = ocrNote,
                        modelName = settings.aiModel,
                    ),
                )
            }
        }
    }

    fun triggerPointExplainAtTap(offset: Offset) {
        val boxSize = 190f
        val rect = Rect(
            left = (offset.x - boxSize).coerceAtLeast(0f),
            top = (offset.y - boxSize * 0.6f).coerceAtLeast(0f),
            right = (offset.x + boxSize).coerceAtMost(mainCanvasSize.width.toFloat()),
            bottom = (offset.y + boxSize * 0.6f).coerceAtMost(mainCanvasSize.height.toFloat()),
        )
        triggerPointToExplain(rect)
    }

    fun dismissAiConsent() {
        _uiState.update { it.copy(pendingAiRequest = null) }
    }

    fun confirmAndSendAiRequest() {
        val req = _uiState.value.pendingAiRequest ?: return
        val doc = _uiState.value.document ?: return
        val page = _uiState.value.pages.getOrNull(_uiState.value.currentPageIndex)
        _uiState.update { it.copy(pendingAiRequest = null, isAiLoading = true) }

        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            val result = aiRepo.explainSelection(
                selectedText = req.selectedText,
                imagePngBytes = req.imageBytes,
                documentTitle = doc.title,
                pageIndex = _uiState.value.currentPageIndex,
                pageId = page?.id,
                subjectId = doc.subjectId,
            )
            when (result) {
                is AppResult.Success -> _uiState.update {
                    it.copy(isAiLoading = false, activeExplanation = result.value)
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(isAiLoading = false, statusMessage = result.messageAr)
                }
            }
        }
    }

    fun insertExplanationOnPage() {
        val exp = _uiState.value.activeExplanation ?: return
        val page = _uiState.value.pages.getOrNull(_uiState.value.currentPageIndex) ?: return
        viewModelScope.launch {
            val item = AnnotationItem(
                pageId = page.id,
                type = "explanation",
                content = "${exp.medicalExplanationAr}\n\n${exp.clinicalCorrelationAr}",
                xFraction = 0.08f,
                yFraction = 0.68f,
                widthFraction = 0.55f,
                heightFraction = 0.24f,
                isSideMargin = false,
                metadataJson = exp.diagram?.svgContent.orEmpty(),
            )
            val id = readerRepo.saveAnnotation(item)
            _uiState.update {
                it.copy(
                    annotations = it.annotations + item.copy(id = id),
                    statusMessage = "تم إدراج الشرح فوق الصفحة.",
                )
            }
        }
    }

    fun pinExplanationToSideMargin() {
        val exp = _uiState.value.activeExplanation ?: return
        val page = _uiState.value.pages.getOrNull(_uiState.value.currentPageIndex) ?: return
        viewModelScope.launch {
            val expandedMargin = _uiState.value.sideMargin.copy(isExpanded = true)
            readerRepo.saveSideMargin(expandedMargin)
            val item = AnnotationItem(
                pageId = page.id,
                type = "explanation",
                content = "${exp.medicalExplanationAr}\n\nالربط السريري: ${exp.clinicalCorrelationAr}",
                xFraction = 0.05f,
                yFraction = 0.05f,
                widthFraction = 0.9f,
                heightFraction = 0.35f,
                isSideMargin = true,
                metadataJson = exp.diagram?.svgContent.orEmpty(),
            )
            val id = readerRepo.saveAnnotation(item)
            _uiState.update {
                it.copy(
                    sideMargin = expandedMargin,
                    annotations = it.annotations + item.copy(id = id),
                    statusMessage = "تم تثبيت الشرح في الهامش الجانبي.",
                )
            }
        }
    }

    fun saveExplanationToSummaries() {
        val exp = _uiState.value.activeExplanation ?: return
        val doc = _uiState.value.document ?: return
        viewModelScope.launch {
            aiRepo.saveSummary(
                SummaryNote(
                    subjectId = doc.subjectId,
                    explanationId = exp.id.takeIf { it > 0 },
                    title = exp.selectedText.lineSequence().firstOrNull()?.take(60).orEmpty()
                        .ifBlank { "${doc.title} — صفحة ${exp.pageNumber}" },
                    selectedExcerpt = exp.selectedText,
                    explanationBody = exp.medicalExplanationAr,
                    clinicalCorrelation = exp.clinicalCorrelationAr,
                    svgDiagram = exp.diagram?.svgContent,
                    documentTitle = doc.title,
                    pageNumber = exp.pageNumber,
                ),
            )
            _uiState.update { it.copy(statusMessage = "تم حفظ الشرح والرسم في دفتر الملخصات.") }
        }
    }

    fun deleteAnnotation(annotationId: Long) {
        viewModelScope.launch {
            readerRepo.deleteAnnotation(annotationId)
            _uiState.update { it.copy(annotations = it.annotations.filterNot { a -> a.id == annotationId }) }
        }
    }

    fun closeExplanation() {
        _uiState.update { it.copy(activeExplanation = null) }
    }

    fun exportCurrentPageWithMargin() {
        val st = _uiState.value
        val doc = st.document ?: return
        val base = st.currentPageBitmap ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val marginPx = if (st.sideMargin.isExpanded) (base.width * 0.42f).toInt() else 0
                val outBmp = Bitmap.createBitmap(base.width + marginPx, base.height, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(outBmp)
                canvas.drawColor(AndroidColor.WHITE)
                canvas.drawBitmap(base, 0f, 0f, null)

                val renderer = CanvasStrokeRenderer.create(textureStore)
                val identity = AndroidMatrix()
                st.strokes.forEach { stroke ->
                    canvas.save()
                    renderer.draw(canvas, stroke, identity)
                    canvas.restore()
                }
                if (marginPx > 0) {
                    canvas.save()
                    canvas.translate(base.width.toFloat(), 0f)
                    st.marginStrokes.forEach { stroke ->
                        canvas.save()
                        renderer.draw(canvas, stroke, identity)
                        canvas.restore()
                    }
                    canvas.restore()
                }
                val file = storage.newExportFile("${doc.title}_p${st.currentPageIndex + 1}", "png")
                FileOutputStream(file).use { outBmp.compress(Bitmap.CompressFormat.PNG, 95, it) }
                outBmp.recycle()
                file.absolutePath
            }.onSuccess { path ->
                _uiState.update { it.copy(statusMessage = "تم تصدير الصفحة والهامش إلى: $path") }
            }.onFailure {
                _uiState.update { it.copy(statusMessage = "تعذر تصدير الصفحة.") }
            }
        }
    }

    /**
     * Exports a real Annotated PDF (.pdf) containing the rendered lecture page, AndroidX Ink
     * vector strokes, side margin, and text/explanation overlays using Android's PdfDocument.
     * The original imported document is NEVER modified or overwritten.
     */
    fun exportAnnotatedPdf() {
        val st = _uiState.value
        val doc = st.document ?: return
        val base = st.currentPageBitmap ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val marginPx = if (st.sideMargin.isExpanded) (base.width * 0.42f).toInt() else 0
                val pageW = base.width + marginPx
                val pageH = base.height
                val pdfDoc = android.graphics.pdf.PdfDocument()
                try {
                    val pageInfo = android.graphics.pdf.PdfDocument.PageInfo.Builder(pageW, pageH, 1).create()
                    val pdfPage = pdfDoc.startPage(pageInfo)
                    val canvas = pdfPage.canvas
                    canvas.drawColor(AndroidColor.WHITE)
                    canvas.drawBitmap(base, 0f, 0f, null)

                    val renderer = CanvasStrokeRenderer.create(textureStore)
                    val identity = AndroidMatrix()
                    st.strokes.forEach { stroke ->
                        canvas.save()
                        renderer.draw(canvas, stroke, identity)
                        canvas.restore()
                    }
                    if (marginPx > 0) {
                        canvas.save()
                        canvas.translate(base.width.toFloat(), 0f)
                        st.marginStrokes.forEach { stroke ->
                            canvas.save()
                            renderer.draw(canvas, stroke, identity)
                            canvas.restore()
                        }
                        canvas.restore()
                    }

                    // Draw text box and explanation overlays onto exported PDF
                    val boxPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        color = AndroidColor.parseColor("#FCE8F0")
                        style = android.graphics.Paint.Style.FILL
                    }
                    val textPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        color = AndroidColor.parseColor("#49313D")
                        textSize = (pageW * 0.018f).coerceIn(16f, 28f)
                    }
                    st.annotations.forEach { ann ->
                        val startX = if (ann.isSideMargin && marginPx > 0) base.width + ann.xFraction * marginPx else ann.xFraction * base.width
                        val startY = ann.yFraction * pageH
                        val boxW = (if (ann.isSideMargin && marginPx > 0) ann.widthFraction * marginPx else ann.widthFraction * base.width).coerceAtLeast(120f)
                        val boxH = (ann.heightFraction * pageH).coerceAtLeast(56f)
                        canvas.drawRoundRect(startX, startY, startX + boxW, startY + boxH, 12f, 12f, boxPaint)
                        val snippet = ann.content.take(180)
                        canvas.drawText(snippet.take(48), startX + 12f, startY + textPaint.textSize + 10f, textPaint)
                    }
                    pdfDoc.finishPage(pdfPage)

                    val outFile = storage.newExportFile("${doc.title}_annotated_p${st.currentPageIndex + 1}", "pdf")
                    FileOutputStream(outFile).use { pdfDoc.writeTo(it) }
                    outFile.absolutePath
                } finally {
                    pdfDoc.close()
                }
            }.onSuccess { path ->
                _uiState.update { it.copy(statusMessage = "تم تصدير ملف PDF مشروح (الأصلي محفوظ دون تعديل):\n$path") }
            }.onFailure {
                _uiState.update { it.copy(statusMessage = "تعذر تصدير ملف PDF المشروح.") }
            }
        }
    }

    fun rotatePage() {
        _uiState.update { it.copy(pageRotationDeg = (it.pageRotationDeg + 90f) % 360f) }
    }

    fun toggleFitWidth() {
        _uiState.update { it.copy(fitWidthMode = !it.fitWidthMode) }
    }

    fun setDisplayMode(mode: com.dryaqeen.app.domain.model.DisplayMode) {
        _uiState.update { it.copy(displayMode = mode) }
        viewModelScope.launch {
            val current = settingsRepo.userSettings.first()
            settingsRepo.updateSettings(current.copy(displayMode = mode))
        }
    }

    fun insertTextBox(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val page = _uiState.value.pages.getOrNull(_uiState.value.currentPageIndex) ?: return
        viewModelScope.launch {
            val item = AnnotationItem(
                pageId = page.id,
                type = "textbox",
                content = clean,
                xFraction = 0.12f,
                yFraction = 0.18f,
                widthFraction = 0.42f,
                heightFraction = 0.14f,
                isSideMargin = false,
            )
            val id = readerRepo.saveAnnotation(item)
            _uiState.update {
                it.copy(
                    annotations = it.annotations + item.copy(id = id),
                    statusMessage = "تمت إضافة مربع نص فوق الصفحة.",
                )
            }
        }
    }

    fun copyAnnotation(item: AnnotationItem) {
        _uiState.update { it.copy(clipboardAnnotation = item, statusMessage = "تم نسخ العنصر.") }
    }

    fun pasteAnnotation() {
        val clip = _uiState.value.clipboardAnnotation ?: return
        val page = _uiState.value.pages.getOrNull(_uiState.value.currentPageIndex) ?: return
        viewModelScope.launch {
            val copy = clip.copy(
                id = 0,
                pageId = page.id,
                xFraction = (clip.xFraction + 0.04f).coerceAtMost(0.75f),
                yFraction = (clip.yFraction + 0.04f).coerceAtMost(0.8f),
            )
            val id = readerRepo.saveAnnotation(copy)
            _uiState.update {
                it.copy(
                    annotations = it.annotations + copy.copy(id = id),
                    statusMessage = "تم لصق العنصر على الصفحة.",
                )
            }
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    private fun cropBitmap(source: Bitmap, screenRect: Rect): Bitmap? {
        if (mainCanvasSize.width <= 0 || mainCanvasSize.height <= 0) return null
        val scaleX = source.width.toFloat() / mainCanvasSize.width
        val scaleY = source.height.toFloat() / mainCanvasSize.height
        val x = (screenRect.left * scaleX).toInt().coerceIn(0, source.width - 1)
        val y = (screenRect.top * scaleY).toInt().coerceIn(0, source.height - 1)
        val w = (screenRect.width * scaleX).toInt().coerceIn(1, source.width - x)
        val h = (screenRect.height * scaleY).toInt().coerceIn(1, source.height - y)
        return runCatching { Bitmap.createBitmap(source, x, y, w, h) }.getOrNull()
    }

    private suspend fun persistMainStrokes() {
        val page = _uiState.value.pages.getOrNull(_uiState.value.currentPageIndex) ?: return
        val entries = history.getOrElse(historyIndex) { emptyList() }
        val records = entries.map { e ->
            InkStrokeRecord(
                pageId = page.id,
                serializedPayload = InkSerializer.serialize(
                    stroke = e.stroke,
                    toolType = e.toolType,
                    refWidth = mainCanvasSize.width.toFloat().coerceAtLeast(1f),
                    refHeight = mainCanvasSize.height.toFloat().coerceAtLeast(1f),
                    audioAnchorId = e.audioAnchorId,
                    groupId = e.groupId,
                ),
                toolType = e.toolType,
                colorLong = e.stroke.brush.colorLong,
                brushSize = e.stroke.brush.size,
                isSideMargin = false,
                audioAnchorId = e.audioAnchorId,
            )
        }
        readerRepo.replaceStrokesForPage(page.id, isSideMargin = false, strokes = records)
    }

    private suspend fun persistMarginStrokes() {
        val page = _uiState.value.pages.getOrNull(_uiState.value.currentPageIndex) ?: return
        val records = marginStrokeEntries.map { e ->
            InkStrokeRecord(
                pageId = page.id,
                serializedPayload = InkSerializer.serialize(
                    stroke = e.stroke,
                    toolType = e.toolType,
                    refWidth = 400f,
                    refHeight = 1400f,
                ),
                toolType = e.toolType,
                colorLong = e.stroke.brush.colorLong,
                brushSize = e.stroke.brush.size,
                isSideMargin = true,
            )
        }
        readerRepo.replaceStrokesForPage(page.id, isSideMargin = true, strokes = records)
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
        laserJob?.cancel()
        aiJob?.cancel()
    }
}
