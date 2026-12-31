package com.dryaqeen.app.presentation.dashboard

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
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
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.LocalLibrary
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dryaqeen.app.domain.model.DhikrCategory
import com.dryaqeen.app.presentation.components.BidiMedicalText
import com.dryaqeen.app.presentation.components.DrYaqeenLogo
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    onOpenLibrary: () -> Unit,
    onOpenSubject: (Long) -> Unit,
    onOpenReader: (Long, Int) -> Unit,
    onOpenPlanner: (Int) -> Unit,
    onOpenSummaries: () -> Unit,
    onOpenFlashcards: () -> Unit,
    onOpenMcq: () -> Unit,
    onOpenDictionary: () -> Unit,
    onOpenMedicalTools: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var newTaskText by remember { mutableStateOf("") }

    val adhkarPool = if (state.showFavoriteAdhkarOnly) state.adhkar.filter { it.isFavorite } else state.adhkar
    val activeDhikr = adhkarPool.getOrNull(state.activeDhikrIndex.coerceIn(0, (adhkarPool.size - 1).coerceAtLeast(0)))

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 1. Personalized Welcome Experience
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            DrYaqeenLogo()
                            if (state.welcomeMessagesEnabled) {
                                IconButton(onClick = { viewModel.nextGreeting() }) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = "رسالة أخرى", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                        if (state.welcomeMessagesEnabled) {
                            Text(
                                text = state.greetingText,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "رسالة ${state.greetingSlot.labelAr} · يمكنكِ تخصيصها أو إيقافها من الإعدادات",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            Text(
                                text = "بيئتك الطبية المتكاملة جاهزة لدراسة اليوم.",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = onOpenLibrary) {
                                Icon(Icons.Rounded.FolderCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("استيراد محاضرة")
                            }
                            OutlinedButton(onClick = { onOpenPlanner(0) }) {
                                Icon(Icons.Rounded.Today, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("ماذا أدرس اليوم؟")
                            }
                        }
                    }
                }
            }

            // 2. «أكملي من حيث توقفتِ» Resume Studying Banner
            state.resumeInfo?.let { info ->
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenReader(info.documentId, (info.pageNumber - 1).coerceAtLeast(0)) },
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier.size(46.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White)
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("أكملي من حيث توقفتِ", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = "أهلين يقين، آخر مرة كنتِ تدرسي ${info.subjectNameEn.ifBlank { info.subjectNameAr }} ووصلتِ للصفحة ${info.pageNumber}. نكمل من هنا؟",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.Medium,
                                )
                                BidiMedicalText(
                                    text = "${info.documentTitle} · ص ${info.pageNumber} من ${info.totalPages}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                )
                            }
                        }
                    }
                }
            }

            // 3. «زاد يومك» — Daily Spiritual Corner (strictly sourced Quran / Sunnah / General Dua)
            if (state.adhkar.isNotEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("زاد يومك", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    activeDhikr?.let { d ->
                                        val badgeColor = when (d.category) {
                                            DhikrCategory.QURAN -> Color(0xFF4E8572)
                                            DhikrCategory.SUNNAH -> Color(0xFFC84F82)
                                            DhikrCategory.DUA -> Color(0xFF7D557C)
                                        }
                                        Surface(color = badgeColor.copy(alpha = 0.14f), shape = RoundedCornerShape(12.dp)) {
                                            Text(
                                                d.category.labelAr,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = badgeColor,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            )
                                        }
                                    }
                                }
                                TextButton(onClick = { viewModel.toggleShowFavoriteAdhkar() }) {
                                    Text(if (state.showFavoriteAdhkarOnly) "عرض الكل" else "المفضلة")
                                }
                            }

                            if (activeDhikr == null) {
                                Text("لا توجد أذكار محفوظة في المفضلة بعد.", style = MaterialTheme.typography.bodyMedium)
                            } else {
                                Text(
                                    text = activeDhikr.arabicText,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    lineHeight = MaterialTheme.typography.titleMedium.lineHeight * 1.15f,
                                )
                                Text(
                                    text = "المصدر: ${activeDhikr.sourceCitation}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = activeDhikr.authenticityNote,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    if (activeDhikr.repeatCount > 1) {
                                        OutlinedButton(onClick = { viewModel.incrementDhikrCount(activeDhikr) }) {
                                            Text("العد: ${activeDhikr.completedCountToday}/${activeDhikr.repeatCount}")
                                        }
                                    }
                                    IconButton(onClick = { viewModel.toggleDhikrFavorite(activeDhikr) }) {
                                        Icon(
                                            if (activeDhikr.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                            contentDescription = "حفظ بالمفضلة",
                                            tint = if (activeDhikr.isFavorite) Color(0xFFC84F82) else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    IconButton(onClick = {
                                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cb.setPrimaryClip(ClipData.newPlainText("زاد يومك", "${activeDhikr.arabicText}\n(${activeDhikr.sourceCitation})"))
                                        scope.launch { snackbar.showSnackbar("تم نسخ النص مع مصدره.") }
                                    }) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = "نسخ")
                                    }
                                    IconButton(onClick = {
                                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, "${activeDhikr.arabicText}\n— ${activeDhikr.sourceCitation}\n(${activeDhikr.authenticityNote})")
                                        }
                                        context.startActivity(Intent.createChooser(sendIntent, "مشاركة"))
                                    }) {
                                        Icon(Icons.Rounded.Share, contentDescription = "مشاركة")
                                    }
                                    Spacer(Modifier.weight(1f))
                                    TextButton(onClick = { viewModel.nextDhikr() }) {
                                        Text("التالي")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Progress Tracker KPIs
            item {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MetricTile("مكتملة", state.overview.completedLectures.toString(), Icons.Rounded.CheckCircle, Color(0xFF4E8572), onOpenLibrary)
                    MetricTile("قيد الدراسة", state.overview.inProgressLectures.toString(), Icons.Rounded.Description, MaterialTheme.colorScheme.primary, onOpenLibrary)
                    MetricTile("لم تبدأ", state.overview.notStartedLectures.toString(), Icons.Rounded.LocalLibrary, Color(0xFF9B7788), onOpenLibrary)
                    MetricTile("ساعات اليوم", "${"%.1f".format(state.overview.todayStudyMinutes / 60f)}", Icons.Rounded.Timer, Color(0xFFC84F82)) { onOpenPlanner(4) }
                    MetricTile("الأسبوع", "${"%.1f".format(state.overview.weekStudyMinutes / 60f)} س", Icons.Rounded.CalendarMonth, Color(0xFFB87489)) { onOpenPlanner(0) }
                    MetricTile("مراجعات اليوم", state.dueReviewsToday.toString(), Icons.Rounded.AutoStories, MaterialTheme.colorScheme.secondary, onOpenFlashcards)
                }
            }

            // 5. Smart Assistant Shortcuts (Planner, Pomodoro, Calendar, Achievements, Medical Tools)
            item {
                Text("المساعد الدراسي والأدوات الطبية", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ShortcutPill("خططي أسبوعك", Icons.Rounded.CalendarMonth) { onOpenPlanner(2) }
                    ShortcutPill("مؤقت Pomodoro", Icons.Rounded.Timer) { onOpenPlanner(4) }
                    ShortcutPill("الإنجازات", Icons.Rounded.EmojiEvents) { onOpenPlanner(5) }
                    ShortcutPill("مركز المراجعة", Icons.Rounded.Style, onOpenFlashcards)
                    ShortcutPill("القاموس الطبي", Icons.Rounded.MenuBook, onOpenDictionary)
                    ShortcutPill("أسئلة USMLE", Icons.Rounded.Quiz, onOpenMcq)
                    ShortcutPill("المرجع والحاسبات", Icons.Rounded.Calculate, onOpenMedicalTools)
                    ShortcutPill("الملخصات", Icons.Rounded.Bookmark, onOpenSummaries)
                }
            }

            // 6. «ماذا أدرس اليوم؟» — Persistent Room Daily Tasks
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("ماذا أدرس اليوم؟ (${state.overview.todayCompletionPercent}%)", style = MaterialTheme.typography.titleLarge)
                            TextButton(onClick = { onOpenPlanner(0) }) { Text("الجدول الكامل") }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = newTaskText,
                                onValueChange = { newTaskText = it },
                                label = { Text("أضيفي مهمة لليوم…") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            Button(onClick = {
                                viewModel.addTodayTask(newTaskText)
                                newTaskText = ""
                            }) { Icon(Icons.Rounded.Add, contentDescription = "إضافة") }
                        }
                        if (state.todayTasks.isEmpty()) {
                            Text("لا توجد مهام مجدولة لليوم بعد. أضيفي مهمة أو أنشئي خطة في «خططي أسبوعك».", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            state.todayTasks.take(6).forEach { task ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().clickable { viewModel.toggleTask(task) }.padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        if (task.isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                        contentDescription = null,
                                        tint = if (task.isCompleted) Color(0xFF4E8572) else MaterialTheme.colorScheme.primary,
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    BidiMedicalText(
                                        text = task.title,
                                        modifier = Modifier.weight(1f),
                                        color = if (task.isCompleted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                    )
                                    IconButton(onClick = { viewModel.removeTask(task.id) }, modifier = Modifier.size(26.dp)) {
                                        Icon(Icons.Rounded.Close, contentDescription = "حذف", modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 7. Incomplete Lectures Box
            if (state.incompleteLectures.isNotEmpty()) {
                item {
                    Text("صندوق المحاضرات غير المكتملة", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.incompleteLectures.take(4).forEach { (doc, prog) ->
                            OutlinedCard(
                                modifier = Modifier.fillMaxWidth().clickable { onOpenReader(doc.id, prog.lastPageIndex) },
                            ) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon(Icons.Rounded.Description, null, tint = MaterialTheme.colorScheme.primary)
                                    Column(modifier = Modifier.weight(1f)) {
                                        BidiMedicalText(text = doc.title, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                                        Text("وصلتِ لص ${prog.lastPageIndex + 1} من ${prog.totalPages} (${prog.progressPercent}%)", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 8. Medical Subjects Carousel (opens isolated Subject Workspace!)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("المواد الطبية", style = MaterialTheme.typography.titleLarge)
                    AssistChip(onClick = onOpenLibrary, label = { Text("عرض الكل") })
                }
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(state.subjects, key = { it.id }) { subject ->
                        Surface(
                            modifier = Modifier.width(164.dp).clickable { onOpenSubject(subject.id) },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            shadowElevation = 1.dp,
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(Color(subject.colorHex)))
                                Text(subject.nameAr, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                BidiMedicalText(text = subject.nameEn, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                        }
                    }
                }
            }

            // 9. Favorites Quick List
            if (state.favoriteDocs.isNotEmpty()) {
                item {
                    Text("المحاضرات المفضلة", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(state.favoriteDocs.take(6), key = { it.id }) { doc ->
                            AssistChip(
                                onClick = { onOpenReader(doc.id, doc.lastReadPage) },
                                label = { Text(doc.title.take(22)) },
                                leadingIcon = { Icon(Icons.Rounded.Favorite, null, tint = Color(0xFFC84F82), modifier = Modifier.size(16.dp)) },
                            )
                        }
                    }
                }
            }

            // 10. Recent Files Section
            item {
                Text("الملفات الأخيرة", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                if (state.recentFiles.isEmpty()) {
                    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("لا توجد محاضرات مستوردة بعد.", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "اضغطي «استيراد محاضرة» لاختيار ملف من الهاتف، أو افتحي أي PDF/Word/PowerPoint من مدير الملفات واختر «د. يقين».",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.recentFiles.forEach { rec ->
                            OutlinedCard(
                                modifier = Modifier.fillMaxWidth().clickable { onOpenReader(rec.document.id, rec.document.lastReadPage) },
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Icon(Icons.Rounded.Description, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Column(modifier = Modifier.weight(1f)) {
                                        BidiMedicalText(text = rec.document.title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                                        Text(
                                            "${rec.subjectNameAr} · ${rec.document.documentType.displayLabel} · ${rec.document.pageCount} صفحة",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        SnackbarHost(hostState = snackbar, modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier.width(152.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Column {
                Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ShortcutPill(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    AssistChip(
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelLarge) },
        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp)) },
    )
}
