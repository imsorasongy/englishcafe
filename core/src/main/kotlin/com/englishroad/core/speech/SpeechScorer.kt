package com.englishroad.core.speech

import kotlin.math.max
import kotlin.math.min

data class SpeechScoreResult(
    val score: Int,
    val passed: Boolean,
    val matchedCandidate: String,
    val missingWords: List<String>,
    val feedbackKo: String
)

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

        return SpeechScoreResult(
            score = clamped,
            passed = passed,
            matchedCandidate = bestCandidate,
            missingWords = bestMissing,
            feedbackKo = feedback
        )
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
