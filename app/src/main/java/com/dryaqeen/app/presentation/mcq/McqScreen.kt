package com.dryaqeen.app.presentation.mcq

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.dryaqeen.app.core.common.AppResult
import com.dryaqeen.app.domain.model.McqQuestion
import com.dryaqeen.app.domain.model.Subject
import com.dryaqeen.app.domain.repository.AiRepository
import com.dryaqeen.app.domain.repository.LibraryRepository
import com.dryaqeen.app.presentation.components.BidiMedicalText
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class McqUiState(
    val subjects: List<Subject> = emptyList(),
    val questions: List<McqQuestion> = emptyList(),
    val isGenerating: Boolean = false,
    val statusMessage: String? = null,
)

@HiltViewModel
class McqViewModel @Inject constructor(
    private val aiRepo: AiRepository,
    private val libraryRepo: LibraryRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(McqUiState())
    val uiState: StateFlow<McqUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            libraryRepo.observeSubjects().collect { list -> _uiState.update { it.copy(subjects = list) } }
        }
        viewModelScope.launch {
            aiRepo.observeMcqs().collect { list -> _uiState.update { it.copy(questions = list) } }
        }
    }

    fun generateFromExcerpt(excerpt: String, lectureTitle: String) {
        if (excerpt.trim().length < 25) {
            _uiState.update { it.copy(statusMessage = "أدخلي نصاً من المحاضرة لا يقل عن 25 حرفاً لتوليد أسئلة مرتبطة به.") }
            return
        }
        val subjectId = _uiState.value.subjects.firstOrNull()?.id ?: 1L
        _uiState.update { it.copy(isGenerating = true) }
        viewModelScope.launch {
            when (val res = aiRepo.generateClinicalMcqs(excerpt, subjectId, null, lectureTitle.ifBlank { "مقتطف محاضرة" }, count = 2)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(isGenerating = false, statusMessage = "تم توليد وحفظ ${res.value.size} سؤال سريري.")
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(isGenerating = false, statusMessage = res.messageAr)
                }
            }
        }
    }

    fun deleteQuestion(id: Long) {
        viewModelScope.launch { aiRepo.deleteMcq(id) }
    }

    fun clearMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }
}

@Composable
fun McqScreen(
    viewModel: McqViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var excerpt by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    val selectedAnswers = remember { mutableStateMapOf<Long, Int>() }

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let {
            snackbar.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Text("مولد الأسئلة السريرية (USMLE Style)", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "يُنشئ حالات سريرية من نص المحاضرة فقط (دون أسئلة عامة منفصلة) مع شرح كل خيار والمعلومة المستفادة.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it },
                            label = { Text("اسم المحاضرة / الموضوع") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = excerpt,
                            onValueChange = { excerpt = it },
                            label = { Text("الصقي مقتطفاً من المحاضرة لتوليد أسئلة سريرية منه") },
                            minLines = 3,
                            maxLines = 6,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Button(
                            enabled = !state.isGenerating,
                            onClick = { viewModel.generateFromExcerpt(excerpt, title) },
                        ) {
                            if (state.isGenerating) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                            } else {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(8.dp))
                            Text("توليد حالات سريرية عبر Gemini")
                        }
                    }
                }
            }

            if (state.questions.isEmpty()) {
                item {
                    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Rounded.Quiz, contentDescription = null, modifier = Modifier.size(44.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("لا توجد أسئلة محفوظة بعد.")
                        }
                    }
                }
            } else {
                items(state.questions, key = { it.id }) { q ->
                    val chosen = selectedAnswers[q.id]
                    val answered = chosen != null
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("حالة سريرية #${q.id}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                                IconButton(onClick = { viewModel.deleteQuestion(q.id) }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "حذف")
                                }
                            }
                            BidiMedicalText(text = q.vignette, style = MaterialTheme.typography.bodyLarge)
                            q.options.forEachIndexed { idx, opt ->
                                val isCorrect = idx in q.correctIndices
                                val isChosen = chosen == idx
                                val bg = when {
                                    answered && isCorrect -> Color(0xFFE5F2EC)
                                    answered && isChosen && !isCorrect -> Color(0xFFF9DDE6)
                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                }
                                val letter = ('A' + idx)
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = !answered) { selectedAnswers[q.id] = idx },
                                    shape = RoundedCornerShape(12.dp),
                                    color = bg,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text("$letter)", fontWeight = FontWeight.Bold)
                                        BidiMedicalText(text = opt, modifier = Modifier.weight(1f))
                                        if (answered && isCorrect) Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color(0xFF4E8572))
                                        if (answered && isChosen && !isCorrect) Icon(Icons.Rounded.Cancel, contentDescription = null, tint = Color(0xFFB53D62))
                                    }
                                }
                            }
                            if (answered) {
                                HorizontalDivider()
                                Text("التفسير:", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                                BidiMedicalText(text = q.correctExplanation, style = MaterialTheme.typography.bodyMedium)
                                if (q.distractorsExplanation.isNotEmpty()) {
                                    Text("لماذا الخيارات الأخرى غير صحيحة؟", style = MaterialTheme.typography.labelLarge)
                                    q.distractorsExplanation.forEachIndexed { idx, d ->
                                        if (d.isNotBlank()) {
                                            BidiMedicalText(text = "• ${'A' + idx}: $d", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                                if (q.keyTakeaway.isNotBlank()) {
                                    Surface(color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f), shape = RoundedCornerShape(10.dp)) {
                                        BidiMedicalText(
                                            text = "الخلاصة: ${q.keyTakeaway}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.padding(10.dp),
                                        )
                                    }
                                }
                                if (q.sourceCitation.isNotBlank()) {
                                    Text("المصدر: ${q.sourceCitation}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
        SnackbarHost(hostState = snackbar, modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }
}
