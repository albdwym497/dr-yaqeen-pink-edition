package com.dryaqeen.app.domain.model

enum class ThemeMode { LIGHT, SMART_DARK, WARM_PAPER }

enum class DocumentType(val extension: String, val displayLabel: String) {
    PDF("pdf", "PDF"),
    DOCX("docx", "Word"),
    PPTX("pptx", "PowerPoint"),
    TXT("txt", "نص"),
    IMAGE("png", "صورة"),
}

enum class ReadingViewMode(val labelAr: String) {
    SINGLE_PAGE("صفحة واحدة"),
    CONTINUOUS_VERTICAL("تمرير عمودي"),
    SIDE_BY_SIDE("صفحتان متجاورتان"),
    SPLIT_DOCUMENT("ملفان بالتزامن"),
    LECTURE_AND_NOTES("محاضرة + دفتر"),
}

enum class NightModePreset(val labelAr: String) {
    ORIGINAL("الأصلي"),
    SMART_DARK("ليلي طبي ذكي"),
    WARM_PAPER("ورق دافئ"),
}

enum class StylusTool(val labelAr: String) {
    PEN("قلم حبر"),
    BALLPOINT("قلم جاف"),
    HIGHLIGHTER("تحديد"),
    PENCIL("رصاص"),
    LASER("مؤشر ليزر"),
    ERASER("ممحاة"),
    LASSO("تحديد حر"),
    POINTER("مؤشر / تأشير"),
}

enum class EraserMode(val labelAr: String) {
    STROKE("حذف المسار"),
    SEGMENT("حذف جزئي"),
}

enum class SideMarginStyle(val labelAr: String) {
    BLANK("أبيض"),
    LINED("مسطّر"),
    DOTTED("منقّط"),
}

enum class InputPolicy(val labelAr: String) {
    STYLUS_DRAW_FINGER_PAN("القلم للكتابة والإصبع للتحريك"),
    BOTH_DRAW("القلم والإصبع للكتابة"),
    PAN_ONLY("تحريك وتكبير فقط"),
}

enum class AiConnectionMode(val labelAr: String) {
    BYOK_DIRECT("مفتاح شخصي BYOK"),
    BACKEND_PROXY("خادم وسيط Proxy (إنتاجي)"),
}

enum class AiSelectionMode(val labelAr: String) {
    POINT_TO_EXPLAIN("تأشير بالقلم"),
    LASSO_SELECTION("تحديد حر"),
    TEXT_SELECTION("تحديد نص"),
}

enum class MorphologyConfidence(val labelAr: String) {
    VERIFIED("تحليل لغوي موثّق"),
    HEURISTIC("تحليل تقريبي استدلالي"),
    UNKNOWN("غير قابل للتفكيك بثقة"),
}

enum class CardState(val code: Int) {
    NEW(0),
    LEARNING(1),
    REVIEW(2),
    RELEARNING(3),
}

enum class ReviewRating(val value: Int, val labelAr: String) {
    AGAIN(1, "إعادة"),
    HARD(2, "صعب"),
    GOOD(3, "جيد"),
    EASY(4, "سهل"),
}

enum class ShapeType(val labelAr: String) {
    LINE("خط مستقيم"),
    ARROW("سهم"),
    CIRCLE("دائرة"),
    RECTANGLE("مستطيل"),
    TRIANGLE("مثلث"),
}

enum class MotionQuality(val labelAr: String, val descriptionAr: String) {
    FULL_3D("حركة 3D كاملة", "أقصى عمق وطبقات وتفاعلات وظلال ثلاثية الأبعاد"),
    BALANCED("حركة متوازنة", "عمق خفيف وتأثيرات سلسة لتوفير البطارية"),
    REDUCED("حركة مخففة", "أداء فائق وثابت بدون دوران أو طفو"),
}

enum class DisplayMode(val labelAr: String) {
    AUTO("تلقائي حسب الشاشة"),
    PHONE("وضع الهاتف"),
    TABLET("وضع التابلت"),
}

