package com.dryaqeen.app

import com.dryaqeen.app.data.local.InitialAssistantSeedData
import com.dryaqeen.app.domain.model.DhikrCategory
import com.dryaqeen.app.domain.model.MessageSlot
import com.dryaqeen.app.domain.model.WelcomeMessage
import com.dryaqeen.app.domain.model.WelcomeMessageEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WelcomeAndAdhkarTest {

    @Test
    fun mapsAllHoursToExpectedTimeSlots() {
        assertEquals(MessageSlot.MORNING, WelcomeMessageEngine.slotForHour(7))
        assertEquals(MessageSlot.AFTERNOON, WelcomeMessageEngine.slotForHour(13))
        assertEquals(MessageSlot.EVENING, WelcomeMessageEngine.slotForHour(19))
        assertEquals(MessageSlot.BEDTIME, WelcomeMessageEngine.slotForHour(23))
        assertEquals(MessageSlot.BEDTIME, WelcomeMessageEngine.slotForHour(2))
    }

    @Test
    fun rotatesMessagesWithoutRepeatingConsecutivelyWhenMultipleExist() {
        val morningMsgs = InitialAssistantSeedData.defaultWelcomeMessages()
            .filter { it.slot == MessageSlot.MORNING.name }
            .mapIndexed { i, e -> WelcomeMessage(id = i.toLong(), slot = MessageSlot.MORNING, text = e.text, enabled = true) }

        assertTrue(morningMsgs.size >= 2)
        val first = WelcomeMessageEngine.pickMessage(morningMsgs, MessageSlot.MORNING, seedDay = 100L, rotationOffset = 0)
        val second = WelcomeMessageEngine.pickMessage(morningMsgs, MessageSlot.MORNING, seedDay = 100L, rotationOffset = 1)
        assertNotEquals(first, second)
    }

    @Test
    fun allSeededAdhkarHaveStrictCategoriesAndSources() {
        val adhkar = InitialAssistantSeedData.defaultAdhkar()
        assertTrue(adhkar.isNotEmpty())
        assertTrue(adhkar.any { it.category == DhikrCategory.QURAN.name })
        assertTrue(adhkar.any { it.category == DhikrCategory.SUNNAH.name })
        assertTrue(adhkar.any { it.category == DhikrCategory.DUA.name })

        adhkar.forEach { item ->
            assertTrue("Missing arabic text", item.arabicText.isNotBlank())
            assertTrue("Missing source citation for: ${item.arabicText}", item.sourceCitation.isNotBlank())
            assertTrue("Missing authenticity note for: ${item.arabicText}", item.authenticityNote.isNotBlank())
            assertTrue("Repeat count must be >= 1", item.repeatCount >= 1)
        }

        // General dua must explicitly warn it is NOT a Prophetic hadith
        val generalDuas = adhkar.filter { it.category == DhikrCategory.DUA.name }
        generalDuas.forEach { dua ->
            assertTrue(dua.authenticityNote.contains("ليس حديثاً"))
        }
    }

    @Test
    fun achievementKeysAreUniqueAndCoverAllExpectedMilestones() {
        val achs = InitialAssistantSeedData.defaultAchievements()
        val keys = achs.map { it.key }.toSet()
        assertEquals(achs.size, keys.size)
        assertTrue(keys.containsAll(listOf("first_lecture", "five_lectures", "first_note", "first_focus", "hour_study", "ten_tasks")))
    }
}
