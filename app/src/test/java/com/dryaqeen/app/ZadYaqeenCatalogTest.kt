package com.dryaqeen.app

import com.dryaqeen.app.domain.model.DhikrCategory
import com.dryaqeen.app.domain.model.DhikrSection
import com.dryaqeen.app.domain.model.MessageSlot
import com.dryaqeen.app.domain.model.WelcomeMessageEngine
import com.dryaqeen.app.domain.model.ZadYaqeenCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ZadYaqeenCatalogTest {

    @Test
    fun allSevenSectionsArePopulatedAndUniqueIds() {
        val ids = ZadYaqeenCatalog.items.map { it.id }.toSet()
        assertEquals(ZadYaqeenCatalog.items.size, ids.size)
        DhikrSection.entries.forEach { section ->
            val list = ZadYaqeenCatalog.itemsInSection(section)
            assertTrue("Section ${section.name} must not be empty", list.isNotEmpty())
        }
    }

    @Test
    fun everyItemHasSourceAndExamSectionDisclosesNoSpecificExamHadith() {
        ZadYaqeenCatalog.items.forEach { item ->
            assertTrue(item.arabicText.isNotBlank())
            assertTrue(item.sourceCitation.isNotBlank())
            assertTrue(item.authenticityNote.isNotBlank())
            if (item.category == DhikrCategory.DUA) {
                assertTrue("General dua must clearly state it is not a Prophetic hadith", item.authenticityNote.contains("ليس حديثاً"))
            }
        }
        val examItems = ZadYaqeenCatalog.itemsInSection(DhikrSection.BEFORE_EXAM)
        assertTrue(examItems.any { it.authenticityNote.contains("لا يثبت حديث نبوي مخصوص للامتحان") })
    }

    @Test
    fun examAndReviewMessageSlotsProvideEncouragement() {
        assertTrue(WelcomeMessageEngine.defaultSlotMessage(MessageSlot.EXAM).isNotBlank())
        assertTrue(WelcomeMessageEngine.defaultSlotMessage(MessageSlot.REVIEW_COMPLETED).isNotBlank())
    }
}
