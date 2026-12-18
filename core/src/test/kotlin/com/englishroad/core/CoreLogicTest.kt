package com.englishroad.core

import com.englishroad.core.ai.AiChatMessage
import com.englishroad.core.ai.AiConfig
import com.englishroad.core.ai.AiConversationEngine
import com.englishroad.core.ai.AiProvider
import com.englishroad.core.ai.AiRoleplayContext
import com.englishroad.core.content.ContentCatalog
import com.englishroad.core.content.ContentParser
import com.englishroad.core.content.ContentValidator
import com.englishroad.core.model.Stage
import com.englishroad.core.placement.PlacementAnswer
import com.englishroad.core.placement.PlacementTestEngine
import com.englishroad.core.planner.DailyPlanner
import com.englishroad.core.planner.DayStep
import com.englishroad.core.planner.StudyMinutes
import com.englishroad.core.speech.LipSyncEngine
import com.englishroad.core.speech.MouthShape
import com.englishroad.core.speech.SpeechScorer
import com.englishroad.core.srs.CardType
import com.englishroad.core.srs.ReviewRating
import com.englishroad.core.srs.SrsEngine
import com.englishroad.core.stats.BadgeId
import com.englishroad.core.stats.DailyStudyRecord
import com.englishroad.core.stats.StatsCalculator
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CoreLogicTest {

    private fun loadStage1Json(): String {
        val candidates = listOf(
            File("../app/src/main/assets/content/stage1.json"),
            File("app/src/main/assets/content/stage1.json")
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("Could not locate stage1.json from ${File(".").absolutePath}")
        return file.readText(Charsets.UTF_8)
    }

    private fun loadPlacementJson(): String {
        val candidates = listOf(
            File("../app/src/main/assets/content/placement.json"),
            File("app/src/main/assets/content/placement.json")
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("Could not locate placement.json from ${File(".").absolutePath}")
        return file.readText(Charsets.UTF_8)
    }

    @Test
    fun stage1ContentParsesAndValidatesCleanly() {
        val bundle = ContentParser.parseStageBundle(loadStage1Json())
        assertEquals(1, bundle.stage)
        assertEquals(30, bundle.days.size)

        val errors = ContentValidator.validateStageBundle(bundle)
        assertTrue(errors.isEmpty(), "Content validation errors: $errors")

        val catalog = ContentCatalog(listOf(bundle))
        assertEquals(210, catalog.allExpressions.size)
        assertEquals(56, catalog.allGrammar.size)
        assertTrue(catalog.searchExpressions("coffee").isNotEmpty() || catalog.searchExpressions("latte").isNotEmpty() || catalog.searchExpressions("like").isNotEmpty())
        assertTrue(catalog.searchDialogues("카페").isNotEmpty())
        assertTrue(catalog.searchGrammar("How about").isNotEmpty())
    }

    @Test
    fun placementContentCoversAllFiveStages() {
        val bundle = ContentParser.parsePlacementBundle(loadPlacementJson())
        assertEquals(10, bundle.questions.size)
        val stages = bundle.questions.map { it.stage }.toSet()
        assertEquals(setOf(1, 2, 3, 4, 5), stages)
    }

    @Test
    fun srsSchedulesAndPrioritizesCorrectionCards() {
        val today = 20000L
        var exprCard = SrsEngine.createExpressionCard(
            cardId = "s1_d01_e1",
            english = "I'd like ~",
            meaningKo = "~을 주문할게요",
            contextKo = "카페 주문",
            stage = 1,
            todayEpochDay = today
        )
        assertEquals(today + 1, exprCard.nextReviewEpochDay)

        // Review GOOD on day + 1
        exprCard = SrsEngine.review(exprCard, ReviewRating.GOOD, today + 1)
        assertEquals(2, exprCard.repetitions)
        // FSRS: 하루 뒤에 알맞음이면 3~6일 뒤
        assertTrue(exprCard.intervalDays in 3..6, exprCard.toString())
        assertEquals(today + 1 + exprCard.intervalDays, exprCard.nextReviewEpochDay)

        // Review EASY on day + 4
        exprCard = SrsEngine.review(exprCard, ReviewRating.EASY, exprCard.nextReviewEpochDay)
        assertTrue(exprCard.intervalDays > 3)

        // Review AGAIN resets repetitions
        val lapsed = SrsEngine.review(exprCard, ReviewRating.AGAIN, today + 15)
        assertEquals(0, lapsed.repetitions)
        assertEquals(1, lapsed.lapses)
        assertEquals(today + 16, lapsed.nextReviewEpochDay)

        // 배운 표현이 먼저, 교정 카드도 함께 나옴
        val corr = SrsEngine.createCorrectionCard(
            id = "corr_1",
            originalEn = "I want coffee to go",
            correctedEn = "I'd like a coffee to go, please.",
            explanationKo = "주문할 때는 I'd like가 더 자연스러워요.",
            stage = 1,
            todayEpochDay = today
        )
        val due = SrsEngine.dueCards(listOf(lapsed, corr), today + 20)
        assertEquals(CardType.EXPRESSION, due.first().cardType)
        assertEquals(2, due.size)
    }

    @Test
    fun dailyPlannerScalesWithStudyMinutesAndOverdueCount() {
        val bundle = ContentParser.parseStageBundle(loadStage1Json())
        val day1 = bundle.days.first()
        val today = 20100L

        val fewCards = (1..4).map { idx ->
            SrsEngine.createExpressionCard("c$idx", "Hello $idx", "안녕 $idx", "", 1, today - 2)
        }
        val plan15 = DailyPlanner.buildPlan(day1, StudyMinutes.MIN_15, fewCards, today, emptySet())
        val plan60 = DailyPlanner.buildPlan(day1, StudyMinutes.MIN_60, fewCards, today, emptySet())

        assertEquals(4, plan15.aiMaxTurns)
        assertFalse(plan15.includeExtraExpressions)
        assertFalse(plan15.recommendReading)
        assertEquals(10, plan60.aiMaxTurns)
        assertTrue(plan60.includeExtraExpressions)
        assertTrue(plan60.recommendReading)

        // When no review cards are due, REVIEW step is auto-completed and nextStep is DIALOGUE_LISTEN
        val planNoReviews = DailyPlanner.buildPlan(day1, StudyMinutes.MIN_30, emptyList(), today, emptySet())
        assertTrue(DayStep.REVIEW in planNoReviews.completedSteps)
        assertEquals(DayStep.DIALOGUE_LISTEN, planNoReviews.nextStep)

        // When heavily overdue (20 cards), extra expressions are trimmed to protect time budget
        val manyOverdue = (1..20).map { idx ->
            SrsEngine.createExpressionCard("o$idx", "Phrase $idx", "뜻 $idx", "", 1, today - 5)
        }
        val heavyPlan = DailyPlanner.buildPlan(day1, StudyMinutes.MIN_30, manyOverdue, today, emptySet())
        assertFalse(heavyPlan.includeExtraExpressions)
        assertEquals(13, heavyPlan.reviewCards.size)
    }

    @Test
    fun speechScorerHandlesContractionsAndCandidates() {
        val res1 = SpeechScorer.score(
            targetEn = "I'd like an iced americano, please.",
            candidates = listOf("I would like an iced americano please")
        )
        assertTrue(res1.passed, "Expected contraction equivalence to pass, got ${res1.score}")
        assertTrue(res1.score >= 95)

        val res2 = SpeechScorer.score(
            targetEn = "Can't wait to see you!",
            candidates = listOf("something random", "cannot wait to see you")
        )
        assertTrue(res2.passed)
        assertEquals("cannot wait to see you", res2.matchedCandidate)

        val res3 = SpeechScorer.score(
            targetEn = "Excuse me, how do I get to the city library?",
            candidates = listOf("Excuse me")
        )
        assertFalse(res3.passed)
        assertTrue(res3.missingWords.contains("library"))
    }

    @Test
    fun lipSyncGeneratesValidFramesEndingClosed() {
        val frames = LipSyncEngine.buildFrames("Nice to meet you!", speechRate = 1.0f)
        assertTrue(frames.size > 3)
        assertEquals(MouthShape.CLOSED, frames.last().shape)
        assertTrue(frames.all { it.durationMs > 0 })
    }

    @Test
    fun placementTestEngineDeterminesStartingStage() {
        val questions = ContentParser.parsePlacementBundle(loadPlacementJson()).questions

        // All fail -> Stage 1
        val allFail = questions.map { PlacementAnswer(it.id, it.stage, passed = false, score = 20) }
        assertEquals(Stage.STAGE_1, PlacementTestEngine.evaluate(questions, allFail).recommendedStage)

        // Pass stage 1 & 2, fail stage 3 -> Stage 3
        val midAnswers = questions.map { q ->
            PlacementAnswer(q.id, q.stage, passed = q.stage <= 2, score = if (q.stage <= 2) 90 else 40)
        }
        assertEquals(Stage.STAGE_3, PlacementTestEngine.evaluate(questions, midAnswers).recommendedStage)

        // All pass -> Stage 5
        val allPass = questions.map { PlacementAnswer(it.id, it.stage, passed = true, score = 95) }
        assertEquals(Stage.STAGE_5, PlacementTestEngine.evaluate(questions, allPass).recommendedStage)
    }

    @Test
    fun aiConversationBuildsRequestsAndParsesAllProviders() {
        val ctx = AiRoleplayContext(
            stage = Stage.STAGE_1,
            scenarioKo = "카페 주문",
            roleAiKo = "바리스타",
            roleUserKo = "손님",
            userName = "Minji",
            targetExpressions = listOf("I'd like ~", "For here or to go?"),
            currentTurn = 2,
            maxTurns = 6
        )
        val history = listOf(
            AiChatMessage(isUser = false, textEn = "Good morning! What can I get for you?")
        )

        val geminiReq = AiConversationEngine.buildRequest(
            AiConfig(AiProvider.GEMINI, apiKey = "TEST_KEY", model = "gemini-2.5-flash"),
            ctx, history, "I want iced latte"
        )
        assertTrue(geminiReq.url.contains("generateContent"))
        assertTrue(geminiReq.bodyJson.contains("systemInstruction"))

        val claudeReq = AiConversationEngine.buildRequest(
            AiConfig(AiProvider.CLAUDE, apiKey = "TEST_KEY", model = "claude-haiku-5-5"),
            ctx, history, "I want iced latte"
        )
        assertEquals("TEST_KEY", claudeReq.headers["x-api-key"])
        assertTrue(claudeReq.bodyJson.contains("claude-haiku-5-5"))

        val openaiReq = AiConversationEngine.buildRequest(
            AiConfig(AiProvider.OPENAI_COMPAT, apiKey = "TEST_KEY", model = "gpt-4o-mini"),
            ctx, history, "I want iced latte"
        )
        assertEquals("Bearer TEST_KEY", openaiReq.headers["Authorization"])
        assertTrue(openaiReq.bodyJson.contains("messages"))

        // Extract Gemini JSON text & parse turn response
        val fakeGeminiResponse = """
            {
              "candidates": [{
                "content": {
                  "parts": [{
                    "text": "```json\n{\"replyEn\":\"Sure! For here or to go?\",\"replyKo\":\"네! 드시고 가실 건가요, 포장하실 건가요?\",\"correction\":{\"originalEn\":\"I want iced latte\",\"correctedEn\":\"I'd like an iced latte, please.\",\"explanationKo\":\"주문할 때는 I'd like가 더 부드러워요.\"},\"hints\":[\"To go, please.\",\"For here, please.\"],\"usedTargetExpressions\":[]}\n```"
                  }]
                }
              }]
            }
        """.trimIndent()
        val extracted = AiConversationEngine.extractModelText(AiProvider.GEMINI, fakeGeminiResponse)
        val turn = AiConversationEngine.parseTurnResponse(
            modelText = extracted,
            targetExpressions = listOf("I'd like ~"),
            userSpokenText = "I'd like an iced latte"
        )
        assertEquals("Sure! For here or to go?", turn.replyEn)
        assertNotNull(turn.correction)
        assertEquals("I'd like an iced latte, please.", turn.correction?.correctedEn)
        assertEquals(2, turn.hints.size)
        assertTrue(turn.usedTargetExpressions.contains("I'd like ~"))

        // Graceful fallback on plain text
        val fallback = AiConversationEngine.parseTurnResponse("Sounds great! What size?")
        assertEquals("Sounds great! What size?", fallback.replyEn)
        assertNull(fallback.correction)
    }

    @Test
    fun statsCalculatorComputesStreakBarsAndBadges() {
        val bundle = ContentParser.parseStageBundle(loadStage1Json())
        val catalog = ContentCatalog(listOf(bundle))
        val today = 20200L

        val records = listOf(
            DailyStudyRecord(today - 2, minutesStudied = 20, spokenSentences = 10, aiSessionsCompleted = 1),
            DailyStudyRecord(today - 1, minutesStudied = 25, spokenSentences = 8, aiSessionsCompleted = 0),
            DailyStudyRecord(today, minutesStudied = 30, spokenSentences = 5, aiSessionsCompleted = 0)
        )
        val cards = (1..25).map { idx ->
            SrsEngine.createExpressionCard("e$idx", "Expr $idx", "뜻 $idx", "", 1, today - 1)
        }
        val stats = StatsCalculator.calculate(
            records = records,
            reviewCards = cards,
            completedDayIds = setOf("s1_d01"),
            catalog = catalog,
            todayEpochDay = today
        )

        assertEquals(3, stats.streakDays)
        assertEquals(75, stats.totalMinutes)
        assertEquals(23, stats.totalSpokenSentences)
        assertEquals(25, stats.learnedExpressionCount)
        assertEquals(14, stats.last14Days.size)
        assertEquals(30, stats.last14Days.last().minutesStudied)

        val unlocked = stats.badges.filter { it.unlocked }.map { it.id }.toSet()
        assertTrue(BadgeId.FIRST_DAY in unlocked)
        assertTrue(BadgeId.STREAK_3 in unlocked)
        assertTrue(BadgeId.SPOKEN_20 in unlocked)
        assertTrue(BadgeId.EXPRESSIONS_25 in unlocked)
        assertTrue(BadgeId.AI_FIRST in unlocked)
        assertFalse(BadgeId.STAGE_1_CLEAR in unlocked)
    }

    @Test
    fun reviewPutsLearnedFirstCapsAndDedupesCorrections() {
        val today = 30000L
        val words = (1..8).map { SrsEngine.createWordCard("w$it", "word$it", "단어", "", 1, today - 1) }
        val corr = (1..6).map { SrsEngine.createCorrectionCard("c$it", "x", "I'd like a coffee $it.", "", 1, today - 1) }
        val due = SrsEngine.dueCards(words + corr, today, limit = 10)
        assertEquals(10, due.size)
        assertEquals(SrsEngine.MAX_CORRECTIONS_PER_DAY, due.count { it.cardType == CardType.CORRECTION })
        assertEquals(CardType.WORD, due.first().cardType)
        val dupA = SrsEngine.createCorrectionCard("d1", "x", "I'd like a coffee, please.", "", 1, today)
        val dupB = SrsEngine.createCorrectionCard("d2", "y", "i'd like a coffee please", "", 1, today).copy(repetitions = 2)
        assertEquals(listOf("d1"), SrsEngine.duplicateCorrectionIds(listOf(dupA, dupB)))
    }
}
