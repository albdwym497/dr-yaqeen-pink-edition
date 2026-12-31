package com.dryaqeen.app.presentation.reader

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BorderColor
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Flare
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Highlight
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.ViewSidebar
import androidx.compose.material.icons.rounded.ViewStream
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dryaqeen.app.core.audio.RecordingState
import com.dryaqeen.app.core.common.BidiTextUtils
import com.dryaqeen.app.domain.model.AnnotationItem
import com.dryaqeen.app.domain.model.EraserMode
import com.dryaqeen.app.domain.model.InputPolicy
import com.dryaqeen.app.domain.model.NightModePreset
import com.dryaqeen.app.domain.model.ReadingViewMode
import com.dryaqeen.app.domain.model.SideMarginStyle
import com.dryaqeen.app.domain.model.StylusTool
import com.dryaqeen.app.presentation.components.AiConsentDialog
import com.dryaqeen.app.presentation.components.BidiMedicalText
import com.dryaqeen.app.presentation.components.FloatingExplanationPanel
import com.dryaqeen.app.presentation.components.SafeSvgDiagramView
import kotlin.math.roundToInt

private val paletteColors = listOf(
    Color(0xFF49313D), // Dark Plum Ink
    Color(0xFFC84F82), // Deep Rose
    Color(0xFFD96B98), // Dusty Rose
    Color(0xFFD9A1AE), // Rose Gold
    Color(0xFF7D557C), // Soft Mauve
    Color(0xFFEFA6C2), // Soft Pink Highlighter
    Color(0xFF4E8572), // Clinical Sage
    Color(0xFF3E6B89), // Medical Blue
)

