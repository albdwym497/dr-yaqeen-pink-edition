package com.dryaqeen.app.presentation.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.dryaqeen.app.core.common.AppResult
import com.dryaqeen.app.core.common.BidiTextUtils
import com.dryaqeen.app.core.notifications.ReminderScheduler
import com.dryaqeen.app.domain.model.AiConnectionMode
import com.dryaqeen.app.domain.model.InputPolicy
import com.dryaqeen.app.domain.model.MessageSlot
import com.dryaqeen.app.domain.model.ThemeMode
import com.dryaqeen.app.domain.model.UserSettings
import com.dryaqeen.app.domain.model.WelcomeMessage
import com.dryaqeen.app.domain.repository.AiRepository
import com.dryaqeen.app.domain.repository.AssistantRepository
import com.dryaqeen.app.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val settings: UserSettings = UserSettings(),
    val welcomeMessages: List<WelcomeMessage> = emptyList(),
    val hasStoredKey: Boolean = false,
    val connectionStatus: String = "غير مهيأ",
    val connectionState: com.dryaqeen.app.core.ai.AiConnectionState = com.dryaqeen.app.core.ai.AiConnectionState.UNCONFIGURED,
    val connectionOk: Boolean? = null,
    val isTesting: Boolean = false,
    val isDiscovering: Boolean = false,
    val discoveredModels: List<com.dryaqeen.app.core.ai.DiscoveredModel> = emptyList(),
    val diagResult: com.dryaqeen.app.core.ai.GeminiDiagnosticResult? = null,
    val lastSuccessAtMillis: Long? = null,
    val backupMessage: String? = null,
    val keyMessage: String? = null,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepo: SettingsRepository,
    private val aiRepo: AiRepository,
    private val assistantRepo: AssistantRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()
    private val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }

    init {
        viewModelScope.launch {
            settingsRepo.userSettings.collect { s ->
                val savedModels = runCatching {
                    json.decodeFromString<List<com.dryaqeen.app.core.ai.DiscoveredModel>>(s.discoveredModelsJson)
                }.getOrDefault(emptyList())
                _uiState.update { st ->
                    st.copy(
                        settings = s,
                        discoveredModels = savedModels.ifEmpty { st.discoveredModels },
                        lastSuccessAtMillis = s.lastVerifiedModelAt.takeIf { it > 0L } ?: st.lastSuccessAtMillis,
                    )
                }
            }
        }
        viewModelScope.launch {
            assistantRepo.observeWelcomeMessages().collect { msgs ->
                _uiState.update { it.copy(welcomeMessages = msgs) }
            }
        }
        viewModelScope.launch {
            val present = settingsRepo.hasApiKey()
            _uiState.update {
                it.copy(
                    hasStoredKey = present,
                    connectionState = if (present) com.dryaqeen.app.core.ai.AiConnectionState.NEEDS_SETUP else com.dryaqeen.app.core.ai.AiConnectionState.UNCONFIGURED,
                    connectionStatus = if (present) {
                        "المفتاح محفوظ مشفّراً عبر Android Keystore — اضغطي «اختبار الاتصال الآن» للتحقق الفعلي من النموذج."
                    } else {
                        "لا يوجد مفتاح محفوظ بعد."
                    },
                )
            }
        }
    }

    fun updateSettings(transform: (UserSettings) -> UserSettings) {
        val next = transform(_uiState.value.settings)
        viewModelScope.launch { settingsRepo.updateSettings(next) }
    }

    fun setProvider(provider: com.dryaqeen.app.core.ai.AIProviderType) {
        val legacyMode = when (provider) {
            com.dryaqeen.app.core.ai.AIProviderType.BACKEND_PROXY -> AiConnectionMode.BACKEND_PROXY
            else -> AiConnectionMode.BYOK_DIRECT
        }
        updateSettings { it.copy(aiProviderType = provider.name, aiConnectionMode = legacyMode) }
        _uiState.update {
            it.copy(
                connectionOk = null,
                diagResult = null,
                connectionState = if (provider == com.dryaqeen.app.core.ai.AIProviderType.GEMINI_DEVELOPER_API && it.hasStoredKey) {
                    com.dryaqeen.app.core.ai.AiConnectionState.NEEDS_SETUP
                } else {
                    com.dryaqeen.app.core.ai.AiConnectionState.NEEDS_SETUP
                },
                connectionStatus = "تم تغيير المزوّد إلى ${provider.labelAr}. المفتاح المحفوظ لم يُحذف.",
            )
        }
    }

    fun setApiVersion(version: com.dryaqeen.app.core.ai.GeminiApiVersion) {
        updateSettings { it.copy(aiApiVersion = version.pathSegment) }
        _uiState.update {
            it.copy(
                connectionOk = null,
                connectionStatus = "تم ضبط إصدار API على ${version.pathSegment}. المفتاح المحفوظ لم يُحذف.",
            )
        }
    }

    fun selectDiscoveredModel(modelId: String) {
        val clean = com.dryaqeen.app.core.ai.SmartModelSelector.normalizeModelId(modelId)
        updateSettings { it.copy(aiModel = clean) }
        _uiState.update {
            it.copy(connectionStatus = "تم اختيار النموذج $clean. اضغطي «اختبار الاتصال الآن» للتحقق منه فعلياً.")
        }
    }

    fun addWelcomeMessage(slot: MessageSlot, text: String) {
        if (text.isBlank()) return
        viewModelScope.launch { assistantRepo.saveWelcomeMessage(slot, text, enabled = true, isCustom = true) }
    }

    fun toggleWelcomeMessage(msg: WelcomeMessage) {
        viewModelScope.launch { assistantRepo.toggleWelcomeMessage(msg) }
    }

    fun deleteWelcomeMessage(id: Long) {
        viewModelScope.launch { assistantRepo.deleteWelcomeMessage(id) }
    }

    fun saveApiKey(raw: String) {
        viewModelScope.launch {
            when (val res = settingsRepo.saveApiKey(raw)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(
                        hasStoredKey = true,
                        connectionState = com.dryaqeen.app.core.ai.AiConnectionState.NEEDS_SETUP,
                        keyMessage = "تم حفظ المفتاح مشفراً عبر Android Keystore. اضغطي «اكتشاف النماذج المتاحة» أو «اختبار الاتصال الآن».",
                        connectionOk = null,
                        diagResult = null,
                    )
                }
                is AppResult.Error -> _uiState.update { it.copy(keyMessage = res.messageAr) }
            }
        }
    }

    fun deleteApiKey() {
        viewModelScope.launch {
            settingsRepo.clearApiKey()
            _uiState.update {
                it.copy(
                    hasStoredKey = false,
                    connectionOk = null,
                    diagResult = null,
                    connectionState = com.dryaqeen.app.core.ai.AiConnectionState.UNCONFIGURED,
                    connectionStatus = "تم حذف المفتاح نهائياً من الجهاز.",
                    keyMessage = "تم حذف المفتاح بنجاح.",
                )
            }
        }
    }

    fun discoverModels(overrideKey: String? = null) {
        _uiState.update {
            it.copy(
                isDiscovering = true,
                connectionState = com.dryaqeen.app.core.ai.AiConnectionState.TESTING,
                connectionStatus = "جارٍ الاستعلام عن النماذج المتاحة فعلياً لهذا المفتاح…",
            )
        }
        viewModelScope.launch {
            when (val res = aiRepo.discoverAvailableModels(overrideKey?.takeIf { it.isNotBlank() })) {
                is AppResult.Success -> {
                    val (ver, models) = res.value
                    _uiState.update {
                        it.copy(
                            isDiscovering = false,
                            discoveredModels = models,
                            connectionState = com.dryaqeen.app.core.ai.AiConnectionState.NEEDS_SETUP,
                            connectionStatus = "تم اكتشاف ${models.size} نموذجاً يدعم generateContent عبر ${ver.pathSegment}. اضغطي «اختبار الاتصال الآن» للتحقق بالتوليد الفعلي.",
                        )
                    }
                }
                is AppResult.Error -> {
                    val nextState = when (res.code) {
                        com.dryaqeen.app.core.common.ErrorCode.AUTH_FAILED -> com.dryaqeen.app.core.ai.AiConnectionState.AUTH_FAILED
                        com.dryaqeen.app.core.common.ErrorCode.MISSING_API_KEY -> com.dryaqeen.app.core.ai.AiConnectionState.UNCONFIGURED
                        com.dryaqeen.app.core.common.ErrorCode.NOT_FOUND -> com.dryaqeen.app.core.ai.AiConnectionState.MODEL_UNAVAILABLE
                        com.dryaqeen.app.core.common.ErrorCode.QUOTA_EXCEEDED -> com.dryaqeen.app.core.ai.AiConnectionState.QUOTA_EXCEEDED
                        else -> com.dryaqeen.app.core.ai.AiConnectionState.NO_INTERNET
                    }
                    _uiState.update {
                        it.copy(
                            isDiscovering = false,
                            connectionOk = false,
                            connectionState = nextState,
                            connectionStatus = res.messageAr,
                        )
                    }
                }
            }
        }
    }

    fun testConnection(overrideKey: String? = null) {
        _uiState.update {
            it.copy(
                isTesting = true,
                connectionState = com.dryaqeen.app.core.ai.AiConnectionState.TESTING,
                connectionStatus = "جارٍ اختبار التوليد الحقيقي (واكتشاف النموذج تلقائياً عند 404)…",
            )
        }
        viewModelScope.launch {
            val diag = aiRepo.diagnoseConnection(overrideKey?.takeIf { it.isNotBlank() })
            _uiState.update {
                it.copy(
                    isTesting = false,
                    connectionOk = diag.isSuccess,
                    diagResult = diag,
                    discoveredModels = if (diag.discoveredModels.isNotEmpty()) diag.discoveredModels else it.discoveredModels,
                    connectionState = diag.connectionState,
                    lastSuccessAtMillis = if (diag.isSuccess) System.currentTimeMillis() else it.lastSuccessAtMillis,
                    connectionStatus = if (diag.isSuccess) {
                        val autoNote = if (diag.autoSelectedModel) " (اختير تلقائياً)" else ""
                        "${diag.status.labelAr} · ${diag.modelUsed}$autoNote عبر ${diag.apiVersionUsed} (${diag.latencyMs} ms)"
                    } else {
                        "${diag.status.labelAr}: ${diag.errorDetailAr.orEmpty()}"
                    },
                )
            }
        }
    }

    fun exportBackup() {
        viewModelScope.launch {
            when (val res = settingsRepo.exportBackupJson()) {
                is AppResult.Success -> _uiState.update { it.copy(backupMessage = "تم حفظ النسخة الاحتياطية في:\n${res.value}") }
                is AppResult.Error -> _uiState.update { it.copy(backupMessage = res.messageAr) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    onOpenCloudSync: () -> Unit = {},
    onOpenGuide: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var keyInput by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }
    var showDeleteKeyConfirm by remember { mutableStateOf(false) }
    var modelInput by remember(state.settings.aiModel) { mutableStateOf(state.settings.aiModel) }
    var proxyInput by remember(state.settings.proxyBaseUrl) { mutableStateOf(state.settings.proxyBaseUrl) }
    var vertexProjectInput by remember(state.settings.vertexProjectId) { mutableStateOf(state.settings.vertexProjectId) }
    var vertexLocInput by remember(state.settings.vertexLocation) { mutableStateOf(state.settings.vertexLocation) }
    var customMsgText by remember { mutableStateOf("") }
    var customMsgSlot by remember { mutableStateOf(MessageSlot.MORNING) }
    var pendingReminderKind by remember { mutableStateOf<String?>(null) }

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            when (pendingReminderKind) {
                "study" -> {
                    viewModel.updateSettings { it.copy(studyRemindersEnabled = true) }
                    ReminderScheduler.syncStudyReminders(context, true)
                }
                "adhkar" -> {
                    viewModel.updateSettings { it.copy(adhkarRemindersEnabled = true) }
                    ReminderScheduler.syncAdhkarReminders(context, true)
                }
            }
        }
        pendingReminderKind = null
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("الإعدادات والأمان والتخصيص", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                com.dryaqeen.app.presentation.components.SectionHelpIconButton(
                    title = "إعدادات التطبيق ومركز الذكاء الاصطناعي",
                    purpose = "تخصيص المظهر الوردي، الحركة 3D، وضع الهاتف/التابلت، التذكيرات، النسخ الاحتياطي، وربط مزوّد Gemini عبر AI Connection Center.",
                    howToUse = "اختاري المزوّد (Gemini Developer API)، أدخلي مفتاح Google AI Studio، واضغطي «اكتشاف النماذج المتاحة» ثم «اختبار الاتصال الآن».",
                    savedData = "جميع الإعدادات تُحفظ في DataStore، ومفتاح API يُشفّر محلياً عبر Android Keystore ولا يُرفع للسحابة.",
                )
            }
        }

        item {
            com.dryaqeen.app.presentation.theme.Pink3DCard(glassmorphic = true, elevationDp = 9.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    com.dryaqeen.app.presentation.components.DrYaqeenLogo()
                    com.dryaqeen.app.presentation.theme.UltimateBadgePill(
                        BidiTextUtils.isolateLtr("v3.1.0 · Build 6"),
                    )
                }
            }
        }

        // «دليلكِ إلى Dr. Yaqeen» Entry Card
        item {
            com.dryaqeen.app.presentation.theme.Pink3DCard(elevationDp = 7.dp, onClick = onOpenGuide) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("دليلكِ إلى Dr. Yaqeen", style = MaterialTheme.typography.titleMedium)
                        Text("رسالة الترحيب الشخصية + شرح 14 قسماً + خطوات البداية السريعة", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Button(onClick = onOpenGuide) { Text("فتح الدليل") }
                }
            }
        }

        // Dual Device Display Mode Selector (Phone / Tablet / Auto)
        item {
            com.dryaqeen.app.presentation.theme.Pink3DCard(elevationDp = 7.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("وضع العرض الذكي (الهاتف / التابلت)", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "اختاري تخطيط الهاتف أو التابلت بحرية في أي وقت دون إغلاق المحاضرة أو فقدان الكتابات.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    com.dryaqeen.app.presentation.components.DeviceModeSelector(
                        selectedMode = state.settings.displayMode,
                        onSelect = { mode -> viewModel.updateSettings { it.copy(displayMode = mode) } },
                    )
                }
            }
        }

        // 3D Motion Settings (Full 3D / Balanced / Reduced)
        item {
            com.dryaqeen.app.presentation.theme.Pink3DCard(elevationDp = 7.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("إعدادات الحركة ثلاثية الأبعاد (Motion Settings)", style = MaterialTheme.typography.titleLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        com.dryaqeen.app.domain.model.MotionQuality.entries.forEach { mq ->
                            FilterChip(
                                selected = state.settings.motionQuality == mq,
                                onClick = { viewModel.updateSettings { it.copy(motionQuality = mq) } },
                                label = { Text(mq.labelAr) },
                            )
                        }
                    }
                    Text(
                        state.settings.motionQuality.descriptionAr,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Cloud Sync Hub Entry Card
        item {
            com.dryaqeen.app.presentation.theme.Pink3DCard(
                elevationDp = 7.dp,
                onClick = onOpenCloudSync,
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("الحساب السحابي والمزامنة (Google / Firebase)", style = MaterialTheme.typography.titleMedium)
                        Text("إدارة الحساب، المزامنة التلقائية، تعارضات الأجهزة، وبصمات SHA", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Button(onClick = onOpenCloudSync) { Text("فتح") }
                }
            }
        }

        // Theme & Reading Appearance
        item {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("مظهر التطبيق (Pink Edition)", style = MaterialTheme.typography.titleLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = state.settings.themeMode == ThemeMode.LIGHT,
                            onClick = { viewModel.updateSettings { it.copy(themeMode = ThemeMode.LIGHT) } },
                            label = { Text("الوردي الفاتح Blush") },
                        )
                        FilterChip(
                            selected = state.settings.themeMode == ThemeMode.SMART_DARK,
                            onClick = { viewModel.updateSettings { it.copy(themeMode = ThemeMode.SMART_DARK) } },
                            label = { Text("الليلي الوردي Dark Pink") },
                        )
                        FilterChip(
                            selected = state.settings.themeMode == ThemeMode.WARM_PAPER,
                            onClick = { viewModel.updateSettings { it.copy(themeMode = ThemeMode.WARM_PAPER) } },
                            label = { Text("ورق وردي دافئ") },
                        )
                    }
                    Text("ملاحظة: لا تتغير ألوان الصور الطبية أو التشريحية أو الأشعة عند تغيير المظهر.", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("شدة معالجة الوضع الليلي (${(state.settings.nightModeIntensity * 100).toInt()}%)", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = state.settings.nightModeIntensity,
                        onValueChange = { v -> viewModel.updateSettings { it.copy(nightModeIntensity = v) } },
                        valueRange = 0.35f..1f,
                    )
                }
            }
        }

        // Personal Assistant: Reminders, Welcome Messages & Pomodoro
        item {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("المساعد الشخصي والتذكيرات", style = MaterialTheme.typography.titleLarge)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("إظهار رسائل الترحيب والتشجيع")
                        Switch(
                            checked = state.settings.welcomeMessagesEnabled,
                            onCheckedChange = { enabled -> viewModel.updateSettings { it.copy(welcomeMessagesEnabled = enabled) } },
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("تذكيرات الدراسة والمراجعة")
                            Text("إشعارات هادئة كل 8 ساعات عند وجود مهام متبقية", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = state.settings.studyRemindersEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    pendingReminderKind = "study"
                                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    viewModel.updateSettings { it.copy(studyRemindersEnabled = enabled) }
                                    ReminderScheduler.syncStudyReminders(context, enabled)
                                }
                            },
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("إشعارات «زاد يومك» (أذكار موثّقة)")
                            Text("تذكير يومي بآية أو ذكر صحيح مع مصدره", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = state.settings.adhkarRemindersEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    pendingReminderKind = "adhkar"
                                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    viewModel.updateSettings { it.copy(adhkarRemindersEnabled = enabled) }
                                    ReminderScheduler.syncAdhkarReminders(context, enabled)
                                }
                            },
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("ساعات الهدوء الليلية (23:00–06:00)")
                            Text("منع إرسال إشعارات الدراسة والأذكار أثناء النوم", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = state.settings.quietHoursEnabled,
                            onCheckedChange = { enabled -> viewModel.updateSettings { it.copy(quietHoursEnabled = enabled) } },
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("أصوات الإنجاز والاحتفال")
                            Text("نغمة لطيفة اختيارية عند إكمال المحاضرة أو التذكير", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = state.settings.celebrationSoundEnabled,
                            onCheckedChange = { enabled -> viewModel.updateSettings { it.copy(celebrationSoundEnabled = enabled) } },
                        )
                    }
                    HorizontalDivider()
                    Text("مؤقت Pomodoro الافتراضي: تركيز ${state.settings.pomodoroFocusMinutes} د / استراحة ${state.settings.pomodoroBreakMinutes} د", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = state.settings.pomodoroFocusMinutes.toFloat(),
                        onValueChange = { v -> viewModel.updateSettings { it.copy(pomodoroFocusMinutes = v.toInt()) } },
                        valueRange = 15f..60f,
                    )
                    HorizontalDivider()
                    Text("تخصيص رسائل الترحيب", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(MessageSlot.MORNING, MessageSlot.AFTERNOON, MessageSlot.EVENING, MessageSlot.BEDTIME, MessageSlot.LECTURE_COMPLETED).forEach { slot ->
                            FilterChip(selected = customMsgSlot == slot, onClick = { customMsgSlot = slot }, label = { Text(slot.labelAr) })
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = customMsgText,
                            onValueChange = { customMsgText = it },
                            label = { Text("أضيفي رسالة جديدة…") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                        )
                        Button(onClick = {
                            viewModel.addWelcomeMessage(customMsgSlot, customMsgText)
                            customMsgText = ""
                        }) { Icon(Icons.Rounded.Add, contentDescription = "إضافة") }
                    }
                    state.welcomeMessages.take(8).forEach { msg ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Switch(checked = msg.enabled, onCheckedChange = { viewModel.toggleWelcomeMessage(msg) })
                            Column(modifier = Modifier.weight(1f)) {
                                Text(msg.text, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                                Text(msg.slot.labelAr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (msg.isCustom) {
                                IconButton(onClick = { viewModel.deleteWelcomeMessage(msg.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "حذف الرسالة", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Stylus & Palm Rejection settings
        item {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("إعدادات القلم ورفض راحة اليد", style = MaterialTheme.typography.titleLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        InputPolicy.entries.forEach { policy ->
                            FilterChip(
                                selected = state.settings.inputPolicy == policy,
                                onClick = { viewModel.updateSettings { it.copy(inputPolicy = policy) } },
                                label = { Text(policy.labelAr) },
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("التحويل الذكي للأشكال الهندسية")
                        Switch(
                            checked = state.settings.shapeSnapEnabled,
                            onCheckedChange = { enabled -> viewModel.updateSettings { it.copy(shapeSnapEnabled = enabled) } },
                        )
                    }
                }
            }
        }

        // AI Connection Center (Unified Provider + Dynamic Model Discovery)
        item {
            val activeProvider = com.dryaqeen.app.core.ai.parseProviderType(
                state.settings.aiProviderType,
                state.settings.aiConnectionMode,
            )
            com.dryaqeen.app.presentation.theme.Pink3DCard(
                elevationDp = 9.dp,
                accentColor = when (state.connectionState) {
                    com.dryaqeen.app.core.ai.AiConnectionState.CONNECTED -> Color(0xFF4E8572)
                    com.dryaqeen.app.core.ai.AiConnectionState.AUTH_FAILED,
                    com.dryaqeen.app.core.ai.AiConnectionState.MODEL_UNAVAILABLE,
                    com.dryaqeen.app.core.ai.AiConnectionState.QUOTA_EXCEEDED,
                    -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.primary
                },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Key, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("AI Connection Center", style = MaterialTheme.typography.titleLarge)
                        }
                        com.dryaqeen.app.presentation.theme.UltimateBadgePill(state.connectionState.labelAr)
                    }

                    // 1. Provider Selection (cleanly separated auth mechanisms!)
                    Text("مزوّد الذكاء الاصطناعي", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        com.dryaqeen.app.core.ai.AIProviderType.entries.forEach { p ->
                            FilterChip(
                                selected = activeProvider == p,
                                onClick = { viewModel.setProvider(p) },
                                label = { Text(BidiTextUtils.isolateLtr(p.labelAr)) },
                            )
                        }
                    }
                    Text(activeProvider.subtitleAr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                    Surface(color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f), shape = RoundedCornerShape(12.dp)) {
                        Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Security, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
                            Text(
                                when (activeProvider) {
                                    com.dryaqeen.app.core.ai.AIProviderType.GEMINI_DEVELOPER_API ->
                                        "أدخلي مفتاح Gemini API من Google AI Studio فقط — لا تستخدمي Firebase API Key أو اعتماد Vertex AI هنا. يُشفّر المفتاح محلياً عبر Android Keystore ولا يُرفع إلى Firestore أو Logcat ولا يُحذف عند تغيير النموذج أو إصدار API."
                                    com.dryaqeen.app.core.ai.AIProviderType.BACKEND_PROXY ->
                                        "يُرسل الطلب إلى خادم HTTPS خاص يحفظ مفتاحك أو بيانات اعتمادك خارج التطبيق."
                                    com.dryaqeen.app.core.ai.AIProviderType.FIREBASE_AI_LOGIC ->
                                        "يستخدم هذا المسار إعداد Firebase (`app/google-services.json`) مع App Check. وهو منفصل تماماً عن مفاتيح Google AI Studio."
                                    com.dryaqeen.app.core.ai.AIProviderType.VERTEX_AI ->
                                        "يستخدم Vertex AI / Gemini Enterprise مصادقة Google Cloud OAuth2/IAM عبر خادم وسيط، ولا يقبل مفتاح AI Studio."
                                },
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }

                    // 2. Provider-specific config inputs
                    when (activeProvider) {
                        com.dryaqeen.app.core.ai.AIProviderType.BACKEND_PROXY -> {
                            OutlinedTextField(
                                value = proxyInput,
                                onValueChange = { proxyInput = it },
                                label = { Text("Backend Proxy HTTPS URL") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedButton(onClick = { viewModel.updateSettings { it.copy(proxyBaseUrl = proxyInput) } }) {
                                Text("حفظ رابط Proxy")
                            }
                        }
                        com.dryaqeen.app.core.ai.AIProviderType.VERTEX_AI -> {
                            OutlinedTextField(
                                value = vertexProjectInput,
                                onValueChange = { vertexProjectInput = it },
                                label = { Text("Google Cloud Project ID") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = vertexLocInput,
                                onValueChange = { vertexLocInput = it },
                                label = { Text("Region (مثال: us-central1)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedButton(onClick = {
                                viewModel.updateSettings {
                                    it.copy(vertexProjectId = vertexProjectInput, vertexLocation = vertexLocInput)
                                }
                            }) { Text("حفظ إعداد Vertex AI") }
                        }
                        else -> Unit
                    }

                    // 3. API Version selector (for Gemini Developer API & Proxy)
                    if (activeProvider == com.dryaqeen.app.core.ai.AIProviderType.GEMINI_DEVELOPER_API ||
                        activeProvider == com.dryaqeen.app.core.ai.AIProviderType.BACKEND_PROXY
                    ) {
                        Text("إصدار API (API Version)", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            com.dryaqeen.app.core.ai.GeminiApiVersion.entries.forEach { ver ->
                                FilterChip(
                                    selected = state.settings.aiApiVersion == ver.pathSegment,
                                    onClick = { viewModel.setApiVersion(ver) },
                                    label = { Text(ver.labelAr) },
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("اكتشاف واختيار النموذج تلقائياً")
                                Text("عند ظهور 404 أو أول تشغيل يستعلم من المزوّد ويختبر نموذجاً متاحاً", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = state.settings.autoSelectModelEnabled,
                                onCheckedChange = { enabled -> viewModel.updateSettings { it.copy(autoSelectModelEnabled = enabled) } },
                            )
                        }
                    }

                    // 4. API Key entry (only for Developer API / Proxy)
                    if (activeProvider == com.dryaqeen.app.core.ai.AIProviderType.GEMINI_DEVELOPER_API ||
                        activeProvider == com.dryaqeen.app.core.ai.AIProviderType.BACKEND_PROXY
                    ) {
                        OutlinedTextField(
                            value = keyInput,
                            onValueChange = { keyInput = it },
                            label = {
                                Text(
                                    if (state.hasStoredKey) "استبدال أو اختبار مفتاح جديد (المحفوظ مشفّر)"
                                    else "أدخلي مفتاح Gemini API من Google AI Studio",
                                )
                            },
                            singleLine = true,
                            visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showKey = !showKey }) {
                                    Icon(if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, contentDescription = "إظهار/إخفاء")
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    // 5. Primary Action Buttons
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (activeProvider == com.dryaqeen.app.core.ai.AIProviderType.GEMINI_DEVELOPER_API ||
                            activeProvider == com.dryaqeen.app.core.ai.AIProviderType.BACKEND_PROXY
                        ) {
                            Button(
                                enabled = keyInput.isNotBlank(),
                                onClick = {
                                    viewModel.saveApiKey(keyInput)
                                    keyInput = ""
                                },
                            ) { Text(if (state.hasStoredKey) "حفظ واستبدال المفتاح" else "حفظ المفتاح مشفراً") }
                        }
                        OutlinedButton(
                            enabled = !state.isDiscovering && !state.isTesting,
                            onClick = { viewModel.discoverModels(overrideKey = keyInput) },
                        ) {
                            if (state.isDiscovering) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            else Text("اكتشاف النماذج المتاحة")
                        }
                        com.dryaqeen.app.presentation.theme.Pink3DButton(
                            enabled = !state.isTesting && !state.isDiscovering,
                            onClick = { viewModel.testConnection(overrideKey = keyInput) },
                        ) {
                            if (state.isTesting) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                            } else {
                                Text("اختبار الاتصال الآن")
                            }
                        }
                        if (state.hasStoredKey) {
                            OutlinedButton(
                                onClick = { showDeleteKeyConfirm = true },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            ) {
                                Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("حذف المفتاح")
                            }
                        }
                    }

                    // 6. Dynamically Discovered Models List (zero hardcoded model list!)
                    if (state.discoveredModels.isNotEmpty()) {
                        HorizontalDivider()
                        Text("النماذج المكتشفة (${state.discoveredModels.size}) — اختاري النموذج:", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            state.discoveredModels.take(12).forEach { model ->
                                val statusDot = when (model.verifiedOk) {
                                    true -> " ✓"
                                    false -> " ✗"
                                    null -> ""
                                }
                                val caps = if (model.supportsVision) " (صور/نص)" else " (نص)"
                                FilterChip(
                                    selected = state.settings.aiModel == model.id,
                                    onClick = {
                                        modelInput = model.id
                                        viewModel.selectDiscoveredModel(model.id)
                                    },
                                    label = { Text(BidiTextUtils.isolateLtr(model.id) + caps + statusDot) },
                                )
                            }
                        }
                    } else {
                        Text(
                            "لا توجد نماذج مكتشفة محفوظة بعد. اضغطي «اكتشاف النماذج المتاحة» بعد إدخال مفتاح صالح لجلب قائمة النماذج الفعلية من Google.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    // Manual Model Override
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = modelInput,
                            onValueChange = { modelInput = it },
                            label = { Text("معرّف النموذج الحالي (اتركيه فارغاً للاكتشاف التلقائي)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedButton(onClick = {
                            val clean = com.dryaqeen.app.core.ai.SmartModelSelector.normalizeModelId(modelInput)
                            modelInput = clean
                            viewModel.updateSettings { it.copy(aiModel = clean) }
                        }) { Text("حفظ") }
                    }

                    // 7. Real Diagnostics Box
                    Surface(
                        color = when (state.connectionState) {
                            com.dryaqeen.app.core.ai.AiConnectionState.CONNECTED -> Color(0xFFE7F5EE)
                            com.dryaqeen.app.core.ai.AiConnectionState.AUTH_FAILED,
                            com.dryaqeen.app.core.ai.AiConnectionState.MODEL_UNAVAILABLE,
                            com.dryaqeen.app.core.ai.AiConnectionState.QUOTA_EXCEEDED,
                            -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (state.connectionState == com.dryaqeen.app.core.ai.AiConnectionState.CONNECTED) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color(0xFF4E8572), modifier = Modifier.size(18.dp))
                                }
                                Text(
                                    "الحالة: ${state.connectionState.labelAr} · ${state.connectionStatus}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = when (state.connectionState) {
                                        com.dryaqeen.app.core.ai.AiConnectionState.CONNECTED -> Color(0xFF2E5C4D)
                                        com.dryaqeen.app.core.ai.AiConnectionState.AUTH_FAILED,
                                        com.dryaqeen.app.core.ai.AiConnectionState.MODEL_UNAVAILABLE,
                                        com.dryaqeen.app.core.ai.AiConnectionState.QUOTA_EXCEEDED,
                                        -> MaterialTheme.colorScheme.onErrorContainer
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                            Text(
                                "المزوّد: ${activeProvider.labelAr} · API: ${state.settings.aiApiVersion} · النموذج: ${state.settings.aiModel.ifBlank { "تلقائي" }} · التوثيق: ${if (state.hasStoredKey) "مفتاح محفوظ محلياً" else "غير محفوظ"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            state.diagResult?.sampleReply?.takeIf { it.isNotBlank() }?.let { reply ->
                                HorizontalDivider()
                                Text("الرد الحي (اختبار Mitochondria):", style = MaterialTheme.typography.labelLarge)
                                Text(reply, style = MaterialTheme.typography.bodySmall)
                            }
                            state.lastSuccessAtMillis?.let { ts ->
                                val timeStr = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date(ts))
                                Text("آخر اختبار ناجح فعلياً: $timeStr", style = MaterialTheme.typography.labelSmall, color = Color(0xFF4E8572))
                            }
                        }
                    }
                    state.keyMessage?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary) }
                }
            }
        }

        // Local Backup Export Card
        item {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("النسخ الاحتياطي المحلي (دون المفاتيح السرية)", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "يشمل الملخصات والبطاقات وملاحظات المواد والمهام اليومية والأذكار المفضلة.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(onClick = { viewModel.exportBackup() }) {
                        Icon(Icons.Rounded.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("تصدير نسخة احتياطية JSON")
                    }
                    state.backupMessage?.let {
                        Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                    }
                }
            }
        }

        // About & Privacy Footer (zero invented contact info)
        item {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("حول التطبيق والخصوصية", style = MaterialTheme.typography.titleMedium)
                    Text("Dr. Yaqeen — د. يقين · الإصدار 3.1.0 (Build 6)", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "تُحفظ ملفاتك وملاحظاتك ورسوماتك وتسجيلاتك محلياً داخل التطبيق وتبقى متاحة دون إنترنت ودون شرط ربط Gemini. مخرجات الذكاء الاصطناعي تعليمية فقط ولا تُعد تشخيصاً أو وصفة طبية.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "الخصوصية: لا يُخزن أي مفتاح API أو كلمة مرور في الشيفرة المصدرية أو ملفات النسخ الاحتياطي JSON.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    if (showDeleteKeyConfirm) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showDeleteKeyConfirm = false },
            title = { Text("تأكيد حذف مفتاح API") },
            text = { Text("هل أنتِ متأكدة من حذف مفتاح Gemini المحفوظ محلياً؟ لن تتأثر محاضراتك أو ملاحظاتك أو جداولك، ويمكنك إضافة مفتاح جديد لاحقاً.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        showDeleteKeyConfirm = false
                        viewModel.deleteApiKey()
                    },
                ) { Text("نعم، احذف المفتاح") }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showDeleteKeyConfirm = false }) { Text("إلغاء") }
            },
        )
    }
}
