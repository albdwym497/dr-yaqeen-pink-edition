package com.dryaqeen.app.domain.model

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Pure Kotlin implementation of the FSRS (Free Spaced Repetition Scheduler, v5 parameters)
 * algorithm for scheduling medical flashcards locally offline.
 *
 * Reference equations: open-spaced-repetition FSRS-5.
 */
object FsrsEngine {
    private const val MS_PER_DAY = 86_400_000L
    private const val MS_PER_MINUTE = 60_000L
    private const val REQUEST_RETENTION = 0.9
    private const val FACTOR = 19.0 / 81.0
    private const val DECAY = -0.5

    // Default FSRS-5 weights (19 parameters)
    private val w = doubleArrayOf(
        0.40255, 1.18385, 3.173, 15.69105, // initial stability S0 for Again, Hard, Good, Easy
        7.1949, 0.5345, 1.4604, 0.0046,    // initial difficulty D0 + difficulty delta
        1.54575, 0.1192, 1.01925,          // recall stability
        1.9395, 0.11, 0.29605, 2.2698,     // forget stability
        0.2315, 2.9898,                    // hard penalty, easy bonus
        0.51655, 0.6621,                   // short-term stability
    )

    fun initialSchedule(cardId: Long, nowMs: Long = System.currentTimeMillis()): ReviewSchedule =
        ReviewSchedule(
            cardId = cardId,
            stability = 0.0,
            difficulty = 0.0,
            elapsedDays = 0,
            scheduledDays = 0,
            reps = 0,
            lapses = 0,
            state = CardState.NEW,
            lastReviewAt = null,
            dueAt = nowMs,
        )

    /**
     * Advances a card's [ReviewSchedule] based on the user's [ReviewRating].
     */
    fun review(
        current: ReviewSchedule,
        rating: ReviewRating,
        nowMs: Long = System.currentTimeMillis(),
    ): ReviewSchedule {
        val elapsedDays = if (current.lastReviewAt != null && nowMs > current.lastReviewAt) {
            ((nowMs - current.lastReviewAt) / MS_PER_DAY).toInt()
        } else {
            0
        }

        val r = rating.value
        return when (current.state) {
            CardState.NEW -> handleNewCard(current, r, nowMs)
            CardState.LEARNING, CardState.RELEARNING -> handleLearningCard(current, r, elapsedDays, nowMs)
            CardState.REVIEW -> handleReviewCard(current, r, elapsedDays, nowMs)
        }
    }

    /**
     * Computes current estimated retrievability (0..1) given elapsed days and stability.
     */
    fun retrievability(elapsedDays: Int, stability: Double): Double {
        if (stability <= 0.0) return 0.0
        return (1.0 + FACTOR * elapsedDays / stability).pow(DECAY)
    }

    private fun handleNewCard(current: ReviewSchedule, r: Int, nowMs: Long): ReviewSchedule {
        val initS = initStability(r)
        val initD = initDifficulty(r)
        return when (r) {
            ReviewRating.AGAIN.value -> current.copy(
                stability = initS,
                difficulty = initD,
                elapsedDays = 0,
                scheduledDays = 0,
                reps = current.reps + 1,
                lapses = current.lapses,
                state = CardState.LEARNING,
                lastReviewAt = nowMs,
                dueAt = nowMs + 1L * MS_PER_MINUTE,
            )
            ReviewRating.HARD.value -> current.copy(
                stability = initS,
                difficulty = initD,
                elapsedDays = 0,
                scheduledDays = 0,
                reps = current.reps + 1,
                state = CardState.LEARNING,
                lastReviewAt = nowMs,
                dueAt = nowMs + 5L * MS_PER_MINUTE,
            )
            ReviewRating.GOOD.value -> {
                val days = nextInterval(initS).coerceAtLeast(1)
                current.copy(
                    stability = initS,
                    difficulty = initD,
                    elapsedDays = 0,
                    scheduledDays = days,
                    reps = current.reps + 1,
                    state = CardState.REVIEW,
                    lastReviewAt = nowMs,
                    dueAt = nowMs + days * MS_PER_DAY,
                )
            }
            else -> {
                val days = nextInterval(initS).coerceAtLeast(4)
                current.copy(
                    stability = initS,
                    difficulty = initD,
                    elapsedDays = 0,
                    scheduledDays = days,
                    reps = current.reps + 1,
                    state = CardState.REVIEW,
                    lastReviewAt = nowMs,
                    dueAt = nowMs + days * MS_PER_DAY,
                )
            }
        }
    }

