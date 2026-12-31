package com.dryaqeen.app.domain.model

data class DailyPlanSuggestion(
    val greetingAr: String,
    val items: List<DailyPlanStep>,
    val totalEstimatedMinutes: Int,
    val suggestedBreakMinutes: Int,
)

data class DailyPlanStep(
    val titleAr: String,
    val estimatedMinutes: Int,
    val badgeAr: String,
    val documentId: Long? = null,
    val pageIndex: Int = 0,
)

/**
 * «شن بندرس اليوم يا أميرة؟» — Deterministic analyzer turning today's tasks, incomplete lectures,
 * upcoming exams, and due FSRS flashcards into a realistic, calm daily plan.
 */
object WhatShouldIStudyEngine {

    fun buildTodayPlan(
        todayTasks: List<DailyTask>,
        incompleteLectures: List<Pair<DocumentItem, LectureProgress>>,
        upcomingExams: List<CalendarEvent>,
        dueFlashcardsCount: Int,
        todayEpochDay: Long,
    ): DailyPlanSuggestion {
        val steps = mutableListOf<DailyPlanStep>()

        // 1. Prioritize nearest upcoming exam within 7 days
        upcomingExams
            .filter { it.eventType == CalendarEventType.EXAM && it.epochDay in todayEpochDay..(todayEpochDay + 7) }
            .minByOrNull { it.epochDay }
            ?.let { exam ->
                val daysLeft = (exam.epochDay - todayEpochDay).coerceAtLeast(0)
                steps += DailyPlanStep(
                    titleAr = "مراجعة مركّزة لامتحان: ${exam.title} (بعد $daysLeft يوم)",
                    estimatedMinutes = 45,
                    badgeAr = "أولوية الامتحان",
                )
            }

        // 2. Resume top incomplete lecture
        incompleteLectures.firstOrNull()?.let { (doc, prog) ->
            steps += DailyPlanStep(
                titleAr = "استكمال ${doc.title} من صفحة ${prog.lastPageIndex + 1} (${prog.progressPercent}%)",
                estimatedMinutes = 40,
                badgeAr = "محاضرة غير مكتملة",
                documentId = doc.id,
                pageIndex = prog.lastPageIndex,
            )
        }

        // 3. Pending daily tasks from Room schedule
        todayTasks.filter { !it.isCompleted }.take(3).forEach { task ->
            steps += DailyPlanStep(
                titleAr = task.title,
                estimatedMinutes = task.estimatedMinutes.coerceIn(10, 90),
                badgeAr = task.taskType.labelAr,
            )
        }

        // 4. Due spaced-repetition flashcards
        if (dueFlashcardsCount > 0) {
            val cardsNow = dueFlashcardsCount.coerceAtMost(25)
            steps += DailyPlanStep(
                titleAr = "مراجعة $cardsNow بطاقة تعليمية مستحقة (FSRS)",
                estimatedMinutes = (cardsNow * 1).coerceIn(10, 30),
                badgeAr = "تكرار متباعد",
            )
        }

        if (steps.isEmpty()) {
            steps += DailyPlanStep("اختاري محاضرة جديدة من المكتبة أو أنشئي جدولك في «جدولي يا دكتورة»", 30, "بداية مرنة")
        }

        val totalMin = steps.sumOf { it.estimatedMinutes }
        val breakMin = (steps.size - 1).coerceAtLeast(1) * 10
        val greeting = "صباح الخير يا أميرة! هذه خطتك المقترحة لليوم بهدوء وتوازن:"

        return DailyPlanSuggestion(
            greetingAr = greeting,
            items = steps,
            totalEstimatedMinutes = totalMin,
            suggestedBreakMinutes = breakMin,
        )
    }
}
