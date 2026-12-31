package com.dryaqeen.app.domain.model

enum class MessageSlot(val labelAr: String) {
    MORNING("الصباح"),
    AFTERNOON("الظهر"),
    EVENING("المساء"),
    BEDTIME("قبل النوم"),
    LECTURE_COMPLETED("إكمال محاضرة"),
    SUBJECT_COMPLETED("إنهاء مادة"),
    ON_SCHEDULE("الالتزام بالجدول"),
    BEHIND_SCHEDULE("التأخر عن الجدول"),
    EXAM("أوقات الاختبارات"),
    REVIEW_COMPLETED("إتمام المراجعة"),
}

enum class DhikrCategory(val labelAr: String) {
    QURAN("قرآن كريم"),
    SUNNAH("حديث / دعاء نبوي"),
    DUA("دعاء عام"),
}

enum class LectureStatus(val labelAr: String) {
    NOT_STARTED("لم تبدأ"),
    IN_PROGRESS("قيد الدراسة"),
    COMPLETED("مكتملة"),
}

enum class TaskType(val labelAr: String) {
    LECTURE("قراءة محاضرة"),
    SHEET("إنهاء شيت"),
    REVIEW("مراجعة مادة"),
    AUDIO("سماع تسجيل"),
    MCQ("حل أسئلة"),
    FLASHCARDS("مراجعة بطاقات"),
    SUMMARY("تلخيص فصل"),
}

enum class CalendarEventType(val labelAr: String) {
    EXAM("اختبار"),
    DEADLINE("موعد تسليم"),
    REVISION("مراجعة"),
    LECTURE("محاضرة"),
}

data class Semester(
    val id: Long = 0,
    val yearId: Long,
    val name: String,
    val isActive: Boolean = true,
)

data class SubjectNote(
    val id: Long = 0,
    val subjectId: Long,
    val documentId: Long? = null,
    val pageNumber: Int? = null,
    val title: String,
    val bodyText: String,
    val strokesJson: String = "[]",
    val imagePaths: List<String> = emptyList(),
    val aiExcerpt: String = "",
    val isFavorite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

data class LectureProgress(
    val documentId: Long,
    val subjectId: Long,
    val status: LectureStatus = LectureStatus.NOT_STARTED,
    val lastPageIndex: Int = 0,
    val totalPages: Int = 1,
    val progressPercent: Int = 0,
    val totalStudySeconds: Long = 0L,
    val lastStudiedAt: Long? = null,
    val isBookmarkedIncomplete: Boolean = false,
)

data class StudySession(
    val id: Long = 0,
    val subjectId: Long? = null,
    val documentId: Long? = null,
    val durationSeconds: Long,
    val sessionType: String = "READING", // READING, POMODORO, REVIEW
    val startedAt: Long,
    val endedAt: Long,
)

data class WeeklyScheduleItem(
    val id: Long = 0,
    val dayOfWeek: Int, // 1 = Saturday .. 7 = Friday (or Calendar.DAY_OF_WEEK mapping)
    val subjectId: Long? = null,
    val documentId: Long? = null,
    val title: String,
    val startTime: String = "09:00",
    val endTime: String = "10:00",
    val durationMinutes: Int = 60,
    val breakMinutes: Int = 10,
    val itemType: String = "LECTURE", // LECTURE, REVIEW, SHEET, BREAK
    val sortOrder: Int = 0,
)

data class StudyPlan(
    val id: Long = 0,
    val name: String,
    val deadlineEpochDay: Long,
    val dailyHours: Float,
    val breakMinutes: Int,
    val createdAt: Long = System.currentTimeMillis(),
)

data class DailyTask(
    val id: Long = 0,
    val subjectId: Long? = null,
    val documentId: Long? = null,
    val title: String,
    val taskType: TaskType = TaskType.LECTURE,
    val priority: Int = 2, // 1 High, 2 Medium, 3 Low
    val dueEpochDay: Long,
    val estimatedMinutes: Int = 45,
    val actualMinutes: Int = 0,
    val isCompleted: Boolean = false,
    val reminderEnabled: Boolean = false,
    val completedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

data class CalendarEvent(
    val id: Long = 0,
    val subjectId: Long? = null,
    val title: String,
    val eventType: CalendarEventType = CalendarEventType.REVISION,
    val epochDay: Long,
    val notes: String = "",
)

data class DhikrItem(
    val id: Long = 0,
    val category: DhikrCategory,
    val arabicText: String,
    val sourceCitation: String,
    val authenticityNote: String,
    val repeatCount: Int = 1,
    val completedCountToday: Int = 0,
    val isFavorite: Boolean = false,
    val isCustom: Boolean = false,
)

data class WelcomeMessage(
    val id: Long = 0,
    val slot: MessageSlot,
    val text: String,
    val enabled: Boolean = true,
    val isCustom: Boolean = false,
)

data class Achievement(
    val key: String,
    val titleAr: String,
    val descriptionAr: String,
    val unlockedAt: Long? = null,
)

data class ProgressOverview(
    val completedLectures: Int = 0,
    val inProgressLectures: Int = 0,
    val notStartedLectures: Int = 0,
    val todayStudyMinutes: Int = 0,
    val weekStudyMinutes: Int = 0,
    val totalStudyMinutes: Int = 0,
    val completedReviews: Int = 0,
    val pendingTasks: Int = 0,
    val todayCompletionPercent: Int = 0,
)
