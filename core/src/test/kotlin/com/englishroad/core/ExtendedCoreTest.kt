package com.englishroad.core

import com.englishroad.core.ai.AiConversationEngine
import com.englishroad.core.ai.AiProvider
import com.englishroad.core.srs.ReviewRating
import com.englishroad.core.srs.SrsEngine
import com.englishroad.core.stats.StatsCalculator
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ExtendedCoreTest {

    @Test
    fun srs30DaySimulationGrowsIntervalsSteadily() {
        val startDay = 20000L
        var cards = (1..10).map { i ->
            SrsEngine.createExpressionCard("sim_$i", "Phrase $i", "표현 $i", "", 1, startDay)
        }
        var totalReviews = 0
        for (dayOffset in 1..30) {
            val today = startDay + dayOffset
            val due = SrsEngine.dueCards(cards, today, limit = 10)
            if (due.isNotEmpty()) {
                val updatedMap = due.associate { card ->
                    totalReviews++
                    val rating = if (card.cardId.endsWith("1") && dayOffset == 1) ReviewRating.HARD else ReviewRating.GOOD
                    card.cardId to SrsEngine.review(card, rating, today)
                }
                cards = cards.map { updatedMap[it.cardId] ?: it }
            }
        }
        assertTrue(totalReviews >= 20, "Expected at least 20 reviews over 30 days, got $totalReviews")
        assertTrue(cards.all { it.intervalDays >= 7 }, "Expected all cards to grow intervals >= 7 days")
    }

    @Test
    fun extractModelTextSupportsClaudeAndOpenAiFormats() {
        val claudeRaw = """
            {"content":[{"type":"text","text":"{\"replyEn\":\"Hi!\",\"replyKo\":\"안녕!\",\"correction\":null,\"hints\":[\"Hello!\"],\"usedTargetExpressions\":[]}"}]}
        """.trimIndent()
        val claudeText = AiConversationEngine.extractModelText(AiProvider.CLAUDE, claudeRaw)
        assertEquals("Hi!", AiConversationEngine.parseTurnResponse(claudeText).replyEn)

        val openAiRaw = """
            {"choices":[{"message":{"role":"assistant","content":"{\"replyEn\":\"Sure thing!\",\"replyKo\":\"물론이죠!\",\"correction\":null,\"hints\":[\"Thanks!\"],\"usedTargetExpressions\":[]}"}}]}
        """.trimIndent()
        val openAiText = AiConversationEngine.extractModelText(AiProvider.OPENAI_COMPAT, openAiRaw)
        assertEquals("Sure thing!", AiConversationEngine.parseTurnResponse(openAiText).replyEn)
    }

    @Test
    fun streakCalculationHandlesYesterdayAndBrokenStreaks() {
        val today = 20500L
        assertEquals(0, StatsCalculator.computeStreak(emptySet(), today))
        assertEquals(2, StatsCalculator.computeStreak(setOf(today - 2, today - 1), today))
        assertEquals(0, StatsCalculator.computeStreak(setOf(today - 3, today - 2), today))
        assertEquals(4, StatsCalculator.computeStreak(setOf(today - 3, today - 2, today - 1, today), today))
    }

    @kotlin.test.Test
    fun cafeLevelGoesUpWithXp() {
        val l = com.englishroad.core.stats.CafeLevel
        kotlin.test.assertEquals(1, l.levelOf(0))
        kotlin.test.assertEquals(2, l.levelOf(100))
        kotlin.test.assertEquals(3, l.levelOf(599))
        kotlin.test.assertEquals(6, l.levelOf(99999))
        kotlin.test.assertEquals("카페 주인", l.titleOf(6))
        kotlin.test.assertEquals(null, l.nextThreshold(6))
        kotlin.test.assertEquals(30 + 40 + 20 + 9 + 15, l.xpOf(1, 20, 1, 3, 3))
    }
}

class SpeakExplainTest {
    @kotlin.test.Test
    fun marksMissedAndCloseWords() {
        val r = com.englishroad.core.speech.SpeechScorer.score("I think it's really cold these days.", listOf("I sink it's cold these days"))
        val byWord = r.marks.associate { it.word to it.status }
        kotlin.test.assertEquals(com.englishroad.core.speech.WordStatus.CLOSE, byWord["think"])
        kotlin.test.assertEquals(com.englishroad.core.speech.WordStatus.MISSED, byWord["really"])
        kotlin.test.assertEquals(com.englishroad.core.speech.WordStatus.OK, byWord["days."])
        kotlin.test.assertTrue(r.tipsKo.any { "th" in it })
        kotlin.test.assertTrue(r.tipsKo.any { "really" in it })
    }

    @Test
    fun aiReplyWithExplanationBeforeJsonShowsOnlyReply() {
        val text = """The most plausible candidate is a muffin.

{
  "replyEn": "A muffin, sounds good!",
  "replyKo": "머핀이요!",
  "hints": ["Could I get a muffin?"]
}"""
        val r = AiConversationEngine.parseTurnResponse(text)
        assertEquals("A muffin, sounds good!", r.replyEn)
        assertEquals("머핀이요!", r.replyKo)
        val broken = AiConversationEngine.parseTurnResponse("""thinking... { "replyEn": "Hello there!", "replyKo": """)
        assertEquals("Hello there!", broken.replyEn)
        assertTrue("{" !in AiConversationEngine.parseTurnResponse("note { bad json").replyEn)
    }
    @Test
    fun punctuationOnlyCorrectionIsDropped() {
        val t = """{"replyEn":"Sure!","replyKo":"","correction":{"originalEn":"yes I would like a latte","correctedEn":"Yes, I'd like a latte.","explanationKo":"쉼표"}}"""
        kotlin.test.assertNull(AiConversationEngine.parseTurnResponse(t).correction)
        val real = """{"replyEn":"Sure!","replyKo":"","correction":{"originalEn":"I want latte","correctedEn":"I'd like a latte.","explanationKo":"x"}}"""
        kotlin.test.assertNotNull(AiConversationEngine.parseTurnResponse(real).correction)
    }
}
