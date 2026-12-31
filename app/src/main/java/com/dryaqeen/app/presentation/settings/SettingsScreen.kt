package com.dryaqeen.app.presentation.settings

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
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Key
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.dryaqeen.app.core.common.AppResult
import com.dryaqeen.app.core.common.BidiTextUtils
import com.dryaqeen.app.domain.model.AiConnectionMode
import com.dryaqeen.app.domain.model.InputPolicy
import com.dryaqeen.app.domain.model.ThemeMode
import com.dryaqeen.app.domain.model.UserSettings
import com.dryaqeen.app.domain.repository.AiRepository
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
    val hasStoredKey: Boolean = false,
    val connectionStatus: String = "لم يتم الاختبار بعد",
    val connectionOk: Boolean? = null,
    val isTesting: Boolean = false,
    val backupMessage: String? = null,
    val keyMessage: String? = null,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepo: SettingsRepository,
    private val aiRepo: AiRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            settingsRepo.userSettings.collect { s ->
                _uiState.update { it.copy(settings = s) }
            }
        }
        viewModelScope.launch {
            val present = settingsRepo.hasApiKey()
            _uiState.update {
                it.copy(
                    hasStoredKey = present,
                    connectionStatus = if (present) "المفتاح محفوظ مشفّراً عبر Android Keystore" else "لا يوجد مفتاح محفوظ",
                )
            }
        }
    }

    fun updateSettings(transform: (UserSettings) -> UserSettings) {
        val next = transform(_uiState.value.settings)
        viewModelScope.launch { settingsRepo.updateSettings(next) }
    }

    fun saveApiKey(raw: String) {
        viewModelScope.launch {
            when (val res = settingsRepo.saveApiKey(raw)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(hasStoredKey = true, keyMessage = "تم حفظ المفتاح مشفراً عبر Android Keystore.", connectionOk = null)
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
                    connectionStatus = "تم حذف المفتاح نهائياً من الجهاز.",
                    keyMessage = "تم حذف المفتاح بنجاح.",
                )
            }
        }
    }

    fun testConnection() {
        _uiState.update { it.copy(isTesting = true, connectionStatus = "جارٍ اختبار الاتصال…") }
        viewModelScope.launch {
            when (val res = aiRepo.testConnection()) {
                is AppResult.Success -> _uiState.update {
                    it.copy(isTesting = false, connectionOk = true, connectionStatus = res.value)
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(isTesting = false, connectionOk = false, connectionStatus = res.messageAr)
                }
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
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var keyInput by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }
    var modelInput by remember(state.settings.aiModel) { mutableStateOf(state.settings.aiModel) }
    var proxyInput by remember(state.settings.proxyBaseUrl) { mutableStateOf(state.settings.proxyBaseUrl) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text("الإعدادات والأمان", style = MaterialTheme.typography.headlineMedium)
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    com.dryaqeen.app.presentation.components.DrYaqeenLogo()
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.22f),
                    ) {
                        Text(
                            BidiTextUtils.isolateLtr("v1.0.0 Pink Edition"),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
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

        // Gemini API Key & Security Card
        item {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Key, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("إعدادات Google Gemini API والأمان", style = MaterialTheme.typography.titleLarge)
                    }

                    Surface(color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f), shape = RoundedCornerShape(12.dp)) {
                        Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Security, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
                            Text(
                                "يُشفّر المفتاح عبر Android Keystore (AES-256-GCM) ولا يُخزن نصاً صريحاً في قاعدة البيانات أو السجلات أو APK. للإنتاج العام يُوصى باستخدام Backend Proxy بدلاً من BYOK.",
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AiConnectionMode.entries.forEach { mode ->
                            FilterChip(
                                selected = state.settings.aiConnectionMode == mode,
                                onClick = { viewModel.updateSettings { it.copy(aiConnectionMode = mode) } },
                                label = { Text(mode.labelAr) },
                            )
                        }
                    }

                    if (state.settings.aiConnectionMode == AiConnectionMode.BACKEND_PROXY) {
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

                    OutlinedTextField(
                        value = keyInput,
                        onValueChange = { keyInput = it },
                        label = { Text(if (state.hasStoredKey) "استبدال مفتاح Gemini API Key" else "أدخلي مفتاح Gemini API Key") },
                        singleLine = true,
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showKey = !showKey }) {
                                Icon(if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, contentDescription = "إظهار/إخفاء")
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Button(
                            enabled = keyInput.isNotBlank(),
                            onClick = {
                                viewModel.saveApiKey(keyInput)
                                keyInput = ""
                            },
                        ) {
                            Text(if (state.hasStoredKey) "استبدال المفتاح" else "حفظ المفتاح")
                        }
                        OutlinedButton(enabled = !state.isTesting, onClick = { viewModel.testConnection() }) {
                            if (state.isTesting) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            else Text("اختبار الاتصال")
                        }
                        if (state.hasStoredKey) {
                            OutlinedButton(
                                onClick = { viewModel.deleteApiKey() },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            ) {
                                Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("حذف")
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (state.connectionOk == true) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color(0xFF4E8572), modifier = Modifier.size(18.dp))
                        }
                        Text(
                            "الحالة: ${state.connectionStatus}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = when (state.connectionOk) {
                                true -> Color(0xFF4E8572)
                                false -> MaterialTheme.colorScheme.error
                                null -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                    state.keyMessage?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary) }

                    HorizontalDivider()
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = modelInput,
                            onValueChange = { modelInput = it },
                            label = { Text("اسم نموذج Gemini (${BidiTextUtils.isolateLtr("gemini-2.5-flash")})") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedButton(onClick = { viewModel.updateSettings { it.copy(aiModel = modelInput) } }) {
                            Text("تحديث")
                        }
                    }
                }
            }
        }

        // Local Backup Export Card
        item {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("النسخ الاحتياطي المحلي (دون المفاتيح السرية)", style = MaterialTheme.typography.titleLarge)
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
    }
}
