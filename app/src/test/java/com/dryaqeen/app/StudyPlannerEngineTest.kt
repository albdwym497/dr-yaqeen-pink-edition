package com.dryaqeen.app

import com.dryaqeen.app.domain.model.StudyPlannerEngine
import com.dryaqeen.app.domain.model.SubjectPlanInput
import com.dryaqeen.app.domain.model.TaskType
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudyPlannerEngineTest {

    @Test
    fun emptyInputsReturnHelpfulMessageAndNoTasks() {
        val res = StudyPlannerEngine.generatePlan(
            inputs = emptyList(),
            startEpochDay = 20_000L,
            deadlineEpochDay = 20_006L,
            availableDaysOfWeek = setOf(1, 2, 3, 4, 5),
            dailyHours = 3f,
            breakMinutes = 10,
        )
        assertTrue(res.tasks.isEmpty())
        assertTrue(res.scheduleItems.isEmpty())
        assertTrue(res.summaryAr.isNotBlank())
    }

    @Test
    fun distributesBalancedInterleavedPlanWithPeriodicReviewsAndNoOverloadWarning() {
        val res = StudyPlannerEngine.generatePlan(
            inputs = listOf(
                SubjectPlanInput(1L, "التشريح", lectureCount = 3, totalPages = 60, difficulty = 3),
                SubjectPlanInput(2L, "الفسيولوجي", lectureCount = 3, totalPages = 50, difficulty = 2),
            ),
            startEpochDay = 20_000L,
            deadlineEpochDay = 20_006L,
            availableDaysOfWeek = setOf(1, 2, 3, 4, 5, 6),
            dailyHours = 4f,
            breakMinutes = 10,
        )
        // 3 + 1 review for each subject = 8 tasks total
        assertTrue(res.tasks.size == 8)
        assertTrue(res.tasks.any { it.taskType == TaskType.REVIEW })
        assertNull(res.overloadWarningAr)
        assertTrue(res.scheduleItems.isNotEmpty())
        // First two tasks should interleave different subjects
        assertTrue(res.tasks[0].subjectId != res.tasks[1].subjectId)
    }

    @Test
    fun emitsOverloadWarningWhenWorkloadExceedsBufferedCapacity() {
        val res = StudyPlannerEngine.generatePlan(
            inputs = listOf(
                SubjectPlanInput(1L, "الباثولوجي", lectureCount = 12, totalPages = 300, difficulty = 3),
            ),
            startEpochDay = 20_000L,
            deadlineEpochDay = 20_001L,
            availableDaysOfWeek = setOf(1, 2),
            dailyHours = 2f,
            breakMinutes = 10,
        )
        assertNotNull(res.overloadWarningAr)
        // Must NOT drop lectures silently even when overloaded
        assertTrue(res.tasks.count { it.taskType == TaskType.LECTURE } == 12)
    }
}
