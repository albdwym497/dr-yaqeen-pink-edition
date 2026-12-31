package com.dryaqeen.app.presentation.medicalstudio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Biotech
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.dryaqeen.app.domain.model.DocumentItem
import com.dryaqeen.app.domain.model.LectureProgress
import com.dryaqeen.app.domain.model.SmartStudyRecall
import com.dryaqeen.app.domain.repository.AiRepository
import com.dryaqeen.app.domain.repository.AssistantRepository
import com.dryaqeen.app.domain.repository.LibraryRepository
import com.dryaqeen.app.presentation.components.BidiMedicalText
import com.dryaqeen.app.presentation.theme.DeepRose
import com.dryaqeen.app.presentation.theme.DustyRose
import com.dryaqeen.app.presentation.theme.Flip3DCard
import com.dryaqeen.app.presentation.theme.Interactive3DBeatingHeart
import com.dryaqeen.app.presentation.theme.Interactive3DBrainNetwork
import com.dryaqeen.app.presentation.theme.Interactive3DDnaHelix
import com.dryaqeen.app.presentation.theme.Pink3DBackdrop
import com.dryaqeen.app.presentation.theme.Pink3DButton
import com.dryaqeen.app.presentation.theme.Pink3DCard
import com.dryaqeen.app.presentation.theme.Pink3DProgressBar
import com.dryaqeen.app.presentation.theme.RoseGold
import com.dryaqeen.app.presentation.theme.RoseSuccess
import com.dryaqeen.app.presentation.theme.UltimateBadgePill
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class MedicalStudioTool(
    val titleAr: String,
    val badgeAr: String,
    val offlineCapable: Boolean,
) {
    ANATOMY_EXPLORER("مستكشف 3D للتشريح", "3D تفاعلي", true),
    DRUG_CARDS("بطاقات الأدوية 3D", "تفاعلي", true),
    DAILY_RECALL("استرجاع يومي + Cloze", "بدون إنترنت", true),
    WEAK_TOPICS("الموضوعات الضعيفة", "تحليل فعلي", true),
    EXPLAIN_STEP("شرح تدريجي", "Gemini", false),
    SOCRATIC_TUTOR("المعلّم السقراطي", "Gemini", false),
    CLINICAL_CASE("حالة سريرية", "Gemini", false),
    DDX_COMPARE("التشخيص التفريقي", "Gemini", false),
    HISTOLOGY("مستكشف الهستولوجي", "Gemini", false),
    PATHWAY_BUILDER("باني المسارات", "Gemini", false),
    MEMORY_PALACE("قصر الذاكرة", "Gemini", false),
    EXAM_SIM("محاكاة اختبار", "Gemini", false),
}

private data class DrugLearningSample(
    val name: String,
    val drugClass: String,
    val mechanism: String,
    val indications: String,
    val adverseEffects: String,
    val contraindications: String,
)