enum class InkRenderMode(val labelAr: String, val descriptionAr: String) {
    CANVAS_STABLE(
        "Compose Canvas الشفاف (مفعّل)",
        "طبقة رسم Jetpack Compose شفافة بالكامل بدون SurfaceView أو AndroidView أو saveLayer لمنع الشاشة السوداء والخطوط الملونة في جميع مستويات التكبير (50%–350%).",
    ),
    LOW_LATENCY_FRONT_BUFFER(
        "توافق التابلت الآمن (Compose Canvas)",
        "تم تعطيل Front-Buffered SurfaceView لحماية الشاشة من السواد والتشوه، ويعمل هذا الوضع أيضاً بطبقة Compose Canvas الشفافة والمستقرة.",
    ),
}

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val nightModeIntensity: Float = 0.85f,
    val nightModePreset: NightModePreset = NightModePreset.ORIGINAL,
    val inputPolicy: InputPolicy = InputPolicy.STYLUS_DRAW_FINGER_PAN,
    val inkRenderMode: InkRenderMode = InkRenderMode.CANVAS_STABLE,
    val shapeSnapEnabled: Boolean = true,
    val aiModel: String = com.dryaqeen.app.core.ai.GeminiConfig.DEFAULT_PRIMARY_MODEL,
    val aiFallbackModel: String = com.dryaqeen.app.core.ai.GeminiConfig.DEFAULT_FALLBACK_MODEL,
    val aiConnectionMode: AiConnectionMode = AiConnectionMode.BYOK_DIRECT,
    val aiProviderType: String = "GEMINI_DEVELOPER_API",
    val aiApiVersion: String = com.dryaqeen.app.core.ai.GeminiConfig.API_VERSION,
    val discoveredModelsJson: String = "[]",
    val lastVerifiedModelAt: Long = 0L,
    val vertexProjectId: String = "",
    val vertexLocation: String = "us-central1",
    val autoSelectModelEnabled: Boolean = true,
    val proxyBaseUrl: String = "",
    val preferredLanguage: String = "ar",
    val defaultBrushColor: Long = 0xFF49313DL,
    val defaultBrushSize: Float = 4.5f,
    val welcomeMessagesEnabled: Boolean = true,
    val adhkarRemindersEnabled: Boolean = false,
    val studyRemindersEnabled: Boolean = false,
    val pomodoroFocusMinutes: Int = 25,
    val pomodoroBreakMinutes: Int = 5,
    val motionQuality: MotionQuality = MotionQuality.FULL_3D,
    val displayMode: DisplayMode = DisplayMode.AUTO,
    val autoSyncEnabled: Boolean = true,
    val wifiOnlySync: Boolean = true,
    val celebrationSoundEnabled: Boolean = true,
    val quietHoursEnabled: Boolean = true,
)

data class AcademicYear(
    val id: Long = 0,
    val name: String,
    val semester: String,
    val sortOrder: Int = 0,
)

data class Subject(
    val id: Long = 0,
    val yearId: Long,
    val nameEn: String,
    val nameAr: String,
    val colorHex: Long,
    val iconName: String = "menu_book",
    val isDefault: Boolean = false,
)

data class Folder(
    val id: Long = 0,
    val subjectId: Long,
    val parentId: Long? = null,
    val name: String,
    val category: String = "lecture", // lecture, reference, summary
)

