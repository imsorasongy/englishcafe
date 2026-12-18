package com.englishroad.core.speech

import kotlin.math.max
import kotlin.math.min

data class SpeechScoreResult(
    val score: Int,
    val passed: Boolean,
    val matchedCandidate: String,
    val missingWords: List<String>,
    val feedbackKo: String,
    /** 목표 문장의 낱말마다 잘 됐는지(화면에 색으로 보여 줌) */
    val marks: List<WordMark> = emptyList(),
    /** 틀린 부분 설명(한국어, 최대 3개) */
    val tipsKo: List<String> = emptyList(),
    /** 틀린 까닭들(EnSlip 이름). 기록과 통계에 씀. */
    val slips: List<String> = emptyList()
)

enum class WordStatus { OK, CLOSE, MISSED }

/** 목표 문장의 낱말 하나: 화면에 쓸 모양, 결과, 비슷하게 들린 말 */
data class WordMark(val word: String, val status: WordStatus, val heardAs: String = "")

object SpeechScorer {
    const val DEFAULT_PASS_THRESHOLD = 75

    private val contractions = mapOf(
        "i'm" to "i am",
        "i'd" to "i would",
        "i'll" to "i will",
        "i've" to "i have",
        "you're" to "you are",
        "you'd" to "you would",
        "you'll" to "you will",
        "you've" to "you have",
        "he's" to "he is",
        "she's" to "she is",
        "it's" to "it is",
        "we're" to "we are",
        "we'd" to "we would",
        "we'll" to "we will",
        "we've" to "we have",
        "they're" to "they are",
        "they'll" to "they will",
        "they've" to "they have",
        "that's" to "that is",
        "there's" to "there is",
        "here's" to "here is",
        "what's" to "what is",
        "where's" to "where is",
        "who's" to "who is",
        "how's" to "how is",
        "let's" to "let us",
        "can't" to "cannot",
        "cannot" to "can not",
        "won't" to "will not",
        "don't" to "do not",
        "doesn't" to "does not",
        "didn't" to "did not",
        "isn't" to "is not",
        "aren't" to "are not",
        "wasn't" to "was not",
        "weren't" to "were not",
        "haven't" to "have not",
        "hasn't" to "has not",
        "couldn't" to "could not",
        "wouldn't" to "would not",
        "shouldn't" to "should not",
        "gonna" to "going to",
        "wanna" to "want to",
        "gotta" to "got to"
    )

    private val numberWords = mapOf(
        "0" to "zero",
        "1" to "one",
        "2" to "two",
        "3" to "three",
        "4" to "four",
        "5" to "five",
        "6" to "six",
        "7" to "seven",
        "8" to "eight",
        "9" to "nine",
        "10" to "ten",
        "11" to "eleven",
        "12" to "twelve",
        "15" to "fifteen",
        "20" to "twenty",
        "30" to "thirty"
    )

    fun normalize(text: String): List<String> {
        val cleaned = text
            .lowercase()
            .replace('’', '\'')
            .replace('‘', '\'')
            .replace('-', ' ')
            .replace(Regex("[^a-z0-9'\\s]"), " ")
            .trim()
        if (cleaned.isBlank()) return emptyList()

        val rawTokens = cleaned.split(Regex("\\s+"))
        val expanded = mutableListOf<String>()
        for (tok in rawTokens) {
            val mapped = contractions[tok] ?: numberWords[tok] ?: tok.replace("'", "")
            val subTokens = mapped.split(" ").filter { it.isNotBlank() }
            for (sub in subTokens) {
                if (sub == "cannot") {
                    expanded += "can"
                    expanded += "not"
                } else {
                    expanded += sub
                }
            }
        }
        return expanded
    }