private val referenceDrugCards = listOf(
    DrugLearningSample(
        name = "Metformin",
        drugClass = "Biguanide",
        mechanism = "يقلل إنتاج الجلوكوز الكبدي (Gluconeogenesis) عبر تنشيط AMPK ويزيد حساسية الأنسجة للأنسولين.",
        indications = "خط العلاج الأول غالباً في داء السكري من النوع الثاني (Type 2 DM).",
        adverseEffects = "اضطرابات هضمية، نقص فيتامين B12، وخطر نادر للحماض اللاكتيكي (Lactic Acidosis).",
        contraindications = "القصور الكلوي الشديد (eGFR < 30 mL/min/1.73m²)، الحماض الاستقلابي الحاد.",
    ),
    DrugLearningSample(
        name = "Propranolol",
        drugClass = "Non-selective Beta-Blocker",
        mechanism = "يثبط مستقبلات β1 وβ2 بشكل تنافسي فيقلل معدل ضربات القلب والنتاج القلبي وتثبيط الرينين.",
        indications = "الرجفان الأساسي، الوقاية من الصداع النصفي، فرط نشاط الغدة الدرقية (للسيطرة على الأعراض).",
        adverseEffects = "بطء القلب، تعب، تشنج قصبي، وقد يُخفي أعراض هبوط السكر ما عدا التعرق.",
        contraindications = "الربو القصبي، الحصار الأذيني البطيني من الدرجة الثانية أو الثالثة.",
    ),
    DrugLearningSample(
        name = "Amoxicillin",
        drugClass = "Aminopenicillin",
        mechanism = "يرتبط ببروتينات ربط البنسلين (PBPs) فيمنع بناء جدار الخلية البكتيرية (Bactericidal).",
        indications = "التهابات الأذن الوسطى والجيوب، بعض التهابات الجهاز التنفسي، وبروتوكولات H. pylori.",
        adverseEffects = "حساسية (طفح/تأق)، إسهال، واضطرابات هضمية.",
        contraindications = "سوابق تحسس شديد للبنسلينات (IgE-mediated anaphylaxis).",
    ),
    DrugLearningSample(
        name = "Furosemide",
        drugClass = "Loop Diuretic (Sulfonamide)",
        mechanism = "يثبط ناقل Na⁺-K⁺-2Cl⁻ في الفرع الصاعد السميك لعروة هنلي (Thick Ascending Limb).",
        indications = "الوذمة الرئوية الحادة، فشل القلب الاحتقاني، الوذمات الشديدة.",
        adverseEffects = "نقص بوتاسيوم الدم، نقص مغنيسيوم، سمية سمعية عند الجرعات العالية، ارتفاع حمض اليوريك.",
        contraindications = "انقطاع البول التام (Anuria)، الحساسية الشديدة للسلفوناميدات (مع التقييم السريري).",
    ),
)

data class MedicalStudioUiState(
    val isLoading: Boolean = false,
    val aiOutput: String? = null,
    val aiError: String? = null,
    val weakLectures: List<Pair<DocumentItem, LectureProgress>> = emptyList(),
)

