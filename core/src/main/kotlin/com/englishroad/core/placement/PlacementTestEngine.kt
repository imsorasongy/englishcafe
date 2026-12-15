package com.englishroad.core.placement

import com.englishroad.core.model.PlacementQuestion
import com.englishroad.core.model.Stage

data class PlacementAnswer(
    val questionId: String,
    val stage: Int,
    val passed: Boolean,
    val score: Int
)

data class StagePlacementSummary(
    val stage: Int,
    val totalQuestions: Int,
    val passedQuestions: Int,
    val passedStage: Boolean
)

data class PlacementResult(
    val recommendedStage: Stage,
    val stageSummaries: List<StagePlacementSummary>,
    val summaryKo: String
)

object PlacementTestEngine {
    fun evaluate(
        questions: List<PlacementQuestion>,
        answers: List<PlacementAnswer>
    ): PlacementResult {
        val answersById = answers.associateBy { it.questionId }
        val stagesPresent = questions.map { it.stage }.distinct().sorted()
        val summaries = mutableListOf<StagePlacementSummary>()

        var recommendedLevel = 1
        var stopped = false

        for (stageLevel in stagesPresent) {
            val stageQuestions = questions.filter { it.stage == stageLevel }
            val passedCount = stageQuestions.count { q -> answersById[q.id]?.passed == true }
            // 단계 통과 기준: 문항의 과반 이상(2문항이면 2문항 모두, 3문항이면 2개 이상)
            val needed = if (stageQuestions.size <= 2) stageQuestions.size else (stageQuestions.size * 2 + 2) / 3
            val stagePassed = stageQuestions.isNotEmpty() && passedCount >= needed

            summaries += StagePlacementSummary(
                stage = stageLevel,
                totalQuestions = stageQuestions.size,
                passedQuestions = passedCount,
                passedStage = stagePassed
            )

            if (!stopped) {
                if (stagePassed) {
                    recommendedLevel = (stageLevel + 1).coerceAtMost(5)
                } else {
                    recommendedLevel = stageLevel
                    stopped = true
                }
            }
        }

        val stage = Stage.fromLevel(recommendedLevel)
        val summaryKo = when (stage) {
            Stage.STAGE_1 -> "기초부터 차근차근 입을 여는 1단계 '생존 회화'가 딱 좋아요."
            Stage.STAGE_2 -> "기본 표현은 알고 있어요! 2단계 '일상 회화'로 이어 가 볼까요?"
            Stage.STAGE_3 -> "일상 대화가 편하시네요! 3단계 '내 이야기 하기'를 추천해요."
            Stage.STAGE_4 -> "잘 들리고 말도 자연스러워요! 4단계 '의견 나누기'에 도전해 보세요."
            Stage.STAGE_5 -> "이미 탄탄한 회화 실력이에요! 5단계 '자연스러운 대화'를 추천해요."
        }

        return PlacementResult(
            recommendedStage = stage,
            stageSummaries = summaries,
            summaryKo = summaryKo
        )
    }
}
