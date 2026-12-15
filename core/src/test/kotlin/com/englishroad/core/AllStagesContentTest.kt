package com.englishroad.core

import com.englishroad.core.content.ContentCatalog
import com.englishroad.core.content.ContentParser
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 앱에 들어가는 1~5단계 내용 파일을 실제 파서로 모두 읽어 봄 */
class AllStagesContentTest {
    @Test
    fun allStageFilesParseAndHaveThirtyDays() {
        val dir = File("../app/src/main/assets/content")
        val bundles = (1..5).map { n ->
            val f = File(dir, "stage$n.json")
            assertTrue(f.exists(), "stage$n.json 없음")
            ContentParser.parseStageBundle(f.readText())
        }
        bundles.forEachIndexed { i, b ->
            assertEquals(i + 1, b.stage)
            assertEquals(30, b.days.size, "${i + 1}단계 날 수")
            b.days.forEach { d ->
                val n = d.dialogue.lines.size
                d.dialogue.questions.forEach { q ->
                    assertTrue(q.afterLineIndex in -1 until n, "${d.id} 질문 줄 번호")
                    assertTrue(q.correctIndex in q.optionsKo.indices, "${d.id} 정답 번호")
                }
            }
        }
        val catalog = ContentCatalog(bundles)
        assertEquals(150, catalog.allDays.size)
    }
}

class AllWordsContentTest {
    @Test
    fun wordFilesAttachToEveryDay() {
        val dir = File("../app/src/main/assets/content")
        (1..5).forEach { n ->
            val bundle = ContentParser.parseStageBundle(File(dir, "stage$n.json").readText())
            val words = ContentParser.parseWordBundle(File(dir, "words_stage$n.json").readText())
            val withWords = ContentParser.attachWords(bundle, words)
            withWords.days.forEach { d ->
                assertTrue(d.words.size >= 8, "${d.id} 단어 수")
                d.words.forEach { w -> assertTrue(w.exampleEn.contains(w.formInText, ignoreCase = true), "${w.id} 예문") }
            }
        }
    }
}
