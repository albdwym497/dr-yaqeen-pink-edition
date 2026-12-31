package com.dryaqeen.app.core.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "user_settings")
data class UserSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val themeMode: String = "LIGHT",
    val nightModeIntensity: Float = 0.85f,
    val nightModePreset: String = "ORIGINAL",
    val inputPolicy: String = "STYLUS_DRAW_FINGER_PAN",
    val shapeSnapEnabled: Boolean = true,
    val aiModel: String = com.dryaqeen.app.core.ai.GeminiConfig.DEFAULT_PRIMARY_MODEL,
    val aiConnectionMode: String = "BYOK_DIRECT",
    val proxyBaseUrl: String = "",
    val preferredLanguage: String = "ar",
    val defaultBrushColor: Long = 0xFF49313DL,
    val defaultBrushSize: Float = 4.5f,
)

@Entity(tableName = "academic_years")
data class AcademicYearEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val semester: String,
    val sortOrder: Int = 0,
)

@Entity(
    tableName = "subjects",
    foreignKeys = [
        ForeignKey(
            entity = AcademicYearEntity::class,
            parentColumns = ["id"],
            childColumns = ["year_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("year_id")],
)
data class SubjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "year_id") val yearId: Long,
    val nameEn: String,
    val nameAr: String,
    val colorHex: Long,
    val iconName: String = "menu_book",
    val isDefault: Boolean = false,
)

@Entity(
    tableName = "folders",
    foreignKeys = [
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["subject_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("subject_id"), Index("parent_id")],
)
data class FolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "subject_id") val subjectId: Long,
    @ColumnInfo(name = "parent_id") val parentId: Long? = null,
    val name: String,
    val category: String = "lecture",
)

@Entity(
    tableName = "documents",
    foreignKeys = [
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["subject_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = FolderEntity::class,
            parentColumns = ["id"],
            childColumns = ["folder_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("subject_id"), Index("folder_id"), Index("file_hash")],
)
data class DocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "subject_id") val subjectId: Long,
    @ColumnInfo(name = "folder_id") val folderId: Long? = null,
    val title: String,
    val originalFileName: String,
    val mimeType: String,
    val documentType: String,
    val originalPath: String,
    val sourceUri: String? = null,
    @ColumnInfo(name = "file_hash") val fileHash: String = "",
    val pageCount: Int = 0,
    val lastReadPage: Int = 0,
    val isFavorite: Boolean = false,
    val conversionNote: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "document_pages",
    foreignKeys = [
        ForeignKey(
            entity = DocumentEntity::class,
            parentColumns = ["id"],
            childColumns = ["document_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["document_id", "page_index"], unique = true)],
)
data class DocumentPageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "document_id") val documentId: Long,
    @ColumnInfo(name = "page_index") val pageIndex: Int,
    val widthPx: Int,
    val heightPx: Int,
    val cachedImagePath: String? = null,
    val extractedText: String = "",
    val hasEmbeddedImages: Boolean = false,
)

@Entity(
    tableName = "annotations",
    foreignKeys = [
        ForeignKey(
            entity = DocumentPageEntity::class,
            parentColumns = ["id"],
            childColumns = ["page_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("page_id")],
)
data class AnnotationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "page_id") val pageId: Long,
    val type: String,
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

@Entity(
    tableName = "ink_strokes",
    foreignKeys = [
        ForeignKey(
            entity = DocumentPageEntity::class,
            parentColumns = ["id"],
            childColumns = ["page_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("page_id"), Index("audio_anchor_id"), Index("is_side_margin")],
)
data class InkStrokeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "page_id") val pageId: Long,
    val serializedPayload: String,
    val toolType: String,
    val colorLong: Long,
    val brushSize: Float,
    @ColumnInfo(name = "is_side_margin") val isSideMargin: Boolean = false,
    @ColumnInfo(name = "audio_anchor_id") val audioAnchorId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "side_margins",
    foreignKeys = [
        ForeignKey(
            entity = DocumentPageEntity::class,
            parentColumns = ["id"],
            childColumns = ["page_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["page_id"], unique = true)],
)
data class SideMarginEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "page_id") val pageId: Long,
    val isExpanded: Boolean = false,
    val widthDp: Float = 260f,
    val style: String = "LINED",
)

@Entity(
    tableName = "audio_recordings",
    foreignKeys = [
        ForeignKey(
            entity = DocumentEntity::class,
            parentColumns = ["id"],
            childColumns = ["document_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("document_id")],
)
data class AudioRecordingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "document_id") val documentId: Long,
    val title: String,
    val filePath: String,
    val durationMs: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "audio_anchors",
    foreignKeys = [
        ForeignKey(
            entity = AudioRecordingEntity::class,
            parentColumns = ["id"],
            childColumns = ["recording_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = DocumentPageEntity::class,
            parentColumns = ["id"],
            childColumns = ["page_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("recording_id"), Index("page_id")],
)
data class AudioAnchorEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "recording_id") val recordingId: Long,
    @ColumnInfo(name = "page_id") val pageId: Long,
    val offsetMs: Long,
    val strokeGroupId: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "ai_explanations",
    foreignKeys = [
        ForeignKey(
            entity = DocumentPageEntity::class,
            parentColumns = ["id"],
            childColumns = ["page_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("page_id"), Index("subject_id")],
)
data class AiExplanationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "page_id") val pageId: Long?,
    @ColumnInfo(name = "subject_id") val subjectId: Long?,
    val documentTitle: String,
    val pageNumber: Int,
    val selectedText: String,
    val medicalExplanationAr: String,
    val clinicalCorrelationAr: String,
    val certaintyNoteAr: String,
    val referencesJson: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "medical_diagrams",
    foreignKeys = [
        ForeignKey(
            entity = AiExplanationEntity::class,
            parentColumns = ["id"],
            childColumns = ["explanation_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("explanation_id")],
)
data class MedicalDiagramEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "explanation_id") val explanationId: Long,
    val diagramType: String,
    val title: String,
    val svgContent: String?,
    val localImagePath: String?,
    val disclaimer: String,
)

@Entity(
    tableName = "summaries",
    foreignKeys = [
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["subject_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("subject_id"), Index("explanation_id")],
)
data class SummaryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "subject_id") val subjectId: Long,
    @ColumnInfo(name = "explanation_id") val explanationId: Long? = null,
    val title: String,
    val selectedExcerpt: String,
    val explanationBody: String,
    val clinicalCorrelation: String,
    val svgDiagram: String? = null,
    val documentTitle: String = "",
    val pageNumber: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "flashcards",
    foreignKeys = [
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["subject_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("subject_id"), Index("document_id")],
)
data class FlashcardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "subject_id") val subjectId: Long,
    @ColumnInfo(name = "document_id") val documentId: Long? = null,
    val topic: String,
    val front: String,
    val back: String,
    val imagePath: String? = null,
    val occlusionRectsJson: String = "[]",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "review_schedules",
    foreignKeys = [
        ForeignKey(
            entity = FlashcardEntity::class,
            parentColumns = ["id"],
            childColumns = ["card_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("due_at")],
)
data class ReviewScheduleEntity(
    @PrimaryKey @ColumnInfo(name = "card_id") val cardId: Long,
    val stability: Double = 0.0,
    val difficulty: Double = 0.0,
    val elapsedDays: Int = 0,
    val scheduledDays: Int = 0,
    val reps: Int = 0,
    val lapses: Int = 0,
    val state: Int = 0,
    val lastReviewAt: Long? = null,
    @ColumnInfo(name = "due_at") val dueAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "mcq_questions",
    foreignKeys = [
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["subject_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("subject_id"), Index("document_id")],
)
data class McqQuestionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "subject_id") val subjectId: Long,
    @ColumnInfo(name = "document_id") val documentId: Long? = null,
    val vignette: String,
    val optionsJson: String,
    val correctIndicesJson: String,
    val correctExplanation: String,
    val distractorsExplanationJson: String,
    val keyTakeaway: String,
    val sourceCitation: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "medical_dictionary",
    indices = [Index("display_term")],
)
data class MedicalDictionaryEntity(
    @PrimaryKey @ColumnInfo(name = "term_key") val termKey: String,
    @ColumnInfo(name = "display_term") val displayTerm: String,
    val translationAr: String,
    val pronunciation: String,
    val definitionAr: String,
    val partsJson: String,
    val similarTermsJson: String,
    val confidence: String,
    val category: String = "General",
)

@Entity(
    tableName = "recent_files",
    foreignKeys = [
        ForeignKey(
            entity = DocumentEntity::class,
            parentColumns = ["id"],
            childColumns = ["document_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("opened_at")],
)
data class RecentFileEntity(
    @PrimaryKey @ColumnInfo(name = "document_id") val documentId: Long,
    @ColumnInfo(name = "opened_at") val openedAt: Long,
)
