package com.dryaqeen.app.data.mapper

import com.dryaqeen.app.core.database.AcademicYearEntity
import com.dryaqeen.app.core.database.AiExplanationEntity
import com.dryaqeen.app.core.database.AnnotationEntity
import com.dryaqeen.app.core.database.AudioAnchorEntity
import com.dryaqeen.app.core.database.AudioRecordingEntity
import com.dryaqeen.app.core.database.DocumentEntity
import com.dryaqeen.app.core.database.DocumentPageEntity
import com.dryaqeen.app.core.database.FlashcardEntity
import com.dryaqeen.app.core.database.FolderEntity
import com.dryaqeen.app.core.database.InkStrokeEntity
import com.dryaqeen.app.core.database.McqQuestionEntity
import com.dryaqeen.app.core.database.MedicalDiagramEntity
import com.dryaqeen.app.core.database.MedicalDictionaryEntity
import com.dryaqeen.app.core.database.ReviewScheduleEntity
import com.dryaqeen.app.core.database.SideMarginEntity
import com.dryaqeen.app.core.database.SubjectEntity
import com.dryaqeen.app.core.database.SummaryEntity
import com.dryaqeen.app.data.local.PartDto
import com.dryaqeen.app.domain.model.AcademicYear
import com.dryaqeen.app.domain.model.AiExplanation
import com.dryaqeen.app.domain.model.AnnotationItem
import com.dryaqeen.app.domain.model.AudioAnchor
import com.dryaqeen.app.domain.model.AudioRecording
import com.dryaqeen.app.domain.model.CardState
import com.dryaqeen.app.domain.model.DictionaryEntry
import com.dryaqeen.app.domain.model.DocumentItem
import com.dryaqeen.app.domain.model.DocumentPage
import com.dryaqeen.app.domain.model.DocumentType
import com.dryaqeen.app.domain.model.Flashcard
import com.dryaqeen.app.domain.model.Folder
import com.dryaqeen.app.domain.model.InkStrokeRecord
import com.dryaqeen.app.domain.model.McqQuestion
import com.dryaqeen.app.domain.model.MedicalDiagram
import com.dryaqeen.app.domain.model.MorphologyConfidence
import com.dryaqeen.app.domain.model.MorphologyPart
import com.dryaqeen.app.domain.model.OcclusionRect
import com.dryaqeen.app.domain.model.ReviewSchedule
import com.dryaqeen.app.domain.model.SideMarginConfig
import com.dryaqeen.app.domain.model.SideMarginStyle
import com.dryaqeen.app.domain.model.Subject
import com.dryaqeen.app.domain.model.SummaryNote
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class OcclusionRectDto(
    val id: String,
    val label: String,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

private val mapperJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

fun AcademicYearEntity.toDomain() = AcademicYear(id, name, semester, sortOrder)
fun SubjectEntity.toDomain() = Subject(id, yearId, nameEn, nameAr, colorHex, iconName, isDefault)
fun FolderEntity.toDomain() = Folder(id, subjectId, parentId, name, category)

fun DocumentEntity.toDomain() = DocumentItem(
    id = id,
    subjectId = subjectId,
    folderId = folderId,
    title = title,
    originalFileName = originalFileName,
    mimeType = mimeType,
    documentType = runCatching { DocumentType.valueOf(documentType) }.getOrDefault(DocumentType.PDF),
    originalPath = originalPath,
    sourceUri = sourceUri,
    fileHash = fileHash,
    pageCount = pageCount,
    lastReadPage = lastReadPage,
    isFavorite = isFavorite,
    conversionNote = conversionNote,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun DocumentItem.toEntity() = DocumentEntity(
    id = id,
    subjectId = subjectId,
    folderId = folderId,
    title = title,
    originalFileName = originalFileName,
    mimeType = mimeType,
    documentType = documentType.name,
    originalPath = originalPath,
    sourceUri = sourceUri,
    fileHash = fileHash,
    pageCount = pageCount,
    lastReadPage = lastReadPage,
    isFavorite = isFavorite,
    conversionNote = conversionNote,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun DocumentPageEntity.toDomain() = DocumentPage(id, documentId, pageIndex, widthPx, heightPx, cachedImagePath, extractedText, hasEmbeddedImages)
fun DocumentPage.toEntity(docId: Long) = DocumentPageEntity(id, docId, pageIndex, widthPx, heightPx, cachedImagePath, extractedText, hasEmbeddedImages)

fun AnnotationEntity.toDomain() = AnnotationItem(id, pageId, type, content, xFraction, yFraction, widthFraction, heightFraction, rotationDeg, isSideMargin, metadataJson, createdAt)
fun AnnotationItem.toEntity() = AnnotationEntity(id, pageId, type, content, xFraction, yFraction, widthFraction, heightFraction, rotationDeg, isSideMargin, metadataJson, createdAt)

fun InkStrokeEntity.toDomain() = InkStrokeRecord(id, pageId, serializedPayload, toolType, colorLong, brushSize, isSideMargin, audioAnchorId, createdAt)
fun InkStrokeRecord.toEntity() = InkStrokeEntity(id, pageId, serializedPayload, toolType, colorLong, brushSize, isSideMargin, audioAnchorId, createdAt)

fun SideMarginEntity.toDomain() = SideMarginConfig(
    id = id,
    pageId = pageId,
    isExpanded = isExpanded,
    widthDp = widthDp,
    style = runCatching { SideMarginStyle.valueOf(style) }.getOrDefault(SideMarginStyle.LINED),
)

fun SideMarginConfig.toEntity() = SideMarginEntity(id, pageId, isExpanded, widthDp, style.name)

fun AudioRecordingEntity.toDomain() = AudioRecording(id, documentId, title, filePath, durationMs, createdAt)
fun AudioRecording.toEntity() = AudioRecordingEntity(id, documentId, title, filePath, durationMs, createdAt)

fun AudioAnchorEntity.toDomain() = AudioAnchor(id, recordingId, pageId, offsetMs, strokeGroupId, createdAt)
fun AudioAnchor.toEntity() = AudioAnchorEntity(id, recordingId, pageId, offsetMs, strokeGroupId, createdAt)

fun MedicalDiagramEntity.toDomain() = MedicalDiagram(id, explanationId, diagramType, title, svgContent, localImagePath, disclaimer)

fun AiExplanationEntity.toDomain(diagram: MedicalDiagram?) = AiExplanation(
    id = id,
    pageId = pageId,
    subjectId = subjectId,
    documentTitle = documentTitle,
    pageNumber = pageNumber,
    selectedText = selectedText,
    medicalExplanationAr = medicalExplanationAr,
    clinicalCorrelationAr = clinicalCorrelationAr,
    certaintyNoteAr = certaintyNoteAr,
    references = runCatching { mapperJson.decodeFromString<List<String>>(referencesJson) }.getOrDefault(emptyList()),
    diagram = diagram,
    createdAt = createdAt,
)

fun SummaryEntity.toDomain() = SummaryNote(id, subjectId, explanationId, title, selectedExcerpt, explanationBody, clinicalCorrelation, svgDiagram, documentTitle, pageNumber, createdAt)
fun SummaryNote.toEntity() = SummaryEntity(id, subjectId, explanationId, title, selectedExcerpt, explanationBody, clinicalCorrelation, svgDiagram, documentTitle, pageNumber, createdAt)

fun FlashcardEntity.toDomain() = Flashcard(
    id = id,
    subjectId = subjectId,
    documentId = documentId,
    topic = topic,
    front = front,
    back = back,
    imagePath = imagePath,
    occlusionRects = runCatching {
        mapperJson.decodeFromString<List<OcclusionRectDto>>(occlusionRectsJson)
            .map { OcclusionRect(it.id, it.label, it.left, it.top, it.right, it.bottom) }
    }.getOrDefault(emptyList()),
    createdAt = createdAt,
)

fun Flashcard.toEntity() = FlashcardEntity(
    id = id,
    subjectId = subjectId,
    documentId = documentId,
    topic = topic,
    front = front,
    back = back,
    imagePath = imagePath,
    occlusionRectsJson = mapperJson.encodeToString(
        occlusionRects.map { OcclusionRectDto(it.id, it.label, it.left, it.top, it.right, it.bottom) },
    ),
    createdAt = createdAt,
)

fun ReviewScheduleEntity.toDomain() = ReviewSchedule(
    cardId = cardId,
    stability = stability,
    difficulty = difficulty,
    elapsedDays = elapsedDays,
    scheduledDays = scheduledDays,
    reps = reps,
    lapses = lapses,
    state = CardState.entries.firstOrNull { it.code == state } ?: CardState.NEW,
    lastReviewAt = lastReviewAt,
    dueAt = dueAt,
)

fun ReviewSchedule.toEntity() = ReviewScheduleEntity(
    cardId = cardId,
    stability = stability,
    difficulty = difficulty,
    elapsedDays = elapsedDays,
    scheduledDays = scheduledDays,
    reps = reps,
    lapses = lapses,
    state = state.code,
    lastReviewAt = lastReviewAt,
    dueAt = dueAt,
)

fun McqQuestionEntity.toDomain() = McqQuestion(
    id = id,
    subjectId = subjectId,
    documentId = documentId,
    vignette = vignette,
    options = runCatching { mapperJson.decodeFromString<List<String>>(optionsJson) }.getOrDefault(emptyList()),
    correctIndices = runCatching { mapperJson.decodeFromString<List<Int>>(correctIndicesJson) }.getOrDefault(listOf(0)),
    correctExplanation = correctExplanation,
    distractorsExplanation = runCatching { mapperJson.decodeFromString<List<String>>(distractorsExplanationJson) }.getOrDefault(emptyList()),
    keyTakeaway = keyTakeaway,
    sourceCitation = sourceCitation,
    createdAt = createdAt,
)

fun McqQuestion.toEntity() = McqQuestionEntity(
    id = id,
    subjectId = subjectId,
    documentId = documentId,
    vignette = vignette,
    optionsJson = mapperJson.encodeToString(options),
    correctIndicesJson = mapperJson.encodeToString(correctIndices),
    correctExplanation = correctExplanation,
    distractorsExplanationJson = mapperJson.encodeToString(distractorsExplanation),
    keyTakeaway = keyTakeaway,
    sourceCitation = sourceCitation,
    createdAt = createdAt,
)

fun MedicalDictionaryEntity.toDomain() = DictionaryEntry(
    termKey = termKey,
    displayTerm = displayTerm,
    translationAr = translationAr,
    pronunciation = pronunciation,
    definitionAr = definitionAr,
    parts = runCatching {
        mapperJson.decodeFromString<List<PartDto>>(partsJson)
            .map { MorphologyPart(it.text, it.role, it.meaningAr) }
    }.getOrDefault(emptyList()),
    similarTerms = runCatching { mapperJson.decodeFromString<List<String>>(similarTermsJson) }.getOrDefault(emptyList()),
    confidence = runCatching { MorphologyConfidence.valueOf(confidence) }.getOrDefault(MorphologyConfidence.VERIFIED),
    category = category,
)

fun DictionaryEntry.toEntity() = MedicalDictionaryEntity(
    termKey = termKey.lowercase().trim(),
    displayTerm = displayTerm,
    translationAr = translationAr,
    pronunciation = pronunciation,
    definitionAr = definitionAr,
    partsJson = mapperJson.encodeToString(parts.map { PartDto(it.text, it.role, it.meaningAr) }),
    similarTermsJson = mapperJson.encodeToString(similarTerms),
    confidence = confidence.name,
    category = category,
)
