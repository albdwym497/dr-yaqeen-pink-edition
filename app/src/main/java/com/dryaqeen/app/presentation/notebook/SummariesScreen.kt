package com.dryaqeen.app.presentation.notebook

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.dryaqeen.app.domain.model.Flashcard
import com.dryaqeen.app.domain.model.Subject
import com.dryaqeen.app.domain.model.SummaryNote
import com.dryaqeen.app.domain.repository.AiRepository
import com.dryaqeen.app.domain.repository.FlashcardRepository
import com.dryaqeen.app.domain.repository.LibraryRepository
import com.dryaqeen.app.presentation.components.BidiMedicalText
import com.dryaqeen.app.presentation.components.SafeSvgDiagramView
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SummariesUiState(
    val subjects: List<Subject> = emptyList(),
    val selectedSubjectId: Long? = null,
    val summaries: List<SummaryNote> = emptyList(),
    val statusMessage: String? = null,
)

@HiltViewModel
class SummariesViewModel @Inject constructor(
    private val aiRepo: AiRepository,
    private val libraryRepo: LibraryRepository,
    private val flashcardRepo: FlashcardRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(SummariesUiState())
    val uiState: StateFlow<SummariesUiState> = _uiState.asStateFlow()
    private var subJob: Job? = null

    init {
        viewModelScope.launch {
            libraryRepo.observeSubjects().collect { list ->
                _uiState.update { it.copy(subjects = list) }
            }
        }
        selectSubject(null)
    }

    fun selectSubject(subjectId: Long?) {
        _uiState.update { it.copy(selectedSubjectId = subjectId) }
        subJob?.cancel()
        subJob = viewModelScope.launch {
            aiRepo.observeSummaries(subjectId).collect { list ->
                _uiState.update { it.copy(summaries = list) }
            }
        }
    }

    fun convertToFlashcard(summary: SummaryNote) {
        viewModelScope.launch {
            flashcardRepo.createCard(
                Flashcard(
                    subjectId = summary.subjectId,
                    topic = summary.title,
                    front = "اشرحي: ${summary.title}\n${summary.selectedExcerpt.take(180)}".trim(),
                    back = buildString {
                        append(summary.explanationBody)
                        if (summary.clinicalCorrelation.isNotBlank()) {
                            append("\n\nالربط السريري: ${summary.clinicalCorrelation}")
                        }
                    },
                ),
            )
            _uiState.update { it.copy(statusMessage = "تم إنشاء بطاقة تعليمية (FSRS) من الملخص بنقرة واحدة.") }
        }
    }

    fun deleteSummary(id: Long) {
        viewModelScope.launch { aiRepo.deleteSummary(id) }
    }

    fun clearMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }
}

@Composable
fun SummariesScreen(
    viewModel: SummariesViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let {
            snackbar.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(modifier = Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("دفتر الملخصات", style = MaterialTheme.typography.headlineMedium)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = state.selectedSubjectId == null,
                        onClick = { viewModel.selectSubject(null) },
                        label = { Text("كل المواد") },
                    )
                }
                items(state.subjects, key = { it.id }) { s ->
                    FilterChip(
                        selected = state.selectedSubjectId == s.id,
                        onClick = { viewModel.selectSubject(s.id) },
                        label = { Text(s.nameAr) },
                    )
                }
            }

            if (state.summaries.isEmpty()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Bookmark, contentDescription = null, modifier = Modifier.size(54.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("لا توجد ملخصات محفوظة بعد.", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "استخدمي أداة AI Point to Explain داخل قارئ المحاضرات واضغطي «حفظ بالملخصات».",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    items(state.summaries, key = { it.id }) { item ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        BidiMedicalText(text = item.title, style = MaterialTheme.typography.titleLarge)
                                        Text(
                                            "${item.documentTitle} · صفحة ${item.pageNumber}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    IconButton(onClick = { viewModel.deleteSummary(item.id) }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "حذف الملخص")
                                    }
                                }
                                if (item.selectedExcerpt.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        BidiMedicalText(
                                            text = item.selectedExcerpt,
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.padding(10.dp),
                                        )
                                    }
                                }
                                BidiMedicalText(text = item.explanationBody, style = MaterialTheme.typography.bodyLarge)
                                if (item.clinicalCorrelation.isNotBlank()) {
                                    HorizontalDivider()
                                    Text("الربط السريري:", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.secondary)
                                    BidiMedicalText(text = item.clinicalCorrelation, style = MaterialTheme.typography.bodyMedium)
                                }
                                item.svgDiagram?.takeIf { it.startsWith("<svg") }?.let { svg ->
                                    Spacer(Modifier.height(4.dp))
                                    SafeSvgDiagramView(rawSvg = svg)
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    OutlinedButton(onClick = { viewModel.convertToFlashcard(item) }) {
                                        Icon(Icons.Rounded.Style, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("تحويل لبطاقة تعليمية")
                                    }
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
