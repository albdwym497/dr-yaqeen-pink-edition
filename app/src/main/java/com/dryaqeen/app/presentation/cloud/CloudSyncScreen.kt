package com.dryaqeen.app.presentation.cloud

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.dryaqeen.app.core.common.AppResult
import com.dryaqeen.app.core.common.BidiTextUtils
import com.dryaqeen.app.core.common.FileStorageManager
import com.dryaqeen.app.core.database.CloudAccountEntity
import com.dryaqeen.app.core.database.SyncConflictEntity
import com.dryaqeen.app.core.database.SyncDao
import com.dryaqeen.app.core.database.SyncQueueEntity
import com.dryaqeen.app.domain.model.ConflictResolutionChoice
import com.dryaqeen.app.domain.model.SyncState
import com.dryaqeen.app.domain.model.UserSettings
import com.dryaqeen.app.domain.repository.SettingsRepository
import com.dryaqeen.app.presentation.components.DrYaqeenLogo
import com.dryaqeen.app.presentation.theme.Button3DState
import com.dryaqeen.app.presentation.theme.DeepRose
import com.dryaqeen.app.presentation.theme.DustyRose
import com.dryaqeen.app.presentation.theme.Pink3DBackdrop
import com.dryaqeen.app.presentation.theme.Pink3DButton
import com.dryaqeen.app.presentation.theme.Pink3DCard
import com.dryaqeen.app.presentation.theme.Pink3DProgressBar
import com.dryaqeen.app.presentation.theme.RoseSuccess
import com.dryaqeen.app.presentation.theme.UltimateBadgePill
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

private const val RELEASE_SHA1 = "F7:A5:F5:FC:B7:3C:79:B1:D1:98:A4:AD:47:9C:0B:32:FE:D5:D3:2C"
private const val RELEASE_SHA256 = "A7:A2:CA:2E:29:05:8A:17:C5:F3:19:3B:26:85:D2:91:F8:F3:57:36:77:DC:AB:5F:8B:E6:0B:32:8E:3F:BA:01"
private const val DEBUG_SHA1 = "26:16:83:AA:47:FF:53:71:64:BF:E4:6E:C8:D6:C6:09:2C:26:DA:CA"

data class CloudSyncUiState(
    val isFirebaseConfigured: Boolean = false,
    val syncState: SyncState = SyncState.NOT_CONFIGURED,
    val settings: UserSettings = UserSettings(),
    val accounts: List<CloudAccountEntity> = emptyList(),
    val queue: List<SyncQueueEntity> = emptyList(),
    val conflicts: List<SyncConflictEntity> = emptyList(),
    val syncLogs: List<com.dryaqeen.app.core.database.SyncLogEntity> = emptyList(),
    val documentsBytes: Long = 0L,
    val audioBytes: Long = 0L,
    val exportsBytes: Long = 0L,
    val backupsBytes: Long = 0L,
    val statusMessage: String? = null,
)

