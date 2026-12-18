package com.englishroad.core.srs

import kotlinx.serialization.Serializable
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

@Serializable
enum class ReviewRating(val labelKo: String, val quality: Int) {
    AGAIN("다시", 1),
    HARD("어려움", 3),
    GOOD("알맞음", 4),
    EASY("쉬움", 5)
}

@Serializable
enum class CardType {
    EXPRESSION,
    CORRECTION,
    WORD
}

@Serializable
data class ReviewCardState(
    val cardId: String,
    val cardType: CardType,
    val english: String,
    val meaningKo: String,
    val contextKo: String = "",
    val stage: Int = 1,
    val easeFactor: Double = 2.5,
    val intervalDays: Int = 0,
    val repetitions: Int = 0,
    val nextReviewEpochDay: Long = 0,
    val lastReviewedEpochDay: Long = 0,
    val lapses: Int = 0,
    /** FSRS 기억 안정성(날). 0이면 아직 계산 전(옛 간격으로 옮겨 옴). */
    val stability: Double = 0.0,
    /** FSRS 어려움(1~10). */
    val difficulty: Double = 0.0
) {
    val isLearned: Boolean
        get() = repetitions >= 1
}

object SrsEngine {
    private const val MIN_EASE = 1.3

    /** 단어 카드: 내일 첫 복습 */
    fun createWordCard(cardId: String, english: String, meaningKo: String, contextKo: String, stage: Int, todayEpochDay: Long): ReviewCardState =
        createExpressionCard(cardId, english, meaningKo, contextKo, stage, todayEpochDay).copy(cardType = CardType.WORD)

    fun createExpressionCard(
        cardId: String,
        english: String,
        meaningKo: String,
        contextKo: String,
        stage: Int,
        todayEpochDay: Long
    ): ReviewCardState = ReviewCardState(
        cardId = cardId,
        cardType = CardType.EXPRESSION,
        english = english,
        meaningKo = meaningKo,
        contextKo = contextKo,
        stage = stage,
        easeFactor = 2.5,
        intervalDays = 1,
        repetitions = 1,
        nextReviewEpochDay = todayEpochDay + 1,
        lastReviewedEpochDay = todayEpochDay,
        lapses = 0
    )

    fun createCorrectionCard(
        id: String,
        originalEn: String,
        correctedEn: String,
        explanationKo: String,
        stage: Int,
        todayEpochDay: Long
    ): ReviewCardState = ReviewCardState(
        cardId = id,
        cardType = CardType.CORRECTION,
        english = correctedEn.trim(),
        meaningKo = explanationKo.trim().ifBlank { "AI 교정 표현" },
        contextKo = "내가 말한 표현: $originalEn",
        stage = stage,
        easeFactor = 2.5,
        intervalDays = 0,
        repetitions = 0,
        nextReviewEpochDay = todayEpochDay + 1,
        lastReviewedEpochDay = todayEpochDay,
        lapses = 0
    )

    // ───── FSRS(Anki 23.10부터 쓰는 방식): 기억날 확률이 90%로 떨어지는 날에 다시 봄 ─────
    private val w = doubleArrayOf(
        0.4872, 1.4003, 3.7145, 13.8206, 5.1618, 1.2298, 0.8975, 0.031, 1.6474,
        0.1367, 1.0461, 2.1072, 0.0793, 0.3246, 1.587, 0.2272, 2.8755,
    )
    private const val DECAY = -0.5
    private const val FACTOR = 19.0 / 81.0
    const val MAX_INTERVAL = 365
    /** 이만큼 틀리면 같은 카드를 반복하지 않고 외우는 방법을 바꿈. */
    const val LEECH_LAPSES = 6

    private fun g(r: ReviewRating) = r.ordinal + 1
    private fun initD(r: ReviewRating) = (w[4] - (g(r) - 3) * w[5]).coerceIn(1.0, 10.0)

    /** 안정성·어려움. 옛 카드는 간격과 ease로 옮겨 옴. */
    fun memoryState(card: ReviewCardState): Pair<Double, Double> {
        if (card.stability > 0.0) return card.stability to card.difficulty.coerceIn(1.0, 10.0)
        if (card.repetitions == 0 && card.intervalDays == 0 && card.lapses == 0) return 0.0 to 0.0
        val d = (5.0 + (2.5 - card.easeFactor) * 4.2).coerceIn(1.0, 10.0)
        return max(card.intervalDays, 1).toDouble() to d
    }

    /** 지금 기억날 확률(0~1). */
    fun retrievability(card: ReviewCardState, today: Long): Double {
        val (s, _) = memoryState(card)
        if (s <= 0.0) return 0.0
        val t = (today - card.lastReviewedEpochDay).coerceAtLeast(0).toDouble()
        return (1 + FACTOR * t / s).pow(DECAY)
    }

