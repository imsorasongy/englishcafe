package com.englishroad.core.planner

import com.englishroad.core.model.DayPack
import com.englishroad.core.srs.ReviewCardState
import com.englishroad.core.srs.SrsEngine
import kotlinx.serialization.Serializable

@Serializable
enum class StudyMinutes(
    val minutes: Int,
    val labelKo: String,
    val maxReviewCards: Int,
    val aiMaxTurns: Int,
    val includeExtraExpressions: Boolean,
    val recommendReading: Boolean
) {
    MIN_15(15, "15분", maxReviewCards = 5, aiMaxTurns = 4, includeExtraExpressions = false, recommendReading = false),
    MIN_30(30, "30분", maxReviewCards = 10, aiMaxTurns = 6, includeExtraExpressions = true, recommendReading = true),
    MIN_45(45, "45분", maxReviewCards = 15, aiMaxTurns = 8, includeExtraExpressions = true, recommendReading = true),
    MIN_60(60, "1시간", maxReviewCards = 20, aiMaxTurns = 10, includeExtraExpressions = true, recommendReading = true);

    companion object {
        fun fromMinutes(minutes: Int): StudyMinutes =
            entries.minByOrNull { kotlin.math.abs(it.minutes - minutes) } ?: MIN_30
    }
}

@Serializable
enum class DayStep(
    val order: Int,
    val titleKo: String,
    val shortTitleKo: String,
    val isOptional: Boolean = false
) {
    REVIEW(1, "지난 표현 복습", "복습"),
    DIALOGUE_LISTEN(2, "오늘의 대화 듣기", "대화 듣기"),
    EXPRESSIONS_GRAMMAR(3, "표현·문법 배우기", "표현·문법"),
    DIALOGUE_PRACTICE(4, "따라 말하기·역할극", "말하기"),
    AI_ROLEPLAY(5, "AI 선생님 회화", "AI 회화"),
    SHORT_READING(6, "짧은 읽기", "짧은 읽기", isOptional = true)
}

data class DailyPlan(
    val dayPack: DayPack,
    val studyMinutes: StudyMinutes,
    val reviewCards: List<ReviewCardState>,
    val includeExtraExpressions: Boolean,
    val aiMaxTurns: Int,
    val recommendReading: Boolean,
    val overdueReviewCount: Int,
    val completedSteps: Set<DayStep>
) {
    val requiredSteps: List<DayStep>
        get() = buildList {
            if (reviewCards.isNotEmpty()) add(DayStep.REVIEW)
            add(DayStep.DIALOGUE_LISTEN)
            add(DayStep.EXPRESSIONS_GRAMMAR)
            add(DayStep.DIALOGUE_PRACTICE)
            add(DayStep.AI_ROLEPLAY)
        }

    val nextStep: DayStep
        get() = DayStep.entries.firstOrNull { step ->
            if (step == DayStep.REVIEW && reviewCards.isEmpty()) return@firstOrNull false
            step !in completedSteps
        } ?: DayStep.SHORT_READING

    val progressFraction: Float
        get() {
            val total = DayStep.entries.count { it != DayStep.REVIEW || reviewCards.isNotEmpty() }
            if (total == 0) return 1f
            val done = completedSteps.count { it != DayStep.REVIEW || reviewCards.isNotEmpty() }
            return (done.toFloat() / total.toFloat()).coerceIn(0f, 1f)
        }
}

object DailyPlanner {
    fun buildPlan(
        dayPack: DayPack,
        studyMinutes: StudyMinutes,
        allReviewCards: List<ReviewCardState>,
        todayEpochDay: Long,
        completedSteps: Set<DayStep>
    ): DailyPlan {
        val overdue = SrsEngine.countOverdue(allReviewCards, todayEpochDay)
        val reviewLimit = if (overdue >= 15) {
            // 밀린 복습이 많으면 시간 내 소화되도록 복습량을 상한 +3까지만 조금 늘리고 추가 표현을 줄임
            studyMinutes.maxReviewCards + 3
        } else {
            studyMinutes.maxReviewCards
        }
        val due = SrsEngine.dueCards(allReviewCards, todayEpochDay, reviewLimit)
        val includeExtras = studyMinutes.includeExtraExpressions && overdue < 15
        val aiTurns = if (overdue >= 15 && studyMinutes == StudyMinutes.MIN_15) {
            3
        } else {
            studyMinutes.aiMaxTurns
        }

        val effectiveCompleted = if (due.isEmpty()) {
            completedSteps + DayStep.REVIEW
        } else {
            completedSteps
        }

        return DailyPlan(
            dayPack = dayPack,
            studyMinutes = studyMinutes,
            reviewCards = due,
            includeExtraExpressions = includeExtras,
            aiMaxTurns = aiTurns,
            recommendReading = studyMinutes.recommendReading,
            overdueReviewCount = overdue,
            completedSteps = effectiveCompleted
        )
    }

    fun selectActiveDay(
        stageDays: List<DayPack>,
        completedDayIds: Set<String>,
        preferredDayId: String? = null
    ): DayPack? {
        if (stageDays.isEmpty()) return null
        if (preferredDayId != null) {
            stageDays.firstOrNull { it.id == preferredDayId }?.let { return it }
        }
        return stageDays.firstOrNull { it.id !in completedDayIds } ?: stageDays.last()
    }
}
