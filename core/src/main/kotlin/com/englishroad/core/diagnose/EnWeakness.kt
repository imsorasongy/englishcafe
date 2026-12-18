package com.englishroad.core.diagnose

import com.englishroad.core.model.WordItem
import kotlin.random.Random

/** 저장된 기록 한 줄(분석에 쓰는 것만). */
data class EnAttemptRow(
    val day: Long, val key: String, val qtype: String, val ok: Boolean,
    val given: String, val answer: String, val slip: String, val tested: String, val src: String,
)

/** 약점 하나: 이 까닭으로 틀린 횟수와, 그 착각이 나올 수 있었던 횟수. */
data class EnWeakSpot(val slip: EnSlip, val errors: Int, val chances: Int, val example: String, val rows: List<EnAttemptRow>) {
    val line: String get() = "최근 ${chances}번 중 ${errors}번"
}

/**
 * 연습 문제 하나.
 * LISTEN: audio를 들려주고 options 중 들린 것 고르기. WORD: prompt(뜻·빈칸 문장)를 보고 고르기. SAY: prompt를 소리 내어 말하기.
 */
data class EnPracticeQ(
    val kind: Kind, val key: String, val prompt: String, val audio: String,
    val options: List<String>, val answer: String, val note: String = "", val promptKo: String = "",
) {
    enum class Kind { LISTEN, WORD, SAY }
}

object EnWeakness {
    private val speechSlips = setOf(EnSlip.END_S, EnSlip.END_ED, EnSlip.TH, EnSlip.RL, EnSlip.VB, EnSlip.FP, EnSlip.ZJ, EnSlip.MISSED, EnSlip.CLOSE)

    /** 두 소리 짝(앞이 겨냥하는 소리). */
    val pairs: Map<EnSlip, List<Pair<String, String>>> = mapOf(
        EnSlip.TH to listOf("think" to "sink", "thank" to "sank", "three" to "tree", "mouth" to "mouse", "thin" to "sin", "thought" to "taught", "they" to "day", "those" to "doze", "bath" to "bass", "worth" to "worse"),
        EnSlip.RL to listOf("right" to "light", "rice" to "lice", "road" to "load", "read" to "lead", "grass" to "glass", "fry" to "fly", "correct" to "collect", "pray" to "play", "wrong" to "long", "crowd" to "cloud"),
        EnSlip.VB to listOf("very" to "berry", "vest" to "best", "van" to "ban", "vote" to "boat", "curve" to "curb", "vet" to "bet", "marvel" to "marble", "vase" to "base"),
        EnSlip.FP to listOf("fan" to "pan", "coffee" to "copy", "fork" to "pork", "fine" to "pine", "fast" to "past", "full" to "pull", "face" to "pace", "fool" to "pool"),
        EnSlip.ZJ to listOf("zest" to "jest", "raise" to "rage", "zoom" to "June", "zip" to "chip", "lazy" to "lady", "prize" to "price"),
        EnSlip.END_S to listOf("cats" to "cat", "books" to "book", "walks" to "walk", "likes" to "like", "weeks" to "week", "friends" to "friend", "needs" to "need", "makes" to "make"),
        EnSlip.END_ED to listOf("walked" to "walk", "played" to "play", "watched" to "watch", "wanted" to "want", "needed" to "need", "cooked" to "cook", "called" to "call", "worked" to "work"),
    )

    /** 이 문장에 그 소리가 들어 있는지(말하기 기회 세기). */
    fun soundIn(slip: EnSlip, text: String): Boolean {
        val t = text.lowercase()
        val words = t.split(Regex("[^a-z']+")).filter { it.isNotBlank() }
        return when (slip) {
            EnSlip.TH -> "th" in t
            EnSlip.RL -> words.any { 'r' in it } && words.any { 'l' in it }
            EnSlip.VB -> 'v' in t
            EnSlip.FP -> 'f' in t || "ph" in t
            EnSlip.ZJ -> 'z' in t
            EnSlip.END_S -> words.any { it.length > 3 && it.endsWith("s") && !it.endsWith("ss") }
            EnSlip.END_ED -> words.any { it.length > 3 && it.endsWith("ed") }
            else -> true
        }
    }

    /** 최근 기록에서 반복해서 틀린 까닭. 말하기는 알아듣기 오차가 있어 세 번부터. */
    fun analyze(rows: List<EnAttemptRow>): List<EnWeakSpot> {
        val bySlip = HashMap<EnSlip, MutableList<EnAttemptRow>>()
        rows.filter { !it.ok }.forEach { r ->
            r.slip.split(',').mapNotNull { EnSlip.of(it.trim()) }.filter { it != EnSlip.UNKNOWN }.forEach { bySlip.getOrPut(it) { ArrayList() } += r }
        }
        return bySlip.mapNotNull { (slip, errs) ->
            val speech = slip in speechSlips
            if (errs.size < (if (speech) 3 else 2)) return@mapNotNull null
            val chances = if (speech) rows.count { it.qtype == "SPEAK" && soundIn(slip, it.answer) }
                else rows.count { (it.qtype == "WORD" || it.qtype == TALK_QTYPE) && (slip.name in it.tested.split(',') || slip.name in it.slip.split(',')) }
            val last = errs.last()
            EnWeakSpot(slip, errs.size, chances.coerceAtLeast(errs.size), if (speech) last.answer else "${last.answer} → ${last.given}", errs)
        }.sortedWith(compareByDescending<EnWeakSpot> { it.errors }.thenByDescending { it.errors.toDouble() / it.chances })
    }


