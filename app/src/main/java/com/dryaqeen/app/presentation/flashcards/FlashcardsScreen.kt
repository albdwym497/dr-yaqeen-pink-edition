package com.dryaqeen.app.presentation.flashcards

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.dryaqeen.app.core.common.FileStorageManager
import com.dryaqeen.app.domain.model.Flashcard
import com.dryaqeen.app.domain.model.FlashcardWithSchedule
import com.dryaqeen.app.domain.model.FsrsEngine
import com.dryaqeen.app.domain.model.OcclusionRect
import com.dryaqeen.app.domain.model.ReviewRating
import com.dryaqeen.app.domain.model.Subject
import com.dryaqeen.app.domain.repository.FlashcardRepository
import com.dryaqeen.app.domain.repository.LibraryRepository
import com.dryaqeen.app.presentation.components.BidiMedicalText
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import javax.inject.Inject

data class FlashcardsUiState(
    val subjects: List<Subject> = emptyList(),
    val allCards: List<FlashcardWithSchedule> = emptyList(),
    val dueCards: List<FlashcardWithSchedule> = emptyList(),
    val reviewingCard: FlashcardWithSchedule? = null,
    val showAnswer: Boolean = false,
    val isGeneratingAi: Boolean = false,
    val aiMessage: String? = null,
)

@HiltViewModel
class FlashcardsViewModel @Inject constructor(
    private val cardRepo: FlashcardRepository,
    private val libraryRepo: LibraryRepository,
    private val aiRepo: com.dryaqeen.app.domain.repository.AiRepository,
    val storage: FileStorageManager,
) : ViewModel() {
    private val _uiState = MutableStateFlow(FlashcardsUiState())
    val uiState: StateFlow<FlashcardsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            libraryRepo.observeSubjects().collect { list ->
                _uiState.update { it.copy(subjects = list) }
            }
        }
        viewModelScope.launch {
            cardRepo.observeAllCards().collect { list ->
                val now = System.currentTimeMillis()
                val due = list.filter { it.schedule.dueAt <= now }
                _uiState.update { it.copy(allCards = list, dueCards = due) }
            }
        }
    }

    fun startReviewSession() {
        val first = _uiState.value.dueCards.firstOrNull() ?: _uiState.value.allCards.firstOrNull()
        _uiState.update { it.copy(reviewingCard = first, showAnswer = false) }
    }

    fun revealAnswer() {
        _uiState.update { it.copy(showAnswer = true) }
    }

    fun submitRating(rating: ReviewRating) {
        val card = _uiState.value.reviewingCard ?: return
        viewModelScope.launch {
            cardRepo.reviewCard(card.card.id, rating)
            val remaining = _uiState.value.dueCards.filterNot { it.card.id == card.card.id }
            _uiState.update { it.copy(reviewingCard = remaining.firstOrNull(), showAnswer = false) }
        }
    }

    fun exitReview() {
        _uiState.update { it.copy(reviewingCard = null, showAnswer = false) }
    }

    fun createCard(
        subjectId: Long,
        topic: String,
        front: String,
        back: String,
        imagePath: String? = null,
        occlusions: List<OcclusionRect> = emptyList(),
    ) {
        if (front.isBlank() || back.isBlank()) return
        viewModelScope.launch {
            cardRepo.createCard(
                Flashcard(
                    subjectId = subjectId,
                    topic = topic.ifBlank { "مراجعة طبية" },
                    front = front.trim(),
                    back = back.trim(),
                    imagePath = imagePath,
                    occlusionRects = occlusions,
                ),
            )
        }
    }

    fun generateCardsWithAi(subjectId: Long, topic: String, sourceText: String, count: Int = 5) {
        if (sourceText.isBlank()) {
            _uiState.update { it.copy(aiMessage = "أدخلي نصاً أو مقتطفاً من المحاضرة لتوليد البطاقات.") }
            return
        }
        _uiState.update { it.copy(isGeneratingAi = true, aiMessage = null) }
        viewModelScope.launch {
            when (val res = aiRepo.generateFlashcards(sourceText, subjectId, topic.ifBlank { "مراجعة طبية" }, count)) {
                is com.dryaqeen.app.core.common.AppResult.Success -> {
                    res.value.forEach { cardRepo.createCard(it) }
                    _uiState.update {
                        it.copy(
                            isGeneratingAi = false,
                            aiMessage = "تم توليد وحفظ ${res.value.size} بطاقات تعليمية بنجاح.",
                        )
                    }
                }
                is com.dryaqeen.app.core.common.AppResult.Error -> {
                    _uiState.update { it.copy(isGeneratingAi = false, aiMessage = res.messageAr) }
                }
            }
        }
    }

    fun deleteCard(cardId: Long) {
        viewModelScope.launch { cardRepo.deleteCard(cardId) }
    }
}