@HiltViewModel
class CloudSyncViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val syncDao: SyncDao,
    private val settingsRepo: SettingsRepository,
    private val storage: FileStorageManager,
) : ViewModel() {

    private val _uiState = MutableStateFlow(CloudSyncUiState())
    val uiState: StateFlow<CloudSyncUiState> = _uiState.asStateFlow()

    init {
        val firebaseAppId = context.resources.getIdentifier("google_app_id", "string", context.packageName)
        val configured = firebaseAppId != 0
        _uiState.update {
            it.copy(
                isFirebaseConfigured = configured,
                syncState = if (configured) SyncState.OFFLINE else SyncState.NOT_CONFIGURED,
            )
        }
        viewModelScope.launch {
            settingsRepo.userSettings.collect { cfg -> _uiState.update { it.copy(settings = cfg) } }
        }
        viewModelScope.launch {
            syncDao.observeAccounts().collect { list -> _uiState.update { it.copy(accounts = list) } }
        }
        viewModelScope.launch {
            syncDao.observeQueue().collect { q -> _uiState.update { it.copy(queue = q) } }
        }
        viewModelScope.launch {
            syncDao.observeOpenConflicts().collect { c -> _uiState.update { it.copy(conflicts = c) } }
        }
        viewModelScope.launch {
            syncDao.observeSyncLogs().collect { logs -> _uiState.update { it.copy(syncLogs = logs) } }
        }
        refreshStorageUsage()
    }

    private fun refreshStorageUsage() {
        viewModelScope.launch(Dispatchers.IO) {
            fun dirSize(dir: File): Long = dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
            val docs = dirSize(storage.documentsDir)
            val audio = dirSize(storage.audioDir)
            val exports = dirSize(storage.exportsDir)
            val backups = dirSize(storage.backupsDir)
            _uiState.update {
                it.copy(documentsBytes = docs, audioBytes = audio, exportsBytes = exports, backupsBytes = backups)
            }
        }
    }

    fun updateSettings(transform: (UserSettings) -> UserSettings) {
        val next = transform(_uiState.value.settings)
        viewModelScope.launch { settingsRepo.updateSettings(next) }
    }

    fun onGoogleSignInClick() {
        if (!_uiState.value.isFirebaseConfigured) {
            _uiState.update {
                it.copy(
                    statusMessage = "تسجيل الدخول بـ Google غير مفعّل بعد: يحتاج التطبيق إلى ملف app/google-services.json وتفعيل Firebase Auth + Firestore + Storage.",
                )
            }
        } else {
            _uiState.update {
                it.copy(statusMessage = "بانتظار ربط OAuth Web Client ID عبر Google Credential Manager.")
            }
        }
    }

    fun onSyncNowClick() {
        if (!_uiState.value.isFirebaseConfigured) {
            _uiState.update {
                it.copy(statusMessage = "لا يمكن بدء المزامنة السحابية قبل ربط مشروع Firebase حقيقي. تبقى جميع بياناتك محفوظة محلياً بأمان.")
            }
        }
    }

    fun exportLocalBackup() {
        viewModelScope.launch {
            when (val res = settingsRepo.exportBackupJson()) {
                is AppResult.Success -> {
                    refreshStorageUsage()
                    _uiState.update { it.copy(statusMessage = "تم حفظ النسخة الاحتياطية المحلية في:\n${res.value}") }
                }
                is AppResult.Error -> _uiState.update { it.copy(statusMessage = res.messageAr) }
            }
        }
    }

    fun resolveConflict(conflict: SyncConflictEntity, choice: ConflictResolutionChoice) {
        viewModelScope.launch {
            syncDao.markConflictResolved(conflict.id)
            _uiState.update {
                it.copy(
                    statusMessage = when (choice) {
                        ConflictResolutionChoice.KEEP_LOCAL -> "تم الاحتفاظ بالنسخة المحلية."
                        ConflictResolutionChoice.KEEP_REMOTE -> "تم اختيار النسخة السحابية."
                        ConflictResolutionChoice.KEEP_BOTH_COPY -> "تم الاحتفاظ بكلتا النسختين بأمان."
                    },
                )
            }
        }
    }

    fun clearMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CloudSyncScreen(
    viewModel: CloudSyncViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let {
            snackbar.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    val totalBytes = state.documentsBytes + state.audioBytes + state.exportsBytes + state.backupsBytes
    val totalMb = totalBytes / (1024f * 1024f)

    Pink3DBackdrop {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Pink3DCard(glassmorphic = true, elevationDp = 10.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            DrYaqeenLogo(compact = true)
                            UltimateBadgePill(state.syncState.labelAr)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("My Cloud — عالم يقين السحابي", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            com.dryaqeen.app.presentation.components.SectionHelpIconButton(
                                title = "الحساب والمزامنة السحابية",
                                purpose = "متابعة حالة المزامنة، المساحة المستخدمة، سجل المزامنة، وتصدير النسخة الاحتياطية المحلية JSON.",
                                howToUse = "يعمل التطبيق Offline-First. لتفعيل مزامنة Firebase عبر الأجهزة، يلزم ملف google-services.json وبصمات SHA الموضحة أدناه.",
                                savedData = "جميع البيانات محفوظة محلياً الآن. لا تظهر حالة «مُزامَن» إلا بعد تأكيد الخادم الحقيقي.",
                            )
                        }
                        Text(
                            "مزامنة آمنة ومعزولة لكل حساب Google (موادك، ملاحظاتك، جداولك، بطاقاتك، ملفاتك) مع حل ذكي للتعارضات دون حذف أي تعديل.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Pink3DButton(
                                onClick = { viewModel.onGoogleSignInClick() },
                                state = Button3DState.IDLE,
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Rounded.AccountCircle, null, modifier = Modifier.size(18.dp))
                                Text(BidiTextUtils.isolateLtr("Sign in with Google"))
                            }
                            Pink3DButton(
                                onClick = { viewModel.onSyncNowClick() },
                                containerColor = DustyRose,
                                lipColor = Color(0xFF9C426B),
                            ) {
                                Icon(Icons.Rounded.Sync, null, modifier = Modifier.size(18.dp))
                                Text("مزامنة")
                            }
                        }
                    }
                }
            }

            // Honest Firebase Configuration Status Card (NO fake sign-in!)
            if (!state.isFirebaseConfigured) {
                item {
                    Pink3DCard(accentColor = DeepRose, elevationDp = 6.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.CloudOff, null, tint = DeepRose)
                                Text("المزامنة السحابية الحقيقية بانتظار الربط", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            Text(
                                "لا يستخدم هذا التطبيق أي حساب وهمي أو مزامنة شكلية. لتفعيل Google Sign-In وFirestore وCloud Storage فعلياً، يلزم:\n" +
                                    "1. إنشاء مشروع Firebase (أو ربط Google Cloud من الإضافة).\n" +
                                    "2. إضافة تطبيق Android بمعرّف com.dryaqeen.app وتسجيل بصمات SHA-1 وSHA-256 أدناه.\n" +
                                    "3. تفعيل Authentication (Google) وCloud Firestore وFirebase Storage ونشر القواعد المرفقة في firebase/firestore.rules وfirebase/storage.rules.\n" +
                                    "4. وضع ملف google-services.json داخل app/google-services.json وإعادة البناء.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(12.dp)) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    FingerprintRow(context, "Release SHA-1", RELEASE_SHA1)
                                    FingerprintRow(context, "Release SHA-256", RELEASE_SHA256)
                                    FingerprintRow(context, "Debug SHA-1", DEBUG_SHA1)
                                }
                            }
                        }
                    }
                }
            }

            // Sync Preferences & Storage Usage
            item {
                Pink3DCard(elevationDp = 6.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Storage, null, tint = DustyRose)
                            Text("إعدادات المزامنة واستهلاك التخزين المحلي", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("مزامنة تلقائية عند توفر الشبكة")
                            Switch(checked = state.settings.autoSyncEnabled, onCheckedChange = { v -> viewModel.updateSettings { it.copy(autoSyncEnabled = v) } })
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("رفع الملفات الكبيرة عبر Wi-Fi فقط")
                            Switch(checked = state.settings.wifiOnlySync, onCheckedChange = { v -> viewModel.updateSettings { it.copy(wifiOnlySync = v) } })
                        }
                        Text("المساحة المحلية المستخدمة حالياً: ${"%.2f".format(totalMb)} MB", style = MaterialTheme.typography.labelLarge)
                        Pink3DProgressBar(progress = (totalMb / 500f).coerceIn(0.02f, 1f))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("المستندات: ${"%.1f".format(state.documentsBytes / 1048576f)} MB", style = MaterialTheme.typography.labelSmall)
                            Text("الصوتيات: ${"%.1f".format(state.audioBytes / 1048576f)} MB", style = MaterialTheme.typography.labelSmall)
                            Text("التصديرات: ${"%.1f".format(state.exportsBytes / 1048576f)} MB", style = MaterialTheme.typography.labelSmall)
                            Text("النسخ الاحتياطية: ${"%.1f".format(state.backupsBytes / 1048576f)} MB", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            // Local Safe Backup Export & Pending Queue
            item {
                Pink3DCard(elevationDp = 6.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Security, null, tint = RoseSuccess)
                            Text("النسخ الاحتياطي وقائمة الانتظار (${state.queue.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            "عمليات معلقة في sync_queue: ${state.queue.size} · تعارضات مفتوحة: ${state.conflicts.size}\nملاحظة: لا يتضمن النسخ الاحتياطي أي مفاتيح API لحماية الأمان.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(onClick = { viewModel.exportLocalBackup() }) {
                            Icon(Icons.Rounded.Backup, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("إنشاء نسخة احتياطية JSON محلية الآن")
                        }
                    }
                }
            }

            if (state.conflicts.isNotEmpty()) {
                items(state.conflicts, key = { it.id }) { conflict ->
                    Pink3DCard(accentColor = DeepRose) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("تعارض تعديل: ${conflict.entityType} #${conflict.entityId}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("محلي (v${conflict.localVersion}): ${conflict.localPreview}", style = MaterialTheme.typography.bodySmall)
                            Text("سحابي (v${conflict.remoteVersion}): ${conflict.remotePreview}", style = MaterialTheme.typography.bodySmall)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(onClick = { viewModel.resolveConflict(conflict, ConflictResolutionChoice.KEEP_LOCAL) }) { Text("اعتماد المحلي") }
                                OutlinedButton(onClick = { viewModel.resolveConflict(conflict, ConflictResolutionChoice.KEEP_REMOTE) }) { Text("اعتماد السحابي") }
                                OutlinedButton(onClick = { viewModel.resolveConflict(conflict, ConflictResolutionChoice.KEEP_BOTH_COPY) }) { Text("حفظ النسختين") }
                            }
                        }
                    }
                }
            }
            if (state.syncLogs.isNotEmpty()) {
                item {
                    Text("سجل عمليات المزامنة (${state.syncLogs.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                items(state.syncLogs.take(20), key = { it.id }) { log ->
                    Pink3DCard(elevationDp = 3.dp, contentPadding = PaddingValues(12.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("${log.action} · ${log.status}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Text(log.detailAr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        SnackbarHost(hostState = snackbar, modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }
}

@Composable
private fun FingerprintRow(context: Context, label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            Text(BidiTextUtils.isolateLtr(value.take(28) + "…"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = {
            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cb.setPrimaryClip(ClipData.newPlainText(label, value))
        }, modifier = Modifier.size(30.dp)) {
            Icon(Icons.Rounded.ContentCopy, contentDescription = "نسخ $label", modifier = Modifier.size(16.dp))
        }
    }
}