data class DocumentItem(
    val id: Long = 0,
    val subjectId: Long,
    val folderId: Long? = null,
    val title: String,
    val originalFileName: String,
    val mimeType: String,
    val documentType: DocumentType,
    val originalPath: String,
    val sourceUri: String? = null,
    val fileHash: String = "",
    val pageCount: Int = 0,
    val lastReadPage: Int = 0,
    val isFavorite: Boolean = false,
    val conversionNote: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

data class DocumentPage(
    val id: Long = 0,
    val documentId: Long,
    val pageIndex: Int,
    val widthPx: Int,
    val heightPx: Int,
    val cachedImagePath: String? = null,
    val extractedText: String = "",
    val hasEmbeddedImages: Boolean = false,
)

data class AnnotationItem(
    val id: Long = 0,
    val pageId: Long,
    val type: String, // explanation, image, text, shape, diagram
    val content: String,
    val xFraction: Float,
    val yFraction: Float,
    val widthFraction: Float,
    val heightFraction: Float,
    val rotationDeg: Float = 0f,
    val isSideMargin: Boolean = false,
    val metadataJson: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

data class InkStrokeRecord(
    val id: Long = 0,
    val pageId: Long,
    val serializedPayload: String,
    val toolType: String,
    val colorLong: Long,
    val brushSize: Float,
    val isSideMargin: Boolean = false,
    val audioAnchorId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

data class SideMarginConfig(
    val id: Long = 0,
    val pageId: Long,
    val isExpanded: Boolean = false,
    val widthDp: Float = 260f,
    val style: SideMarginStyle = SideMarginStyle.LINED,
)

data class AudioRecording(
    val id: Long = 0,
    val documentId: Long,
    val title: String,
    val filePath: String,
    val durationMs: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
)

data class AudioAnchor(
    val id: Long = 0,
    val recordingId: Long,
    val pageId: Long,
    val offsetMs: Long,
    val strokeGroupId: String,
    val createdAt: Long = System.currentTimeMillis(),
)

data class MedicalDiagram(
    val id: Long = 0,
    val explanationId: Long,
    val diagramType: String, // flowchart, pathway, labeled, classification
    val title: String,
    val svgContent: String?,
    val localImagePath: String? = null,
    val disclaimer: String = "رسم تخطيطي تعليمي مولّد بالذكاء الاصطناعي؛ راجعي الأطالس التشريحية المعتمدة للدقة المرجعية.",
)

data class AiExplanation(
    val id: Long = 0,
    val pageId: Long?,
    val subjectId: Long?,
    val documentTitle: String = "",
    val pageNumber: Int = 0,
    val selectedText: String,
    val medicalExplanationAr: String,
    val clinicalCorrelationAr: String,
    val certaintyNoteAr: String = "",
    val references: List<String> = emptyList(),
    val diagram: MedicalDiagram? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

data class SummaryNote(
    val id: Long = 0,
    val subjectId: Long,
    val explanationId: Long? = null,
    val title: String,
    val selectedExcerpt: String,
    val explanationBody: String,
    val clinicalCorrelation: String,
    val svgDiagram: String? = null,
    val documentTitle: String = "",
    val pageNumber: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
)

data class OcclusionRect(
    val id: String,
    val label: String,
    val left: Float,   // normalized 0..1
    val top: Float,
    val right: Float,
    val bottom: Float,
)

data class Flashcard(
    val id: Long = 0,
    val subjectId: Long,
    val documentId: Long? = null,
    val topic: String,
    val front: String,
    val back: String,
    val imagePath: String? = null,
    val occlusionRects: List<OcclusionRect> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
)

data class ReviewSchedule(
    val cardId: Long,
    val stability: Double = 0.0,
    val difficulty: Double = 0.0,
    val elapsedDays: Int = 0,
    val scheduledDays: Int = 0,
    val reps: Int = 0,
    val lapses: Int = 0,
    val state: CardState = CardState.NEW,
    val lastReviewAt: Long? = null,
    val dueAt: Long = System.currentTimeMillis(),
)

data class FlashcardWithSchedule(
    val card: Flashcard,
    val schedule: ReviewSchedule,
)

data class McqQuestion(
    val id: Long = 0,
    val subjectId: Long,
    val documentId: Long? = null,
    val vignette: String,
    val options: List<String>,
    val correctIndices: List<Int>,
    val correctExplanation: String,
    val distractorsExplanation: List<String>,
    val keyTakeaway: String,
    val sourceCitation: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

data class MorphologyPart(
    val text: String,
    val role: String, // Prefix, Root, Suffix
    val meaningAr: String,
)

data class DictionaryEntry(
    val termKey: String,
    val displayTerm: String,
    val translationAr: String,
    val pronunciation: String,
    val definitionAr: String,
    val parts: List<MorphologyPart>,
    val similarTerms: List<String>,
    val confidence: MorphologyConfidence,
    val category: String = "General",
)

data class SearchResult(
    val documentId: Long,
    val documentTitle: String,
    val pageId: Long,
    val pageIndex: Int,
    val snippet: String,
    val charOffset: Int,
    val source: String, // document_page, summary_note
)

data class RecentFileEntry(
    val document: DocumentItem,
    val subjectNameAr: String,
    val openedAt: Long,
)

data class StudyTask(
    val id: String,
    val title: String,
    val subjectName: String,
    val isCompleted: Boolean = false,
)

data class LabItem(
    val nameEn: String,
    val nameAr: String,
    val referenceRange: String,
    val unit: String,
    val clinicalNote: String,
)

data class LabPanel(
    val id: String,
    val titleEn: String,
    val titleAr: String,
    val items: List<LabItem>,
    val disclaimer: String,
)
