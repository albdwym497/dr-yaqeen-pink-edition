package com.dryaqeen.app.presentation.dictionary

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.dryaqeen.app.core.common.BidiTextUtils
import com.dryaqeen.app.domain.model.DictionaryEntry
import com.dryaqeen.app.domain.model.MorphologyAnalyzer
import com.dryaqeen.app.domain.model.MorphologyConfidence
import com.dryaqeen.app.domain.repository.DictionaryRepository
import com.dryaqeen.app.presentation.components.BidiMedicalText
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DictionaryUiState(
    val query: String = "",
    val entries: List<DictionaryEntry> = emptyList(),
    val analyzedResult: DictionaryEntry? = null,
)

@HiltViewModel
class DictionaryViewModel @Inject constructor(
    private val repo: DictionaryRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(DictionaryUiState())
    val uiState: StateFlow<DictionaryUiState> = _uiState.asStateFlow()
    private var queryJob: Job? = null

    init {
        onQueryChange("")
    }

    fun onQueryChange(q: String) {
        _uiState.update { it.copy(query = q) }
        queryJob?.cancel()
        queryJob = viewModelScope.launch {
            repo.observeEntries(q).collect { list ->
                val heuristic = if (list.isEmpty() && q.trim().length >= 5) {
                    val (parts, conf) = MorphologyAnalyzer.analyzeHeuristic(q)
                    if (conf != MorphologyConfidence.UNKNOWN) {
                        DictionaryEntry(
                            termKey = q.lowercase().trim(),
                            displayTerm = q.trim(),
                            translationAr = "تحليل استدلالي لمصطلح غير مفهرس",
                            pronunciation = "",
                            definitionAr = "لم يُعثر على تعريف مؤكد محلياً؛ تم عرض تفكيك لغوي تقريبي لتمييزه بوضوح عن الإدخالات الموثّقة.",
                            parts = parts,
                            similarTerms = emptyList(),
                            confidence = conf,
                        )
                    } else null
                } else null
                _uiState.update { it.copy(entries = list, analyzedResult = heuristic) }
            }
        }
    }

    fun addCustomTerm(term: String, translationAr: String, definitionAr: String) {
        if (term.isBlank() || translationAr.isBlank()) return
        val (parts, conf) = MorphologyAnalyzer.analyzeHeuristic(term)
        viewModelScope.launch {
            repo.addOrUpdateEntry(
                DictionaryEntry(
                    termKey = term.trim().lowercase(),
                    displayTerm = term.trim(),
                    translationAr = translationAr.trim(),
                    pronunciation = "",
                    definitionAr = definitionAr.trim(),
                    parts = parts,
                    similarTerms = emptyList(),
                    confidence = if (parts.isEmpty()) MorphologyConfidence.UNKNOWN else conf,
                    category = "Custom",
                ),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DictionaryScreen(
    viewModel: DictionaryViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showAddDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text("القاموس الطبي الذكي (دون إنترنت)", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "يميّز بوضوح بين التفكيك اللغوي الموثّق (Prefix / Root / Suffix) والتقريبي",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OutlinedButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("إضافة مصطلح")
            }
        }

        OutlinedTextField(
            value = state.query,
            onValueChange = { viewModel.onQueryChange(it) },
            placeholder = { Text("ابحثي بمصطلح إنجليزي أو عربي (مثل Pericarditis, Hypokalemia)…") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            state.analyzedResult?.let { heuristic ->
                item {
                    DictionaryCard(heuristic)
                }
            }
            items(state.entries, key = { it.termKey }) { entry ->
                DictionaryCard(entry)
            }
        }
    }

    if (showAddDialog) {
        var term by remember { mutableStateOf("") }
        var ar by remember { mutableStateOf("") }
        var def by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("إضافة مصطلح للقاموس المحلي") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = term, onValueChange = { term = it }, label = { Text("English Term") }, singleLine = true)
                    OutlinedTextField(value = ar, onValueChange = { ar = it }, label = { Text("الترجمة العربية") }, singleLine = true)
                    OutlinedTextField(value = def, onValueChange = { def = it }, label = { Text("التعريف الطبي") }, minLines = 2)
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.addCustomTerm(term, ar, def)
                    showAddDialog = false
                }) { Text("حفظ") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("إلغاء") } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DictionaryCard(entry: DictionaryEntry) {
    val isVerified = entry.confidence == MorphologyConfidence.VERIFIED
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = BidiTextUtils.isolateLtr(entry.displayTerm),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(entry.translationAr, style = MaterialTheme.typography.titleMedium)
                }
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (isVerified) Color(0xFFE5F2EC) else MaterialTheme.colorScheme.tertiaryContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            if (isVerified) Icons.Rounded.Verified else Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = if (isVerified) Color(0xFF4E8572) else Color(0xFF9B6B7C),
                        )
                        Text(
                            entry.confidence.labelAr,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF49313D),
                        )
                    }
                }
            }

            if (entry.pronunciation.isNotBlank()) {
                Text(
                    "النطق: ${BidiTextUtils.isolateLtr(entry.pronunciation)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            BidiMedicalText(text = entry.definitionAr, style = MaterialTheme.typography.bodyMedium)

            if (entry.parts.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    entry.parts.forEach { part ->
                        val bg = when (part.role) {
                            "Prefix" -> Color(0xFFFCE8F0)
                            "Root" -> Color(0xFFF5D8E4)
                            else -> Color(0xFFF4E4E8)
                        }
                        Surface(shape = RoundedCornerShape(10.dp), color = bg) {
                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                Text(
                                    BidiTextUtils.isolateLtr("${part.text} (${part.role})"),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color(0xFF49313D),
                                )
                                Text(part.meaningAr, style = MaterialTheme.typography.labelMedium, color = Color(0xFF9B7788))
                            }
                        }
                    }
                }
            }

            if (entry.similarTerms.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    entry.similarTerms.forEach { sim ->
                        AssistChip(onClick = {}, label = { Text(BidiTextUtils.isolateLtr(sim), style = MaterialTheme.typography.labelMedium) })
                    }
                }
            }
        }
    }
}