    fun score(
        targetEn: String,
        candidates: List<String>,
        passThreshold: Int = DEFAULT_PASS_THRESHOLD
    ): SpeechScoreResult {
        val targetTokens = normalize(targetEn)
        val validCandidates = candidates.filter { it.isNotBlank() }
        if (targetTokens.isEmpty() || validCandidates.isEmpty()) {
            return SpeechScoreResult(
                score = 0,
                passed = false,
                matchedCandidate = "",
                missingWords = targetTokens,
                feedbackKo = "목소리가 잘 들리지 않았어요. 조금 더 또박또박 말해 보세요."
            )
        }

        var bestScore = -1
        var bestCandidate = validCandidates.first()
        var bestMissing = targetTokens

        for (candidate in validCandidates) {
            val candTokens = normalize(candidate)
            val (s, missing) = compareTokens(targetTokens, candTokens)
            if (s > bestScore) {
                bestScore = s
                bestCandidate = candidate
                bestMissing = missing
            }
        }

        val clamped = bestScore.coerceIn(0, 100)
        val passed = clamped >= passThreshold
        val feedback = when {
            clamped >= 95 -> "아주 자연스러워요!"
            clamped >= passThreshold -> "잘 말했어요! 다음으로 넘어가 볼까요?"
            bestMissing.isNotEmpty() -> {
                val hint = bestMissing.take(2).joinToString(", ")
                "조금만 더 또렷하게! '$hint' 부분을 살려서 다시 말해 보세요."
            }
            else -> "한 번 더 천천히 따라 말해 보세요."
        }

        val (marks, tips) = explain(targetEn, normalize(bestCandidate))
        return SpeechScoreResult(
            score = clamped,
            passed = passed,
            matchedCandidate = bestCandidate,
            missingWords = bestMissing,
            feedbackKo = feedback,
            marks = marks,
            tipsKo = tips,
            slips = marks.filter { it.status != WordStatus.OK }.map { m ->
                if (m.status == WordStatus.MISSED) com.englishroad.core.diagnose.EnSlip.MISSED.name
                else com.englishroad.core.diagnose.EnDiagnose.speechSlip(clean(m.word), m.heardAs).name
            }.distinct()
        )
    }

    /**
     * 목표 문장과 들린 말을 낱말 순서대로 맞춰 보고(정렬),
     * 낱말마다 OK / 비슷하게 들림 / 빠짐을 매기고 틀린 부분 설명을 만듦.
     */
    fun explain(targetEn: String, spoken: List<String>): Pair<List<WordMark>, List<String>> {
        val surface = targetEn.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        // 화면 낱말 → 비교용 토큰(줄임말은 둘로 펼쳐질 수 있음)
        val owner = mutableListOf<Int>()
        val tokens = mutableListOf<String>()
        surface.forEachIndexed { i, w -> normalize(w).forEach { t -> tokens += t; owner += i } }
        val n = tokens.size
        val m = spoken.size
        // 낱말 단위 편집 거리 정렬
        val dp = Array(n + 1) { DoubleArray(m + 1) }
        for (i in 0..n) dp[i][0] = i.toDouble()
        for (j in 0..m) dp[0][j] = j * 0.6
        for (i in 1..n) for (j in 1..m) {
            val sim = if (tokens[i - 1] == spoken[j - 1]) 1.0 else stringSimilarity(tokens[i - 1], spoken[j - 1])
            val sub = if (sim >= 1.0) 0.0 else if (sim >= 0.5) 1.0 - sim * 0.6 else 1.4
            dp[i][j] = minOf(dp[i - 1][j - 1] + sub, dp[i - 1][j] + 1.0, dp[i][j - 1] + 0.6)
        }
        val tokStatus = Array(n) { WordStatus.MISSED }
        val tokHeard = Array(n) { "" }
        var i = n
        var j = m
        while (i > 0 && j > 0) {
            val sim = if (tokens[i - 1] == spoken[j - 1]) 1.0 else stringSimilarity(tokens[i - 1], spoken[j - 1])
            val sub = if (sim >= 1.0) 0.0 else if (sim >= 0.5) 1.0 - sim * 0.6 else 1.4
            if (dp[i][j] == dp[i - 1][j - 1] + sub && sub < 1.4) {
                if (sim >= 1.0) tokStatus[i - 1] = WordStatus.OK
                else { tokStatus[i - 1] = WordStatus.CLOSE; tokHeard[i - 1] = spoken[j - 1] }
                i--; j--
            } else if (dp[i][j] == dp[i - 1][j] + 1.0) {
                i--
            } else {
                j--
            }
        }
        val marks = surface.mapIndexed { si, w ->
            val idx = owner.indices.filter { owner[it] == si }
            val st = when {
                idx.isEmpty() -> WordStatus.OK
                idx.all { tokStatus[it] == WordStatus.OK } -> WordStatus.OK
                idx.any { tokStatus[it] == WordStatus.MISSED } && idx.none { tokStatus[it] == WordStatus.OK } -> WordStatus.MISSED
                else -> WordStatus.CLOSE
            }
            WordMark(w, st, idx.map { tokHeard[it] }.filter { it.isNotBlank() }.joinToString(" "))
        }
        // 설명 만들기
        val tips = mutableListOf<String>()
        var k = 0
        while (k < marks.size && tips.size < 3) {
            val mk = marks[k]
            if (mk.status == WordStatus.MISSED) {
                var e = k
                while (e + 1 < marks.size && marks[e + 1].status == WordStatus.MISSED) e++
                val phrase = marks.subList(k, e + 1).joinToString(" ") { clean(it.word) }
                tips += "'$phrase' 부분이 안 들렸어요. 빠뜨리지 말고 또렷하게 말해 보세요."
                k = e + 1
                continue
            }
            if (mk.status == WordStatus.CLOSE) {
                val t = clean(mk.word).lowercase()
                tips += "'$t'이(가) '${mk.heardAs}'처럼 들렸어요. " + soundTip(t, mk.heardAs)
            }
            k++
        }
        return marks to tips
    }

