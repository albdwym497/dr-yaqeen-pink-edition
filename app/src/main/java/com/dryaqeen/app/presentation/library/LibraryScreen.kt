package com.dryaqeen.app.presentation.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import com.dryaqeen.app.presentation.components.BidiMedicalText

@Composable
fun LibraryScreen(
    onOpenReader: (Long, Int) -> Unit,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    var showAddSubject by remember { mutableStateOf(false) }
    var showAddFolder by remember { mutableStateOf(false) }
    var moveTargetDoc by remember { mutableStateOf<DocumentItem?>(null) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.importUri(uri.toString())
        }
    }

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let {
            snackbar.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(
            modifier = Modifier.fillMaxSize().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Top Header & SAF Import
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text("المكتبة الطبية", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "PDF · DOCX · PPTX · TXT · PNG/JPG — مع فهرسة وبحث محلي دون إنترنت",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { showAddSubject = true }) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("مادة جديدة")
                    }
                    if (state.selectedSubjectId != null) {
                        OutlinedButton(onClick = { showAddFolder = true }) {
                            Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("مجلد")
                        }
                    }
                    Button(
                        enabled = !state.isImporting,
                        onClick = {
                            filePicker.launch(
                                arrayOf(
                                    "application/pdf",
                                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                    "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                                    "text/plain",
                                    "image/*",
                                ),
                            )
                        },
                    ) {
                        if (state.isImporting) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                        } else {
                            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text("استيراد ملف")
                    }
                }
            }

            // Offline Search Bar
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = { viewModel.onSearchQueryChange(it) },
                placeholder = { Text("ابحثي داخل ملفات PDF وDOCX وPPTX والملاحظات دون إنترنت…") },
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
                            Text("لم يُعثر على نتائج مطابقة في المحتوى المفهرس.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            state.searchResults.take(10).forEach { hit ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            if (hit.documentId > 0) onOpenReader(hit.documentId, hit.pageIndex)
                                        }
                                        .padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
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

            // Subjects Filter Chips
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = state.selectedSubjectId == null && !state.favoritesOnly,
                        onClick = { viewModel.selectSubject(null) },
                        label = { Text("الكل") },
                    )
                }
                item {
                    FilterChip(
                        selected = state.favoritesOnly,
                        onClick = { viewModel.toggleFavoritesFilter() },
                        label = { Text("المفضلة") },
                        leadingIcon = { Icon(Icons.Rounded.Favorite, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    )
                }
                items(state.subjects, key = { it.id }) { subject ->
                    FilterChip(
                        selected = state.selectedSubjectId == subject.id,
                        onClick = { viewModel.selectSubject(subject.id) },
                        label = { Text(subject.nameAr) },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(Color(subject.colorHex)),
                            )
                        },
                    )
                }
            }

            // Folders row if subject selected
            if (state.folders.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = state.selectedFolderId == null,
                            onClick = { viewModel.selectFolder(null) },
                            label = { Text("كل المجلدات") },
                        )
                    }
                    items(state.folders, key = { it.id }) { folder ->
                        FilterChip(
                            selected = state.selectedFolderId == folder.id,
                            onClick = { viewModel.selectFolder(folder.id) },
                            label = { Text(folder.name) },
                            leadingIcon = { Icon(Icons.Rounded.Folder, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        )
                    }
                }
            }

            // Documents List
            if (state.documents.isEmpty()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(56.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("لا توجد مستندات في هذا القسم.", style = MaterialTheme.typography.titleMedium)
                        Text("اضغطي «استيراد ملف» لإضافة محاضرة PDF أو Word أو PowerPoint أو صورة.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    items(state.documents, key = { it.id }) { doc ->
                        OutlinedCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenReader(doc.id, doc.lastReadPage) },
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
                                    Text(
                                        "${doc.pageCount} صفحة · آخر قراءة: ص ${doc.lastReadPage + 1}",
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
                                IconButton(onClick = { viewModel.deleteDocument(doc.id) }) {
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

    if (showAddFolder) {
        var folderName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddFolder = false },
            title = { Text("إضافة مجلد جديد") },
            text = {
                OutlinedTextField(value = folderName, onValueChange = { folderName = it }, label = { Text("اسم المجلد (محاضرات / مراجع / ملخصات)") })
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.addFolder(folderName)
                    showAddFolder = false
                }) { Text("إنشاء") }
            },
            dismissButton = { TextButton(onClick = { showAddFolder = false }) { Text("إلغاء") } },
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