@HiltViewModel
class MedicalStudioViewModel @Inject constructor(
    private val aiRepo: AiRepository,
    private val libraryRepo: LibraryRepository,
    private val assistantRepo: AssistantRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MedicalStudioUiState())
    val uiState: StateFlow<MedicalStudioUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                libraryRepo.observeDocuments(),
                assistantRepo.observeIncompleteLectures(),
            ) { docs, incomplete ->
                val map = docs.associateBy { it.id }
                incomplete.mapNotNull { prog -> map[prog.documentId]?.let { it to prog } }
                    .sortedBy { it.second.progressPercent }
            }.collect { pairs ->
                _uiState.update { it.copy(weakLectures = pairs) }
            }
        }
    }

    fun runTool(tool: MedicalStudioTool, topic: String) {
        val clean = topic.trim()
        if (clean.isEmpty()) {
            _uiState.update { it.copy(aiError = "اكتبي الموضوع أو المصطلح الطبي أولاً.") }
            return
        }
        val sys = "You are Dr. Yaqeen's educational medical tutor. Reply clearly in Arabic while preserving exact English medical terminology. Always add a concise reminder that AI output is educational and must be verified against standard medical references or clinical instructors. Never issue personalized patient diagnoses or prescriptions."
        val user = when (tool) {
            MedicalStudioTool.EXPLAIN_STEP -> "اشرح هذا الموضوع تدريجياً من الأساسيات إلى الفهم العميق على 3 مستويات: $clean"
            MedicalStudioTool.SOCRATIC_TUTOR -> "تصرّف كمعلّم سقراطي حول الموضوع التالي: $clean. لا تعطِ الإجابة الكاملة مباشرة، بل اطرح 3 أسئلة متدرجة تقود الطالبة لاكتشاف الفكرة مع تلميح بسيط لكل سؤال."
            MedicalStudioTool.CLINICAL_CASE -> "أنشئ حالة سريرية تعليمية قصيرة (Clinical Vignette) تتعلق بـ: $clean، ثم وضّح طريقة التفكير السريري خطوة بخطوة مع التأكيد أنها للتدريب التعليمي."
            MedicalStudioTool.DDX_COMPARE -> "قدّم مقارنة تعليمية منظمة للتشخيص التفريقي (Differential Diagnosis) بين العناصر المذكورة أو المرتبطة بـ: $clean، في نقاط واضحة للفروقات الرئيسية."
            MedicalStudioTool.HISTOLOGY -> "اشرح أهم السمات المجهرية (Histology features) والصبغات الشائعة وعلاقتها بالوظيفة أو المرض لـ: $clean."
            MedicalStudioTool.PATHWAY_BUILDER -> "ابنِ مساراً فسيولوجياً أو كيميائياً حيوياً متسلسلاً باستخدام أسهم نصية واضحة لـ: $clean، مع تحديد الخطوة المحددة للمعدل (Rate-limiting step) والمنظمات."
            MedicalStudioTool.MEMORY_PALACE -> "صمّم قصر ذاكرة بصري (Memory Palace) واختصاراً تعليمياً مبتكراً لحفظ كل عناصر: $clean دون حذف أي عنصر مهم."
            MedicalStudioTool.EXAM_SIM -> "أنشئ اختبار محاكاة تعليمي قصير (3 أسئلة متعددة الخيارات USMLE-style) مع تصحيح مفصل وملاحظة لماذا الخيارات الأخرى خاطئة حول: $clean."
            else -> "اشرح هذا الموضوع الطبي بوضوح: $clean"
        }

        _uiState.update { it.copy(isLoading = true, aiError = null, aiOutput = null) }
        viewModelScope.launch {
            when (val res = aiRepo.runLearningPrompt(sys, user)) {
                is AppResult.Success -> _uiState.update { it.copy(isLoading = false, aiOutput = res.value) }
                is AppResult.Error -> _uiState.update { it.copy(isLoading = false, aiError = res.messageAr) }
            }
        }
    }

    fun clearOutput() {
        _uiState.update { it.copy(aiOutput = null, aiError = null) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun YaqeenMedicalEngineScreen(
    onOpenReader: (Long, Int) -> Unit = { _, _ -> },
    onOpenMcq: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    viewModel: MedicalStudioViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var activeTool by remember { mutableStateOf(MedicalStudioTool.ANATOMY_EXPLORER) }
    var activeModel3D by remember { mutableIntStateOf(0) }
    var topicInput by remember { mutableStateOf("") }
    var recallInput by remember { mutableStateOf("Mitochondria generate ATP via oxidative phosphorylation across the inner membrane using the electron transport chain.") }
    var showAnswers by remember { mutableStateOf(false) }

    Pink3DBackdrop {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Pink3DCard(glassmorphic = true, elevationDp = 10.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        UltimateBadgePill("YAQEEN MEDICAL LEARNING ENGINE · 12 أداة")
                        Text("استوديو الفهم والحفظ الطبي", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "أدوات تفاعلية ثلاثية الأبعاد ومراجعة ذكية بدون إنترنت، بالإضافة إلى مدرّس Gemini السريري. جميع المخرجات التعليمية تُراجع دائماً مع المراجع الطبية المعتمدة.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // 12-Tool Selector Grid
            item {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MedicalStudioTool.entries.forEach { tool ->
                        FilterChip(
                            selected = activeTool == tool,
                            onClick = {
                                activeTool = tool
                                viewModel.clearOutput()
                            },
                            label = { Text("${tool.titleAr} · ${tool.badgeAr}") },
                        )
                    }
                }
            }

            // Tool Body
            when (activeTool) {
                MedicalStudioTool.ANATOMY_EXPLORER -> item {
                    Pink3DCard(elevationDp = 10.dp, accentColor = DeepRose) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text("مستكشف المجسمات التفاعلية 3D", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = activeModel3D == 0, onClick = { activeModel3D = 0 }, label = { Text("القلب النابض") })
                                FilterChip(selected = activeModel3D == 1, onClick = { activeModel3D = 1 }, label = { Text("الشبكة الدماغية") })
                                FilterChip(selected = activeModel3D == 2, onClick = { activeModel3D = 2 }, label = { Text("DNA") })
                            }
                            when (activeModel3D) {
                                0 -> Interactive3DBeatingHeart(size = 220.dp)
                                1 -> Interactive3DBrainNetwork(size = 220.dp)
                                else -> Interactive3DDnaHelix(size = 220.dp)
                            }
                            Text(
                                when (activeModel3D) {
                                    0 -> "اسحبي بإصبعك لتدوير القلب، واضغطي عليه لتحفيز نبضة Lub-Dub فسيولوجية."
                                    1 -> "اسحبي للتدوير: تمثيل شبكي ثلاثي الأبعاد للمشابك بين نصفي الكرة المخية."
                                    else -> "اسحبي لتدوير الحلزون المزدوج DNA بترتيب عمق Z حقيقي."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                "تنويه: نماذج تفاعلية مبنية بالعرض الرياضي الثلاثي الأبعاد للتوضيح التعليمي وليست أطالس تشريحية مرجعية دقيقة.",
                                style = MaterialTheme.typography.labelSmall,
                                color = DustyRose,
                            )
                        }
                    }
                }

                MedicalStudioTool.DRUG_CARDS -> {
                    item {
                        Text("بطاقات الأدوية ثلاثية الأبعاد (اضغطي على البطاقة لقلبها)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    items(referenceDrugCards, key = { it.name }) { drug ->
                        var flipped by remember(drug.name) { mutableStateOf(false) }
                        Flip3DCard(
                            flipped = flipped,
                            onToggle = { flipped = !flipped },
                            front = {
                                Pink3DCard(elevationDp = 8.dp, accentColor = DeepRose) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            BidiMedicalText(text = drug.name, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                                            BidiMedicalText(text = drug.drugClass, style = MaterialTheme.typography.labelMedium, color = DustyRose)
                                            Text("اضغطي لإظهار الآلية والاستعمالات والموانع", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Icon(Icons.Rounded.Flip, contentDescription = "قلب البطاقة", tint = DeepRose)
                                    }
                                }
                            },
                            back = {
                                Pink3DCard(elevationDp = 8.dp, accentColor = RoseSuccess) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        BidiMedicalText(text = "${drug.name} — ${drug.drugClass}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = DeepRose)
                                        Text("الآلية: ${drug.mechanism}", style = MaterialTheme.typography.bodySmall)
                                        Text("الاستطبابات: ${drug.indications}", style = MaterialTheme.typography.bodySmall)
                                        Text("الآثار الجانبية: ${drug.adverseEffects}", style = MaterialTheme.typography.bodySmall)
                                        Text("الموانع: ${drug.contraindications}", style = MaterialTheme.typography.bodySmall, color = DeepRose)
                                    }
                                }
                            },
                        )
                    }
                }

                MedicalStudioTool.DAILY_RECALL -> item {
                    val cloze = remember(recallInput) { SmartStudyRecall.buildClozeDeletion(recallInput, maxBlanks = 4) }
                    val keyLines = remember(recallInput) { SmartStudyRecall.extractKeySentences(recallInput, maxItems = 4) }
                    Pink3DCard(elevationDp = 8.dp, accentColor = RoseGold) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("استرجاع نشط + Cloze Deletion (يعمل دون إنترنت)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            OutlinedTextField(
                                value = recallInput,
                                onValueChange = {
                                    recallInput = it
                                    showAnswers = false
                                },
                                label = { Text("الصقي فقرة من المحاضرة") },
                                minLines = 3,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(14.dp)) {
                                BidiMedicalText(
                                    text = cloze.maskedText,
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.padding(14.dp),
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Pink3DButton(onClick = { showAnswers = !showAnswers }) {
                                    Text(if (showAnswers) "إخفاء الإجابات" else "إظهار الكلمات المخفية")
                                }
                            }
                            if (showAnswers && cloze.hiddenAnswers.isNotEmpty()) {
                                Text("الكلمات المطلوب تذكرها: ${cloze.hiddenAnswers.joinToString(" · ")}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = RoseSuccess)
                            }
                            if (keyLines.isNotEmpty()) {
                                HorizontalDivider()
                                Text("الجمل المفتاحية المستخرجة:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                keyLines.forEachIndexed { idx, s ->
                                    BidiMedicalText(text = "${idx + 1}. $s", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }

                MedicalStudioTool.WEAK_TOPICS -> item {
                    Pink3DCard(elevationDp = 8.dp, accentColor = DeepRose) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.TrendingDown, null, tint = DeepRose)
                                Text("الموضوعات التي تحتاج مراجعة (من تقدمك الفعلي)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            if (state.weakLectures.isEmpty()) {
                                Text("لا توجد محاضرات قيد الدراسة حالياً. ابدئي أي محاضرة من المكتبة وسيظهر هنا ترتيب الموضوعات الأقل إنجازاً تلقائياً.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                state.weakLectures.forEach { (doc, prog) ->
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            BidiMedicalText(text = doc.title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                            Text("${prog.progressPercent}%", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = DeepRose)
                                        }
                                        Pink3DProgressBar(progress = prog.progressPercent / 100f, height = 7.dp)
                                        OutlinedButton(onClick = { onOpenReader(doc.id, prog.lastPageIndex) }) {
                                            Text("استكمال من صفحة ${prog.lastPageIndex + 1}")
                                        }
                                    }
                                    HorizontalDivider()
                                }
                            }
                        }
                    }
                }

                else -> item {
                    Pink3DCard(elevationDp = 8.dp, accentColor = DeepRose) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(
                                    when (activeTool) {
                                        MedicalStudioTool.SOCRATIC_TUTOR -> Icons.Rounded.School
                                        MedicalStudioTool.CLINICAL_CASE, MedicalStudioTool.DDX_COMPARE -> Icons.Rounded.Psychology
                                        MedicalStudioTool.HISTOLOGY -> Icons.Rounded.Biotech
                                        MedicalStudioTool.PATHWAY_BUILDER -> Icons.Rounded.Science
                                        MedicalStudioTool.EXAM_SIM -> Icons.Rounded.Quiz
                                        else -> Icons.Rounded.AutoAwesome
                                    },
                                    contentDescription = null,
                                    tint = DeepRose,
                                )
                                Text(activeTool.titleAr, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            }
                            OutlinedTextField(
                                value = topicInput,
                                onValueChange = { topicInput = it },
                                label = { Text("اكتبي الموضوع الطبي أو أسماء المصطلحات…") },
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Pink3DButton(enabled = !state.isLoading, onClick = { viewModel.runTool(activeTool, topicInput) }) {
                                    if (state.isLoading) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                                    else Text("تشغيل عبر Gemini")
                                }
                                OutlinedButton(onClick = onOpenSettings) { Text("مركز اتصال Gemini") }
                                if (activeTool == MedicalStudioTool.EXAM_SIM) {
                                    OutlinedButton(onClick = onOpenMcq) { Text("بنك أسئلتي") }
                                }
                            }
                            state.aiError?.let { err ->
                                Surface(color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f), shape = RoundedCornerShape(12.dp)) {
                                    Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(12.dp))
                                }
                            }
                            state.aiOutput?.let { reply ->
                                Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(14.dp)) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        BidiMedicalText(text = reply, style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            "تنويه: مخرج تعليمي مولّد بالذكاء الاصطناعي — تحققي دائماً من المرجع الطبي المعتمد.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = DustyRose,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}