    /** 최근 사흘 단어 문제 정답률. 기록이 적으면 null. */
    fun accuracy(rows: List<EnAttemptRow>, today: Long): Double? {
        val rs = rows.filter { it.day > today - 3 && it.qtype == "WORD" && it.src != "practice" }
        if (rs.size < 15) return null
        return rs.count { it.ok }.toDouble() / rs.size
    }

    /** 뜻을 보고 영어 고르기(다른 모양으로 다시 낼 때). */
    fun meaningQ(w: WordItem, pool: List<WordItem>, all: List<WordItem>, rnd: Random, with: WordItem? = null): EnPracticeQ {
        val base = EnDiagnose.options(w, pool, all, rnd).toMutableList()
        if (with != null && base.none { it.id == with.id } && with.id != w.id) { base.removeAt(base.indexOfLast { it.id != w.id }); base += with }
        val opts = base.map { it.english }.distinct().shuffled(rnd)
        return EnPracticeQ(EnPracticeQ.Kind.WORD, w.id, w.meaningKo, w.english, opts, w.english, "${w.english} = ${w.meaningKo}", w.exampleKo)
    }

    /** 빈칸 문장에 알맞은 말 고르기. */
    fun blankQ(w: WordItem, others: List<WordItem>, rnd: Random): EnPracticeQ? {
        val form = w.formInText.ifBlank { w.english }
        if (w.exampleEn.isBlank() || !w.exampleEn.contains(form, ignoreCase = true)) return null
        val opts = (listOf(w.english) + others.map { it.english }).distinct().take(4).shuffled(rnd)
        return EnPracticeQ(EnPracticeQ.Kind.WORD, w.id, w.exampleEn.replace(form, "_____", ignoreCase = true), w.exampleEn, opts, w.english,
            "${w.english} = ${w.meaningKo}", w.exampleKo)
    }

    /**
     * 약점 하나를 겨냥한 연습.
     * 소리: 두 소리 중 들린 쪽 고르기 8개 + 그 소리 낱말 말하기 3개 + 틀렸던 내 문장 다시 말하기.
     * 빠뜨림·다르게 들림: 틀렸던 문장을 듣고 다시 말하기.
     * 단어 착각: 헷갈린 둘을 번갈아(뜻 보고 고르기, 빈칸 채우기).
     */
    fun practice(spot: EnWeakSpot, all: List<WordItem>, rnd: Random, n: Int = 10): List<EnPracticeQ> {
        val out = ArrayList<EnPracticeQ>()
        val sentences = spot.rows.filter { it.qtype == "SPEAK" }.map { it.answer }.filter { it.isNotBlank() }.distinct().takeLast(4)
        val ps = pairs[spot.slip]
        if (ps != null) {
            ps.shuffled(rnd).take(8).forEach { (a, b) ->
                val play = if (rnd.nextBoolean()) a else b
                out += EnPracticeQ(EnPracticeQ.Kind.LISTEN, "pair:$a", "들린 쪽은?", play, listOf(a, b).shuffled(rnd), play, "$a ↔ $b")
            }
            ps.shuffled(rnd).take(3).forEach { (a, _) -> out += EnPracticeQ(EnPracticeQ.Kind.SAY, "say:$a", a, a, emptyList(), a) }
            sentences.take(2).forEach { out += EnPracticeQ(EnPracticeQ.Kind.SAY, "say", it, it, emptyList(), it, "전에 틀렸던 문장") }
            return out
        }
        if (spot.slip == EnSlip.MISSED || spot.slip == EnSlip.CLOSE) {
            sentences.forEach { out += EnPracticeQ(EnPracticeQ.Kind.SAY, "say", it, it, emptyList(), it, "먼저 듣고 그대로 말해 보세요") }
            return out
        }
        // 회화에서 틀린 내 문장부터
        out += EnTalk.practice(spot.rows, rnd)
        if (spot.slip in EnTalk.grammarSlips) return out
        val byEn = all.groupBy { it.english.lowercase() }
        val byId = all.associateBy { it.id }
        val couples = spot.rows.mapNotNull { r -> byId[r.key]?.let { it to byEn[r.given.lowercase()]?.firstOrNull() } }.distinctBy { it.first.id }
        var round = 0
        while (out.size < n && round < 3 && couples.isNotEmpty()) {
            for ((w, other) in couples) {
                if (out.size >= n) break
                val pool = all.filter { it.stage == w.stage }.shuffled(rnd).take(20)
                val q = if (round % 2 == 0) meaningQ(w, pool, all, rnd, other)
                    else (if (other != null && rnd.nextBoolean()) blankQ(other, listOf(w), rnd) else blankQ(w, listOfNotNull(other), rnd)) ?: meaningQ(w, pool, all, rnd, other)
                out += q
            }
            round++
        }
        return out
    }
}
