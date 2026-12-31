package com.dryaqeen.app.presentation.dashboard

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dryaqeen.app.R
import com.dryaqeen.app.domain.model.DhikrCategory
import com.dryaqeen.app.presentation.components.BidiMedicalText
import com.dryaqeen.app.presentation.components.DrYaqeenLogo
import com.dryaqeen.app.presentation.theme.DeepRose
import com.dryaqeen.app.presentation.theme.DustyRose
import com.dryaqeen.app.presentation.theme.Floating3DOrb
import com.dryaqeen.app.presentation.theme.Medical3DIllustrationTile
import com.dryaqeen.app.presentation.theme.Pink3DBackdrop
import com.dryaqeen.app.presentation.theme.Pink3DButton
import com.dryaqeen.app.presentation.theme.Pink3DCard
import com.dryaqeen.app.presentation.theme.Pink3DProgressBar
import com.dryaqeen.app.presentation.theme.RoseGold
import com.dryaqeen.app.presentation.theme.RoseSuccess
import com.dryaqeen.app.presentation.theme.UltimateBadgePill
import com.dryaqeen.app.presentation.theme.medical3DDrawableForSubject
import kotlinx.coroutines.launch

/**
 * Pink 3D Ultimate Study Command Center.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    onOpenLibrary: () -> Unit,
    onOpenSubject: (Long) -> Unit,
    onOpenReader: (Long, Int) -> Unit,
    onOpenPlanner: (Int) -> Unit,
    onOpenZadYaqeen: () -> Unit,
    onOpenCloudSync: () -> Unit,
    onOpenSummaries: () -> Unit,
    onOpenFlashcards: () -> Unit,
    onOpenMcq: () -> Unit,
    onOpenDictionary: () -> Unit,
    onOpenMedicalTools: () -> Unit,
    onOpenMedicalStudio: () -> Unit = {},
    onOpenGuide: () -> Unit = {},
    onOpenSettings: () -> Unit,
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var newTaskText by remember { mutableStateOf("") }
    val parallax by com.dryaqeen.app.presentation.theme.rememberDeviceParallaxOffset()
    val todayTip = com.dryaqeen.app.domain.model.MedicalTipsCatalog.tipOfTheDay(
        java.time.LocalDate.now().toEpochDay() + state.tipOffset,
    )
    val todayDateArabic = remember {
        val fmt = java.time.format.DateTimeFormatter.ofPattern("EEEE، d MMMM yyyy", java.util.Locale("ar"))
        java.time.LocalDate.now().format(fmt)
    }

    val adhkarPool = if (state.showFavoriteAdhkarOnly) state.adhkar.filter { it.isFavorite } else state.adhkar
    val activeDhikr = adhkarPool.getOrNull(state.activeDhikrIndex.coerceIn(0, (adhkarPool.size - 1).coerceAtLeast(0)))

    Pink3DBackdrop {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 1. Hero 3D Welcome Command Card with real live 3D Clock + Beating Heart + Date + Help
            item {
                Pink3DCard(
                    glassmorphic = true,
                    elevationDp = 12.dp,
                    modifier = Modifier.graphicsLayer {
                        translationX = parallax.x * 0.35f
                        translationY = parallax.y * 0.35f
                    },
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            DrYaqeenLogo()
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                com.dryaqeen.app.presentation.theme.Interactive3DStudyClock(size = 52.dp)
                                com.dryaqeen.app.presentation.theme.Interactive3DBeatingHeart(size = 52.dp)
                                com.dryaqeen.app.presentation.components.SectionHelpIconButton(
                                    title = "الصفحة الرئيسية",
                                    purpose = "لوحة التحكم اليومية لمتابعة محاضراتك، التاريخ والساعة، نسبة الإنجاز، وآخر نشاط دراسي.",
                                    howToUse = "اضغطي «استيراد محاضرة» لإضافة ملف، أو «شن بندرس اليوم يا أميرة؟» لاقتراح خطة من بياناتك الفعلية، أو «دليلكِ إلى Dr. Yaqeen» لقراءة شرح كل الأقسام.",
                                    savedData = "المهام، تقدم المحاضرات، والأذكار المفضلة محفوظة محلياً داخل قاعدة بيانات Room.",
                                )
                                if (state.welcomeMessagesEnabled) {
                                    IconButton(onClick = { viewModel.nextGreeting() }) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = "رسالة أخرى", tint = DeepRose)
                                    }
                                }
                            }
                        }
                        Text(
                            text = todayDateArabic,
                            style = MaterialTheme.typography.labelLarge,
                            color = DustyRose,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (state.welcomeMessagesEnabled) {
                            Text(
                                text = state.greetingText,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "رسالة ${state.greetingSlot.labelAr} · اسحبي القلب لتدويره واضغطي للنبض",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Pink3DButton(onClick = onOpenLibrary) {
                                Icon(Icons.Rounded.FolderCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text("استيراد محاضرة")
                            }
                            Pink3DButton(
                                onClick = { viewModel.buildWhatToStudyToday() },
                                containerColor = DustyRose,
                                lipColor = Color(0xFF9C426B),
                            ) {
                                Icon(Icons.Rounded.Today, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text("شن بندرس اليوم يا أميرة؟")
                            }
                            Pink3DButton(
                                onClick = onOpenGuide,
                                containerColor = RoseGold,
                                lipColor = Color(0xFF9F6A78),
                            ) {
                                Icon(Icons.Rounded.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text("دليلكِ إلى Dr. Yaqeen")
                            }
                            Pink3DButton(
                                onClick = onOpenMedicalStudio,
                                containerColor = Color(0xFFB35D82),
                                lipColor = Color(0xFF7B3555),
                            ) {
                                Icon(Icons.Rounded.AutoStories, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text("استوديو 3D الطبي")
                            }
                        }
                        // Real-time progress ring synced with actual lecture completion
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            val totalLecs = (state.overview.completedLectures + state.overview.inProgressLectures + state.overview.notStartedLectures).coerceAtLeast(1)
                            val pct = state.overview.completedLectures.toFloat() / totalLecs
                            com.dryaqeen.app.presentation.theme.Progress3DRing(
                                progress = pct,
                                label = "${(pct * 100).toInt()}%",
                                size = 70.dp,
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("تقدمك العام في المحاضرات", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                Text(
                                    "${state.overview.completedLectures} مكتملة · ${state.overview.inProgressLectures} قيد الدراسة · ${state.dueReviewsToday} مراجعة مستحقة",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            // 1b. «نصيحة دكتورة المستقبل» Daily Curated Card
            item {
                Pink3DCard(accentColor = RoseGold, elevationDp = 6.dp, contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("نصيحة دكتورة المستقبل", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = DeepRose)
                                UltimateBadgePill(todayTip.category.labelAr)
                            }
                            Text(todayTip.titleAr, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                            Text(todayTip.bodyAr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { viewModel.nextTip() }) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "نصيحة أخرى", tint = DeepRose)
                        }
                    }
                }
            }

            // 2. «أكملي من حيث توقفتِ» 3D Resume Banner
            state.resumeInfo?.let { info ->
                item {
                    Pink3DCard(
                        accentColor = DeepRose,
                        elevationDp = 10.dp,
                        onClick = { onOpenReader(info.documentId, (info.pageNumber - 1).coerceAtLeast(0)) },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Floating3DOrb(size = 52.dp, accent = DeepRose, bobAmplitudePx = 4f) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = DeepRose, modifier = Modifier.size(28.dp))
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                UltimateBadgePill("أكملي من حيث توقفتِ")
                                Text(
                                    text = "أهلين يقين، آخر مرة كنتِ تدرسي ${info.subjectNameEn.ifBlank { info.subjectNameAr }} ووصلتِ للصفحة ${info.pageNumber}. نكمل من هنا؟",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Pink3DProgressBar(progress = info.pageNumber.toFloat() / info.totalPages.coerceAtLeast(1), height = 8.dp)
                                BidiMedicalText(
                                    text = "${info.documentTitle} · ص ${info.pageNumber} من ${info.totalPages}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            // 3. «زاد يقين» Compact 3D Spiritual Card
            if (state.adhkar.isNotEmpty()) {
                item {
                    Pink3DCard(glassmorphic = true, accentColor = RoseGold, elevationDp = 7.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("طمأنينة القلب · زاد يقين", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = DeepRose)
                                    activeDhikr?.let { d ->
                                        val badgeColor = when (d.category) {
                                            DhikrCategory.QURAN -> RoseSuccess
                                            DhikrCategory.SUNNAH -> DeepRose
                                            DhikrCategory.DUA -> Color(0xFF7D557C)
                                        }
                                        Surface(color = badgeColor.copy(alpha = 0.14f), shape = RoundedCornerShape(12.dp)) {
                                            Text(d.category.labelAr, style = MaterialTheme.typography.labelSmall, color = badgeColor, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                                        }
                                    }
                                }
                                TextButton(onClick = onOpenZadYaqeen) { Text("كل الأقسام (7)") }
                            }
                            activeDhikr?.let { d ->
                                Text(d.arabicText, style = MaterialTheme.typography.titleMedium, lineHeight = MaterialTheme.typography.titleMedium.lineHeight * 1.18f)
                                Text("المصدر: ${d.sourceCitation}", style = MaterialTheme.typography.labelMedium, color = DustyRose)
                                Text(d.authenticityNote, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    if (d.repeatCount > 1) {
                                        OutlinedButton(onClick = { viewModel.incrementDhikrCount(d) }) {
                                            Text("العد: ${d.completedCountToday}/${d.repeatCount}")
                                        }
                                    }
                                    IconButton(onClick = { viewModel.toggleDhikrFavorite(d) }) {
                                        Icon(if (d.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, contentDescription = "مفضلة", tint = if (d.isFavorite) DeepRose else MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = {
                                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cb.setPrimaryClip(ClipData.newPlainText("زاد يقين", "${d.arabicText}\n(${d.sourceCitation})"))
                                        scope.launch { snackbar.showSnackbar("تم نسخ النص مع مصدره.") }
                                    }) { Icon(Icons.Rounded.ContentCopy, contentDescription = "نسخ") }
                                    IconButton(onClick = {
                                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, "${d.arabicText}\n— ${d.sourceCitation}")
                                        }
                                        context.startActivity(Intent.createChooser(sendIntent, "مشاركة"))
                                    }) { Icon(Icons.Rounded.Share, contentDescription = "مشاركة") }
                                    Spacer(Modifier.weight(1f))
                                    TextButton(onClick = { viewModel.nextDhikr() }) { Text("التالي") }
                                }
                            }
                        }
                    }
                }
            }

            // 4. 3D KPI Metrics Tiles
            item {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Metric3DTile("مكتملة", state.overview.completedLectures.toString(), Icons.Rounded.CheckCircle, RoseSuccess, onOpenLibrary)
                    Metric3DTile("قيد الدراسة", state.overview.inProgressLectures.toString(), Icons.Rounded.Description, DeepRose, onOpenLibrary)
                    Metric3DTile("لم تبدأ", state.overview.notStartedLectures.toString(), Icons.Rounded.LocalLibrary, RoseGold, onOpenLibrary)
                    Metric3DTile("ساعات اليوم", "${"%.1f".format(state.overview.todayStudyMinutes / 60f)}", Icons.Rounded.Timer, DustyRose) { onOpenPlanner(4) }
                    Metric3DTile("مراجعات اليوم", state.dueReviewsToday.toString(), Icons.Rounded.AutoStories, Color(0xFFB87489), onOpenFlashcards)
                    Metric3DTile("الإنجازات", "3D", Icons.Rounded.EmojiEvents, DeepRose) { onOpenPlanner(5) }
                }
            }

            // 5. Smart Command Shortcuts (includes Cloud Sync + Zad Yaqeen + 3D Trophy)
            item {
                Text("أدوات القيادة الدراسية", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ShortcutPill("استوديو 3D الطبي", Icons.Rounded.AutoStories, onOpenMedicalStudio)
                    ShortcutPill("My Cloud السحابي", Icons.Rounded.Cloud, onOpenCloudSync)
                    ShortcutPill("طمأنينة القلب", Icons.Rounded.Favorite, onOpenZadYaqeen)
                    ShortcutPill("جدولي يا دكتورة", Icons.Rounded.CalendarMonth) { onOpenPlanner(0) }
                    ShortcutPill("قسّمي منهجك", Icons.Rounded.Today) { onOpenPlanner(2) }
                    ShortcutPill("مؤقت Pomodoro", Icons.Rounded.Timer) { onOpenPlanner(4) }
                    ShortcutPill("البطاقات و FSRS", Icons.Rounded.Style, onOpenFlashcards)
                    ShortcutPill("أسئلة USMLE", Icons.Rounded.Quiz, onOpenMcq)
                    ShortcutPill("القاموس الطبي", Icons.Rounded.MenuBook, onOpenDictionary)
                    ShortcutPill("المرجع والحاسبات", Icons.Rounded.Calculate, onOpenMedicalTools)
                    ShortcutPill("الملخصات", Icons.Rounded.Bookmark, onOpenSummaries)
                    ShortcutPill("الإعدادات و 3D", Icons.Rounded.EmojiEvents, onOpenSettings)
                }
            }

            // 6. Medical Subjects 3D Carousel with Custom 3D Illustrations
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("المواد الطبية", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    AssistChip(onClick = onOpenLibrary, label = { Text("عرض الكل") })
                }
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(state.subjects, key = { it.id }) { subject ->
                        Pink3DCard(
                            modifier = Modifier.width(168.dp),
                            accentColor = Color(subject.colorHex),
                            elevationDp = 8.dp,
                            contentPadding = PaddingValues(14.dp),
                            onClick = { onOpenSubject(subject.id) },
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Medical3DIllustrationTile(
                                    drawableRes = medical3DDrawableForSubject(subject.nameEn, subject.nameAr),
                                    contentDescription = "رسم توضيحي لمادة ${subject.nameAr}",
                                    size = 64.dp,
                                    accent = Color(subject.colorHex),
                                )
                                Text(subject.nameAr, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                                BidiMedicalText(text = subject.nameEn, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                        }
                    }
                }
                Text(
                    "الرسومات ثلاثية الأبعاد توضيحية تحفيزية وليست مراجع تشريحية دقيقة.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                    modifier = Modifier.padding(top = 6.dp),
                )
            }

            // 7. «ماذا أدرس اليوم؟» 3D Daily Tasks Card
            item {
                Pink3DCard(elevationDp = 7.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("ماذا أدرس اليوم؟ (${state.overview.todayCompletionPercent}%)", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            TextButton(onClick = { onOpenPlanner(0) }) { Text("الجدول الكامل") }
                        }
                        Pink3DProgressBar(progress = state.overview.todayCompletionPercent / 100f, height = 8.dp)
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
                            Pink3DButton(onClick = {
                                viewModel.addTodayTask(newTaskText)
                                newTaskText = ""
                            }) { Icon(Icons.Rounded.Add, contentDescription = "إضافة") }
                        }
                        if (state.todayTasks.isEmpty()) {
                            Text("لا توجد مهام مجدولة لليوم بعد.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            state.todayTasks.take(6).forEach { task ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().clickable { viewModel.toggleTask(task) }.padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        if (task.isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                        contentDescription = null,
                                        tint = if (task.isCompleted) RoseSuccess else DeepRose,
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

            // 8. Recent Files
            item {
                Text("الملفات الأخيرة", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                if (state.recentFiles.isEmpty()) {
                    Pink3DCard(glassmorphic = true, elevationDp = 4.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("لا توجد محاضرات مستوردة بعد.", style = MaterialTheme.typography.titleMedium)
                            Text("اضغطي «استيراد محاضرة» لاختيار ملف من الهاتف، أو افتحي أي PDF/Word/PowerPoint من مدير الملفات واختر «د. يقين».", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        state.recentFiles.forEach { rec ->
                            Pink3DCard(
                                elevationDp = 5.dp,
                                contentPadding = PaddingValues(14.dp),
                                onClick = { onOpenReader(rec.document.id, rec.document.lastReadPage) },
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Icon(Icons.Rounded.Description, contentDescription = null, tint = DeepRose)
                                    Column(modifier = Modifier.weight(1f)) {
                                        BidiMedicalText(text = rec.document.title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                                        Text("${rec.subjectNameAr} · ${rec.document.documentType.displayLabel} · ${rec.document.pageCount} صفحة", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        // «شن بندرس اليوم يا أميرة؟» Daily Plan Suggestion Dialog
        state.suggestedPlan?.let { plan ->
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { viewModel.dismissSuggestedPlan() },
                title = { Text("شن بندرس اليوم يا أميرة؟") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(plan.greetingAr, style = MaterialTheme.typography.bodyMedium)
                        plan.items.forEach { step ->
                            Pink3DCard(
                                elevationDp = 3.dp,
                                contentPadding = PaddingValues(10.dp),
                                onClick = step.documentId?.let { id ->
                                    {
                                        viewModel.dismissSuggestedPlan()
                                        onOpenReader(id, step.pageIndex)
                                    }
                                },
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        BidiMedicalText(text = step.titleAr, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold))
                                        Text("${step.badgeAr} · ${step.estimatedMinutes} دقيقة", style = MaterialTheme.typography.labelSmall, color = DustyRose)
                                    }
                                    if (step.documentId != null) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = "فتح", tint = DeepRose)
                                    }
                                }
                            }
                        }
                        Text(
                            "الإجمالي المقترح: ${plan.totalEstimatedMinutes} د دراسة + ${plan.suggestedBreakMinutes} د راحة.",
                            style = MaterialTheme.typography.labelMedium,
                            color = RoseSuccess,
                        )
                    }
                },
                confirmButton = {
                    Pink3DButton(onClick = { viewModel.dismissSuggestedPlan() }) { Text("جاهزة يا أميرة") }
                },
            )
        }

        SnackbarHost(hostState = snackbar, modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }
}

@Composable
private fun Metric3DTile(
    label: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
) {
    Pink3DCard(
        modifier = Modifier.width(154.dp),
        accentColor = accent,
        elevationDp = 6.dp,
        shape = RoundedCornerShape(18.dp),
        contentPadding = PaddingValues(12.dp),
        onClick = onClick,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Floating3DOrb(size = 38.dp, accent = accent, bobAmplitudePx = 0f) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(19.dp))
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
        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = DeepRose) },
    )
}
