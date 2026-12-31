package com.dryaqeen.app

import com.dryaqeen.app.core.notifications.SmartNotificationHelper
import com.dryaqeen.app.domain.model.CalendarEvent
import com.dryaqeen.app.domain.model.CalendarEventType
import com.dryaqeen.app.domain.model.DailyTask
import com.dryaqeen.app.domain.model.DocumentItem
import com.dryaqeen.app.domain.model.DocumentType
import com.dryaqeen.app.domain.model.LectureProgress
import com.dryaqeen.app.domain.model.LectureStatus
import com.dryaqeen.app.domain.model.MedicalTipsCatalog
import com.dryaqeen.app.domain.model.SmartStudyRecall
import com.dryaqeen.app.domain.model.TaskType
import com.dryaqeen.app.domain.model.TipCategory
import com.dryaqeen.app.domain.model.WhatShouldIStudyEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudyCompanionTest {

    @Test
    fun medicalTipsCatalog_coversAllFourCategoriesAndRotatesByDay() {
        val cats = MedicalTipsCatalog.tips.map { it.category }.toSet()
        assertEquals(TipCategory.entries.toSet(), cats)
        assertTrue(MedicalTipsCatalog.tips.size >= 16)
        assertNotEquals(MedicalTipsCatalog.tipOfTheDay(100L).id, MedicalTipsCatalog.tipOfTheDay(101L).id)
        assertEquals(MedicalTipsCatalog.tipOfTheDay(100L).id, MedicalTipsCatalog.tipOfTheDay(100L).id)
    }

    @Test
    fun whatShouldIStudyEngine_prioritizesUpcomingExamThenIncompleteLectureThenTasksAndCards() {
        val today = 20_000L
        val doc = DocumentItem(
            id = 42L, subjectId = 1L, title = "Cardiac Cycle", originalFileName = "cardio.pdf",
            mimeType = "application/pdf", documentType = DocumentType.PDF, originalPath = "/tmp/cardio.pdf", pageCount = 20,
        )
        val prog = LectureProgress(
            documentId = 42L, subjectId = 1L, status = LectureStatus.IN_PROGRESS,
            lastPageIndex = 7, totalPages = 20, progressPercent = 35,
        )
        val exam = CalendarEvent(id = 1L, subjectId = 1L, title = "Physiology Midterm", eventType = CalendarEventType.EXAM, epochDay = today + 2)
        val task = DailyTask(id = 2L, title = "تلخيص محاضرة ECG", taskType = TaskType.SUMMARY, priority = 1, dueEpochDay = today, estimatedMinutes = 30)

        val plan = WhatShouldIStudyEngine.buildTodayPlan(
            todayTasks = listOf(task),
            incompleteLectures = listOf(doc to prog),
            upcomingExams = listOf(exam),
            dueFlashcardsCount = 15,
            todayEpochDay = today,
        )
        assertEquals(4, plan.items.size)
        assertTrue(plan.items[0].badgeAr.contains("امتحان"))
        assertEquals(42L, plan.items[1].documentId)
        assertEquals(7, plan.items[1].pageIndex)
        assertTrue(plan.items[2].titleAr.contains("ECG"))
        assertTrue(plan.items[3].titleAr.contains("15"))
        assertTrue(plan.totalEstimatedMinutes > 0)
    }

    @Test
    fun smartStudyRecall_clozeDeletionMasksTermsAndPreservesAnswers() {
        val text = "Mitochondria generate adenosine triphosphate via oxidative phosphorylation across the inner mitochondrial membrane."
        val cloze = SmartStudyRecall.buildClozeDeletion(text, maxBlanks = 3)
        assertTrue(cloze.maskedText.contains("_______"))
        assertEquals(3, cloze.hiddenAnswers.size)
        cloze.hiddenAnswers.forEach { ans -> assertTrue(text.contains(ans)) }

        val keys = SmartStudyRecall.extractKeySentences("First important cardiology sentence here. Second pathology sentence explains necrosis.", 3)
        assertEquals(2, keys.size)
    }

    @Test
    fun quietHours_respectsOvernightWindow23To06() {
        assertTrue(SmartNotificationHelper.isWithinQuietHours(23))
        assertTrue(SmartNotificationHelper.isWithinQuietHours(0))
        assertTrue(SmartNotificationHelper.isWithinQuietHours(5))
        assertFalse(SmartNotificationHelper.isWithinQuietHours(6))
        assertFalse(SmartNotificationHelper.isWithinQuietHours(14))
        assertFalse(SmartNotificationHelper.isWithinQuietHours(22))
    }
}
