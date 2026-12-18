package com.englishroad.core

import com.englishroad.core.content.ContentParser
import com.englishroad.core.diagnose.EnDiagnose
import com.englishroad.core.diagnose.EnSlip
import com.englishroad.core.model.WordItem
import com.englishroad.core.speech.SpeechScorer
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EnDiagnoseTest {
    private fun w(e: String, ko: String) = WordItem(id = e, english = e, meaningKo = ko)

    @Test fun relations() {
        assertEquals(EnSlip.CONFUSABLE, EnDiagnose.relation(w("borrow", "빌리다"), w("lend", "빌려주다")))
        assertEquals(EnSlip.FAMILY, EnDiagnose.relation(w("decide", "결정하다"), w("decision", "결정")))
        assertEquals(EnSlip.CONFUSABLE, EnDiagnose.relation(w("quiet", "조용한"), w("quite", "꽤")))
        assertEquals(EnSlip.LOOKALIKE, EnDiagnose.relation(w("overnight", "밤사이"), w("oversight", "간과")))
        assertEquals(EnSlip.SYNONYM, EnDiagnose.why(w("trip", "여행"), w("tour", "관광 여행")).slip)
        assertEquals(EnSlip.UNKNOWN, EnDiagnose.why(w("apple", "사과"), w("river", "강")).slip)
    }

    @Test fun speechSlips() {
        assertEquals(EnSlip.TH, EnDiagnose.speechSlip("think", "sink"))
        assertEquals(EnSlip.RL, EnDiagnose.speechSlip("rice", "lice"))
        assertEquals(EnSlip.END_S, EnDiagnose.speechSlip("books", "book"))
        val r = SpeechScorer.score("I think so", listOf("I sink so"))
        assertTrue(EnSlip.TH.name in r.slips, r.slips.toString())
    }

    /** 실제 단어로 보기를 만들어 착각 보기가 얼마나 들어가는지 보고 몇 개 찍어 봄. */
    @Test fun optionsFromContent() {
        val dir = File("../app/src/main/assets/content")
        val words = (1..5).mapNotNull { n -> File(dir, "words_stage$n.json").takeIf { it.exists() }?.readText() }
            .flatMap { ContentParser.parseWordBundle(it).days.flatMap { d -> d.words } }
        assertTrue(words.size > 1000)
        val rnd = Random(3)
        var diag = 0
        val samples = ArrayList<String>()
        words.forEachIndexed { i, x ->
            val opts = EnDiagnose.options(x, words.shuffled(rnd).take(8), words, rnd)
            assertEquals(4, opts.size)
            assertEquals(4, opts.map { it.english.lowercase() }.distinct().size)
            assertTrue(opts.any { it.id == x.id })
            val tags = opts.filter { it.id != x.id }.map { o -> o.english + (EnDiagnose.relation(x, o)?.let { "[${it.label}]" } ?: "") }
            if (opts.any { it.id != x.id && EnDiagnose.relation(x, it) != null }) diag++
            if (i % 60 == 0) samples += "${x.english} | ${tags.joinToString(" / ")}"
        }
        File("build/en_diagnose_report.txt").apply { parentFile.mkdirs() }.writeText("$diag/${words.size}\n" + samples.joinToString("\n"))
    }
}

class EnWeaknessTest {
    @kotlin.test.Test fun weakSpotsAndPractice() {
        val rows = listOf(
            com.englishroad.core.diagnose.EnAttemptRow(1, "a", "SPEAK", false, "I sink so", "I think so", "TH", "", "review"),
            com.englishroad.core.diagnose.EnAttemptRow(1, "a", "SPEAK", false, "sank you", "thank you", "TH", "", "review"),
            com.englishroad.core.diagnose.EnAttemptRow(1, "a", "SPEAK", false, "sree", "three", "TH,MISSED", "", "review"),
            com.englishroad.core.diagnose.EnAttemptRow(1, "b", "SPEAK", true, "", "the end", "", "", "review"),
        )
        val spots = com.englishroad.core.diagnose.EnWeakness.analyze(rows)
        kotlin.test.assertEquals(com.englishroad.core.diagnose.EnSlip.TH, spots.first().slip)
        kotlin.test.assertEquals(4, spots.first().chances)
        val qs = com.englishroad.core.diagnose.EnWeakness.practice(spots.first(), emptyList(), kotlin.random.Random(1))
        kotlin.test.assertTrue(qs.count { it.kind == com.englishroad.core.diagnose.EnPracticeQ.Kind.LISTEN } == 8)
        qs.filter { it.kind == com.englishroad.core.diagnose.EnPracticeQ.Kind.LISTEN }.forEach { kotlin.test.assertTrue(it.answer in it.options && it.audio == it.answer) }
    }

    @kotlin.test.Test fun fsrsGrows() {
        var c = com.englishroad.core.srs.SrsEngine.createWordCard("w", "lend", "빌려주다", "", 1, 100)
        val first = com.englishroad.core.srs.SrsEngine.review(c, com.englishroad.core.srs.ReviewRating.GOOD, 101)
        val second = com.englishroad.core.srs.SrsEngine.review(first, com.englishroad.core.srs.ReviewRating.GOOD, first.nextReviewEpochDay)
        kotlin.test.assertTrue(second.intervalDays > first.intervalDays, "$first $second")
        val fail = com.englishroad.core.srs.SrsEngine.review(second, com.englishroad.core.srs.ReviewRating.AGAIN, second.nextReviewEpochDay)
        kotlin.test.assertEquals(1, fail.intervalDays); kotlin.test.assertEquals(1, fail.lapses)
    }
}
