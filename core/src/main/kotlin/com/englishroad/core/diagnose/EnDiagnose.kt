package com.englishroad.core.diagnose

import com.englishroad.core.model.WordItem

/** 틀린 까닭. label: 통계에 쓸 짧은 이름, say: 틀린 직후 보여 줄 말. */
enum class EnSlip(val label: String, val say: String) {
    // 말하기
    END_S("끝의 -s", "끝의 -s 소리를 빠뜨렸어요"),
    END_ED("끝의 -ed", "끝의 -ed(과거) 소리를 빠뜨렸어요"),
    TH("th 소리", "th 소리가 ㅅ·ㄷ처럼 들렸어요"),
    RL("r·l 구별", "r과 l이 바뀌어 들렸어요"),
    VB("v·b 구별", "v가 ㅂ처럼 들렸어요"),
    FP("f·p 구별", "f가 ㅍ처럼 들렸어요"),
    ZJ("z 소리", "z가 ㅈ처럼 들렸어요"),
    MISSED("빠뜨린 낱말", "낱말을 빠뜨렸어요"),
    CLOSE("비슷하게 들린 낱말", "다른 낱말처럼 들렸어요"),
    // 단어 고르기
    CONFUSABLE("자주 헷갈리는 짝", "자주 헷갈리는 짝이에요"),
    FAMILY("품사·형태", "같은 뿌리의 다른 품사(형태)를 골랐어요"),
    LOOKALIKE("철자·소리 비슷한 말", "철자나 소리가 비슷한 다른 말과 헷갈렸어요"),
    SYNONYM("뜻 비슷한 말", "뜻이 비슷한 말이지만 이 문장에는 안 맞아요"),
    // 회화(AI가 고쳐 준 말)
    TENSE("시제", "시제(현재·과거·미래)를 틀렸어요"),
    ARTICLE("관사 a·the", "a·the를 빠뜨리거나 잘못 썼어요"),
    PREP("전치사", "전치사(in·on·at·to 등)를 잘못 썼어요"),
    VERB_FORM("동사 모양", "동사 모양(-s·-ing·to 등)을 틀렸어요"),
    WORD_ORDER("낱말 순서", "낱말 순서가 어색했어요"),
    UNKNOWN("모름", "");

    companion object {
        fun of(name: String): EnSlip? = entries.firstOrNull { it.name == name }
    }
}

/** 오답 하나의 까닭과 설명(예: '빌려주다 lend ↔ 빌리다 borrow'). */
data class EnWhy(val slip: EnSlip, val note: String = "")

object EnDiagnose {
    /** 한국 사람이 자주 헷갈리는 낱말 묶음. */
    private val confusableGroups = listOf(
        "borrow lend", "say tell speak talk", "see look watch", "hear listen", "make do", "bring take",
        "rise raise", "lie lay", "affect effect", "accept except", "lose loose", "quite quiet", "advice advise",
        "then than", "bored boring", "interested interesting", "excited exciting", "tired tiring",
        "surprised surprising", "win beat", "rob steal", "remember remind", "fun funny", "expect wait",
        "hope wish", "job work", "trip travel journey", "customer guest client", "price cost fee",
        "arrive reach", "fit suit match", "teach learn", "alone lonely", "during while", "until by",
        "beside besides", "economic economical", "sensible sensitive", "especially specially",
        "dessert desert", "hard hardly", "late lately", "near nearly", "high tall", "small little",
        "big large", "spend pass", "for since", "ago before", "already yet still", "few little",
        "many much", "other another", "each every", "almost most", "convenient comfortable",
        "check confirm", "worry concern", "agree accept", "wear put", "fix repair", "kind type",
        "cook cooker", "receipt recipe", "possible available", "busy crowded", "mean means",
    )
    private val confusable: Map<String, Set<String>> by lazy {
        val m = HashMap<String, MutableSet<String>>()
        for (g in confusableGroups) {
            val ws = g.split(' ')
            for (a in ws) for (b in ws) if (a != b) m.getOrPut(a) { LinkedHashSet() } += b
        }
        m
    }

    private fun head(e: String) = e.trim().lowercase().substringBefore(' ')

    fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        var prev = IntArray(b.length + 1) { it }
        var cur = IntArray(b.length + 1)
        for (i in 1..a.length) {
            cur[0] = i
            for (j in 1..b.length) cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            val t = prev; prev = cur; cur = t
        }
        return prev[b.length]
    }

    private fun koTokens(ko: String) = ko.split(',', ';', '/', '·', ' ', '(', ')').map { it.trim() }.filter { it.length >= 2 }.toSet()

    /** 두 낱말 사이 착각의 종류. 상관없으면 null. */
    fun relation(right: WordItem, other: WordItem): EnSlip? {
        val a = right.english.trim().lowercase()
        val b = other.english.trim().lowercase()
        if (a == b) return null
        if (confusable[head(a)]?.contains(head(b)) == true) return EnSlip.CONFUSABLE
        val pre = a.commonPrefixWith(b).length
        if (a.length >= 4 && b.length >= 4 && pre >= 4 && pre >= 0.6 * minOf(a.length, b.length) && !a.contains(' ') && !b.contains(' ')) return EnSlip.FAMILY
        if (a.length >= 4 && b.length >= 4 && levenshtein(a, b) <= if (a.length >= 7) 2 else 1) return EnSlip.LOOKALIKE
        return null
    }

    /** 고른 오답이 왜 틀렸는지. 뜻이 겹치면 '뜻 비슷한 말'. */
    fun why(right: WordItem, chosen: WordItem): EnWhy {
        val note = "${chosen.english} = ${chosen.meaningKo}"
        relation(right, chosen)?.let { return EnWhy(it, note) }
        if (koTokens(right.meaningKo).intersect(koTokens(chosen.meaningKo)).isNotEmpty()) return EnWhy(EnSlip.SYNONYM, note)
        return EnWhy(EnSlip.UNKNOWN, note)
    }

    /**
     * 빈칸 문제의 보기: 착각을 알아보는 오답(헷갈리는 짝, 같은 뿌리, 비슷한 철자)을 두 개까지,
     * 나머지는 그날 단어에서 아무렇게나. 뜻이 겹치는 말은 둘 다 맞을 수 있어서 넣지 않음.
     */
    fun options(w: WordItem, dayWords: List<WordItem>, all: List<WordItem>, rnd: kotlin.random.Random = kotlin.random.Random): List<WordItem> {
        val sentence = w.exampleEn.lowercase()
        fun usable(o: WordItem) = o.id != w.id && o.english.lowercase() != w.english.lowercase() &&
            koTokens(o.meaningKo).intersect(koTokens(w.meaningKo)).isEmpty() && !sentence.contains(o.english.lowercase())
        val diag = all.asSequence().filter { usable(it) && relation(w, it) != null }
            .distinctBy { it.english.lowercase() }.toList().shuffled(rnd)
            .sortedBy { if (relation(w, it) == EnSlip.CONFUSABLE) 0 else 1 }.take(2)
        val rest = dayWords.filter { usable(it) && diag.none { d -> d.english.equals(it.english, true) } }.shuffled(rnd)
        val others = (diag + rest + all.filter { usable(it) }.shuffled(rnd).take(10)).distinctBy { it.english.lowercase() }.take(3)
        return (others + w).shuffled(rnd)
    }

    /** 말하기 설명 한 줄의 까닭(SpeechScorer.soundTip과 같은 판단). */
    fun speechSlip(target: String, heard: String): EnSlip {
        val t = target.lowercase()
        val h = heard.lowercase()
        return when {
            h.isBlank() -> EnSlip.MISSED
            t.endsWith("s") && (h == t.dropLast(1) || h == t.dropLast(2)) -> EnSlip.END_S
            t.endsWith("ed") && (h == t.dropLast(2) || h == t.dropLast(1)) -> EnSlip.END_ED
            "th" in t && "th" !in h -> EnSlip.TH
            t.replace('r', 'l') == h.replace('r', 'l') -> EnSlip.RL
            t.replace('v', 'b') == h.replace('v', 'b') -> EnSlip.VB
            t.replace('f', 'p') == h.replace('f', 'p') -> EnSlip.FP
            t.replace('z', 'j') == h.replace('z', 'j') -> EnSlip.ZJ
            else -> EnSlip.CLOSE
        }
    }
}
