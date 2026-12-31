package com.dryaqeen.app.presentation.medicaltools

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.dryaqeen.app.core.common.AppResult
import com.dryaqeen.app.core.common.BidiTextUtils
import com.dryaqeen.app.data.local.MedicalReferenceData
import com.dryaqeen.app.domain.model.CalculatorResult
import com.dryaqeen.app.domain.model.MedicalCalculators
import com.dryaqeen.app.domain.model.MnemonicBuilder
import com.dryaqeen.app.domain.model.MnemonicResult
import com.dryaqeen.app.domain.repository.AiRepository
import com.dryaqeen.app.presentation.components.BidiMedicalText
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MedicalToolsUiState(
    val aiMnemonicText: String? = null,
    val offlineMnemonic: MnemonicResult? = null,
    val isAiBusy: Boolean = false,
    val aiError: String? = null,
)

@HiltViewModel
class MedicalToolsViewModel @Inject constructor(
    private val aiRepo: AiRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(MedicalToolsUiState())
    val uiState: StateFlow<MedicalToolsUiState> = _uiState.asStateFlow()

    fun buildOfflineMnemonic(title: String, rawLines: String, lang: String) {
        val items = rawLines.lines().map { it.trim().trimStart('-', '*', '•') }.filter { it.isNotEmpty() }
        val built = MnemonicBuilder.buildOfflineAcronym(title, items, lang)
        _uiState.update { it.copy(offlineMnemonic = built, aiError = null) }
    }

    fun generateAiMnemonic(title: String, rawLines: String, lang: String) {
        if (rawLines.isBlank()) return
        _uiState.update { it.copy(isAiBusy = true, aiError = null) }
        viewModelScope.launch {
            when (val res = aiRepo.generateMnemonic(title, rawLines, lang)) {
                is AppResult.Success -> _uiState.update { it.copy(isAiBusy = false, aiMnemonicText = res.value) }
                is AppResult.Error -> _uiState.update { it.copy(isAiBusy = false, aiError = res.messageAr) }
            }
        }
    }
}

@Composable
fun MedicalToolsScreen(
    viewModel: MedicalToolsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("المرجع المخبري", "الحاسبات الطبية", "صانع وسائل الحفظ (Mnemonics)")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
            Text("الأدوات والمرجع الطبي السريع", style = MaterialTheme.typography.headlineMedium)
            Text(
                "تعمل القيم المرجعية والحاسبات وصانع الاختصارات الأساسي بالكامل دون اتصال بالإنترنت.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TabRow(selectedTabIndex = selectedTab) {
            tabs.forEachIndexed { idx, label ->
                Tab(selected = selectedTab == idx, onClick = { selectedTab = idx }, text = { Text(label) })
            }
        }

        when (selectedTab) {
            0 -> LabReferenceTab()
            1 -> CalculatorsTab()
            2 -> MnemonicsTab(state, viewModel)
        }
    }
}

