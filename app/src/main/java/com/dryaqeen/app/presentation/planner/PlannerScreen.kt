package com.dryaqeen.app.presentation.planner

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
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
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
import com.dryaqeen.app.domain.model.CalendarEventType
import com.dryaqeen.app.domain.model.SubjectPlanInput
import com.dryaqeen.app.domain.model.TaskType
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val daysArabic = listOf(
    1 to "السبت",
    2 to "الأحد",
    3 to "الاثنين",
    4 to "الثلاثاء",
    5 to "الأربعاء",
    6 to "الخميس",
    7 to "الجمعة",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlannerScreen(
    initialTab: Int = 0,
    viewModel: PlannerViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var selectedTab by remember { mutableIntStateOf(initialTab.coerceIn(0, 5)) }
    var showAddTask by remember { mutableStateOf(false) }
    var showAddSchedule by remember { mutableStateOf(false) }
    var showAddEvent by remember { mutableStateOf(false) }

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let {
            snackbar.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("الجدول الدراسي الذكي", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                    com.dryaqeen.app.presentation.components.SectionHelpIconButton(
                        title = "الجدول الدراسي والخطة",
                        purpose = "تنظيم المحاضرات والمراجعات والامتحانات وأداة «قسّمي منهجك» ومؤقت Pomodoro.",
                        howToUse = "أضيفي مهامك اليومية أو حصص الأسبوع، أو استخدمي تبويب الخطة لتوزيع المواد على الأيام مع أوقات راحة مرنة.",
                        savedData = "جميع المهام والجداول والأحداث تُحفظ تلقائياً في Room وتعمل دون إنترنت.",
                    )
                }
                Text(
                    "نظّمي وقتك ومحاضراتك ومراجعاتك بهدوء وتوازن يا دكتورة يقين",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 12.dp) {
                listOf("المهام اليومية", "الجدول الأسبوعي", "خططي أسبوعك", "التقويم", "مؤقت التركيز", "الإنجازات").forEachIndexed { idx, label ->
                    Tab(selected = selectedTab == idx, onClick = { selectedTab = idx }, text = { Text(label) })
                }
            }

            when (selectedTab) {
                0 -> DailyTasksTab(state, viewModel, onAddTask = { showAddTask = true })
                1 -> WeeklyScheduleTab(state, viewModel, onAddSlot = { showAddSchedule = true })
                2 -> CurriculumPlannerTab(state, viewModel)
                3 -> CalendarTab(state, viewModel, onAddEvent = { showAddEvent = true })
                4 -> PomodoroTab(state, viewModel)
                5 -> AchievementsTab(state)
            }
        }

        SnackbarHost(hostState = snackbar, modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }

    if (showAddTask) {
        var title by remember { mutableStateOf("") }
        var estMin by remember { mutableStateOf("45") }
        var taskType by remember { mutableStateOf(TaskType.LECTURE) }
        var priority by remember { mutableIntStateOf(2) }
        var selectedSubj by remember { mutableStateOf<Long?>(state.subjects.firstOrNull()?.id) }
        var daysOffset by remember { mutableIntStateOf(0) }
        AlertDialog(
            onDismissRequest = { showAddTask = false },
            title = { Text("إضافة مهمة دراسية") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("اسم المهمة") }, singleLine = true)
                    OutlinedTextField(
                        value = estMin,
                        onValueChange = { estMin = it.filter(Char::isDigit) },
                        label = { Text("المدة المتوقعة (دقائق)") },
                        singleLine = true,
                    )
                    Text("النوع:", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TaskType.entries.forEach { t ->
                            FilterChip(selected = taskType == t, onClick = { taskType = t }, label = { Text(t.labelAr) })
                        }
                    }
                    Text("الأولوية:", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(1 to "عالية", 2 to "متوسطة", 3 to "هادئة").forEach { (p, label) ->
                            FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(label) })
                        }
                    }
                    Text("اليوم:", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0 to "اليوم", 1 to "غداً", 2 to "بعد يومين").forEach { (d, label) ->
                            FilterChip(selected = daysOffset == d, onClick = { daysOffset = d }, label = { Text(label) })
                        }
                    }
                    if (state.subjects.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(state.subjects) { s ->
                                FilterChip(selected = selectedSubj == s.id, onClick = { selectedSubj = s.id }, label = { Text(s.nameAr) })
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.addTask(
                        title = title,
                        subjectId = selectedSubj,
                        type = taskType,
                        priority = priority,
                        estimatedMinutes = estMin.toIntOrNull() ?: 45,
                        dueEpochDay = LocalDate.now().toEpochDay() + daysOffset,
                        reminder = true,
                    )
                    showAddTask = false
                }) { Text("إضافة") }
            },
            dismissButton = { TextButton(onClick = { showAddTask = false }) { Text("إلغاء") } },
        )
    }

    if (showAddSchedule) {
        var title by remember { mutableStateOf("") }
        var day by remember { mutableIntStateOf(1) }
        var start by remember { mutableStateOf("09:00") }
        var end by remember { mutableStateOf("10:00") }
        var subjId by remember { mutableStateOf<Long?>(state.subjects.firstOrNull()?.id) }
        AlertDialog(
            onDismissRequest = { showAddSchedule = false },
            title = { Text("إضافة حصة في الجدول الأسبوعي") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("عنوان الحصة / المحاضرة") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = start, onValueChange = { start = it }, label = { Text("البداية") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = end, onValueChange = { end = it }, label = { Text("النهاية") }, modifier = Modifier.weight(1f), singleLine = true)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        daysArabic.forEach { (num, name) ->
                            FilterChip(selected = day == num, onClick = { day = num }, label = { Text(name) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.addScheduleItem(day, subjId, title, start, end, 60)
                    showAddSchedule = false
                }) { Text("حفظ") }
            },
            dismissButton = { TextButton(onClick = { showAddSchedule = false }) { Text("إلغاء") } },
        )
    }

    if (showAddEvent) {
        var title by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }
        var evType by remember { mutableStateOf(CalendarEventType.EXAM) }
        AlertDialog(
            onDismissRequest = { showAddEvent = false },
            title = { Text("إضافة موعد في التقويم (${LocalDate.ofEpochDay(state.selectedDayEpoch)})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("العنوان") }, singleLine = true)
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("ملاحظات") })
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CalendarEventType.entries.forEach { t ->
                            FilterChip(selected = evType == t, onClick = { evType = t }, label = { Text(t.labelAr) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.addCalendarEvent(title, state.subjects.firstOrNull()?.id, evType, state.selectedDayEpoch, notes)
                    showAddEvent = false
                }) { Text("إضافة") }
            },
            dismissButton = { TextButton(onClick = { showAddEvent = false }) { Text("إلغاء") } },
        )
    }
}