    private fun handleLearningCard(
        current: ReviewSchedule,
        r: Int,
        elapsedDays: Int,
        nowMs: Long,
    ): ReviewSchedule {
        val s = shortTermStability(max(current.stability, 0.1), r)
        val d = nextDifficulty(if (current.difficulty <= 0.0) initDifficulty(r) else current.difficulty, r)
        return when (r) {
            ReviewRating.AGAIN.value -> current.copy(
                stability = s,
                difficulty = d,
                elapsedDays = elapsedDays,
                scheduledDays = 0,
                reps = current.reps + 1,
                state = current.state,
                lastReviewAt = nowMs,
                dueAt = nowMs + 5L * MS_PER_MINUTE,
            )
            ReviewRating.HARD.value -> current.copy(
                stability = s,
                difficulty = d,
                elapsedDays = elapsedDays,
                scheduledDays = 0,
                reps = current.reps + 1,
                state = current.state,
                lastReviewAt = nowMs,
                dueAt = nowMs + 10L * MS_PER_MINUTE,
            )
            else -> {
                val days = nextInterval(s).coerceAtLeast(if (r == ReviewRating.EASY.value) 3 else 1)
                current.copy(
                    stability = s,
                    difficulty = d,
                    elapsedDays = elapsedDays,
                    scheduledDays = days,
                    reps = current.reps + 1,
                    state = CardState.REVIEW,
                    lastReviewAt = nowMs,
                    dueAt = nowMs + days * MS_PER_DAY,
                )
            }
        }
    }

    private fun handleReviewCard(
        current: ReviewSchedule,
        r: Int,
        elapsedDays: Int,
        nowMs: Long,
    ): ReviewSchedule {
        val stableBase = max(current.stability, 0.1)
        val retr = retrievability(elapsedDays, stableBase)
        val newD = nextDifficulty(current.difficulty, r)

        return if (r == ReviewRating.AGAIN.value) {
            val forgetS = nextForgetStability(newD, stableBase, retr)
            current.copy(
                stability = forgetS,
                difficulty = newD,
                elapsedDays = elapsedDays,
                scheduledDays = 0,
                reps = current.reps + 1,
                lapses = current.lapses + 1,
                state = CardState.RELEARNING,
                lastReviewAt = nowMs,
                dueAt = nowMs + 10L * MS_PER_MINUTE,
            )
        } else {
            val recallS = nextRecallStability(newD, stableBase, retr, r)
            val days = nextInterval(recallS).coerceAtLeast(1)
            current.copy(
                stability = recallS,
                difficulty = newD,
                elapsedDays = elapsedDays,
                scheduledDays = days,
                reps = current.reps + 1,
                state = CardState.REVIEW,
                lastReviewAt = nowMs,
                dueAt = nowMs + days * MS_PER_DAY,
            )
        }
    }

    private fun initStability(rating: Int): Double = max(w[rating - 1], 0.1)

    private fun initDifficulty(rating: Int): Double =
        clampDifficulty(w[4] - exp(w[5] * (rating - 1)) + 1.0)

    private fun nextDifficulty(currentD: Double, rating: Int): Double {
        val deltaD = -w[6] * (rating - 3)
        val damped = currentD + deltaD * (10.0 - currentD) / 9.0
        val meanRev = w[7] * initDifficulty(ReviewRating.EASY.value) + (1.0 - w[7]) * damped
        return clampDifficulty(meanRev)
    }

    private fun shortTermStability(s: Double, rating: Int): Double =
        max(s * exp(w[17] * (rating - 3 + w[18])), 0.1)

    private fun nextRecallStability(d: Double, s: Double, r: Double, rating: Int): Double {
        val hardPenalty = if (rating == ReviewRating.HARD.value) w[15] else 1.0
        val easyBonus = if (rating == ReviewRating.EASY.value) w[16] else 1.0
        val growth = 1.0 + exp(w[8]) *
            (11.0 - d) *
            s.pow(-w[9]) *
            (exp((1.0 - r) * w[10]) - 1.0) *
            hardPenalty *
            easyBonus
        return max(s * growth, 0.1)
    }

    private fun nextForgetStability(d: Double, s: Double, r: Double): Double {
        val forget = w[11] *
            d.pow(-w[12]) *
            ((s + 1.0).pow(w[13]) - 1.0) *
            exp((1.0 - r) * w[14])
        return min(max(forget, 0.1), s)
    }

    private fun nextInterval(stability: Double): Int {
        val interval = (stability / FACTOR) * (REQUEST_RETENTION.pow(1.0 / DECAY) - 1.0)
        return interval.roundToInt().coerceIn(1, 36500)
    }

    private fun clampDifficulty(d: Double): Double = d.coerceIn(1.0, 10.0)
}
