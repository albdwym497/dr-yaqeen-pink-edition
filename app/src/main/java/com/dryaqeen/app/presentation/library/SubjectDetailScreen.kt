package com.dryaqeen.app.presentation.library

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.ink.strokes.Stroke
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dryaqeen.app.core.ink.BrushFactory
import com.dryaqeen.app.core.ink.InkSerializer
import com.dryaqeen.app.domain.model.InputPolicy
import com.dryaqeen.app.domain.model.LectureStatus
import com.dryaqeen.app.domain.model.StylusTool
import com.dryaqeen.app.domain.model.SubjectNote
import com.dryaqeen.app.presentation.components.BidiMedicalText
import com.dryaqeen.app.presentation.reader.InkDrawingSurface
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val noteJson = Json { ignoreUnknownKeys = true }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SubjectDetailScreen(
    onBack: () -> Unit,
    onOpenReader: (Long, Int) -> Unit,
    onOpenFlashcards: () -> Unit,
    onOpenMcq: () -> Unit,
    viewModel: SubjectDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddFolder by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf<SubjectNote?>(null) }
    var showNoteEditor by remember { mutableStateOf(false) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.importFileToSubject(uri.toString())
    }

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let {
            snackbar.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    val subjectColor = Color(state.subject?.colorHex ?: 0xFFD96B98L)

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Subject Workspace Header
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "رجوع للمكتبة")
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(state.subject?.nameAr ?: "المادة الطبية", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            BidiMedicalText(
                                text = state.subject?.nameEn ?: "",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    // Metrics chips + Progress Bar
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        InfoBadge("نسبة الإنجاز: ${state.averageProgressPercent}%", subjectColor)
                        InfoBadge("المحاضرات/الملفات: ${state.documents.size}", MaterialTheme.colorScheme.primary)
                        InfoBadge("الملاحظات: ${state.notes.size}", MaterialTheme.colorScheme.secondary)
                        InfoBadge("مكتملة: ${state.completedCount}", Color(0xFF4E8572))
                    }

                    LinearProgressIndicator(
                        progress = { state.averageProgressPercent / 100f },
                        modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                        color = subjectColor,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    )

                    state.lastStudiedTitle?.let { last ->
                        val dateStr = state.lastStudiedAt?.let {
                            SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date(it))
                        }.orEmpty()
                        Text(
                            text = "آخر زيارة: $last · ص ${state.lastStudiedPage + 1} · $dateStr",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            enabled = !state.isImporting,
                            onClick = { filePicker.launch(arrayOf("*/*")) },
                        ) {
                            if (state.isImporting) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                            } else {
                                Icon(Icons.Rounded.UploadFile, null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text("استيراد محاضرة/شيت")
                        }
                        OutlinedButton(onClick = {
                            editingNote = null
                            showNoteEditor = true
                        }) {
                            Icon(Icons.Rounded.NoteAdd, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("إنشاء ملاحظة")
                        }
                        OutlinedButton(onClick = { showAddFolder = true }) {
                            Icon(Icons.Rounded.CreateNewFolder, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("مجلد")
                        }
                    }
                }
            }

            // Subject Tabs
            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("المحاضرات") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("الملاحظات (${state.notes.size})") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("الملخصات") })
                Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("البطاقات") })
            }

            when (selectedTab) {
                0 -> {
                    // Isolated Documents & Folders
                    Column(modifier = Modifier.weight(1f).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (state.folders.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item {
                                    FilterChip(
                                        selected = state.selectedFolderId == null,
                                        onClick = { viewModel.selectFolder(null) },
                                        label = { Text("الكل") },
                                    )
                                }
                                items(state.folders, key = { it.id }) { f ->
                                    FilterChip(
                                        selected = state.selectedFolderId == f.id,
                                        onClick = { viewModel.selectFolder(f.id) },
                                        label = { Text(f.name) },
                                        leadingIcon = { Icon(Icons.Rounded.Folder, null, modifier = Modifier.size(15.dp)) },
                                    )
                                }
                            }
                        }
                        val visibleDocs = if (state.selectedFolderId == null) state.documents
                        else state.documents.filter { it.folderId == state.selectedFolderId }

                        if (visibleDocs.isEmpty()) {
                            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Text("لا توجد محاضرات أو شيتات في هذه المادة بعد.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(visibleDocs, key = { it.id }) { doc ->
                                    val prog = state.progressMap[doc.id]
                                    val status = prog?.status ?: LectureStatus.NOT_STARTED
                                    OutlinedCard(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onOpenReader(doc.id, prog?.lastPageIndex ?: doc.lastReadPage) },
                                        shape = RoundedCornerShape(16.dp),
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                Icon(Icons.Rounded.Description, null, tint = subjectColor)
                                                Column(modifier = Modifier.weight(1f)) {
                                                    BidiMedicalText(text = doc.title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                                                    Text(
                                                        "${doc.documentType.displayLabel} · ${doc.pageCount} صفحة · ${status.labelAr} (${prog?.progressPercent ?: 0}%)",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                IconButton(onClick = { viewModel.toggleFavoriteDocument(doc.id) }) {
                                                    Icon(
                                                        if (doc.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                                        contentDescription = "مفضلة",
                                                        tint = if (doc.isFavorite) Color(0xFFC84F82) else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                IconButton(onClick = {
                                                    val next = if (status == LectureStatus.COMPLETED) LectureStatus.IN_PROGRESS else LectureStatus.COMPLETED
                                                    viewModel.setDocumentStatus(doc, next)
                                                }) {
                                                    Icon(
                                                        Icons.Rounded.CheckCircle,
                                                        contentDescription = "تبديل الإكمال",
                                                        tint = if (status == LectureStatus.COMPLETED) Color(0xFF4E8572) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                                    )
                                                }
                                                IconButton(onClick = { viewModel.deleteDocument(doc.id) }) {
                                                    Icon(Icons.Rounded.Delete, contentDescription = "حذف")
                                                }
                                            }
                                            LinearProgressIndicator(
                                                progress = { (prog?.progressPercent ?: 0) / 100f },
                                                modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(3.dp)),
                                                color = subjectColor,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    // Isolated Per-Subject Notebook (text + stylus ink + image + Gemini excerpt)
                    Column(modifier = Modifier.weight(1f).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                editingNote = null
                                showNoteEditor = true
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Rounded.NoteAdd, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("إنشاء ملاحظة مستقلة لـ ${state.subject?.nameAr ?: "المادة"}")
                        }
                        if (state.notes.isEmpty()) {
                            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Text(
                                    "دفتر ملاحظات ${state.subject?.nameAr ?: "المادة"} فارغ.\nدوّني ملاحظاتك بالكتابة أو القلم الذكي أو الصور هنا دون أن تختلط بأي مادة أخرى.",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                                items(state.notes, key = { it.id }) { note ->
                                    val linkedDoc = state.documents.firstOrNull { it.id == note.documentId }
                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                editingNote = note
                                                showNoteEditor = true
                                            },
                                        shape = RoundedCornerShape(16.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    BidiMedicalText(text = note.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                                    if (linkedDoc != null) {
                                                        Text(
                                                            "مرتبطة بـ: ${linkedDoc.title}${note.pageNumber?.let { " · ص $it" } ?: ""}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = subjectColor,
                                                        )
                                                    }
                                                }
                                                IconButton(onClick = { viewModel.toggleNoteFavorite(note) }) {
                                                    Icon(
                                                        if (note.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                                        contentDescription = "مفضلة",
                                                        tint = if (note.isFavorite) Color(0xFFC84F82) else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                IconButton(onClick = {
                                                    editingNote = note
                                                    showNoteEditor = true
                                                }) { Icon(Icons.Rounded.Edit, contentDescription = "تعديل") }
                                                IconButton(onClick = { viewModel.deleteNote(note.id) }) {
                                                    Icon(Icons.Rounded.Delete, contentDescription = "حذف")
                                                }
                                            }
                                            if (note.bodyText.isNotBlank()) {
                                                BidiMedicalText(text = note.bodyText, style = MaterialTheme.typography.bodyMedium, maxLines = 4)
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                if (note.strokesJson.length > 4) {
                                                    InfoBadge("تحتوي رسم بالقلم", MaterialTheme.colorScheme.primary)
                                                }
                                                if (note.imagePaths.isNotEmpty()) {
                                                    InfoBadge("${note.imagePaths.size} صورة", MaterialTheme.colorScheme.secondary)
                                                }
                                                if (note.aiExcerpt.isNotBlank()) {
                                                    InfoBadge("شرح Gemini", Color(0xFF7D557C))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    // Subject-scoped Summaries & Audio Recordings
                    LazyColumn(
                        modifier = Modifier.weight(1f).padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item {
                            Text("ملخصات المادة (${state.summaries.size})", style = MaterialTheme.typography.titleMedium)
                        }
                        if (state.summaries.isEmpty()) {
                            item { Text("لا توجد ملخصات محفوظة لهذه المادة بعد.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        } else {
                            items(state.summaries, key = { it.id }) { sum ->
                                OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        BidiMedicalText(text = sum.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                        BidiMedicalText(text = sum.explanationBody, style = MaterialTheme.typography.bodyMedium, maxLines = 4)
                                    }
                                }
                            }
                        }
                        item {
                            Spacer(Modifier.height(8.dp))
                            Text("التسجيلات الصوتية (${state.recordings.size})", style = MaterialTheme.typography.titleMedium)
                        }
                        if (state.recordings.isEmpty()) {
                            item { Text("لا توجد تسجيلات صوتية مرتبطة بمحاضرات هذه المادة.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        } else {
                            items(state.recordings, key = { it.id }) { rec ->
                                val isPlaying = state.playbackState.filePath == rec.filePath && state.playbackState.isPlaying
                                OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Icon(Icons.Rounded.GraphicEq, null, tint = subjectColor)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(rec.title, style = MaterialTheme.typography.titleSmall)
                                            Text("${rec.durationMs / 1000} ثانية", style = MaterialTheme.typography.labelSmall)
                                        }
                                        IconButton(onClick = { viewModel.playRecording(rec) }) {
                                            Icon(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                3 -> {
                    // Subject-scoped Flashcards & USMLE MCQs
                    LazyColumn(
                        modifier = Modifier.weight(1f).padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = onOpenFlashcards) { Text("فتح مركز البطاقات (${state.flashcards.size})") }
                                OutlinedButton(onClick = onOpenMcq) { Text("أسئلة الاختبار (${state.mcqs.size})") }
                            }
                        }
                        items(state.flashcards, key = { it.card.id }) { fc ->
                            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    BidiMedicalText(text = fc.card.front, style = MaterialTheme.typography.titleSmall)
                                    BidiMedicalText(text = fc.card.back, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        items(state.mcqs, key = { it.id }) { q ->
                            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    BidiMedicalText(text = q.vignette, style = MaterialTheme.typography.bodyMedium, maxLines = 3)
                                }
                            }
                        }
                    }
                }
            }
        }

        SnackbarHost(hostState = snackbar, modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }

    if (showAddFolder) {
        var name by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("lecture") }
        AlertDialog(
            onDismissRequest = { showAddFolder = false },
            title = { Text("إنشاء مجلد داخل ${state.subject?.nameAr ?: "المادة"}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("اسم المجلد") })
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("lecture" to "محاضرات", "sheet" to "شيتات", "reference" to "مراجع", "book" to "كتب").forEach { (k, label) ->
                            FilterChip(selected = category == k, onClick = { category = k }, label = { Text(label) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.addFolder(name, category)
                    showAddFolder = false
                }) { Text("إنشاء") }
            },
            dismissButton = { TextButton(onClick = { showAddFolder = false }) { Text("إلغاء") } },
        )
    }

    if (showNoteEditor) {
        SubjectNoteEditorDialog(
            initialNote = editingNote,
            documents = state.documents.map { it.id to it.title },
            textureStore = viewModel.textureStore,
            onPickImageCopy = { uri -> viewModel.copyNoteImageToStorage(uri) },
            onDismiss = { showNoteEditor = false },
            onSave = { id, title, body, strokesJson, imgs, aiExcerpt, docId, pageNum, fav ->
                viewModel.saveNote(id, title, body, strokesJson, imgs, aiExcerpt, docId, pageNum, fav)
                showNoteEditor = false
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SubjectNoteEditorDialog(
    initialNote: SubjectNote?,
    documents: List<Pair<Long, String>>,
    textureStore: com.dryaqeen.app.core.ink.AppTextureBitmapStore,
    onPickImageCopy: suspend (String) -> String?,
    onDismiss: () -> Unit,
    onSave: (Long, String, String, String, List<String>, String, Long?, Int?, Boolean) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf(initialNote?.title.orEmpty()) }
    var body by remember { mutableStateOf(initialNote?.bodyText.orEmpty()) }
    var aiExcerpt by remember { mutableStateOf(initialNote?.aiExcerpt.orEmpty()) }
    var selectedDocId by remember { mutableStateOf(initialNote?.documentId) }
    var pageText by remember { mutableStateOf(initialNote?.pageNumber?.toString().orEmpty()) }
    var showSketchPad by remember { mutableStateOf(false) }
    val imagePaths = remember { mutableStateListOf<String>().apply { addAll(initialNote?.imagePaths.orEmpty()) } }
    val inkStrokes = remember {
        mutableStateListOf<Stroke>().apply {
            val raw = initialNote?.strokesJson ?: "[]"
            runCatching {
                noteJson.decodeFromString<List<String>>(raw).mapNotNull { InkSerializer.deserialize(it)?.stroke }
            }.getOrNull()?.let { addAll(it) }
        }
    }
    val brush = remember { BrushFactory.createBrush(StylusTool.PEN, Color(0xFF49313D), 4f) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                onPickImageCopy(uri.toString())?.let { copied -> imagePaths.add(copied) }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialNote == null) "ملاحظة جديدة" else "تعديل الملاحظة") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("عنوان الملاحظة") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text("نص الملاحظة (يدعم العربية والمصطلحات الإنجليزية)") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = aiExcerpt,
                    onValueChange = { aiExcerpt = it },
                    label = { Text("مقتطف / شرح Gemini (اختياري)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (documents.isNotEmpty()) {
                    Text("ربط بمحاضرة (اختياري):", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(selected = selectedDocId == null, onClick = { selectedDocId = null }, label = { Text("بدون") })
                        }
                        items(documents) { (id, docTitle) ->
                            FilterChip(selected = selectedDocId == id, onClick = { selectedDocId = id }, label = { Text(docTitle.take(18)) })
                        }
                    }
                    OutlinedTextField(
                        value = pageText,
                        onValueChange = { pageText = it.filter(Char::isDigit) },
                        label = { Text("رقم الصفحة (اختياري)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { showSketchPad = !showSketchPad }) {
                        Icon(Icons.Rounded.Draw, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (showSketchPad) "إخفاء الرسم (${inkStrokes.size})" else "رسم بالقلم (${inkStrokes.size})")
                    }
                    OutlinedButton(onClick = { imagePicker.launch("image/*") }) {
                        Icon(Icons.Rounded.Image, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("إدراج صورة")
                    }
                }

                if (showSketchPad) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp)),
                    ) {
                        InkDrawingSurface(
                            strokes = inkStrokes.toList(),
                            textureStore = textureStore,
                            currentBrush = brush,
                            onGetNextBrush = { brush },
                            activeTool = StylusTool.PEN,
                            inputPolicy = InputPolicy.BOTH_DRAW,
                            laserTrail = emptyList(),
                            onStrokesFinished = { added -> inkStrokes.addAll(added) },
                            onEraseStart = {},
                            onErase = { _, _ -> },
                            onEraseEnd = {},
                            onLassoComplete = {},
                            onPointExplainTap = {},
                            onPointerTapStroke = {},
                            onLaserPoints = {},
                            inkRenderMode = com.dryaqeen.app.domain.model.InkRenderMode.CANVAS_STABLE,
                            isTransformedOrScrollable = true,
                            modifier = Modifier.fillMaxSize(),
                        )
                        if (inkStrokes.isNotEmpty()) {
                            TextButton(
                                onClick = { inkStrokes.clear() },
                                modifier = Modifier.align(Alignment.TopEnd),
                            ) { Text("مسح الرسم") }
                        }
                    }
                }

                if (imagePaths.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(imagePaths) { p ->
                            val bmp = remember(p) {
                                if (File(p).exists()) BitmapFactory.decodeFile(p) else null
                            }
                            if (bmp != null) {
                                Box {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "صورة مرفقة",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(72.dp).clip(RoundedCornerShape(10.dp)),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val serialized = noteJson.encodeToString(
                    inkStrokes.map { InkSerializer.serialize(it, "PEN", 1000f, 600f) },
                )
                onSave(
                    initialNote?.id ?: 0L,
                    title,
                    body,
                    serialized,
                    imagePaths.toList(),
                    aiExcerpt,
                    selectedDocId,
                    pageText.toIntOrNull(),
                    initialNote?.isFavorite ?: false,
                )
            }) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } },
    )
}

@Composable
private fun InfoBadge(text: String, color: Color) {
    Surface(color = color.copy(alpha = 0.14f), shape = RoundedCornerShape(14.dp)) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}