@Composable
private fun DailyTasksTab(state: PlannerUiState, vm: PlannerViewModel, onAddTask: () -> Unit) {
    val todayEpoch = LocalDate.now().toEpochDay()
    val todayTasks = state.tasks.filter { it.dueEpochDay == todayEpoch }
    val doneToday = todayTasks.count { it.isCompleted }
    val pct = if (todayTasks.isEmpty()) 0 else (doneToday * 100) / todayTasks.size

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("إنجاز اليوم: $doneToday من ${todayTasks.size} ($pct%)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Button(onClick = onAddTask) {
                            Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("مهمة جديدة")
                        }
                    }
                    LinearProgressIndicator(
                        progress = { pct / 100f },
                        modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                    )
                }
            }
        }
        if (state.tasks.isEmpty()) {
            item {
                Text("لا توجد مهام بعد. أضيفي مهمة أو استخدمي تبويب «خططي أسبوعك» لتوزيع المنهج.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            items(state.tasks, key = { it.id }) { task ->
                val subj = state.subjects.firstOrNull { it.id == task.subjectId }
                val dateLabel = when (task.dueEpochDay) {
                    todayEpoch -> "اليوم"
                    todayEpoch + 1 -> "غداً"
                    else -> LocalDate.ofEpochDay(task.dueEpochDay).format(DateTimeFormatter.ofPattern("dd/MM"))
                }
                OutlinedCard(modifier = Modifier.fillMaxWidth().clickable { vm.toggleTask(task) }) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            if (task.isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            null,
                            tint = if (task.isCompleted) Color(0xFF4E8572) else MaterialTheme.colorScheme.primary,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                task.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (task.isCompleted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                "${task.taskType.labelAr} · ${subj?.nameAr ?: "عام"} · ${task.estimatedMinutes} د · $dateLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { vm.deleteTask(task.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "حذف")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeeklyScheduleTab(state: PlannerUiState, vm: PlannerViewModel, onAddSlot: () -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Button(onClick = onAddSlot, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Add, null)
                Spacer(Modifier.width(6.dp))
                Text("إضافة موعد للجدول الأسبوعي")
            }
        }
        items(daysArabic, key = { it.first }) { (dayNum, dayName) ->
            val itemsForDay = state.scheduleItems.filter { it.dayOfWeek == dayNum }.sortedWith(compareBy({ it.sortOrder }, { it.startTime }))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(dayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    if (itemsForDay.isEmpty()) {
                        Text("يوم راحة / مرن للمهام المتأخرة.", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        itemsForDay.forEachIndexed { idx, slot ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(8.dp)) {
                                    Text(
                                        "${slot.startTime}–${slot.endTime}",
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                                Text(slot.title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                IconButton(enabled = idx > 0, onClick = { vm.moveScheduleItem(slot, -1) }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Rounded.ArrowUpward, null, modifier = Modifier.size(16.dp))
                                }
                                IconButton(enabled = idx < itemsForDay.lastIndex, onClick = { vm.moveScheduleItem(slot, 1) }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Rounded.ArrowDownward, null, modifier = Modifier.size(16.dp))
                                }
                                IconButton(onClick = { vm.deleteScheduleItem(slot.id) }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Rounded.Delete, null, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CurriculumPlannerTab(state: PlannerUiState, vm: PlannerViewModel) {
    val lectureCounts = remember { mutableStateMapOf<Long, Int>() }
    val pageCounts = remember { mutableStateMapOf<Long, Int>() }
    val difficulties = remember { mutableStateMapOf<Long, Int>() }
    var daysUntilDeadline by remember { mutableFloatStateOf(7f) }
    var dailyHours by remember { mutableFloatStateOf(3f) }
    var breakMinutes by remember { mutableFloatStateOf(10f) }
    var availableDays by remember { mutableStateOf(setOf(1, 2, 3, 4, 5, 6)) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary)
                        Text("خططي أسبوعك بواقعية", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "أدخلي عدد المحاضرات لكل مادة، ليوزّعها التطبيق على أيامك بتوازن مع وقت راحة وهامش احتياطي ~15%. لا يفترض التطبيق حجم منهج لم تدخليه.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text("المدة حتى الموعد النهائي: ${daysUntilDeadline.toInt()} يوم")
                    Slider(value = daysUntilDeadline, onValueChange = { daysUntilDeadline = it }, valueRange = 2f..30f)
                    Text("ساعات الدراسة اليومية المتاحة: ${"%.1f".format(dailyHours)} ساعة")
                    Slider(value = dailyHours, onValueChange = { dailyHours = it }, valueRange = 1f..10f)
                    Text("مدة الراحة بين الجلسات: ${breakMinutes.toInt()} دقيقة")
                    Slider(value = breakMinutes, onValueChange = { breakMinutes = it }, valueRange = 5f..30f)
                    Text("الأيام المتاحة للدراسة:", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        daysArabic.forEach { (num, name) ->
                            val selected = num in availableDays
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    availableDays = if (selected && availableDays.size > 1) availableDays - num else availableDays + num
                                },
                                label = { Text(name) },
                            )
                        }
                    }
                }
            }
        }
        items(state.subjects.take(10), key = { it.id }) { subj ->
            val count = lectureCounts[subj.id] ?: 0
            val diff = difficulties[subj.id] ?: 2
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(subj.nameAr, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(1 to "سهل", 2 to "متوسط", 3 to "صعب").forEach { (d, lbl) ->
                                FilterChip(selected = diff == d, onClick = { difficulties[subj.id] = d }, label = { Text(lbl) })
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = { lectureCounts[subj.id] = (count - 1).coerceAtLeast(0) }) { Text("-") }
                        Text(" $count محاضرة ", style = MaterialTheme.typography.labelLarge)
                        OutlinedButton(onClick = { lectureCounts[subj.id] = count + 1 }) { Text("+") }
                    }
                }
            }
        }
        item {
            Button(
                onClick = {
                    val inputs = state.subjects.mapNotNull { s ->
                        val c = lectureCounts[s.id] ?: 0
                        if (c > 0) SubjectPlanInput(s.id, s.nameAr, c, pageCounts[s.id] ?: (c * 20), difficulties[s.id] ?: 2) else null
                    }
                    vm.previewPlan(inputs, daysUntilDeadline.toInt(), availableDays, dailyHours, breakMinutes.toInt())
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("إنشاء جدول مقترح متوازن")
            }
        }
        state.previewPlan?.let { preview ->
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(preview.summaryAr, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        preview.overloadWarningAr?.let { warn ->
                            Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(10.dp)) {
                                Text(warn, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(8.dp))
                            }
                        }
                        if (preview.tasks.isNotEmpty()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = {
                                    vm.applyPreviewPlan("خطة دراسية", daysUntilDeadline.toInt(), dailyHours, breakMinutes.toInt())
                                }) { Text("اعتماد الخطة وحفظها") }
                                OutlinedButton(onClick = { vm.clearPreview() }) { Text("إلغاء") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarTab(state: PlannerUiState, vm: PlannerViewModel, onAddEvent: () -> Unit) {
    val today = LocalDate.now()
    val startOfMonth = today.withDayOfMonth(1)
    val daysInMonth = today.lengthOfMonth()
    val selectedDay = LocalDate.ofEpochDay(state.selectedDayEpoch)
    val dayEvents = state.calendarEvents.filter { it.epochDay == state.selectedDayEpoch }
    val dayTasks = state.tasks.filter { it.dueEpochDay == state.selectedDayEpoch }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("تقويم ${today.month.name} ${today.year}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Button(onClick = onAddEvent) {
                    Icon(Icons.Rounded.Event, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("إضافة موعد")
                }
            }
        }
        item {
            // Simple responsive 7-column calendar grid
            val rows = (1..daysInMonth).chunked(7)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                rows.forEach { week ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        week.forEach { dayOfMonth ->
                            val date = startOfMonth.withDayOfMonth(dayOfMonth)
                            val ep = date.toEpochDay()
                            val hasMarker = state.calendarEvents.any { it.epochDay == ep } || state.tasks.any { it.dueEpochDay == ep }
                            val isSelected = ep == state.selectedDayEpoch
                            Surface(
                                modifier = Modifier.weight(1f).height(44.dp).clickable { vm.selectCalendarDay(ep) },
                                shape = RoundedCornerShape(10.dp),
                                color = when {
                                    isSelected -> MaterialTheme.colorScheme.primary
                                    date == today -> MaterialTheme.colorScheme.primaryContainer
                                    else -> MaterialTheme.colorScheme.surface
                                },
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            "$dayOfMonth",
                                            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                            style = MaterialTheme.typography.labelLarge,
                                        )
                                        if (hasMarker) {
                                            Box(
                                                modifier = Modifier
                                                    .size(5.dp)
                                                    .clip(CircleShape)
                                                    .background(if (isSelected) Color.White else MaterialTheme.colorScheme.primary),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        item {
            Text("تفاصيل يوم ${selectedDay.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))}", style = MaterialTheme.typography.titleMedium)
        }
        if (dayEvents.isEmpty() && dayTasks.isEmpty()) {
            item { Text("لا توجد أحداث أو مهام في هذا اليوم.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        items(dayEvents, key = { "e_${it.id}" }) { ev ->
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ev.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("${ev.eventType.labelAr}${if (ev.notes.isNotBlank()) " · ${ev.notes}" else ""}", style = MaterialTheme.typography.labelSmall)
                    }
                    IconButton(onClick = { vm.deleteCalendarEvent(ev.id) }) { Icon(Icons.Rounded.Delete, null) }
                }
            }
        }
        items(dayTasks, key = { "t_${it.id}" }) { t ->
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(t.title, modifier = Modifier.weight(1f))
                    Text(if (t.isCompleted) "مكتملة" else "متبقية", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PomodoroTab(state: PlannerUiState, vm: PlannerViewModel) {
    val mm = state.pomodoroRemainingSec / 60
    val ss = state.pomodoroRemainingSec % 60
    val clockText = "%02d:%02d".format(mm, ss)

    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Icon(Icons.Rounded.Timer, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(44.dp))
        Text(
            if (state.pomodoroIsBreak) "وقت استراحة لطيفة" else "جلسة تركيز ودراسة",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Surface(
            modifier = Modifier.size(210.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    clockText,
                    style = MaterialTheme.typography.displayMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = { vm.startOrPausePomodoro() }) {
                Icon(if (state.pomodoroRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null)
                Spacer(Modifier.width(6.dp))
                Text(if (state.pomodoroRunning) "إيقاف مؤقت" else "ابدئي الآن")
            }
            OutlinedButton(onClick = { vm.resetPomodoro() }) {
                Icon(Icons.Rounded.Replay, null)
                Spacer(Modifier.width(6.dp))
                Text("إعادة")
            }
        }
        Text("اختر المادة المرتبطة بالجلسة:", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            state.subjects.take(8).forEach { s ->
                FilterChip(
                    selected = state.pomodoroSubjectId == s.id,
                    onClick = { vm.setPomodoroSubject(s.id) },
                    label = { Text(s.nameAr) },
                )
            }
        }
        Text("مدة الجلسة: ${state.pomodoroFocusMinutes} دقيقة · الراحة: ${state.pomodoroBreakMinutes} دقيقة", style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(25 to 5, 45 to 10, 50 to 10).forEach { (f, b) ->
                OutlinedButton(onClick = { vm.setPomodoroDurations(f, b) }) { Text("$f/$b") }
            }
        }
    }
}

@Composable
private fun AchievementsTab(state: PlannerUiState) {
    val unlocked = state.achievements.count { it.unlockedAt != null }
    val total = state.achievements.size.coerceAtLeast(1)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            com.dryaqeen.app.presentation.theme.Pink3DCard(glassmorphic = true, elevationDp = 9.dp) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    com.dryaqeen.app.presentation.theme.Medical3DIllustrationTile(
                        drawableRes = com.dryaqeen.app.R.drawable.med3d_trophy,
                        contentDescription = "شارة إنجازات ثلاثية الأبعاد",
                        size = 64.dp,
                        animateFloat = true,
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("إنجازات دكتورة يقين ($unlocked / ${state.achievements.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        com.dryaqeen.app.presentation.theme.Pink3DProgressBar(progress = unlocked.toFloat() / total, height = 8.dp)
                        Text("كل خطوة صغيرة تقربك من حلمك؛ لا مقارنة بأحد، فقط تقدّمك أنتِ.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        items(state.achievements, key = { it.key }) { ach ->
            val isUnlocked = ach.unlockedAt != null
            com.dryaqeen.app.presentation.theme.Pink3DCard(
                glassmorphic = !isUnlocked,
                accentColor = if (isUnlocked) com.dryaqeen.app.presentation.theme.DeepRose else com.dryaqeen.app.presentation.theme.RoseGold,
                elevationDp = if (isUnlocked) 8.dp else 3.dp,
                contentPadding = PaddingValues(14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    com.dryaqeen.app.presentation.theme.Medical3DIllustrationTile(
                        drawableRes = com.dryaqeen.app.R.drawable.med3d_trophy,
                        contentDescription = ach.titleAr,
                        size = 46.dp,
                        accent = if (isUnlocked) com.dryaqeen.app.presentation.theme.DeepRose else Color.Gray,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ach.titleAr, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(ach.descriptionAr, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    com.dryaqeen.app.presentation.theme.UltimateBadgePill(
                        text = if (isUnlocked) "مُتحقّق" else "قادم",
                        accent = if (isUnlocked) com.dryaqeen.app.presentation.theme.RoseSuccess else com.dryaqeen.app.presentation.theme.RoseGold,
                    )
                }
            }
        }
    }
}
