package com.englishroad.core.stats

import com.englishroad.core.content.ContentCatalog
import com.englishroad.core.model.Stage
import com.englishroad.core.srs.ReviewCardState

data class DailyStudyRecord(
    val epochDay: Long,
    val minutesStudied: Int,
    val spokenSentences: Int,
    val aiSessionsCompleted: Int = 0
)

data class DayBarData(
    val epochDay: Long,
    val minutesStudied: Int
)

data class StageProgress(
    val stage: Stage,
    val completedDays: Int,
    val totalDays: Int
) {
    val fraction: Float
        get() = if (totalDays <= 0) 0f else (completedDays.toFloat() / totalDays.toFloat()).coerceIn(0f, 1f)
}

enum class BadgeId(
    val titleKo: String,
    val descriptionKo: String
) {
    FIRST_DAY("첫 커피", "하루 묶음 1편 완료"),
    STREAK_3("작심삼일 돌파", "3일 연속 학습"),
    STREAK_7("일주일의 습관", "7일 연속 학습"),
    STREAK_30("한 달의 단골", "30일 연속 학습"),
    SPOKEN_20("입이 트였어요", "영어로 20문장 말하기"),
    SPOKEN_100("말하기 달인", "영어로 100문장 말하기"),
    SPOKEN_500("수다왕", "영어로 500문장 말하기"),
    EXPRESSIONS_25("표현 수집가", "핵심 표현 25개 익히기"),
    EXPRESSIONS_100("표현 백과", "핵심 표현 100개 익히기"),
    AI_FIRST("에마와 첫 인사", "AI 선생님과 첫 회화 완료"),
    AI_10("에마의 단골", "AI 선생님과 회화 10번"),
    STAGE_1_CLEAR("기초 회화 완주", "1단계 하루 묶음 모두 완료")
}

/** 카페 레벨: 경험치가 쌓이면 손님 → 카페 주인으로 올라감. */
object CafeLevel {
    val titlesKo = listOf("손님", "단골", "견습 바리스타", "바리스타", "헤드 바리스타", "카페 주인")
    /** 각 레벨이 시작되는 경험치 */
    val thresholds = listOf(0, 100, 300, 600, 1000, 1600)

    fun xpOf(completedDays: Int, spoken: Int, aiSessions: Int, learnedExpressions: Int, streak: Int): Int =
        completedDays * 30 + spoken * 2 + aiSessions * 20 + learnedExpressions * 3 + streak * 5

    /** 1부터 6까지 */
    fun levelOf(xp: Int): Int = thresholds.indexOfLast { xp >= it } + 1

    fun titleOf(level: Int): String = titlesKo[(level - 1).coerceIn(0, titlesKo.lastIndex)]

    /** 다음 레벨까지 필요한 경험치(마지막 레벨이면 null) */
    fun nextThreshold(level: Int): Int? = thresholds.getOrNull(level)
}

data class BadgeStatus(
    val id: BadgeId,
    val unlocked: Boolean
)

data class LearningStats(
    val streakDays: Int,
    val totalMinutes: Int,
    val totalSpokenSentences: Int,
    val learnedExpressionCount: Int,
    val correctionCardCount: Int,
    val last14Days: List<DayBarData>,
    val stageProgress: List<StageProgress>,
    val badges: List<BadgeStatus>,
    val totalAiSessions: Int = 0,
    val xp: Int = 0
) {
    val level: Int get() = CafeLevel.levelOf(xp)
    val levelTitleKo: String get() = CafeLevel.titleOf(level)
}

object StatsCalculator {
    fun calculate(
        records: List<DailyStudyRecord>,
        reviewCards: List<ReviewCardState>,
        completedDayIds: Set<String>,
        catalog: ContentCatalog,
        todayEpochDay: Long
    ): LearningStats {
        val byDay = records.associateBy { it.epochDay }
        val activeDays = records.filter { it.minutesStudied > 0 || it.spokenSentences > 0 }
            .map { it.epochDay }
            .toSet()

        val streak = computeStreak(activeDays, todayEpochDay)
        val totalMinutes = records.sumOf { it.minutesStudied }
        val totalSpoken = records.sumOf { it.spokenSentences }
        val totalAiSessions = records.sumOf { it.aiSessionsCompleted }
        val learnedExpressions = reviewCards.count { it.isLearned }
        val correctionCount = reviewCards.count { it.cardType == com.englishroad.core.srs.CardType.CORRECTION }

        val last14 = ((todayEpochDay - 13)..todayEpochDay).map { day ->
            DayBarData(
                epochDay = day,
                minutesStudied = byDay[day]?.minutesStudied ?: 0
            )
        }

        val stageProgress = Stage.entries.map { stage ->
            val days = catalog.daysForStage(stage.level)
            val completed = days.count { it.id in completedDayIds }
            StageProgress(
                stage = stage,
                completedDays = completed,
                totalDays = days.size
            )
        }

        val stage1Days = catalog.daysForStage(1)
        val stage1Complete = stage1Days.isNotEmpty() && stage1Days.all { it.id in completedDayIds }

        val badges = listOf(
            BadgeStatus(BadgeId.FIRST_DAY, completedDayIds.isNotEmpty()),
            BadgeStatus(BadgeId.STREAK_3, streak >= 3),
            BadgeStatus(BadgeId.STREAK_7, streak >= 7),
            BadgeStatus(BadgeId.STREAK_30, streak >= 30),
            BadgeStatus(BadgeId.SPOKEN_20, totalSpoken >= 20),
            BadgeStatus(BadgeId.SPOKEN_100, totalSpoken >= 100),
            BadgeStatus(BadgeId.SPOKEN_500, totalSpoken >= 500),
            BadgeStatus(BadgeId.EXPRESSIONS_25, learnedExpressions >= 25),
            BadgeStatus(BadgeId.EXPRESSIONS_100, learnedExpressions >= 100),
            BadgeStatus(BadgeId.AI_FIRST, totalAiSessions >= 1),
            BadgeStatus(BadgeId.AI_10, totalAiSessions >= 10),
            BadgeStatus(BadgeId.STAGE_1_CLEAR, stage1Complete)
        )

        return LearningStats(
            streakDays = streak,
            totalMinutes = totalMinutes,
            totalSpokenSentences = totalSpoken,
            learnedExpressionCount = learnedExpressions,
            correctionCardCount = correctionCount,
            last14Days = last14,
            stageProgress = stageProgress,
            badges = badges,
            totalAiSessions = totalAiSessions,
            xp = CafeLevel.xpOf(completedDayIds.size, totalSpoken, totalAiSessions, learnedExpressions, streak)
        )
    }

    fun computeStreak(activeDays: Set<Long>, todayEpochDay: Long): Int {
        if (activeDays.isEmpty()) return 0
        var cursor = if (todayEpochDay in activeDays) {
            todayEpochDay
        } else if ((todayEpochDay - 1) in activeDays) {
            todayEpochDay - 1
        } else {
            return 0
        }
        var count = 0
        while (cursor in activeDays) {
            count++
            cursor--
        }
        return count
    }
}
