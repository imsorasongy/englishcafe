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
    STAGE_1(1, "A1", "생존 회화", "생존", "카페·길·식당에서 바로 쓰는 필수 표현"),
    STAGE_2(2, "A2", "일상 회화", "일상", "취미·약속·하루 일과를 자연스럽게 나누기"),
    STAGE_3(3, "B1", "내 이야기 하기", "이야기", "경험·계획·느낌을 문장으로 이어 말하기"),
    STAGE_4(4, "B2", "의견 나누기", "의견", "이유를 들어 내 생각을 설득력 있게 말하기"),
    STAGE_5(5, "C1", "자연스러운 대화", "자연", "뉘앙스와 맥락을 살려 막힘없이 대화하기");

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
    val explanationKo: String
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
    val aiRoleplay: AiRoleplaySpec
) {
    val allExpressions: List<ExpressionItem>
        get() = expressions + extraExpressions
}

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
