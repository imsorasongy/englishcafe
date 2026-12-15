package com.englishroad.core.srs

import kotlinx.serialization.Serializable
import kotlin.math.max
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
    val lapses: Int = 0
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

    fun review(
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
