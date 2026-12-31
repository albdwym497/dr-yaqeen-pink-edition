package com.dryaqeen.app.presentation.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NoteAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dryaqeen.app.domain.model.DocumentItem
import com.dryaqeen.app.domain.model.LectureStatus
import com.dryaqeen.app.domain.model.Subject
import com.dryaqeen.app.presentation.components.BidiMedicalText

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LibraryScreen(
    onOpenReader: (Long, Int) -> Unit,
    onOpenSubject: (Long) -> Unit,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    var showAddSubject by remember { mutableStateOf(false) }
    var showAddSemester by remember { mutableStateOf(false) }
    var showImportTargetPicker by remember { mutableStateOf(false) }
    var pendingImportUris by remember { mutableStateOf<List<String>>(emptyList()) }
    var moveTargetDoc by remember { mutableStateOf<DocumentItem?>(null) }
    var editSubject by remember { mutableStateOf<Subject?>(null) }
    var confirmDeleteDoc by remember { mutableStateOf<DocumentItem?>(null) }
    var confirmDeleteSubject by remember { mutableStateOf<Subject?>(null) }
    var sortMode by remember { mutableStateOf(0) } // 0=date, 1=name, 2=type

    // Universal "*/*" SAF picker ensures Android OEM file managers NEVER hide .doc/.ppt/.pdf/Downloads files.
    // Magic-byte sniffing inside DocumentProcessor validates format strictly after copying.
    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            pendingImportUris = listOf(uri.toString())
            showImportTargetPicker = true
        }
    }
    val multiFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            pendingImportUris = uris.map { it.toString() }
            showImportTargetPicker = true
        }
    }

    LaunchedEffect(state.statusMessage, state.lastImportedDocId) {
        val msg = state.statusMessage ?: return@LaunchedEffect
        val docId = state.lastImportedDocId
        val result = snackbar.showSnackbar(
            message = msg,
            actionLabel = if (docId != null) "فتح الآن" else null,
            duration = SnackbarDuration.Long,
        )
        if (result == SnackbarResult.ActionPerformed && docId != null) {
            viewModel.clearLastImportedDoc()
            onOpenReader(docId, 0)
        } else {
            viewModel.clearLastImportedDoc()
        }
        viewModel.clearMessage()
    }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Responsive Header (FlowRow prevents button clipping on narrow phone screens)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("المكتبة الطبية الذكية", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                    com.dryaqeen.app.presentation.components.SectionHelpIconButton(
                        title = "المكتبة الطبية الذكية",
                        purpose = "تنظيم المحاضرات والشيتات والكتب داخل مواد مستقلة مع دعم البحث المحلي والفرز والمفضلة.",
                        howToUse = "استخدمي «استيراد ملف» أو «عدة ملفات» لإضافة PDF/DOCX/PPTX/TXT/صور، ويمكنك فتح الملفات مباشرة من مدير الملفات عبر «فتح باستخدام د. يقين».",
                        savedData = "تُنسخ الملفات بأمان لتخزين التطبيق الداخلي مع بياناتها في Room وتظل متاحة دون إنترنت.",
                    )
                }
                Text(
                    "السنة ← الفصل ← المادة ← محاضرات وشيتات وملاحظات مستقلة لكل مادة",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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
                            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text("استيراد ملف")
                    }
                    OutlinedButton(
                        enabled = !state.isImporting,
                        onClick = { multiFilePicker.launch(arrayOf("*/*")) },
                    ) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("عدة ملفات")
                    }
                    OutlinedButton(onClick = { showAddSubject = true }) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("مادة جديدة")
                    }
                    OutlinedButton(onClick = { showAddSemester = true }) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("فصل جديد")
                    }
                }
            }

            // Academic Year & Semesters pill row
            if (state.years.isNotEmpty() || state.semesters.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.years.firstOrNull()?.let { yr ->
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(20.dp),
                            ) {
                                Text(
                                    text = yr.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                    items(state.semesters, key = { it.id }) { sem ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(20.dp),
                        ) {
                            Text(
                                text = sem.name,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }

            // Offline Search Bar
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = { viewModel.onSearchQueryChange(it) },
                placeholder = { Text("ابحثي في كل المواد والملفات (PDF/Word/PPT/TXT) دون إنترنت…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            )

            // Instant Offline Search Hits
            if (state.searchQuery.trim().length >= 2) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "نتائج البحث المحلي (${state.searchResults.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        if (state.searchResults.isEmpty()) {
                            Text("لم يُعثر على نتائج مطابقة.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            state.searchResults.take(8).forEach { hit ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            if (hit.documentId > 0) onOpenReader(hit.documentId, hit.pageIndex)
                                        }
                                        .padding(8.dp),
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        BidiMedicalText(
                                            text = "${hit.documentTitle} · صفحة ${hit.pageIndex + 1}",
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                        BidiMedicalText(
                                            text = hit.snippet,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                        )
                                    }
                                }
                                HorizontalDivider()
                            }
                        }
                    }
                }
            }

            // Library Mode Filter Chips
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(LibraryFilterMode.entries) { mode ->
                    FilterChip(
                        selected = state.filterMode == mode,
                        onClick = { viewModel.setFilterMode(mode) },
                        label = { Text(mode.labelAr) },
                    )
                }
            }

            // Main Content
            if (state.filterMode == LibraryFilterMode.SUBJECTS) {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    items(state.subjects, key = { it.id }) { subject ->
                        val stats = state.subjectStats[subject.id] ?: SubjectSummaryStats()
                        var menuOpen by remember { mutableStateOf(false) }
                        com.dryaqeen.app.presentation.theme.Pink3DCard(
                            modifier = Modifier.fillMaxWidth(),
                            accentColor = Color(subject.colorHex),
                            elevationDp = 8.dp,
                            contentPadding = PaddingValues(16.dp),
                            onClick = { onOpenSubject(subject.id) },
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    com.dryaqeen.app.presentation.theme.Medical3DIllustrationTile(
                                        drawableRes = com.dryaqeen.app.presentation.theme.medical3DDrawableForSubject(subject.nameEn, subject.nameAr),
                                        contentDescription = "رسم توضيحي لمادة ${subject.nameAr}",
                                        size = 54.dp,
                                        accent = Color(subject.colorHex),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(subject.nameAr, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        BidiMedicalText(
                                            text = subject.nameEn,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Box {
                                        IconButton(onClick = { menuOpen = true }) {
                                            Icon(Icons.Rounded.MoreVert, contentDescription = "خيارات المادة")
                                        }
                                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                            DropdownMenuItem(
                                                text = { Text("تعديل الاسم") },
                                                leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                                                onClick = {
                                                    menuOpen = false
                                                    editSubject = subject
                                                },
                                            )
                                            DropdownMenuItem(
                                                text = { Text("حذف المادة") },
                                                leadingIcon = { Icon(Icons.Rounded.Delete, null) },
                                                onClick = {
                                                    menuOpen = false
                                                    confirmDeleteSubject = subject
                                                },
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    StatPill(Icons.Rounded.Description, "${stats.documentCount} ملف")
                                    StatPill(Icons.Rounded.NoteAlt, "${stats.notesCount} ملاحظة")
                                    Text(
                                        "مكتمل: ${stats.completedCount}/${stats.documentCount}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }

                                com.dryaqeen.app.presentation.theme.Pink3DProgressBar(
                                    progress = stats.averageProgressPercent / 100f,
                                    height = 8.dp,
                                    accent = Color(subject.colorHex),
                                )

                                stats.lastLectureTitle?.let { lastTitle ->
                                    Text(
                                        text = "آخر محاضرة: $lastTitle (ص ${stats.lastLecturePage + 1})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (state.documents.isEmpty()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(56.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("لا توجد مستندات في هذا القسم بعد.", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "اضغطي «استيراد ملف من الهاتف» لإضافة PDF أو Word أو PowerPoint أو TXT أو صورة،\nأو افتحي الملف مباشرة من مدير الملفات واختر «د. يقين».",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                val sortedDocs = remember(state.documents, sortMode) {
                    when (sortMode) {
                        1 -> state.documents.sortedBy { it.title.lowercase() }
                        2 -> state.documents.sortedBy { it.documentType.extension }
                        else -> state.documents.sortedByDescending { it.updatedAt }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("فرز:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FilterChip(selected = sortMode == 0, onClick = { sortMode = 0 }, label = { Text("التاريخ") })
                    FilterChip(selected = sortMode == 1, onClick = { sortMode = 1 }, label = { Text("الاسم") })
                    FilterChip(selected = sortMode == 2, onClick = { sortMode = 2 }, label = { Text("النوع") })
                }
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    items(sortedDocs, key = { it.id }) { doc ->
                        val prog = state.progressMap[doc.id]
                        val subjectName = state.subjects.firstOrNull { it.id == doc.subjectId }?.nameAr ?: ""
                        val sizeLabel = remember(doc.originalPath) {
                            val bytes = runCatching { java.io.File(doc.originalPath).length() }.getOrDefault(0L)
                            when {
                                bytes >= 1024L * 1024L -> "${"%.1f".format(bytes / (1024f * 1024f))} MB"
                                bytes >= 1024L -> "${bytes / 1024L} KB"
                                else -> ""
                            }
                        }
                        OutlinedCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenReader(doc.id, prog?.lastPageIndex ?: doc.lastReadPage) },
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            doc.documentType.extension.uppercase(),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    BidiMedicalText(text = doc.title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                                    val sizePart = if (sizeLabel.isNotBlank()) " · $sizeLabel" else ""
                                    Text(
                                        "$subjectName · ${doc.pageCount} ص$sizePart · ${prog?.status?.labelAr ?: LectureStatus.NOT_STARTED.labelAr}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(onClick = { viewModel.toggleFavorite(doc.id) }) {
                                    Icon(
                                        if (doc.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                        contentDescription = "مفضلة",
                                        tint = if (doc.isFavorite) Color(0xFFC84F82) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(onClick = { moveTargetDoc = doc }) {
                                    Icon(Icons.Rounded.DriveFileMove, contentDescription = "نقل لمادة أخرى")
                                }
                                IconButton(onClick = { confirmDeleteDoc = doc }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "حذف")
                                }
                            }
                        }
                    }
                }
            }
        }

        SnackbarHost(hostState = snackbar, modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }

    // Subject picker after selecting one or more files from phone storage
    if (showImportTargetPicker && pendingImportUris.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = {
                showImportTargetPicker = false
                pendingImportUris = emptyList()
            },
            title = {
                Text(
                    if (pendingImportUris.size == 1) "اختاري المادة لحفظ الملف"
                    else "اختاري المادة لحفظ ${pendingImportUris.size} ملفات",
                )
            },
            text = {
                LazyColumn(modifier = Modifier.height(260.dp)) {
                    items(state.subjects, key = { it.id }) { subj ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val uris = pendingImportUris
                                    showImportTargetPicker = false
                                    pendingImportUris = emptyList()
                                    uris.forEach { uri -> viewModel.importUri(uri, targetSubjectId = subj.id) }
                                }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(Color(subj.colorHex)))
                            Text("${subj.nameAr} (${subj.nameEn})", style = MaterialTheme.typography.bodyLarge)
                        }
                        HorizontalDivider()
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showImportTargetPicker = false
                    pendingImportUris = emptyList()
                }) { Text("إلغاء") }
            },
        )
    }

    confirmDeleteDoc?.let { doc ->
        AlertDialog(
            onDismissRequest = { confirmDeleteDoc = null },
            title = { Text("تأكيد حذف الملف") },
            text = { Text("هل أنتِ متأكدة من حذف \"${doc.title}\" ورسوماته المرتبطة نهائياً من المكتبة؟") },
            confirmButton = {
                Button(onClick = {
                    viewModel.deleteDocument(doc.id)
                    confirmDeleteDoc = null
                }) { Text("حذف") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteDoc = null }) { Text("إلغاء") }
            },
        )
    }

    confirmDeleteSubject?.let { subj ->
        AlertDialog(
            onDismissRequest = { confirmDeleteSubject = null },
            title = { Text("تأكيد حذف المادة") },
            text = { Text("هل أنتِ متأكدة من حذف مادة \"${subj.nameAr}\" وجميع ملفاتها وملاحظاتها المرتبطة؟") },
            confirmButton = {
                Button(onClick = {
                    viewModel.deleteSubject(subj.id)
                    confirmDeleteSubject = null
                }) { Text("حذف") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteSubject = null }) { Text("إلغاء") }
            },
        )
    }

    if (showAddSubject) {
        var arName by remember { mutableStateOf("") }
        var enName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddSubject = false },
            title = { Text("إضافة مادة طبية") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = arName, onValueChange = { arName = it }, label = { Text("الاسم بالعربية") })
                    OutlinedTextField(value = enName, onValueChange = { enName = it }, label = { Text("الاسم بالإنجليزية (مثل Neurology)") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.addSubject(arName, enName)
                    showAddSubject = false
                }) { Text("حفظ") }
            },
            dismissButton = { TextButton(onClick = { showAddSubject = false }) { Text("إلغاء") } },
        )
    }

    editSubject?.let { subj ->
        var arName by remember { mutableStateOf(subj.nameAr) }
        var enName by remember { mutableStateOf(subj.nameEn) }
        AlertDialog(
            onDismissRequest = { editSubject = null },
            title = { Text("تعديل اسم المادة") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = arName, onValueChange = { arName = it }, label = { Text("الاسم بالعربية") })
                    OutlinedTextField(value = enName, onValueChange = { enName = it }, label = { Text("الاسم بالإنجليزية") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.renameSubject(subj.id, arName, enName)
                    editSubject = null
                }) { Text("حفظ") }
            },
            dismissButton = { TextButton(onClick = { editSubject = null }) { Text("إلغاء") } },
        )
    }

    if (showAddSemester) {
        var semName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddSemester = false },
            title = { Text("إضافة فصل دراسي") },
            text = {
                OutlinedTextField(value = semName, onValueChange = { semName = it }, label = { Text("مثال: الفصل الدراسي الثاني") })
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.addSemester(semName)
                    showAddSemester = false
                }) { Text("إضافة") }
            },
            dismissButton = { TextButton(onClick = { showAddSemester = false }) { Text("إلغاء") } },
        )
    }

    moveTargetDoc?.let { doc ->
        AlertDialog(
            onDismissRequest = { moveTargetDoc = null },
            title = { Text("نقل \"${doc.title}\" إلى مادة") },
            text = {
                LazyColumn(modifier = Modifier.height(240.dp)) {
                    items(state.subjects) { subj ->
                        Text(
                            text = "${subj.nameAr} (${subj.nameEn})",
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.moveDocument(doc.id, subj.id)
                                    moveTargetDoc = null
                                }
                                .padding(vertical = 10.dp),
                        )
                        HorizontalDivider()
                    }
                }
            },
            confirmButton = { TextButton(onClick = { moveTargetDoc = null }) { Text("إلغاء") } },
        )
    }
}

@Composable
private fun StatPill(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
