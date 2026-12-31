package com.dryaqeen.app.domain.model

import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.abs

/**
 * Selects personalized, non-repetitive welcome & encouragement messages for Dr. Yaqeen
 * according to the time of day and study milestones.
 */
object WelcomeMessageEngine {

    fun slotForHour(hour24: Int): MessageSlot = when (hour24) {
        in 5..11 -> MessageSlot.MORNING
        in 12..16 -> MessageSlot.AFTERNOON
        in 17..21 -> MessageSlot.EVENING
        else -> MessageSlot.BEDTIME
    }

    fun pickMessage(
        messages: List<WelcomeMessage>,
        slot: MessageSlot,
        seedDay: Long = LocalDate.now().toEpochDay(),
        rotationOffset: Int = 0,
    ): String {
        val candidates = messages.filter { it.enabled && it.slot == slot }
        if (candidates.isEmpty()) {
            return defaultSlotMessage(slot)
        }
        val idx = abs((seedDay + rotationOffset).toInt()) % candidates.size
        return candidates[idx].text
    }

    fun currentGreeting(
        messages: List<WelcomeMessage>,
        hour24: Int = LocalTime.now().hour,
        rotationOffset: Int = 0,
    ): Pair<MessageSlot, String> {
        val slot = slotForHour(hour24)
        return slot to pickMessage(messages, slot, LocalDate.now().toEpochDay(), rotationOffset)
    }

    fun defaultSlotMessage(slot: MessageSlot): String = when (slot) {
        MessageSlot.MORNING -> "صباح الورد يا دكتورة المستقبل، مستقبلك الجميل يبدأ من صفحة اليوم."
        MessageSlot.AFTERNOON -> "يا يقين، كل معلومة تتعلمينها اليوم تقربك خطوة من حلمك."
        MessageSlot.EVENING -> "دكتورة يقين، خلي حلمك أكبر من تعبك، وخطواتك أقوى من تأجيلك."
        MessageSlot.BEDTIME -> "راجعي بهدوء، نامي جيداً، وتذكري أن الراحة جزء مهم من رحلة النجاح."
        MessageSlot.LECTURE_COMPLETED -> "برافو يا يقين، محاضرة أخرى أصبحت جزءاً من معرفتك."
        MessageSlot.SUBJECT_COMPLETED -> "إنجاز جميل يا يقين، خطوة جديدة نحو حلمك الكبير."
        MessageSlot.ON_SCHEDULE -> "رائعة، انضباطك اليوم هو أجمل استثمار في مستقبلك."
        MessageSlot.BEHIND_SCHEDULE -> "لا بأس يا يقين، لا تجعلي يوماً غير مثالي يفسد رحلتك، ابدئي من جديد."
        MessageSlot.EXAM -> "باقي خطوة وتحصدي تعبك، ثقي بنفسك وخذي نفساً عميقاً."
        MessageSlot.REVIEW_COMPLETED -> "كل مراجعة تقربك من إتقان المعلومة، استمري يا دكتورة."
    }
}