    fun review(
        card: ReviewCardState,
        rating: ReviewRating,
        todayEpochDay: Long
    ): ReviewCardState {
        val (s0, d0) = memoryState(card)
        val s: Double
        val d: Double
        if (s0 <= 0.0) {
            s = w[g(rating) - 1]; d = initD(rating)
        } else {
            val r = retrievability(card, todayEpochDay)
            d = (w[7] * initD(ReviewRating.EASY) + (1 - w[7]) * (d0 - w[6] * (g(rating) - 3))).coerceIn(1.0, 10.0)
            s = if (rating == ReviewRating.AGAIN) {
                min(s0, w[11] * d0.pow(-w[12]) * ((s0 + 1).pow(w[13]) - 1) * exp(w[14] * (1 - r)))
            } else {
                val hard = if (rating == ReviewRating.HARD) w[15] else 1.0
                val easy = if (rating == ReviewRating.EASY) w[16] else 1.0
                s0 * (exp(w[8]) * (11 - d0) * s0.pow(-w[9]) * (exp(w[10] * (1 - r)) - 1) * hard * easy + 1)
            }
        }
        val full = if (rating == ReviewRating.AGAIN) 1 else min(MAX_INTERVAL, max(1, (s / FACTOR * (0.9.pow(1 / DECAY) - 1)).roundToInt()))
        val ivl = if (s0 <= 0.0) min(full, 2) else full
        return card.copy(
            easeFactor = card.easeFactor,
            intervalDays = ivl,
            repetitions = if (rating == ReviewRating.AGAIN) 0 else card.repetitions + 1,
            nextReviewEpochDay = todayEpochDay + ivl,
            lastReviewedEpochDay = todayEpochDay,
            lapses = card.lapses + if (rating == ReviewRating.AGAIN) 1 else 0,
            stability = max(0.1, s),
            difficulty = d
        )
    }

    /** 옛 SM-2 계산(시험 비교용으로만 남김). */
    fun reviewSm2(
        card: ReviewCardState,
        rating: ReviewRating,
        todayEpochDay: Long
    ): ReviewCardState {
        val q = rating.quality
        val newEase = max(
            MIN_EASE,
            card.easeFactor + (0.1 - (5 - q) * (0.08 + (5 - q) * 0.02))
        )

        if (rating == ReviewRating.AGAIN) {
            return card.copy(
                easeFactor = max(MIN_EASE, card.easeFactor - 0.2),
                intervalDays = 1,
                repetitions = 0,
                nextReviewEpochDay = todayEpochDay + 1,
                lastReviewedEpochDay = todayEpochDay,
                lapses = card.lapses + 1
            )
        }

        val nextRepetitions = card.repetitions + 1
        val baseInterval = when (nextRepetitions) {
            1 -> 1
            2 -> 3
            else -> max(1, (card.intervalDays * newEase).roundToInt())
        }

        val adjustedInterval = when (rating) {
            ReviewRating.HARD -> max(1, (baseInterval * 0.8).roundToInt())
            ReviewRating.GOOD -> baseInterval
            ReviewRating.EASY -> max(baseInterval + 1, (baseInterval * 1.3).roundToInt())
            ReviewRating.AGAIN -> 1
        }

        return card.copy(
            easeFactor = newEase,
            intervalDays = adjustedInterval,
            repetitions = nextRepetitions,
            nextReviewEpochDay = todayEpochDay + adjustedInterval,
            lastReviewedEpochDay = todayEpochDay
        )
    }

    /** AI 교정 카드는 하루 이만큼만 섞음(배운 표현·단어가 먼저) */
    const val MAX_CORRECTIONS_PER_DAY = 3

    /** 교정 문장 비교용: 대소문자·문장부호·공백 무시 */
    fun normalizeSentence(s: String): String =
        s.lowercase().replace(Regex("[^a-z0-9' ]"), " ").replace(Regex("\\s+"), " ").trim()

    /** 같은 교정 문장이 여러 장이면 하나만 남김(복습을 더 많이 한 카드). 지울 카드 id를 돌려줌 */
    fun duplicateCorrectionIds(cards: List<ReviewCardState>): List<String> =
        cards.filter { it.cardType == CardType.CORRECTION }
            .groupBy { normalizeSentence(it.english) }
            .values.flatMap { g -> g.sortedWith(compareByDescending<ReviewCardState> { it.repetitions }.thenByDescending { it.lastReviewedEpochDay }).drop(1) }
            .map { it.cardId }

    fun dueCards(
        cards: List<ReviewCardState>,
        todayEpochDay: Long,
        limit: Int = Int.MAX_VALUE
    ): List<ReviewCardState> {
        val due = cards.filter { it.nextReviewEpochDay <= todayEpochDay }
        // 최근에 배운(마지막으로 본) 표현·단어 먼저 → 어제 배운 것이 앞에
        val learned = due.filter { it.cardType != CardType.CORRECTION }
            .sortedWith(compareByDescending<ReviewCardState> { it.lastReviewedEpochDay }.thenBy { it.nextReviewEpochDay }.thenBy { it.easeFactor })
        val corrections = due.filter { it.cardType == CardType.CORRECTION }
            .sortedWith(compareBy<ReviewCardState> { it.nextReviewEpochDay }.thenBy { it.easeFactor })
            .take(MAX_CORRECTIONS_PER_DAY)
        val nCorr = minOf(corrections.size, limit)
        val picked = learned.take((limit - nCorr).coerceAtLeast(0))
        // 교정 카드는 사이사이 섞음
        val out = picked.toMutableList()
        corrections.take(nCorr).forEachIndexed { i, c -> out.add(minOf(out.size, (i + 1) * 3 + i), c) }
        return out
    }

    fun countOverdue(cards: List<ReviewCardState>, todayEpochDay: Long): Int =
        cards.count { it.nextReviewEpochDay < todayEpochDay }
}
