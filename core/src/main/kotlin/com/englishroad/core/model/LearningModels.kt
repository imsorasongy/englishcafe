package com.englishroad.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class Stage(
    val level: Int,
    val cefr: String,
    val titleKo: String,
    val shortTitleKo: String,
    val descriptionKo: String
) {
    STAGE_1(1, "A2", "기초 회화", "기초", "나와 일상(일·가족·습관·감정)을 막힘없이 말하기"),
    STAGE_2(2, "B1", "생각 말하기", "생각", "경험·이유·고민을 이어서 설명하기"),
    STAGE_3(3, "B1+", "의견 나누기", "의견", "생활 속 이슈에 찬반과 이유를 말하기"),
    STAGE_4(4, "B2", "시사 토크", "시사", "뉴스·사회·기술·환경 이야기를 가볍게 나누기"),
    STAGE_5(5, "C1", "깊은 토론", "토론", "가치관·국제 이슈를 뉘앙스 살려 토론하기");

    companion object {
        fun fromLevel(level: Int): Stage = entries.firstOrNull { it.level == level } ?: STAGE_1
    }
}

@Serializable
enum class PronunciationCategory(val labelKo: String, val badgeText: String) {
    STRESS("강세", "강세"),
    LINKING("연음", "연음"),
    R_L("r / l 구분", "r·l"),
    F_P("f / p 구분", "f·p"),
    TH("th 발음", "th"),
    VOWEL_LENGTH("장·단모음", "장단모음")
}

@Serializable
data class PronunciationTip(
    val category: PronunciationCategory,
    val focusText: String,
    val tipKo: String
)

@Serializable
data class ExampleSentence(
    val en: String,
    val ko: String
)

@Serializable
data class ExpressionItem(
    val id: String,
    val stage: Int,
    val dayNumber: Int,
    val english: String,
    val meaningKo: String,
    val situationKo: String,
    val examples: List<ExampleSentence>,
    val pronunciationTip: PronunciationTip,
    val isExtra: Boolean = false
)

@Serializable
data class GrammarItem(
    val id: String,
    val stage: Int,
    val dayNumber: Int,
    val titleKo: String,
    val patternEn: String,
    val explanationKo: String,
    val examples: List<ExampleSentence>
)

@Serializable
data class Speaker(
    val id: String,
    val name: String,
    val roleKo: String,
    val isMale: Boolean
)

@Serializable
data class DialogueLine(
    val speakerId: String,
    val en: String,
    val ko: String,
    val expressionIds: List<String> = emptyList()
)

@Serializable
data class ComprehensionQuestion(
    val questionKo: String,
    val optionsKo: List<String>,
    val correctIndex: Int,
    val explanationKo: String,
    /** 이 질문이 대화 몇 번째 줄(0부터)까지 들은 뒤에 나오는지. -1이면 대화 끝. */
    val afterLineIndex: Int = -1
)

@Serializable
data class DialoguePack(
    val id: String,
    val titleKo: String,
    val titleEn: String,
    val situationKo: String,
    val speakers: List<Speaker>,
    val lines: List<DialogueLine>,
    val questions: List<ComprehensionQuestion>,
    val expressionIds: List<String>,
    val grammarIds: List<String>,
    val extraExpressionIds: List<String> = emptyList()
)

@Serializable
data class ReadingSection(
    val id: String,
    val formatKo: String,
    val titleKo: String,
    val titleEn: String,
    val bodyEn: String,
    val bodyKo: String,
    val highlightedExpressionIds: List<String>,
    val questions: List<ComprehensionQuestion>
)

@Serializable
data class AiRoleplaySpec(
    val roleAiKo: String,
    val roleUserKo: String,
    val scenarioKo: String,
    val openingEn: String,
    val openingKo: String,
    val targetExpressionIds: List<String>
)

@Serializable
data class DayPack(
    val id: String,
    val stage: Int,
    val dayNumber: Int,
    val titleKo: String,
    val titleEn: String,
    val iconKey: String,
    val dialogue: DialoguePack,
    val expressions: List<ExpressionItem>,
    val extraExpressions: List<ExpressionItem> = emptyList(),
    val grammarPoints: List<GrammarItem>,
    val reading: ReadingSection,
    val aiRoleplay: AiRoleplaySpec,
    /** 그날 대화·읽기에서 고른 단어(words_stageN.json에서 채움) */
    val words: List<WordItem> = emptyList()
) {
    val allExpressions: List<ExpressionItem>
        get() = expressions + extraExpressions
}

/** 그날 대화·읽기에 나온 단어 하나 */
@Serializable
data class WordItem(
    val id: String,
    val english: String,
    val ipa: String = "",
    val pos: String = "",
    val meaningKo: String,
    val formInText: String = "",
    val exampleEn: String = "",
    val exampleKo: String = "",
    val source: String = "dialogue",
    val collocations: List<String> = emptyList(),
    val tipKo: String = "",
    val stage: Int = 0,
    val dayNumber: Int = 0,
    val dayTitleKo: String = ""
)

@Serializable
data class WordDay(val dayId: String, val words: List<WordItem>)

@Serializable
data class WordBundle(val stage: Int, val days: List<WordDay>)

@Serializable
data class StageContentBundle(
    val stage: Int,
    val days: List<DayPack>
)

@Serializable
enum class PlacementQuestionType {
    LISTENING,
    SPEAKING
}

@Serializable
data class PlacementQuestion(
    val id: String,
    val stage: Int,
    val type: PlacementQuestionType,
    val promptKo: String,
    val audioTextEn: String,
    val optionsKo: List<String> = emptyList(),
    val correctIndex: Int = -1,
    val targetSpeechEn: String = "",
    val translationKo: String = ""
)

@Serializable
data class PlacementTestBundle(
    val questions: List<PlacementQuestion>
)

@Serializable
data class FreeTalkTopic(
    val id: String,
    val titleKo: String,
    val subtitleKo: String,
    val iconKey: String,
    val scenarioKo: String,
    val openingEn: String,
    val openingKo: String
)
