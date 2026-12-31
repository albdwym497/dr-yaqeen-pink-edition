package com.dryaqeen.app.domain.model

import kotlin.math.ceil
import kotlin.math.max

data class SubjectPlanInput(
    val subjectId: Long,
    val subjectNameAr: String,
    val lectureCount: Int,
    val totalPages: Int,
    val difficulty: Int = 2, // 1 easy, 2 medium, 3 hard
)

data class GeneratedPlanResult(
    val scheduleItems: List<WeeklyScheduleItem>,
    val tasks: List<DailyTask>,
    val summaryAr: String,
    val overloadWarningAr: String? = null,
)

/**
 * Deterministic curriculum scheduler for "خططي أسبوعك".
 * Strictly relies on user-provided lecture counts, pages, deadline, available days,
 * daily hours, and break duration — never claims to know unseen syllabus size.
 * Leaves ~15% buffer time and inserts periodic review slots without overloading a single day.
 */
object StudyPlannerEngine {

    fun generatePlan(
        inputs: List<SubjectPlanInput>,
        startEpochDay: Long,
        deadlineEpochDay: Long,
        availableDaysOfWeek: Set<Int>, // 1=Sat .. 7=Fri
        dailyHours: Float,
        breakMinutes: Int,
    ): GeneratedPlanResult {
        val activeSubjects = inputs.filter { it.lectureCount > 0 || it.totalPages > 0 }
        if (activeSubjects.isEmpty() || availableDaysOfWeek.isEmpty() || dailyHours <= 0.5f) {
            return GeneratedPlanResult(
                scheduleItems = emptyList(),
                tasks = emptyList(),
                summaryAr = "أدخلي مادة واحدة على الأقل مع عدد المحاضرات والأيام والساعات المتاحة.",
                overloadWarningAr = null,
            )
        }

        val totalSpanDays = max(1, (deadlineEpochDay - startEpochDay + 1).toInt()).coerceAtMost(90)
        // Map day offsets to repeating 1..7 day slots and keep only user-available days
        val usableDays = (0 until totalSpanDays).mapNotNull { offset ->
            val dow = ((offset) % 7) + 1
            val epochDay = startEpochDay + offset
            if (dow in availableDaysOfWeek) (epochDay to dow) else null
        }.ifEmpty {
            listOf(startEpochDay to (availableDaysOfWeek.firstOrNull() ?: 1))
        }

        // Reserve ~15% buffer capacity for catch-up & rest
        val effectiveDailyMinutes = (dailyHours * 60f * 0.85f).toInt().coerceAtLeast(30)

        // Build unit work items weighted by difficulty (harder lecture gets ~55–65 min, medium ~45, easy ~35)
        data class WorkUnit(val subject: SubjectPlanInput, val title: String, val minutes: Int, val priority: Int, val type: TaskType)

        val workQueue = mutableListOf<WorkUnit>()
        activeSubjects.forEach { subj ->
            val count = subj.lectureCount.coerceAtLeast(1)
            val pagesPerLec = if (subj.totalPages > 0) ceil(subj.totalPages.toDouble() / count).toInt() else 0
            val baseMin = when (subj.difficulty.coerceIn(1, 3)) {
                3 -> 60
                2 -> 45
                else -> 35
            }
            for (i in 1..count) {
                val pagesLabel = if (pagesPerLec > 0) " (~$pagesPerLec ص)" else ""
                workQueue += WorkUnit(
                    subject = subj,
                    title = "${subj.subjectNameAr} — محاضرة $i$pagesLabel",
                    minutes = baseMin,
                    priority = if (subj.difficulty >= 3) 1 else 2,
                    type = TaskType.LECTURE,
                )
            }
            // Add periodic revision block for every subject
            workQueue += WorkUnit(
                subject = subj,
                title = "مراجعة شاملة: ${subj.subjectNameAr}",
                minutes = 35,
                priority = 2,
                type = TaskType.REVIEW,
            )
        }

        // Interleave subjects so a single day stays varied and balanced
        val interleaved = mutableListOf<WorkUnit>()
        val bySubject = workQueue.groupBy { it.subject.subjectId }.values.map { it.toMutableList() }
        while (bySubject.any { it.isNotEmpty() }) {
            for (bucket in bySubject) {
                if (bucket.isNotEmpty()) interleaved += bucket.removeAt(0)
            }
        }

        val totalNeededMin = interleaved.sumOf { it.minutes }
        val totalCapacityMin = usableDays.size * effectiveDailyMinutes
        val overloadWarning = if (totalNeededMin > totalCapacityMin) {
            "تنبيه: الوقت المطلوب (${totalNeededMin / 60} س) أكبر من السعة المتاحة (${totalCapacityMin / 60} س بعد ترك وقت احتياطي 15%). يُنصح بتمديد الموعد النهائي أو زيادة الساعات اليومية."
        } else {
            null
        }

        val tasks = mutableListOf<DailyTask>()
        val weeklyItems = mutableListOf<WeeklyScheduleItem>()
        val dayMinutesUsed = IntArray(usableDays.size)
        var dayCursor = 0

        for (unit in interleaved) {
            var placed = false
            var attempts = 0
            while (attempts < usableDays.size) {
                val idx = (dayCursor + attempts) % usableDays.size
                if (dayMinutesUsed[idx] + unit.minutes <= effectiveDailyMinutes) {
                    val (epochDay, dow) = usableDays[idx]
                    val startMin = 9 * 60 + dayMinutesUsed[idx]
                    val endMin = startMin + unit.minutes
                    dayMinutesUsed[idx] += unit.minutes + breakMinutes.coerceIn(0, 30)
                    tasks += DailyTask(
                        subjectId = unit.subject.subjectId,
                        title = unit.title,
                        taskType = unit.type,
                        priority = unit.priority,
                        dueEpochDay = epochDay,
                        estimatedMinutes = unit.minutes,
                    )
                    if (weeklyItems.count { it.dayOfWeek == dow } < 6) {
                        weeklyItems += WeeklyScheduleItem(
                            dayOfWeek = dow,
                            subjectId = unit.subject.subjectId,
                            title = unit.title,
                            startTime = formatClock(startMin),
                            endTime = formatClock(endMin),
                            durationMinutes = unit.minutes,
                            breakMinutes = breakMinutes,
                            itemType = if (unit.type == TaskType.REVIEW) "REVIEW" else "LECTURE",
                            sortOrder = weeklyItems.count { it.dayOfWeek == dow },
                        )
                    }
                    dayCursor = (idx + 1) % usableDays.size
                    placed = true
                    break
                }
                attempts++
            }
            if (!placed) {
                // Place on the lightest loaded day so no lecture is ever silently dropped
                val lightestIdx = dayMinutesUsed.indices.minByOrNull { dayMinutesUsed[it] } ?: 0
                val (epochDay, _) = usableDays[lightestIdx]
                dayMinutesUsed[lightestIdx] += unit.minutes
                tasks += DailyTask(
                    subjectId = unit.subject.subjectId,
                    title = unit.title,
                    taskType = unit.type,
                    priority = unit.priority,
                    dueEpochDay = epochDay,
                    estimatedMinutes = unit.minutes,
                )
            }
        }

        val summary = "تم توزيع ${tasks.size} مهمة دراسية على ${usableDays.size} يوماً متاحاً مع ترك هامش احتياطي (~15%) وفترات راحة ($breakMinutes د). يمكنكِ تعديل أي مهمة يدوياً."
        return GeneratedPlanResult(
            scheduleItems = weeklyItems,
            tasks = tasks,
            summaryAr = summary,
            overloadWarningAr = overloadWarning,
        )
    }

    private fun formatClock(totalMinutes: Int): String {
        val h = (totalMinutes / 60) % 24
        val m = totalMinutes % 60
        return "%02d:%02d".format(h, m)
    }
}
