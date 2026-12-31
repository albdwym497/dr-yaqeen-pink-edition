package com.dryaqeen.app

import com.dryaqeen.app.domain.model.CardState
import com.dryaqeen.app.domain.model.FsrsEngine
import com.dryaqeen.app.domain.model.ReviewRating
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FsrsEngineTest {
    private val now = 1_767_168_000_000L

    @Test
    fun newCard_good_transitionsToReviewWithPositiveInterval() {
        val init = FsrsEngine.initialSchedule(cardId = 1L, nowMs = now)
        val next = FsrsEngine.review(init, ReviewRating.GOOD, nowMs = now)
        assertEquals(CardState.REVIEW, next.state)
        assertEquals(1, next.reps)
        assertTrue(next.scheduledDays >= 1)
        assertTrue(next.dueAt > now)
    }

    @Test
    fun newCard_again_staysInLearningShortInterval() {
        val init = FsrsEngine.initialSchedule(cardId = 2L, nowMs = now)
        val next = FsrsEngine.review(init, ReviewRating.AGAIN, nowMs = now)
        assertEquals(CardState.LEARNING, next.state)
        assertEquals(0, next.scheduledDays)
        assertTrue(next.dueAt - now <= 2 * 60_000L)
    }

    @Test
    fun reviewCard_easyProducesLongerIntervalThanGood() {
        val first = FsrsEngine.review(FsrsEngine.initialSchedule(3L, now), ReviewRating.GOOD, now)
        val later = now + first.scheduledDays * 86_400_000L
        val good = FsrsEngine.review(first, ReviewRating.GOOD, later)
        val easy = FsrsEngine.review(first, ReviewRating.EASY, later)
        assertTrue(easy.scheduledDays > good.scheduledDays)
    }

    @Test
    fun reviewCard_againIncrementsLapsesAndMovesToRelearning() {
        val first = FsrsEngine.review(FsrsEngine.initialSchedule(4L, now), ReviewRating.GOOD, now)
        val later = now + first.scheduledDays * 86_400_000L
        val lapsed = FsrsEngine.review(first, ReviewRating.AGAIN, later)
        assertEquals(CardState.RELEARNING, lapsed.state)
        assertEquals(1, lapsed.lapses)
    }

    @Test
    fun retrievability_decaysMonotonicallyWithTime() {
        val r0 = FsrsEngine.retrievability(0, 10.0)
        val r5 = FsrsEngine.retrievability(5, 10.0)
        val r30 = FsrsEngine.retrievability(30, 10.0)
        assertEquals(1.0, r0, 0.001)
        assertTrue(r5 < r0 && r30 < r5)
    }
}