@Composable
fun ReaderScreen(
    onBack: () -> Unit,
    viewModel: ReaderViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val currentBrush by viewModel.currentBrush.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var showNightMenu by remember { mutableStateOf(false) }
    var showViewMenu by remember { mutableStateOf(false) }
    var showAudioBar by remember { mutableStateOf(false) }
    var showBrushSettings by remember { mutableStateOf(false) }
    var showSplitPicker by remember { mutableStateOf(false) }
    var showExportMenu by remember { mutableStateOf(false) }
    var showThumbnails by remember { mutableStateOf(false) }
    var fullScreen by remember { mutableStateOf(false) }
    var showTextBoxDialog by remember { mutableStateOf(false) }
    var showUnderstandingSheet by remember { mutableStateOf(false) }
    var showCompareDialog by remember { mutableStateOf(false) }
    var toolbarExpanded by remember { mutableStateOf(true) }
    var toolbarOffsetX by remember { mutableFloatStateOf(0f) }
    var toolbarOffsetY by remember { mutableFloatStateOf(0f) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) viewModel.startRecording()
    }

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Compact Top Workspace Bar
            Surface(
                tonalElevation = 2.dp,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { viewModel.flushReadingSessionAndLeave(onBack) }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "رجوع")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        BidiMedicalText(
                            text = state.document?.title ?: "جاري التحميل…",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                        )
                        if (state.pages.isNotEmpty()) {
                            Text(
                                text = "صفحة ${state.currentPageIndex + 1} من ${state.pages.size} · ${state.lectureStatus.labelAr}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (state.lectureStatus == com.dryaqeen.app.domain.model.LectureStatus.COMPLETED) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }

                    // Explicit lecture completion toggle (never auto-completed just by opening)
                    IconButton(onClick = { viewModel.toggleLectureCompleted() }) {
                        val done = state.lectureStatus == com.dryaqeen.app.domain.model.LectureStatus.COMPLETED
                        Icon(
                            if (done) Icons.Rounded.CheckCircle else Icons.Rounded.CheckCircleOutline,
                            contentDescription = if (done) "مكتملة" else "تحديد كمكتملة",
                            tint = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    // Page navigation stepper
                    IconButton(
                        enabled = state.currentPageIndex > 0,
                        onClick = { viewModel.goToPage(state.currentPageIndex - 1) },
                    ) { Icon(Icons.Rounded.ChevronRight, contentDescription = "السابقة") }
                    IconButton(
                        enabled = state.currentPageIndex < state.pages.lastIndex,
                        onClick = { viewModel.goToPage(state.currentPageIndex + 1) },
                    ) { Icon(Icons.Rounded.ChevronLeft, contentDescription = "التالية") }

                    // Reading View & Dual-Device Mode Menu
                    Box {
                        IconButton(onClick = { showViewMenu = true }) {
                            Icon(Icons.Rounded.ViewStream, contentDescription = "أوضاع العرض والتحرير")
                        }
                        DropdownMenu(expanded = showViewMenu, onDismissRequest = { showViewMenu = false }) {
                            ReadingViewMode.entries.forEach { mode ->
                                DropdownMenuItem(
                                    text = { Text(mode.labelAr) },
                                    onClick = {
                                        showViewMenu = false
                                        if (mode == ReadingViewMode.SPLIT_DOCUMENT) {
                                            showSplitPicker = true
                                        } else {
                                            viewModel.setViewMode(mode)
                                        }
                                    },
                                )
                            }
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("تكبير (+) — ${(zoomScale * 100).roundToInt()}%") },
                                onClick = {
                                    zoomScale = (zoomScale + 0.25f).coerceIn(
                                        com.dryaqeen.app.core.ink.StylusTouchPolicy.MIN_ZOOM,
                                        com.dryaqeen.app.core.ink.StylusTouchPolicy.MAX_ZOOM,
                                    )
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("تصغير (-) — ${(zoomScale * 100).roundToInt()}%") },
                                onClick = {
                                    zoomScale = (zoomScale - 0.25f).coerceIn(
                                        com.dryaqeen.app.core.ink.StylusTouchPolicy.MIN_ZOOM,
                                        com.dryaqeen.app.core.ink.StylusTouchPolicy.MAX_ZOOM,
                                    )
                                    if (zoomScale <= 1.0f) panOffset = Offset.Zero
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("إعادة التكبير إلى 100%") },
                                onClick = {
                                    zoomScale = 1f
                                    panOffset = Offset.Zero
                                    showViewMenu = false
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(if (state.fitWidthMode) "ملاءمة الصفحة" else "ملاءمة العرض") },
                                onClick = {
                                    zoomScale = if (!state.fitWidthMode) 1.25f else 1f
                                    panOffset = Offset.Zero
                                    viewModel.toggleFitWidth()
                                    showViewMenu = false
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("تدوير الصفحة 90° (${state.pageRotationDeg.toInt()}°)") },
                                onClick = { viewModel.rotatePage() },
                            )
                            DropdownMenuItem(
                                text = { Text(if (showThumbnails) "إخفاء شريط الصفحات" else "عرض مصغرات الصفحات") },
                                onClick = {
                                    showThumbnails = !showThumbnails
                                    showViewMenu = false
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(if (fullScreen) "إنهاء ملء الشاشة" else "ملء الشاشة") },
                                onClick = {
                                    fullScreen = !fullScreen
                                    showViewMenu = false
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("إدراج مربع نص") },
                                onClick = {
                                    showViewMenu = false
                                    showTextBoxDialog = true
                                },
                            )
                            if (state.clipboardAnnotation != null) {
                                DropdownMenuItem(
                                    text = { Text("لصق العنصر المنسوخ") },
                                    onClick = {
                                        viewModel.pasteAnnotation()
                                        showViewMenu = false
                                    },
                                )
                            }
                            HorizontalDivider()
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp).width(240.dp)) {
                                Text("وضع الجهاز (دون إغلاق المحاضرة)", style = MaterialTheme.typography.labelMedium)
                                Spacer(Modifier.height(6.dp))
                                com.dryaqeen.app.presentation.components.DeviceModeSelector(
                                    selectedMode = state.displayMode,
                                    onSelect = {
                                        viewModel.setDisplayMode(it)
                                        showViewMenu = false
                                    },
                                )
                            }
                        }
                    }

                    // Smart Medical Night Mode Menu
                    Box {
                        IconButton(onClick = { showNightMenu = true }) {
                            Icon(
                                Icons.Rounded.DarkMode,
                                contentDescription = "الوضع الليلي الطبي",
                                tint = if (state.nightModePreset != NightModePreset.ORIGINAL) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                        DropdownMenu(expanded = showNightMenu, onDismissRequest = { showNightMenu = false }) {
                            NightModePreset.entries.forEach { preset ->
                                DropdownMenuItem(
                                    text = { Text(preset.labelAr) },
                                    onClick = { viewModel.setNightMode(preset) },
                                )
                            }
                            HorizontalDivider()
                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp).width(220.dp)) {
                                Text("درجة المعالجة", style = MaterialTheme.typography.labelMedium)
                                Slider(
                                    value = state.nightIntensity,
                                    onValueChange = { viewModel.setNightMode(state.nightModePreset, it) },
                                    valueRange = 0.35f..1f,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("حماية الصور الطبية", style = MaterialTheme.typography.labelMedium)
                                    Switch(
                                        checked = state.preserveMedicalImages,
                                        onCheckedChange = { viewModel.togglePreserveMedicalImages() },
                                    )
                                }
                            }
                        }
                    }

                    // Expandable Side Margin toggle
                    IconButton(onClick = { viewModel.toggleSideMargin() }) {
                        Icon(
                            Icons.Rounded.ViewSidebar,
                            contentDescription = "الهامش الجانبي",
                            tint = if (state.sideMargin.isExpanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    // Audio Recorder toggle
                    IconButton(onClick = { showAudioBar = !showAudioBar }) {
                        Icon(
                            Icons.Rounded.GraphicEq,
                            contentDescription = "التسجيل الصوتي",
                            tint = if (state.recordingState == RecordingState.RECORDING) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    // AI Point to Explain current selection / page
                    IconButton(onClick = { viewModel.triggerPointToExplain(null) }) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = "شرح بالذكاء الاصطناعي", tint = MaterialTheme.colorScheme.primary)
                    }

                    // Export Menu (PNG or real Annotated PDF — original untouched)
                    Box {
                        IconButton(onClick = { showExportMenu = true }) {
                            Icon(Icons.Rounded.FileDownload, contentDescription = "تصدير")
                        }
                        DropdownMenu(expanded = showExportMenu, onDismissRequest = { showExportMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("تصدير PDF مشروح (Annotated PDF)") },
                                onClick = {
                                    showExportMenu = false
                                    viewModel.exportAnnotatedPdf()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("تصدير صورة PNG مع الهامش") },
                                onClick = {
                                    showExportMenu = false
                                    viewModel.exportCurrentPageWithMargin()
                                },
                            )
                        }
                    }
                }
            }

            // Thin Pink 3D Lecture Progress Bar
            if (state.pages.isNotEmpty() && !fullScreen) {
                com.dryaqeen.app.presentation.theme.Pink3DProgressBar(
                    progress = (state.currentPageIndex + 1).toFloat() / state.pages.size.coerceAtLeast(1),
                    height = 5.dp,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }

            // Smart Immersive Reader Study Modes (Reading / Annotation / Focus / AI / Revision / Presentation)
            AnimatedVisibility(visible = !fullScreen && state.studyMode != ReaderStudyMode.FOCUS && state.studyMode != ReaderStudyMode.PRESENTATION) {
                Surface(color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ReaderStudyMode.entries.forEach { mode ->
                            FilterChip(
                                selected = state.studyMode == mode,
                                onClick = {
                                    viewModel.setStudyMode(mode)
                                    if (mode == ReaderStudyMode.AI_LEARNING || mode == ReaderStudyMode.REVISION) {
                                        showUnderstandingSheet = true
                                    }
                                },
                                label = { Text(mode.labelAr, style = MaterialTheme.typography.labelMedium) },
                            )
                        }
                        AssistChip(
                            onClick = { showUnderstandingSheet = true },
                            label = { Text("أدوات الفهم والحفظ", style = MaterialTheme.typography.labelMedium) },
                            leadingIcon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary) },
                        )
                    }
                }
            }

            // Exit pill when in Focus or Presentation Mode
            AnimatedVisibility(visible = state.studyMode == ReaderStudyMode.FOCUS || state.studyMode == ReaderStudyMode.PRESENTATION) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("وضع ${state.studyMode.labelAr} نشط", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    TextButton(onClick = { viewModel.setStudyMode(ReaderStudyMode.ANNOTATION) }) {
                        Text("إظهار الأدوات")
                    }
                }
            }

            // Return-position banner («أهلين بعودتك يا دكتورة...»)
            state.resumePagePromptIndex?.let { resumeIdx ->
                if (!fullScreen) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "أهلين بعودتك يا دكتورة، آخر مرة وقفنا عند الصفحة ${resumeIdx + 1}.",
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { viewModel.jumpToResumePage() }) { Text("كمّلي من هنا") }
                            IconButton(onClick = { viewModel.dismissResumeBanner() }, modifier = Modifier.size(24.dp)) {
                                Icon(Icons.Rounded.Close, contentDescription = "إغلاق", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            // Quick Page Thumbnails Navigation Strip
            AnimatedVisibility(visible = showThumbnails && state.pages.isNotEmpty() && !fullScreen) {
                Surface(color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        state.pages.forEachIndexed { idx, _ ->
                            val active = idx == state.currentPageIndex
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .size(width = 48.dp, height = 56.dp)
                                    .border(
                                        width = if (active) 2.dp else 1.dp,
                                        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                        shape = RoundedCornerShape(10.dp),
                                    )
                                    .clickable { viewModel.goToPage(idx) },
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "${idx + 1}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Optional conversion notice for DOCX/PPTX
            state.document?.conversionNote?.let { note ->
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = note,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Audio Sync Bar
            AnimatedVisibility(visible = showAudioBar || state.recordingState != RecordingState.IDLE) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        when (state.recordingState) {
                            RecordingState.IDLE -> {
                                Button(
                                    onClick = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                                ) {
                                    Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("تسجيل متزامن مع الكتابة")
                                }
                            }
                            RecordingState.RECORDING, RecordingState.PAUSED -> {
                                Icon(
                                    Icons.Rounded.FiberManualRecord,
                                    contentDescription = null,
                                    tint = if (state.recordingState == RecordingState.RECORDING) Color(0xFFC84F82) else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    BidiTextUtils.formatDurationMs(state.recordingElapsedMs),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                IconButton(onClick = { viewModel.pauseOrResumeRecording() }) {
                                    Icon(
                                        if (state.recordingState == RecordingState.RECORDING) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = "إيقاف/استئناف",
                                    )
                                }
                                IconButton(onClick = { viewModel.stopRecording() }) {
                                    Icon(Icons.Rounded.Stop, contentDescription = "إنهاء وحفظ")
                                }
                            }
                        }
                        if (state.recordings.isNotEmpty()) {
                            Text("التسجيلات:", style = MaterialTheme.typography.labelLarge)
                            state.recordings.forEach { rec ->
                                AssistChip(
                                    onClick = {
                                        if (state.playbackState.activeRecordingId == rec.id) {
                                            viewModel.togglePlayback()
                                        } else {
                                            viewModel.playRecording(rec)
                                        }
                                    },
                                    label = {
                                        Text("${rec.title} (${BidiTextUtils.formatDurationMs(rec.durationMs)})")
                                    },
                                    leadingIcon = {
                                        Icon(
                                            if (state.playbackState.activeRecordingId == rec.id && state.playbackState.isPlaying) {
                                                Icons.Rounded.Pause
                                            } else {
                                                Icons.Rounded.PlayArrow
                                            },
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // Main Reading + Stylus + Side Margin Workspace
            if (state.isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Main Document Pane
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                            .pointerInput(state.inputPolicy, state.activeTool) {
                                // Non-conflicting touch-only pan/zoom detector:
                                // COMPLETELY ignores PointerType.Stylus so writing works at EVERY
                                // zoom level (50%–350%) without gesture theft or canceled strokes!
                                awaitEachGesture {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val pressed = event.changes.filter { it.pressed }
                                        if (pressed.isEmpty()) break

                                        val hasStylus = pressed.any { it.type == PointerType.Stylus }
                                        if (hasStylus && state.inputPolicy != InputPolicy.PAN_ONLY) {
                                            // Stylus owns this gesture — never zoom/pan or consume!
                                            continue
                                        }

                                        val allowTouchGesture =
                                            pressed.size >= 2 ||
                                                state.inputPolicy == InputPolicy.PAN_ONLY ||
                                                state.inputPolicy == InputPolicy.STYLUS_DRAW_FINGER_PAN ||
                                                state.activeTool == StylusTool.POINTER

                                        if (!allowTouchGesture) continue

                                        val zoomChange = event.calculateZoom()
                                        val panChange = event.calculatePan()
                                        if (zoomChange != 1f || panChange != Offset.Zero) {
                                            val nextZoom = (zoomScale * zoomChange).coerceIn(
                                                com.dryaqeen.app.core.ink.StylusTouchPolicy.MIN_ZOOM,
                                                com.dryaqeen.app.core.ink.StylusTouchPolicy.MAX_ZOOM,
                                            )
                                            zoomScale = nextZoom
                                            panOffset = if (nextZoom > 0.55f) {
                                                panOffset + panChange
                                            } else {
                                                Offset.Zero
                                            }
                                            if (pressed.size >= 2 || state.inputPolicy == InputPolicy.PAN_ONLY) {
                                                pressed.forEach { it.consume() }
                                            }
                                        }
                                    }
                                }
                            },
                    ) {
                        val bmp = state.currentPageBitmap
                        val memoizedPageImage = remember(bmp) { bmp?.asImageBitmap() }
                        if (state.viewMode == ReadingViewMode.CONTINUOUS_VERTICAL) {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize().padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                items(state.pages, key = { it.id }) { p ->
                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { viewModel.goToPage(p.pageIndex) },
                                        colors = CardDefaults.cardColors(
                                            containerColor = if (p.pageIndex == state.currentPageIndex) {
                                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant
                                            },
                                        ),
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp)) {
                                            Text("صفحة ${p.pageIndex + 1}", style = MaterialTheme.typography.titleMedium)
                                            if (p.extractedText.isNotBlank()) {
                                                BidiMedicalText(
                                                    text = p.extractedText.take(360),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    maxLines = 6,
                                                )
                                            }
                                            Text(
                                                "انقري لفتح هذه الصفحة في مساحة القلم",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            // Always-mounted unified graphicsLayer — ZERO SurfaceView, ZERO layer swapping!
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer(
                                        scaleX = zoomScale,
                                        scaleY = zoomScale,
                                        translationX = panOffset.x,
                                        translationY = panOffset.y,
                                        rotationZ = state.pageRotationDeg,
                                    ),
                            ) {
                                if (memoizedPageImage != null) {
                                    Image(
                                        bitmap = memoizedPageImage,
                                        contentDescription = "صفحة المحاضرة",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = if (state.fitWidthMode) ContentScale.FillWidth else ContentScale.Fit,
                                    )
                                } else {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Text(
                                            "لا توجد صورة معروضة لهذه الصفحة.",
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }

                                // Inserted Annotations on Page
                                state.annotations.filter { !it.isSideMargin }.forEach { ann ->
                                    InsertedAnnotationCard(
                                        annotation = ann,
                                        onDelete = { viewModel.deleteAnnotation(ann.id) },
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(16.dp),
                                    )
                                }

                                // Pure transparent Jetpack Compose Canvas overlay (zero SurfaceView / AndroidView / saveLayer)
                                InkDrawingSurface(
                                    strokes = state.strokes,
                                    textureStore = viewModel.textureStore,
                                    currentBrush = currentBrush,
                                    onGetNextBrush = { viewModel.getCurrentBrush() },
                                    activeTool = state.activeTool,
                                    inputPolicy = state.inputPolicy,
                                    laserTrail = state.laserTrail,
                                    onStrokesFinished = { viewModel.onMainStrokesFinished(it) },
                                    onEraseStart = { viewModel.startErase(false) },
                                    onErase = { x, y -> viewModel.eraseAt(x, y, false) },
                                    onEraseEnd = { viewModel.endErase(false) },
                                    onLassoComplete = { rect -> viewModel.triggerPointToExplain(rect) },
                                    onPointExplainTap = { off -> viewModel.triggerPointExplainAtTap(off) },
                                    onPointerTapStroke = { off -> viewModel.onPointerTap(off) },
                                    onLaserPoints = { pts -> viewModel.onLaserUpdate(pts) },
                                    onCanvasSizeChanged = { sz -> viewModel.updateCanvasSize(sz) },
                                    inkRenderMode = state.inkRenderMode,
                                    isTransformedOrScrollable = true,
                                )
                            }
                        }

                        // Shape Recognition Accept / Revert prompt
                        state.pendingShapeSnap?.let { snap ->
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(12.dp),
                                shape = RoundedCornerShape(14.dp),
                                shadowElevation = 6.dp,
                                color = MaterialTheme.colorScheme.surface,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Text("تحويل إلى ${snap.recognized.type.labelAr}؟", style = MaterialTheme.typography.labelLarge)
                                    Button(onClick = { viewModel.acceptShapeSnap() }) { Text("قبول") }
                                    TextButton(onClick = { viewModel.dismissShapeSnap() }) { Text("إبقاء الأصل") }
                                }
                            }
                        }
                    }

                    // Secondary Split / Side-by-Side Pane
                    if (state.viewMode == ReadingViewMode.SIDE_BY_SIDE && state.secondSideBySideBitmap != null) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
                        ) {
                            Image(
                                bitmap = state.secondSideBySideBitmap!!.asImageBitmap(),
                                contentDescription = "الصفحة المجاورة",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Fit,
                            )
                        }
                    } else if (state.viewMode == ReadingViewMode.SPLIT_DOCUMENT && state.splitSecondBitmap != null) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
                        ) {
                            Column(modifier = Modifier.fillMaxSize()) {
                                Surface(color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = state.splitSecondDocument?.title.orEmpty(),
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                    )
                                }
                                Image(
                                    bitmap = state.splitSecondBitmap!!.asImageBitmap(),
                                    contentDescription = "مستند مقارن",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Fit,
                                )
                            }
                        }
                    }

                    // Expandable Side Margin / Lecture + Notes Workspace
                    if (state.sideMargin.isExpanded || state.viewMode == ReadingViewMode.LECTURE_AND_NOTES) {
                        Row(modifier = Modifier.fillMaxHeight()) {
                            // Drag handle to resize margin width
                            Box(
                                modifier = Modifier
                                    .width(12.dp)
                                    .fillMaxHeight()
                                    .pointerInput(Unit) {
                                        detectDragGestures(
                                            onDragEnd = { viewModel.commitSideMarginConfig() },
                                        ) { change, dragAmount ->
                                            change.consume()
                                            // RTL: dragging left expands side margin
                                            viewModel.updateSideMarginWidth(-dragAmount.x / 2f)
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.DragHandle, contentDescription = "تغيير عرض الهامش", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }

                            SideMarginPane(
                                style = state.sideMargin.style,
                                widthDp = state.sideMargin.widthDp,
                                strokes = state.marginStrokes,
                                annotations = state.annotations.filter { it.isSideMargin },
                                textureStore = viewModel.textureStore,
                                currentBrush = currentBrush,
                                onGetNextBrush = { viewModel.getCurrentBrush() },
                                activeTool = state.activeTool,
                                inputPolicy = state.inputPolicy,
                                onChangeStyle = { viewModel.commitSideMarginConfig(it) },
                                onStrokesFinished = { viewModel.onMarginStrokesFinished(it) },
                                onEraseStart = { viewModel.startErase(true) },
                                onErase = { x, y -> viewModel.eraseAt(x, y, true) },
                                onEraseEnd = { viewModel.endErase(true) },
                                onDeleteAnnotation = { viewModel.deleteAnnotation(it) },
                            )
                        }
                    }
                }
            }
        }

        // Draggable Floating Stylus Toolbar
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp)
                .offset { IntOffset(toolbarOffsetX.roundToInt(), toolbarOffsetY.roundToInt()) },
            shape = RoundedCornerShape(22.dp),
            tonalElevation = 6.dp,
            shadowElevation = 8.dp,
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(
                    modifier = Modifier
                        .pointerInput(Unit) {
                            detectDragGestures { change, drag ->
                                change.consume()
                                toolbarOffsetX += drag.x
                                toolbarOffsetY += drag.y
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    IconButton(onClick = { toolbarExpanded = !toolbarExpanded }, modifier = Modifier.size(34.dp)) {
                        Icon(
                            if (toolbarExpanded) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                            contentDescription = "طي/توسيع شريط الأدوات",
                        )
                    }

                    if (toolbarExpanded) {
                        val toolIcons = listOf(
                            StylusTool.PEN to Icons.Rounded.Edit,
                            StylusTool.BALLPOINT to Icons.Rounded.Draw,
                            StylusTool.HIGHLIGHTER to Icons.Rounded.Highlight,
                            StylusTool.PENCIL to Icons.Rounded.BorderColor,
                            StylusTool.LASER to Icons.Rounded.Flare,
                            StylusTool.ERASER to Icons.Rounded.Layers,
                            StylusTool.LASSO to Icons.Rounded.Gesture,
                            StylusTool.POINTER to Icons.Rounded.NearMe,
                        )
                        toolIcons.forEach { (tool, icon) ->
                            val selected = state.activeTool == tool
                            IconButton(
                                onClick = { viewModel.selectTool(tool) },
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent),
                            ) {
                                Icon(
                                    icon,
                                    contentDescription = tool.labelAr,
                                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }

                        // Brush Color/Size dot
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(state.brushColor)
                                .border(2.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                .clickable { showBrushSettings = !showBrushSettings },
                        )

                        IconButton(enabled = state.canUndo, onClick = { viewModel.undo() }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "تراجع")
                        }
                        IconButton(enabled = state.canRedo, onClick = { viewModel.redo() }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "إعادة")
                        }

                        // Stylus/Finger input policy quick cycle
                        IconButton(
                            onClick = {
                                val next = when (state.inputPolicy) {
                                    InputPolicy.STYLUS_DRAW_FINGER_PAN -> InputPolicy.BOTH_DRAW
                                    InputPolicy.BOTH_DRAW -> InputPolicy.PAN_ONLY
                                    InputPolicy.PAN_ONLY -> InputPolicy.STYLUS_DRAW_FINGER_PAN
                                }
                                viewModel.setInputPolicy(next)
                            },
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                if (state.inputPolicy == InputPolicy.PAN_ONLY) Icons.Rounded.TouchApp else Icons.Rounded.Brush,
                                contentDescription = state.inputPolicy.labelAr,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                }

                // Expandable brush & eraser settings popover
                AnimatedVisibility(visible = showBrushSettings || state.activeTool == StylusTool.ERASER && toolbarExpanded) {
                    Column(
                        modifier = Modifier
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                            .width(340.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (state.activeTool == StylusTool.ERASER) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                EraserMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = state.eraserMode == mode,
                                        onClick = { viewModel.setEraserMode(mode) },
                                        label = { Text(mode.labelAr) },
                                    )
                                }
                            }
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                paletteColors.forEach { c ->
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(c)
                                            .border(
                                                width = if (state.brushColor == c) 3.dp else 1.dp,
                                                color = if (state.brushColor == c) MaterialTheme.colorScheme.primary else Color.LightGray,
                                                shape = CircleShape,
                                            )
                                            .clickable { viewModel.updateBrushSettings(color = c) },
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("السماكة", style = MaterialTheme.typography.labelMedium)
                                Slider(
                                    value = state.brushSize,
                                    onValueChange = { viewModel.updateBrushSettings(size = it) },
                                    valueRange = 1.5f..28f,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val isHl = state.activeTool == StylusTool.HIGHLIGHTER
                                val displayOpacity = if (isHl) {
                                    com.dryaqeen.app.core.ink.StylusTouchPolicy.normalizeHighlighterAlpha(state.brushOpacity)
                                } else {
                                    state.brushOpacity
                                }
                                Text("الشفافية ${(displayOpacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium)
                                Slider(
                                    value = displayOpacity,
                                    onValueChange = { viewModel.updateBrushSettings(opacity = it) },
                                    valueRange = if (isHl) {
                                        com.dryaqeen.app.core.ink.StylusTouchPolicy.HIGHLIGHTER_MIN_ALPHA..com.dryaqeen.app.core.ink.StylusTouchPolicy.HIGHLIGHTER_MAX_ALPHA
                                    } else {
                                        0.2f..1f
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Loading indicator for Gemini AI
        if (state.isAiLoading) {
            Surface(
                modifier = Modifier.align(Alignment.Center),
                shape = RoundedCornerShape(16.dp),
                shadowElevation = 8.dp,
                color = MaterialTheme.colorScheme.surface,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                    Text("جارٍ تحليل المقتطف عبر Gemini…")
                }
            }
        }

        // Draggable Floating Explanation Panel
        state.activeExplanation?.let { exp ->
            FloatingExplanationPanel(
                explanation = exp,
                onInsertOnPage = { viewModel.insertExplanationOnPage() },
                onPinToSideMargin = { viewModel.pinExplanationToSideMargin() },
                onSaveToSummaries = { viewModel.saveExplanationToSummaries() },
                onClose = { viewModel.closeExplanation() },
                modifier = Modifier.align(Alignment.CenterEnd).padding(20.dp),
            )
        }

        // Consent Dialog before any data leaves device
        state.pendingAiRequest?.let { req ->
            AiConsentDialog(
                selectedTextPreview = req.selectedText,
                hasImageSnippet = req.imageBytes != null,
                ocrNoteAr = req.ocrNoteAr,
                modelName = req.modelName,
                onConfirm = { viewModel.confirmAndSendAiRequest() },
                onDismiss = { viewModel.dismissAiConsent() },
            )
        }

        // Split Screen Second Document Picker
        if (showSplitPicker) {
            AlertDialog(
                onDismissRequest = { showSplitPicker = false },
                title = { Text("اختيار مستند للعرض المتزامن") },
                text = {
                    LazyColumn(modifier = Modifier.height(260.dp)) {
                        items(state.allDocuments) { doc ->
                            Text(
                                text = "${doc.title} (${doc.pageCount} ص)",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showSplitPicker = false
                                        viewModel.openSplitSecondDocument(doc)
                                    }
                                    .padding(vertical = 10.dp, horizontal = 4.dp),
                            )
                            HorizontalDivider()
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showSplitPicker = false }) { Text("إغلاق") }
                },
            )
        }

        if (showTextBoxDialog) {
            var boxText by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { showTextBoxDialog = false },
                title = { Text("إدراج مربع نص فوق الصفحة") },
                text = {
                    androidx.compose.material3.OutlinedTextField(
                        value = boxText,
                        onValueChange = { boxText = it },
                        label = { Text("اكتبي الملاحظة أو التعليق الطبي…") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
                confirmButton = {
                    Button(onClick = {
                        viewModel.insertTextBox(boxText)
                        showTextBoxDialog = false
                    }) { Text("إدراج") }
                },
                dismissButton = {
                    TextButton(onClick = { showTextBoxDialog = false }) { Text("إلغاء") }
                },
            )
        }

        if (showUnderstandingSheet) {
            AlertDialog(
                onDismissRequest = { showUnderstandingSheet = false },
                title = { Text("أدوات الفهم والحفظ للصفحة ${state.currentPageIndex + 1}") },
                text = {
                    LazyColumn(modifier = Modifier.height(340.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val actions = listOf(
                            "explain" to "اشرح لي هذه الصفحة ببساطة",
                            "summarize" to "لخّص الصفحة",
                            "keypoints" to "استخرج أهم النقاط",
                            "terms" to "وضّح المصطلحات الطبية",
                            "clinical" to "اربط المعلومة بحالة سريرية",
                            "diagram" to "أنشئ رسماً تخطيطياً نصياً",
                            "quiz" to "اختبرني في هذه الصفحة",
                            "memorize" to "ما الذي يجب حفظه؟",
                            "cloze" to "استرجاع نشط + Cloze (دون إنترنت)",
                            "compare" to "ما الفرق بين مصطلحين؟",
                        )
                        items(actions) { (key, label) ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                                modifier = Modifier.fillMaxWidth().clickable {
                                    showUnderstandingSheet = false
                                    if (key == "compare") showCompareDialog = true
                                    else viewModel.runPageUnderstandingTool(key)
                                },
                            ) {
                                Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(12.dp))
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showUnderstandingSheet = false }) { Text("إغلاق") }
                },
            )
        }

        if (showCompareDialog) {
            var termA by remember { mutableStateOf("") }
            var termB by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { showCompareDialog = false },
                title = { Text("المقارنة بين مصطلحين أو مرضين") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        androidx.compose.material3.OutlinedTextField(value = termA, onValueChange = { termA = it }, label = { Text("المصطلح الأول") }, singleLine = true)
                        androidx.compose.material3.OutlinedTextField(value = termB, onValueChange = { termB = it }, label = { Text("المصطلح الثاني") }, singleLine = true)
                    }
                },
                confirmButton = {
                    Button(enabled = termA.isNotBlank() && termB.isNotBlank(), onClick = {
                        showCompareDialog = false
                        viewModel.runPageUnderstandingTool("compare", termA.trim(), termB.trim())
                    }) { Text("قارن الآن") }
                },
                dismissButton = { TextButton(onClick = { showCompareDialog = false }) { Text("إلغاء") } },
            )
        }

        if (state.understandingTitle != null && (state.understandingLoading || state.understandingBody != null)) {
            AlertDialog(
                onDismissRequest = { viewModel.clearUnderstandingResult() },
                title = { Text(state.understandingTitle ?: "") },
                text = {
                    if (state.understandingLoading) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp))
                            Text("جارٍ تحليل الصفحة…")
                        }
                    } else {
                        Column(modifier = Modifier.height(300.dp).verticalScroll(rememberScrollState())) {
                            BidiMedicalText(text = state.understandingBody.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { viewModel.clearUnderstandingResult() }) { Text("حسناً") }
                },
            )
        }

        com.dryaqeen.app.presentation.theme.LectureCelebration3DOverlay(
            visible = state.showCelebration,
            message = state.celebrationMessage,
            soundEnabled = state.celebrationSoundEnabled,
            onDismiss = { viewModel.dismissCelebration() },
        )

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 64.dp),
        )
    }
}

@Composable
private fun SideMarginPane(
    style: SideMarginStyle,
    widthDp: Float,
    strokes: List<androidx.ink.strokes.Stroke>,
    annotations: List<AnnotationItem>,
    textureStore: com.dryaqeen.app.core.ink.AppTextureBitmapStore,
    currentBrush: androidx.ink.brush.Brush,
    onGetNextBrush: () -> androidx.ink.brush.Brush,
    activeTool: StylusTool,
    inputPolicy: InputPolicy,
    onChangeStyle: (SideMarginStyle) -> Unit,
    onStrokesFinished: (List<androidx.ink.strokes.Stroke>) -> Unit,
    onEraseStart: () -> Unit,
    onErase: (Float, Float) -> Unit,
    onEraseEnd: () -> Unit,
    onDeleteAnnotation: (Long) -> Unit,
) {
    Surface(
        modifier = Modifier
            .width(widthDp.dp)
            .fillMaxHeight()
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFFFFF8FA),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("الهامش الجانبي", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onTertiaryContainer)
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    SideMarginStyle.entries.forEach { st ->
                        TextButton(
                            onClick = { onChangeStyle(st) },
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                        ) {
                            Text(
                                st.labelAr,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (style == st) FontWeight.Bold else FontWeight.Normal,
                            )
                        }
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                // Background ruled / dotted / blank paper pattern
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val lineColor = Color(0xFFF0D4E0)
                    when (style) {
                        SideMarginStyle.BLANK -> Unit
                        SideMarginStyle.LINED -> {
                            var y = 40f
                            while (y < size.height) {
                                drawLine(lineColor, Offset(18f, y), Offset(size.width - 18f, y), strokeWidth = 1.4f)
                                y += 44f
                            }
                        }
                        SideMarginStyle.DOTTED -> {
                            var y = 32f
                            while (y < size.height) {
                                var x = 26f
                                while (x < size.width - 16f) {
                                    drawCircle(lineColor, radius = 2.1f, center = Offset(x, y))
                                    x += 34f
                                }
                                y += 34f
                            }
                        }
                    }
                }

                // Pinned explanation cards in margin
                if (annotations.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        annotations.forEach { ann ->
                            InsertedAnnotationCard(annotation = ann, onDelete = { onDeleteAnnotation(ann.id) })
                        }
                    }
                }

                // Independent Ink layer on the expandable side margin
                InkDrawingSurface(
                    strokes = strokes,
                    textureStore = textureStore,
                    currentBrush = currentBrush,
                    onGetNextBrush = onGetNextBrush,
                    activeTool = activeTool,
                    inputPolicy = inputPolicy,
                    laserTrail = emptyList(),
                    onStrokesFinished = onStrokesFinished,
                    onEraseStart = onEraseStart,
                    onErase = onErase,
                    onEraseEnd = onEraseEnd,
                    onLassoComplete = {},
                    onPointExplainTap = {},
                    onPointerTapStroke = {},
                    onLaserPoints = {},
                    inkRenderMode = com.dryaqeen.app.domain.model.InkRenderMode.CANVAS_STABLE,
                    isTransformedOrScrollable = true,
                )
            }
        }
    }
}

@Composable
private fun InsertedAnnotationCard(
    annotation: AnnotationItem,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(0.95f),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f)),
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("شرح مثبت", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                IconButton(onClick = onDelete, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Rounded.Delete, contentDescription = "حذف الشرح", modifier = Modifier.size(16.dp))
                }
            }
            BidiMedicalText(text = annotation.content, style = MaterialTheme.typography.bodyMedium, maxLines = 8)
            if (annotation.metadataJson.startsWith("<svg")) {
                SafeSvgDiagramView(rawSvg = annotation.metadataJson, modifier = Modifier.height(140.dp))
            }
        }
    }
}