    private fun clean(w: String) = w.trim { !it.isLetterOrDigit() && it != '\'' }

    /** 한국 사람이 자주 헷갈리는 소리 짚어 주기 */
    internal fun soundTip(target: String, heard: String): String {
        val t = target.lowercase()
        val h = heard.lowercase()
        return when {
            t.endsWith("s") && (h == t.dropLast(1) || h == t.dropLast(2)) -> "끝의 -s 소리를 살려 주세요."
            t.endsWith("ed") && (h == t.dropLast(2) || h == t.dropLast(1)) -> "끝의 -ed(과거) 소리를 살려 주세요."
            "th" in t && "th" !in h -> "th는 혀끝을 윗니에 살짝 대고 바람을 내보내는 소리예요(ㅅ·ㄷ이 아니에요)."
            t.replace('r', 'l') == h.replace('r', 'l') -> "r과 l을 구분해 주세요. r은 혀가 입천장에 닿지 않게 둥글게, l은 혀끝을 윗잇몸에 붙여요."
            t.replace('v', 'b') == h.replace('v', 'b') -> "v는 윗니를 아랫입술에 대고 떨리게 내요(ㅂ이 아니에요)."
            t.replace('f', 'p') == h.replace('f', 'p') -> "f는 윗니를 아랫입술에 대고 바람을 내보내요(ㅍ이 아니에요)."
            t.replace('z', 'j') == h.replace('z', 'j') -> "z는 ㅈ이 아니라 벌이 윙 하는 떨리는 소리예요."
            else -> "천천히 또박또박 다시 말해 보세요."
        }
    }

    private fun compareTokens(target: List<String>, spoken: List<String>): Pair<Int, List<String>> {
        if (spoken.isEmpty()) return 0 to target

        val spokenPool = spoken.toMutableList()
        var matchedWordScore = 0.0
        val missing = mutableListOf<String>()

        for (tWord in target) {
            val exactIdx = spokenPool.indexOf(tWord)
            if (exactIdx >= 0) {
                matchedWordScore += 1.0
                spokenPool.removeAt(exactIdx)
            } else {
                // 유사 발음 단어 근사 일치 (예: r/l, s 끝음 등)
                var bestIdx = -1
                var bestSim = 0.0
                for ((idx, sWord) in spokenPool.withIndex()) {
                    val sim = stringSimilarity(tWord, sWord)
                    if (sim > bestSim) {
                        bestSim = sim
                        bestIdx = idx
                    }
                }
                if (bestIdx >= 0 && bestSim >= 0.72) {
                    matchedWordScore += bestSim
                    spokenPool.removeAt(bestIdx)
                } else {
                    missing += tWord
                }
            }
        }

        val recall = matchedWordScore / target.size.toDouble()
        val targetJoined = target.joinToString(" ")
        val spokenJoined = spoken.joinToString(" ")
        val charSim = stringSimilarity(targetJoined, spokenJoined)
        val extraPenalty = max(0, spoken.size - target.size - 2) * 0.05

        val combined = ((recall * 0.65 + charSim * 0.35 - extraPenalty) * 100.0).toInt()
        return combined.coerceIn(0, 100) to missing
    }

    internal fun stringSimilarity(a: String, b: String): Double {
        if (a == b) return 1.0
        val maxLen = max(a.length, b.length)
        if (maxLen == 0) return 1.0
        val dist = levenshtein(a, b)
        return (1.0 - dist.toDouble() / maxLen.toDouble()).coerceIn(0.0, 1.0)
    }

    private fun levenshtein(a: String, b: String): Int {
        val prev = IntArray(b.length + 1) { it }
        val curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = min(min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost)
            }
            for (j in prev.indices) prev[j] = curr[j]
        }
        return prev[b.length]
    }
}
