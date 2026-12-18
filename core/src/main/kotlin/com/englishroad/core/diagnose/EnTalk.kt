package com.englishroad.core.diagnose

import com.englishroad.core.model.WordItem
import kotlin.random.Random

/**
 * 회화에서 다룰 약점 하나.
 * label: 짧은 모양(예: lend / borrow), about: 무엇을 헷갈리는지(AI에게 넘길 설명), keys: 맞게 쓰면 복습에 '알맞음'을 줄 단어 id.
 */
data class EnTalkWeak(val slip: EnSlip, val label: String, val about: String, val keys: List<String>)

/** 회화 기록에 붙이는 표시(src)와 종류(qtype). */
const val TALK_SRC = "talk"
const val TALK_QTYPE = "TALK"

object EnTalk {
    /** 말하면서 드러나는 낱말 착각(소리 실수는 알아듣기 오차가 섞여서 회화 질문으로는 다루지 않음). */
    private val wordSlips = setOf(EnSlip.CONFUSABLE, EnSlip.FAMILY, EnSlip.LOOKALIKE, EnSlip.SYNONYM)
    /** 회화에서 고쳐 받은 문법 실수. */
    val grammarSlips = listOf(EnSlip.TENSE, EnSlip.ARTICLE, EnSlip.PREP, EnSlip.VERB_FORM, EnSlip.WORD_ORDER)
    /** AI가 고를 낱말 실수. */
    val talkWordSlips = listOf(EnSlip.CONFUSABLE, EnSlip.FAMILY, EnSlip.SYNONYM)
    /** 발음이 다르게 들린 종류. */
    val soundSlips = listOf(EnSlip.TH, EnSlip.RL, EnSlip.VB, EnSlip.FP, EnSlip.ZJ, EnSlip.END_S, EnSlip.END_ED, EnSlip.CLOSE)

    /**
     * 한 대화에 다룰 약점을 많이 틀린 것부터 max개까지.
     * 낱말 착각(헷갈린 짝)과 회화에서 반복한 문법 실수를 먼저, 모자라면 오늘 다시 볼(틀렸던) 단어로 채움.
     */
    fun pick(spots: List<EnWeakSpot>, ghosts: List<String>, words: (String) -> WordItem?, max: Int = 2): List<EnTalkWeak> {
        val out = ArrayList<EnTalkWeak>()
        for (s in spots) {
            if (out.size >= max) break
            val w = when (s.slip) {
                in wordSlips -> {
                    val r = s.rows.lastOrNull { words(it.key) != null && it.given.isNotBlank() } ?: continue
                    val a = words(r.key)!!
                    EnTalkWeak(s.slip, "${a.english} / ${r.given}", "mixes up \"${a.english}\" (${a.meaningKo}) and \"${r.given}\"", listOf(a.id))
                }
                in grammarSlips -> {
                    val r = s.rows.lastOrNull { it.src == TALK_SRC } ?: continue
                    EnTalkWeak(s.slip, s.slip.label, "${s.slip.name.lowercase().replace('_', ' ')} mistakes (e.g. said \"${r.given}\" instead of \"${r.answer}\")", emptyList())
                }
                else -> null
            } ?: continue
            if (out.none { it.label == w.label }) out += w
        }
        for (id in ghosts) {
            if (out.size >= max) break
            val w = words(id) ?: continue
            if (out.none { id in it.keys }) out += EnTalkWeak(EnSlip.UNKNOWN, w.english, "often gets the word \"${w.english}\" (${w.meaningKo}) wrong", listOf(w.id))
        }
        return out
    }

    /** 맞게 쓴 약점에서 복습에 올릴 단어: 내 말에 든 것, 없으면 첫 단어. */
    fun creditKeys(w: EnTalkWeak, said: String, words: (String) -> WordItem?): List<String> {
        val s = " " + said.lowercase().replace(Regex("[^a-z' ]"), " ") + " "
        val hit = w.keys.filter { k -> words(k)?.english?.lowercase()?.trim()?.let { e -> e.isNotEmpty() && " $e" in s } == true }
        return hit.ifEmpty { w.keys.take(1) }
    }

    /**
     * 회화에서 틀린 내 문장으로 연습: 다른 낱말만 비운 빈칸 고르기, 그리고 고친 문장 소리 내어 말하기.
     * given: 내가 한 말, answer: 고친 말.
     */
    fun practice(rows: List<EnAttemptRow>, rnd: Random, n: Int = 4): List<EnPracticeQ> {
        val out = ArrayList<EnPracticeQ>()
        rows.filter { it.src == TALK_SRC && !it.ok && it.given.isNotBlank() && it.answer.isNotBlank() }
            .distinctBy { it.answer.lowercase() }.takeLast(n).forEach { r ->
                blank(r.given, r.answer)?.let { (prompt, wrong, right) ->
                    val opts = listOf(right, wrong).shuffled(rnd)
                    out += EnPracticeQ(EnPracticeQ.Kind.WORD, "talk", prompt, r.answer, opts, right, "${r.given} → ${r.answer}", "회화에서 틀린 말 · 맞는 쪽은?")
                }
                out += EnPracticeQ(EnPracticeQ.Kind.SAY, "say", r.answer, r.answer, emptyList(), r.answer, "고친 문장을 말해 보세요")
            }
        return out
    }

    /** 두 문장에서 앞뒤 같은 낱말은 남기고 다른 곳만 비움. (빈칸 문장, 틀린 조각, 맞는 조각) */
    fun blank(wrong: String, right: String): Triple<String, String, String>? {
        val a = wrong.trim().split(Regex("\\s+"))
        val b = right.trim().split(Regex("\\s+"))
        fun eq(x: String, y: String) = x.trimEnd('.', ',', '!', '?').equals(y.trimEnd('.', ',', '!', '?'), ignoreCase = true)
        var pre = 0
        while (pre < a.size && pre < b.size && eq(a[pre], b[pre])) pre++
        var suf = 0
        while (suf < a.size - pre && suf < b.size - pre && eq(a[a.size - 1 - suf], b[b.size - 1 - suf])) suf++
        val w = a.subList(pre, a.size - suf).joinToString(" ")
        val r = b.subList(pre, b.size - suf).joinToString(" ")
        if (r.isBlank() || w.equals(r, ignoreCase = true)) return null
        val prompt = (b.take(pre) + "_____" + b.takeLast(suf)).joinToString(" ")
        return Triple(prompt, w.ifBlank { "—" }, r)
    }
}
