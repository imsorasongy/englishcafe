package com.englishroad.core.content

import com.englishroad.core.model.DayPack
import com.englishroad.core.model.ExpressionItem
import com.englishroad.core.model.FreeTalkTopic
import com.englishroad.core.model.GrammarItem
import com.englishroad.core.model.PlacementTestBundle
import com.englishroad.core.model.StageContentBundle
import com.englishroad.core.model.WordBundle
import com.englishroad.core.model.WordItem
import kotlinx.serialization.json.Json

object ContentParser {
    val json: Json = Json {
        ignoreUnknownKeys = true
        prettyPrint = false
    }

    fun parseStageBundle(rawJson: String): StageContentBundle =
        json.decodeFromString(StageContentBundle.serializer(), rawJson)

    fun parseWordBundle(rawJson: String): WordBundle =
        json.decodeFromString(WordBundle.serializer(), rawJson)

    /** 단계 묶음에 단어 목록을 날짜별로 붙임 */
    fun attachWords(bundle: StageContentBundle, words: WordBundle?): StageContentBundle {
        if (words == null) return bundle
        val byDay = words.days.associate { it.dayId to it.words }
        return bundle.copy(days = bundle.days.map { d ->
            val ws = byDay[d.id] ?: return@map d
            d.copy(words = ws.map { it.copy(stage = d.stage, dayNumber = d.dayNumber, dayTitleKo = d.titleKo) })
        })
    }

    fun parsePlacementBundle(rawJson: String): PlacementTestBundle =
        json.decodeFromString(PlacementTestBundle.serializer(), rawJson)
}

object ContentValidator {
    fun validateStageBundle(bundle: StageContentBundle): List<String> {
        val errors = mutableListOf<String>()
        if (bundle.stage !in 1..5) {
            errors += "Invalid stage: ${bundle.stage}"
        }
        val dayNumbers = mutableSetOf<Int>()
        val allIds = mutableSetOf<String>()

        // 앞날 표현을 뒷날 대화에서 다시 쓰는 것(복습)은 허용
        val stageExprIds = bundle.days.flatMap { d -> d.expressions.map { it.id } + d.extraExpressions.map { it.id } }.toSet()
        for (day in bundle.days) {
            if (!dayNumbers.add(day.dayNumber)) {
                errors += "Duplicate dayNumber ${day.dayNumber} in stage ${bundle.stage}"
            }
            if (!allIds.add(day.id)) {
                errors += "Duplicate day id ${day.id}"
            }
            if (day.stage != bundle.stage) {
                errors += "Day ${day.id} stage mismatch: ${day.stage} != ${bundle.stage}"
            }

            val exprIds = day.expressions.map { it.id }.toSet()
            val extraIds = day.extraExpressions.map { it.id }.toSet()
            val allDayExprIds = exprIds + extraIds
            val grammarIds = day.grammarPoints.map { it.id }.toSet()
            val speakerIds = day.dialogue.speakers.map { it.id }.toSet()

            if (day.dialogue.speakers.size < 2) {
                errors += "Day ${day.id} dialogue needs at least 2 speakers"
            }
            if (day.dialogue.lines.size < 4) {
                errors += "Day ${day.id} dialogue has too few lines (${day.dialogue.lines.size})"
            }
            for ((idx, line) in day.dialogue.lines.withIndex()) {
                if (line.speakerId !in speakerIds) {
                    errors += "Day ${day.id} line $idx unknown speaker ${line.speakerId}"
                }
                for (tag in line.expressionIds) {
                    if (tag !in allDayExprIds && tag !in stageExprIds) {
                        errors += "Day ${day.id} line $idx references unknown expression $tag"
                    }
                }
            }
            for (tag in day.dialogue.expressionIds) {
                if (tag !in exprIds) {
                    errors += "Day ${day.id} dialogue.expressionIds contains unknown id $tag"
                }
            }
            for (tag in day.dialogue.extraExpressionIds) {
                if (tag !in extraIds) {
                    errors += "Day ${day.id} dialogue.extraExpressionIds contains unknown id $tag"
                }
            }
            for (gid in day.dialogue.grammarIds) {
                if (gid !in grammarIds) {
                    errors += "Day ${day.id} dialogue.grammarIds contains unknown id $gid"
                }
            }
            if (day.dialogue.questions.isEmpty()) {
                errors += "Day ${day.id} dialogue needs comprehension questions"
            }
            for ((idx, q) in day.dialogue.questions.withIndex()) {
                if (q.correctIndex !in q.optionsKo.indices) {
                    errors += "Day ${day.id} dialogue question $idx has invalid correctIndex ${q.correctIndex}"
                }
            }
            for (expr in day.allExpressions) {
                if (expr.examples.isEmpty()) {
                    errors += "Expression ${expr.id} needs at least one example"
                }
                if (expr.pronunciationTip.tipKo.isBlank()) {
                    errors += "Expression ${expr.id} needs pronunciation tip"
                }
            }
            for (g in day.grammarPoints) {
                if (g.examples.isEmpty()) {
                    errors += "Grammar ${g.id} needs at least one example"
                }
            }
            for (hid in day.reading.highlightedExpressionIds) {
                if (hid !in allDayExprIds) {
                    errors += "Day ${day.id} reading highlights unknown expression $hid"
                }
            }
            for ((idx, q) in day.reading.questions.withIndex()) {
                if (q.correctIndex !in q.optionsKo.indices) {
                    errors += "Day ${day.id} reading question $idx has invalid correctIndex"
                }
            }
            for (tid in day.aiRoleplay.targetExpressionIds) {
                if (tid !in allDayExprIds) {
                    errors += "Day ${day.id} aiRoleplay targets unknown expression $tid"
                }
            }
        }
        return errors
    }
}