@Composable
private fun LabReferenceTab() {
    val panels = MedicalReferenceData.panels
    var selectedId by remember { mutableStateOf(panels.first().id) }
    val active = panels.first { it.id == selectedId }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(panels, key = { it.id }) { panel ->
                    FilterChip(
                        selected = panel.id == selectedId,
                        onClick = { selectedId = panel.id },
                        label = { Text(panel.titleAr) },
                    )
                }
            }
        }
        item {
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
                    Text(active.disclaimer, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        items(active.items) { item ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(BidiTextUtils.isolateLtr(item.nameEn), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(item.nameAr, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(10.dp)) {
                            Text(
                                BidiTextUtils.isolateLtr("${item.referenceRange} ${item.unit}"),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    BidiMedicalText(text = item.clinicalNote, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CalculatorsTab() {
    val calcNames = listOf("BMI", "CrCl", "eGFR", "Corrected Ca", "Anion Gap", "Osmolarity", "ABG")
    var selected by remember { mutableIntStateOf(0) }
    var result by remember { mutableStateOf<CalculatorResult?>(null) }

    // Shared inputs
    var v1 by remember { mutableStateOf("") }
    var v2 by remember { mutableStateOf("") }
    var v3 by remember { mutableStateOf("") }
    var v4 by remember { mutableStateOf("") }
    var isFemale by remember { mutableStateOf(true) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                calcNames.forEachIndexed { idx, name ->
                    FilterChip(
                        selected = selected == idx,
                        onClick = {
                            selected = idx
                            v1 = ""; v2 = ""; v3 = ""; v4 = ""
                            result = null
                        },
                        label = { Text(BidiTextUtils.isolateLtr(name)) },
                    )
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    when (selected) {
                        0 -> {
                            NumField(v1, { v1 = it }, "الوزن (kg)")
                            NumField(v2, { v2 = it }, "الطول (cm)")
                        }
                        1 -> {
                            NumField(v1, { v1 = it }, "العمر (years)")
                            NumField(v2, { v2 = it }, "الوزن (kg)")
                            NumField(v3, { v3 = it }, "Serum Creatinine (mg/dL)")
                            SexToggle(isFemale) { isFemale = it }
                        }
                        2 -> {
                            NumField(v1, { v1 = it }, "العمر (years ≥ 18)")
                            NumField(v2, { v2 = it }, "Serum Creatinine (mg/dL)")
                            SexToggle(isFemale) { isFemale = it }
                        }
                        3 -> {
                            NumField(v1, { v1 = it }, "Measured Ca (mg/dL)")
                            NumField(v2, { v2 = it }, "Albumin (g/dL)")
                        }
                        4 -> {
                            NumField(v1, { v1 = it }, "Na⁺ (mEq/L)")
                            NumField(v2, { v2 = it }, "Cl⁻ (mEq/L)")
                            NumField(v3, { v3 = it }, "HCO₃⁻ (mEq/L)")
                            NumField(v4, { v4 = it }, "Albumin (g/dL) — اختياري")
                        }
                        5 -> {
                            NumField(v1, { v1 = it }, "Na⁺ (mEq/L)")
                            NumField(v2, { v2 = it }, "Glucose (mg/dL)")
                            NumField(v3, { v3 = it }, "BUN (mg/dL)")
                        }
                        6 -> {
                            NumField(v1, { v1 = it }, "pH")
                            NumField(v2, { v2 = it }, "PaCO₂ (mmHg)")
                            NumField(v3, { v3 = it }, "HCO₃⁻ (mEq/L)")
                        }
                    }

                    Button(
                        onClick = {
                            val d1 = v1.toDoubleOrNull() ?: 0.0
                            val d2 = v2.toDoubleOrNull() ?: 0.0
                            val d3 = v3.toDoubleOrNull() ?: 0.0
                            val d4 = v4.toDoubleOrNull()
                            result = when (selected) {
                                0 -> MedicalCalculators.calculateBmi(d1, d2)
                                1 -> MedicalCalculators.calculateCreatinineClearance(d1, d2, d3, isFemale)
                                2 -> MedicalCalculators.calculateEgfrCkdEpi2021(d1, d2, isFemale)
                                3 -> MedicalCalculators.calculateCorrectedCalcium(d1, d2)
                                4 -> MedicalCalculators.calculateAnionGap(d1, d2, d3, d4)
                                5 -> MedicalCalculators.calculateSerumOsmolarity(d1, d2, d3)
                                6 -> MedicalCalculators.interpretAbg(d1, d2, d3)
                                else -> null
                            }
                        },
                    ) {
                        Icon(Icons.Rounded.Calculate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("احسبي الناتج")
                    }
                }
            }
        }

        result?.let { res ->
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(res.calculatorNameAr, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                        Text(
                            BidiTextUtils.isolateLtr("${res.valueText} ${res.unit}"),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        BidiMedicalText(text = res.interpretationAr, style = MaterialTheme.typography.titleMedium)
                        HorizontalDivider()
                        Text("الصيغة الرياضية: ${BidiTextUtils.isolateLtr(res.formula)}", style = MaterialTheme.typography.labelMedium)
                        BidiMedicalText(text = res.explanationAr, style = MaterialTheme.typography.bodyMedium)
                        Surface(color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f), shape = RoundedCornerShape(10.dp)) {
                            Text("تنبيه وقيود المعادلة: ${res.limitationsAr}", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(10.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MnemonicsTab(state: MedicalToolsUiState, viewModel: MedicalToolsViewModel) {
    var topic by remember { mutableStateOf("") }
    var itemsInput by remember { mutableStateOf("") }
    var lang by remember { mutableStateOf("en") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("تحويل القوائم الطويلة إلى وسائل حفظ دون إسقاط أي عنصر", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(value = topic, onValueChange = { topic = it }, label = { Text("اسم القائمة / الموضوع") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = itemsInput,
                        onValueChange = { itemsInput = it },
                        label = { Text("ضعي كل عنصر في سطر مستقل") },
                        minLines = 4,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = lang == "en", onClick = { lang = "en" }, label = { Text("English") })
                        FilterChip(selected = lang == "ar", onClick = { lang = "ar" }, label = { Text("العربية") })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { viewModel.buildOfflineMnemonic(topic, itemsInput, lang) }) {
                            Text("إنشاء فوري دون إنترنت")
                        }
                        OutlinedButton(enabled = !state.isAiBusy, onClick = { viewModel.generateAiMnemonic(topic, itemsInput, lang) }) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("تحسين بـ Gemini")
                        }
                    }
                }
            }
        }

        state.offlineMnemonic?.let { m ->
            item {
                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(m.title, style = MaterialTheme.typography.titleLarge)
                        Text(
                            BidiTextUtils.isolateLtr(m.acronym),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                        m.mappedItems.forEach { (letter, full) ->
                            BidiMedicalText(text = "• $letter ← $full", style = MaterialTheme.typography.bodyMedium)
                        }
                        Text("تم الحفاظ على جميع العناصر (${m.mappedItems.size}).", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                    }
                }
            }
        }

        state.aiMnemonicText?.let { raw ->
            item {
                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                    BidiMedicalText(text = raw, modifier = Modifier.padding(16.dp))
                }
            }
        }
        state.aiError?.let { err ->
            item {
                Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun NumField(value: String, onValue: (String) -> Unit, label: String) {
    OutlinedTextField(
        value = value,
        onValueChange = onValue,
        label = { Text(BidiTextUtils.formatMixedMedicalText(label)) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun SexToggle(isFemale: Boolean, onChange: (Boolean) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = isFemale, onClick = { onChange(true) }, label = { Text("أنثى") })
        FilterChip(selected = !isFemale, onClick = { onChange(false) }, label = { Text("ذكر") })
    }
}
