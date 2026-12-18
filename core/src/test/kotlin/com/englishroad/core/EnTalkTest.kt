package com.englishroad.core

import com.englishroad.core.ai.AiConversationEngine
import com.englishroad.core.ai.AiRoleplayContext
import com.englishroad.core.diagnose.EnAttemptRow
import com.englishroad.core.diagnose.EnPracticeQ
import com.englishroad.core.diagnose.EnSlip
import com.englishroad.core.diagnose.EnTalk
import com.englishroad.core.diagnose.EnTalkWeak
import com.englishroad.core.diagnose.EnWeakness
import com.englishroad.core.diagnose.TALK_QTYPE
import com.englishroad.core.diagnose.TALK_SRC
import com.englishroad.core.model.Stage
import com.englishroad.core.model.WordItem
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EnTalkTest {
    private val lend = WordItem(id = "w_lend", english = "lend", meaningKo = "빌려주다")
    private fun find(id: String) = if (id == lend.id) lend else null

    @Test fun promptCarriesWeakPoints() {
        val ctx = AiRoleplayContext(Stage.STAGE_1, "카페", "점원", "손님",
            weak = listOf(EnTalkWeak(EnSlip.CONFUSABLE, "lend / borrow", "mixes up lend and borrow", listOf("w_lend"))))
        val p = AiConversationEngine.buildSystemPrompt(ctx)
        assertTrue("W1. lend / borrow" in p, p)
        assertTrue("\"coachKo\"" in p && "\"weakOk\"" in p)
        assertTrue("TENSE" in p && "\"sound\"" in p && "TH" in p)
        val plain = AiConversationEngine.buildSystemPrompt(ctx.copy(weak = emptyList()))
        assertFalse("W1." in plain || "\"coachKo\"" in plain)
        assertTrue("misheard" in plain, "알아듣기 오류를 실수로 보지 않게")
    }

    @Test fun parsesSlipCoachAndWeakOk() {
        val r = AiConversationEngine.parseTurnResponse("""{"coachKo":"lend랑 borrow 자주 헷갈리죠?","replyEn":"Go ahead, try again!","replyKo":"다시 해 봐요",
            "correction":{"originalEn":"I borrowed my umbrella to him","correctedEn":"I lent my umbrella to him","explanationKo":"빌려줄 때는 lend","slip":"confusable","sound":false,"weak":1},
            "hints":[],"usedTargetExpressions":[],"weakOk":["W2"]}""")
        assertEquals("CONFUSABLE", r.correction?.slip)
        assertEquals(1, r.correction?.weak)
        assertTrue(r.coachKo.startsWith("lend랑"))
        assertEquals(listOf(2), r.weakOk)
        val s = AiConversationEngine.parseTurnResponse("""{"coachKo":"x","replyEn":"Nice!","correction":{"originalEn":"I sink so","correctedEn":"I think so","explanationKo":"th는 혀를","slip":"TH","sound":true,"weak":1}}""")
        assertTrue(s.correction!!.sound)
        assertEquals(0, s.correction!!.weak)
        assertEquals("", s.coachKo)
        assertEquals("", AiConversationEngine.parseTurnResponse("""{"replyEn":"a","correction":{"originalEn":"a b","correctedEn":"a c","slip":"WHAT"}}""").correction?.slip)
    }

    @Test fun picksWeakAndPracticesTalk() {
        val rows = listOf(
            EnAttemptRow(1, "w_lend", "WORD", false, "borrow", "lend", "CONFUSABLE", "CONFUSABLE", "word"),
            EnAttemptRow(1, "w_lend", "WORD", false, "borrow", "lend", "CONFUSABLE", "CONFUSABLE", "word"),
            EnAttemptRow(1, "talk", TALK_QTYPE, false, "I go there yesterday.", "I went there yesterday.", "TENSE", "", TALK_SRC),
            EnAttemptRow(2, "talk", TALK_QTYPE, false, "She go to school.", "She goes to school.", "TENSE", "", TALK_SRC),
        )
        val spots = EnWeakness.analyze(rows)
        val weak = EnTalk.pick(spots, emptyList(), ::find)
        assertEquals(setOf("lend / borrow", "시제"), weak.map { it.label }.toSet())
        assertEquals(listOf("w_lend"), EnTalk.creditKeys(weak.first { it.keys.isNotEmpty() }, "I'll lend you my pen", ::find))

        assertEquals(Triple("I _____ there yesterday.", "go", "went"), EnTalk.blank("I go there yesterday.", "I went there yesterday."))
        val qs = EnWeakness.practice(spots.first { it.slip == EnSlip.TENSE }, emptyList(), Random(1))
        assertEquals(4, qs.size)
        assertEquals(EnPracticeQ.Kind.WORD, qs[0].kind)
        assertEquals("went", qs[0].answer)
        assertEquals(EnPracticeQ.Kind.SAY, qs[1].kind)
    }
}