class ContentCatalog(
    val bundles: List<StageContentBundle>
) {
    val allDays: List<DayPack> = bundles.flatMap { it.days }.sortedWith(compareBy({ it.stage }, { it.dayNumber }))
    val allExpressions: List<ExpressionItem> = allDays.flatMap { it.allExpressions }
    val allGrammar: List<GrammarItem> = allDays.flatMap { it.grammarPoints }
    val allWords: List<WordItem> = allDays.flatMap { it.words }
    private val wordById = allWords.associateBy { it.id }
    fun findWord(id: String): WordItem? = wordById[id]

    fun searchWords(query: String, stageFilter: Int? = null): List<WordItem> {
        val q = query.trim().lowercase()
        return allWords.filter { w ->
            (stageFilter == null || w.stage == stageFilter) &&
                (q.isEmpty() || w.english.lowercase().contains(q) || w.meaningKo.lowercase().contains(q))
        }
    }

    private val dayById = allDays.associateBy { it.id }
    private val exprById = allExpressions.associateBy { it.id }
    private val grammarById = allGrammar.associateBy { it.id }

    fun daysForStage(stage: Int): List<DayPack> = allDays.filter { it.stage == stage }
    fun findDay(id: String): DayPack? = dayById[id]
    fun findDay(stage: Int, dayNumber: Int): DayPack? = allDays.firstOrNull { it.stage == stage && it.dayNumber == dayNumber }
    fun findExpression(id: String): ExpressionItem? = exprById[id]
    fun findGrammar(id: String): GrammarItem? = grammarById[id]

    fun searchExpressions(query: String, stageFilter: Int? = null): List<ExpressionItem> {
        val q = query.trim().lowercase()
        return allExpressions.filter { item ->
            (stageFilter == null || item.stage == stageFilter) &&
                (q.isEmpty() ||
                    item.english.lowercase().contains(q) ||
                    item.meaningKo.lowercase().contains(q) ||
                    item.situationKo.lowercase().contains(q))
        }
    }

    fun searchDialogues(query: String, stageFilter: Int? = null): List<DayPack> {
        val q = query.trim().lowercase()
        return allDays.filter { day ->
            (stageFilter == null || day.stage == stageFilter) &&
                (q.isEmpty() ||
                    day.titleKo.lowercase().contains(q) ||
                    day.titleEn.lowercase().contains(q) ||
                    day.dialogue.situationKo.lowercase().contains(q))
        }
    }

    fun searchGrammar(query: String, stageFilter: Int? = null): List<GrammarItem> {
        val q = query.trim().lowercase()
        return allGrammar.filter { g ->
            (stageFilter == null || g.stage == stageFilter) &&
                (q.isEmpty() ||
                    g.titleKo.lowercase().contains(q) ||
                    g.patternEn.lowercase().contains(q) ||
                    g.explanationKo.lowercase().contains(q))
        }
    }

    companion object {
        val defaultFreeTalkTopics: List<FreeTalkTopic> = listOf(
            FreeTalkTopic(
                id = "free_daily",
                titleKo = "오늘 하루 이야기",
                subtitleKo = "오늘 있었던 일을 가볍게 나눠요",
                iconKey = "sun",
                scenarioKo = "편한 친구처럼 오늘 하루가 어땠는지 영어로 가볍게 이야기합니다.",
                openingEn = "Hey! How is your day going so far?",
                openingKo = "안녕! 오늘 하루 지금까지 어때?"
            ),
            FreeTalkTopic(
                id = "free_food",
                titleKo = "좋아하는 음식과 카페",
                subtitleKo = "자주 가는 가게와 메뉴 소개하기",
                iconKey = "coffee",
                scenarioKo = "좋아하는 음식, 커피, 최근에 맛있게 먹은 것에 대해 영어로 이야기합니다.",
                openingEn = "I just grabbed a cup of coffee. What kind of food or drinks do you like?",
                openingKo = "방금 커피 한 잔 사 왔어. 어떤 음식이나 음료를 좋아해?"
            ),
            FreeTalkTopic(
                id = "free_travel",
                titleKo = "가고 싶은 여행지",
                subtitleKo = "여행 계획과 기억에 남는 곳",
                iconKey = "map",
                scenarioKo = "가 보고 싶은 도시나 즐거웠던 여행 경험에 대해 영어로 이야기합니다.",
                openingEn = "If you could travel anywhere next month, where would you go?",
                openingKo = "다음 달에 어디든 여행 갈 수 있다면 어디로 가고 싶어?"
            ),
            FreeTalkTopic(
                id = "free_hobby",
                titleKo = "주말과 취미",
                subtitleKo = "쉬는 날 무엇을 하며 보내는지",
                iconKey = "music",
                scenarioKo = "주말에 주로 하는 일과 취미 생활에 대해 영어로 편하게 대화합니다.",
                openingEn = "What do you usually like to do on the weekend?",
                openingKo = "주말에 보통 뭐 하면서 보내는 걸 좋아해?"
            ),
            FreeTalkTopic(
                id = "free_work",
                titleKo = "일과 공부 이야기",
                subtitleKo = "요즘 바쁜 일과 목표 나누기",
                iconKey = "briefcase",
                scenarioKo = "요즘 하는 일이나 공부, 영어 배우는 이유에 대해 영어로 이야기합니다.",
                openingEn = "What has been keeping you busy these days?",
                openingKo = "요즘 뭐 때문에 바쁘게 지내고 있어?"
            )
        )
    }
}