@Composable
fun FlashcardsScreen(
    viewModel: FlashcardsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showCreateDialog by remember { mutableStateOf(false) }
    var showAiDialog by remember { mutableStateOf(false) }
    var aiTopic by remember { mutableStateOf("") }
    var aiSourceText by remember { mutableStateOf("") }
    var occlusionImagePath by remember { mutableStateOf<String?>(null) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                val out = viewModel.storage.newSnippetFile()
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(out).use { input.copyTo(it) }
                }
                occlusionImagePath = out.absolutePath
                showCreateDialog = true
            }
        }
    }

    val activeReview = state.reviewingCard
    if (activeReview != null) {
        ReviewSessionView(
            cardWithSchedule = activeReview,
            showAnswer = state.showAnswer,
            onReveal = { viewModel.revealAnswer() },
            onRate = { viewModel.submitRating(it) },
            onExit = { viewModel.exitReview() },
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("البطاقات التعليمية (FSRS)", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "المستحق اليوم: ${state.dueCards.size} · إجمالي البطاقات: ${state.allCards.size} · يدعم Image Occlusion",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    enabled = !state.isGeneratingAi,
                    onClick = { showAiDialog = true },
                ) {
                    Text(if (state.isGeneratingAi) "جاري التوليد..." else "توليد بـ Gemini")
                }
                OutlinedButton(onClick = { imagePicker.launch(arrayOf("image/*")) }) {
                    Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Image Occlusion")
                }
                OutlinedButton(onClick = {
                    occlusionImagePath = null
                    showCreateDialog = true
                }) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("بطاقة جديدة")
                }
                Button(
                    enabled = state.allCards.isNotEmpty(),
                    onClick = { viewModel.startReviewSession() },
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("بدء المراجعة")
                }
            }
        }

        state.aiMessage?.let { msg ->
            Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                Text(msg, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
            }
        }

        if (state.allCards.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Style, contentDescription = null, modifier = Modifier.size(54.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("لا توجد بطاقات تعليمية بعد.", style = MaterialTheme.typography.titleMedium)
                    Text("أنشئي بطاقة نصية أو بطاقة Image Occlusion أو ولّدي بطاقات بالذكاء الاصطناعي.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                items(state.allCards, key = { it.card.id }) { item ->
                    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                BidiMedicalText(text = item.card.front, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                                Text(
                                    "${item.card.topic} · المراجعات: ${item.schedule.reps} · الفاصل الحالي: ${item.schedule.scheduledDays} يوم" +
                                        if (item.card.occlusionRects.isNotEmpty()) " · ${item.card.occlusionRects.size} قناع" else "",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { viewModel.deleteCard(item.card.id) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "حذف")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAiDialog) {
        AlertDialog(
            onDismissRequest = { showAiDialog = false },
            title = { Text("توليد بطاقات تعليمية بـ Gemini") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = aiTopic,
                        onValueChange = { aiTopic = it },
                        label = { Text("الموضوع (مثال: Cardiac Physiology)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = aiSourceText,
                        onValueChange = { aiSourceText = it },
                        label = { Text("الصقي فقرة أو مقتطفاً من المحاضرة") },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = aiSourceText.isNotBlank() && !state.isGeneratingAi,
                    onClick = {
                        val subjectId = state.subjects.firstOrNull()?.id ?: 1L
                        viewModel.generateCardsWithAi(subjectId, aiTopic, aiSourceText, count = 5)
                        showAiDialog = false
                    },
                ) { Text("توليد وحفظ") }
            },
            dismissButton = { TextButton(onClick = { showAiDialog = false }) { Text("إلغاء") } },
        )
    }

    if (showCreateDialog) {
        CreateFlashcardDialog(
            subjects = state.subjects,
            imagePath = occlusionImagePath,
            onDismiss = { showCreateDialog = false },
            onCreate = { subjectId, topic, front, back, masks ->
                viewModel.createCard(subjectId, topic, front, back, occlusionImagePath, masks)
                showCreateDialog = false
            },
        )
    }
}

@Composable
private fun ReviewSessionView(
    cardWithSchedule: FlashcardWithSchedule,
    showAnswer: Boolean,
    onReveal: () -> Unit,
    onRate: (ReviewRating) -> Unit,
    onExit: () -> Unit,
) {
    val card = cardWithSchedule.card
    val bitmap = remember(card.imagePath) {
        card.imagePath?.takeIf { File(it).exists() }?.let { BitmapFactory.decodeFile(it) }
    }
    var revealedMasks by remember(card.id) { mutableStateOf<Set<String>>(emptySet()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("جلسة مراجعة FSRS — ${card.topic}", style = MaterialTheme.typography.titleLarge)
            TextButton(onClick = onExit) { Text("إنهاء الجلسة") }
        }

        Card(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                BidiMedicalText(text = card.front, style = MaterialTheme.typography.headlineSmall)

                if (bitmap != null) {
                    Box(modifier = Modifier.fillMaxWidth().height(260.dp)) {
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = "صورة البطاقة",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit,
                        )
                        if (card.occlusionRects.isNotEmpty()) {
                            Canvas(modifier = Modifier.fillMaxSize().clickable {
                                revealedMasks = if (revealedMasks.size == card.occlusionRects.size) emptySet()
                                else card.occlusionRects.map { it.id }.toSet()
                            }) {
                                card.occlusionRects.forEach { mask ->
                                    if (!showAnswer && mask.id !in revealedMasks) {
                                        drawRect(
                                            color = Color(0xFFD96B98),
                                            topLeft = Offset(mask.left * size.width, mask.top * size.height),
                                            size = Size((mask.right - mask.left) * size.width, (mask.bottom - mask.top) * size.height),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (showAnswer) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        BidiMedicalText(
                            text = card.back,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            }
        }

        if (!showAnswer) {
            Button(onClick = onReveal, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text("إظهار الإجابة", style = MaterialTheme.typography.titleMedium)
            }
        } else {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val buttonColors = mapOf(
                    ReviewRating.AGAIN to Color(0xFFB53D62),
                    ReviewRating.HARD to Color(0xFFC78494),
                    ReviewRating.GOOD to Color(0xFFD96B98),
                    ReviewRating.EASY to Color(0xFF5D9482),
                )
                ReviewRating.entries.forEach { rating ->
                    val preview = FsrsEngine.review(cardWithSchedule.schedule, rating)
                    val intervalLabel = if (preview.scheduledDays == 0) "دقائق" else "${preview.scheduledDays} يوم"
                    Button(
                        onClick = { onRate(rating) },
                        colors = ButtonDefaults.buttonColors(containerColor = buttonColors[rating] ?: MaterialTheme.colorScheme.primary),
                        modifier = Modifier.weight(1f).height(58.dp),
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(rating.labelAr, fontWeight = FontWeight.Bold)
                            Text(intervalLabel, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateFlashcardDialog(
    subjects: List<Subject>,
    imagePath: String?,
    onDismiss: () -> Unit,
    onCreate: (Long, String, String, String, List<OcclusionRect>) -> Unit,
) {
    var topic by remember { mutableStateOf("") }
    var front by remember { mutableStateOf("") }
    var back by remember { mutableStateOf("") }
    val masks = remember { mutableStateListOf<OcclusionRect>() }
    var dragStart by remember { mutableStateOf<Offset?>(null) }
    var dragEnd by remember { mutableStateOf<Offset?>(null) }
    var boxSize by remember { mutableStateOf(IntSize(1, 1)) }
    val bitmap = remember(imagePath) {
        imagePath?.takeIf { File(it).exists() }?.let { BitmapFactory.decodeFile(it) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (bitmap != null) "بطاقة Image Occlusion" else "إنشاء بطاقة تعليمية") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = topic, onValueChange = { topic = it }, label = { Text("الموضوع") }, singleLine = true)
                OutlinedTextField(value = front, onValueChange = { front = it }, label = { Text("السؤال / الواجهة") })
                OutlinedTextField(value = back, onValueChange = { back = it }, label = { Text("الإجابة") })
                if (bitmap != null) {
                    Text("اسحبي فوق الصورة لرسم مستطيل يخفي التسمية التشريحية (${masks.size} قناع):", style = MaterialTheme.typography.labelMedium)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                            .onSizeChanged { boxSize = it }
                            .pointerInput(Unit) {
                                detectDragGestures(
                                    onDragStart = { dragStart = it; dragEnd = it },
                                    onDrag = { change, _ -> dragEnd = change.position; change.consume() },
                                    onDragEnd = {
                                        val s = dragStart
                                        val e = dragEnd
                                        if (s != null && e != null && boxSize.width > 10 && boxSize.height > 10) {
                                            val left = minOf(s.x, e.x) / boxSize.width
                                            val right = maxOf(s.x, e.x) / boxSize.width
                                            val top = minOf(s.y, e.y) / boxSize.height
                                            val bottom = maxOf(s.y, e.y) / boxSize.height
                                            if (right - left > 0.04f && bottom - top > 0.04f) {
                                                masks += OcclusionRect(UUID.randomUUID().toString(), "تسمية ${masks.size + 1}", left, top, right, bottom)
                                            }
                                        }
                                        dragStart = null
                                        dragEnd = null
                                    },
                                )
                            },
                    ) {
                        Image(bitmap = bitmap.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            masks.forEach { m ->
                                drawRect(
                                    color = Color(0xCCD96B98),
                                    topLeft = Offset(m.left * size.width, m.top * size.height),
                                    size = Size((m.right - m.left) * size.width, (m.bottom - m.top) * size.height),
                                )
                            }
                            if (dragStart != null && dragEnd != null) {
                                drawRect(
                                    color = Color(0x66EFA6C2),
                                    topLeft = Offset(minOf(dragStart!!.x, dragEnd!!.x), minOf(dragStart!!.y, dragEnd!!.y)),
                                    size = Size(kotlin.math.abs(dragEnd!!.x - dragStart!!.x), kotlin.math.abs(dragEnd!!.y - dragStart!!.y)),
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val subj = subjects.firstOrNull()?.id ?: 1L
                onCreate(subj, topic, front.ifBlank { if (bitmap != null) "حددي الجزء المخفي في الصورة" else "" }, back, masks.toList())
            }) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } },
    )
}
