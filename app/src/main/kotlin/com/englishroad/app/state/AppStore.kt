package com.englishroad.app.state

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.englishroad.app.ai.AiHttpClient
import com.englishroad.app.audio.EnglishSpeechRecognizer
import com.englishroad.app.audio.EnglishTtsPlayer
import com.englishroad.app.data.EnglishRoadDb
import com.englishroad.app.data.UserPrefs
import com.englishroad.core.ai.AiChatMessage
import com.englishroad.core.ai.AiConfig
import com.englishroad.core.ai.AiCorrection
import com.englishroad.core.ai.AiRoleplayContext
import com.englishroad.core.content.ContentCatalog
import com.englishroad.core.content.ContentParser
import com.englishroad.core.model.DayPack
import com.englishroad.core.model.ExpressionItem
import com.englishroad.core.model.FreeTalkTopic
import com.englishroad.core.model.PlacementQuestion
import com.englishroad.core.model.Stage
import com.englishroad.core.planner.DailyPlan
import com.englishroad.core.planner.DailyPlanner
import com.englishroad.core.planner.DayStep
import com.englishroad.core.planner.StudyMinutes
import com.englishroad.core.srs.ReviewCardState
import com.englishroad.core.srs.ReviewRating
import com.englishroad.core.srs.SrsEngine
import com.englishroad.core.stats.DailyStudyRecord
import com.englishroad.core.stats.LearningStats
import com.englishroad.core.stats.StatsCalculator
import java.time.LocalDate
import java.util.UUID

enum class BottomTab(val labelKo: String) {
    TODAY("오늘"),
    LIBRARY("라이브러리"),
    AI_CHAT("회화"),
    STATS("통계"),
    SETTINGS("설정")
}

sealed interface ActiveOverlay {
    data object None : ActiveOverlay
    data class ReviewFlow(val dayPack: DayPack) : ActiveOverlay
    data class DialogueListenFlow(val dayPack: DayPack) : ActiveOverlay
    data class ExpressionsGrammarFlow(val dayPack: DayPack) : ActiveOverlay
    data class DialoguePracticeFlow(val dayPack: DayPack) : ActiveOverlay
    data class ShortReadingFlow(val dayPack: DayPack) : ActiveOverlay
    /** 단어장(별표 단어 등)만 모아 복습 */
    data class WordbookReview(val cards: List<com.englishroad.core.srs.ReviewCardState>, val titleKo: String) : ActiveOverlay
    data class AiRoleplayFlow(
        val dayPack: DayPack?,
        val freeTopic: FreeTalkTopic?
    ) : ActiveOverlay
}

class AppStore(context: Context) {
    val db = EnglishRoadDb(context.applicationContext)
    val prefs = UserPrefs(context.applicationContext)
    val tts = EnglishTtsPlayer(context.applicationContext)
    val speech = EnglishSpeechRecognizer(context.applicationContext)
    val aiClient = AiHttpClient()

    val catalog: ContentCatalog
    val placementQuestions: List<PlacementQuestion>

    var onboardingDone by mutableStateOf(prefs.onboardingDone)
        private set
    var currentStage by mutableStateOf(Stage.fromLevel(prefs.currentStage))
        private set
    var studyMinutes by mutableStateOf(prefs.studyMinutes)
        private set
    var userName by mutableStateOf(prefs.userName)
        private set
    var speechRate by mutableStateOf(prefs.speechRate)
        private set
    var aiConfig by mutableStateOf(prefs.getAiConfig())
        private set

    var selectedTab by mutableStateOf(BottomTab.TODAY)
    var activeOverlay by mutableStateOf<ActiveOverlay>(ActiveOverlay.None)

    var reviewCards by mutableStateOf<List<ReviewCardState>>(emptyList())
        private set
    var completedStepsByDay by mutableStateOf<Map<String, Set<DayStep>>>(emptyMap())
        private set
    var dailyStats by mutableStateOf<List<DailyStudyRecord>>(emptyList())
        private set
    var activeDayId by mutableStateOf(prefs.activeDayId)
        private set

    var lastSeenLevel by mutableStateOf(prefs.lastSeenLevel)

    /** 레벨업 창을 닫을 때 */
    fun acknowledgeLevel(level: Int) {
        lastSeenLevel = level
        prefs.lastSeenLevel = level
    }

    /** 단어장 별표 */
    var starredWords by mutableStateOf(prefs.starredWords)
        private set

    fun isStarred(wordId: String) = wordId in starredWords
    fun toggleStar(wordId: String) {
        starredWords = if (wordId in starredWords) starredWords - wordId else starredWords + wordId
        prefs.starredWords = starredWords
    }

    /** 복습 카드에 보여 줄 예문: 답이 보이지 않게 단어 자리를 빈칸으로 */
    fun wordHint(w: com.englishroad.core.model.WordItem): String =
        w.exampleEn.replace(w.formInText.ifBlank { w.english }, "_____", ignoreCase = true)

    /** 단어 하나를 복습 카드로(이미 있으면 그대로) */
    fun enrollWordCard(w: com.englishroad.core.model.WordItem) {
        if (reviewCards.any { it.cardId == w.id }) return
        db.upsertReviewCard(SrsEngine.createWordCard(w.id, w.english, w.meaningKo, wordHint(w), w.stage, todayEpochDay()))
        reloadFromDb()
    }

    /** 단어장 단어만 카드로 모아 복습 시작(아직 카드가 없으면 새로 만듦) */
    fun openWordbookReview(words: List<com.englishroad.core.model.WordItem>, titleKo: String) {
        if (words.isEmpty()) return
        val today = todayEpochDay()
        val byId = reviewCards.associateBy { it.cardId }
        val cards = words.map { w -> byId[w.id] ?: SrsEngine.createWordCard(w.id, w.english, w.meaningKo, wordHint(w), w.stage, today) }
        activeOverlay = ActiveOverlay.WordbookReview(cards, titleKo)
    }

    /** 통계 화면 안에서 배지 모아 보기를 열었는지 */
    var showBadgeCollection by mutableStateOf(false)

    init {
        val stage1Json = context.assets.open("content/stage1.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        val placementJson = context.assets.open("content/placement.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        fun wordsOf(n: Int) = runCatching {
            context.assets.open("content/words_stage$n.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrNull()?.let { raw -> runCatching { ContentParser.parseWordBundle(raw) }.getOrNull() }
        val stage1Bundle = ContentParser.attachWords(ContentParser.parseStageBundle(stage1Json), wordsOf(1))
        val moreBundles = (2..5).mapNotNull { n ->
            runCatching {
                context.assets.open("content/stage$n.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
            }.getOrNull()?.let { ContentParser.attachWords(ContentParser.parseStageBundle(it), wordsOf(n)) }
        }
        catalog = ContentCatalog(listOf(stage1Bundle) + moreBundles)
        placementQuestions = ContentParser.parsePlacementBundle(placementJson).questions

        tts.setSpeechRate(speechRate)
        reloadFromDb()
    }

    fun todayEpochDay(): Long = LocalDate.now().toEpochDay()

    fun reloadFromDb() {
        reviewCards = db.getAllReviewCards()
        completedStepsByDay = db.getAllCompletedSteps()
        dailyStats = db.getAllDailyStats()
    }

    val completedDayIds: Set<String>
        get() = completedStepsByDay.filterValues { steps ->
            DayStep.DIALOGUE_LISTEN in steps &&
                DayStep.EXPRESSIONS_GRAMMAR in steps &&
                DayStep.DIALOGUE_PRACTICE in steps
        }.keys

    val activeDayPack: DayPack
        get() {
            val stageDays = catalog.daysForStage(currentStage.level).ifEmpty { catalog.allDays }
            return DailyPlanner.selectActiveDay(stageDays, completedDayIds, activeDayId)
                ?: catalog.allDays.first()
        }

    val todayPlan: DailyPlan
        get() {
            val day = activeDayPack
            val completed = completedStepsByDay[day.id].orEmpty()
            return DailyPlanner.buildPlan(
                dayPack = day,
                studyMinutes = studyMinutes,
                allReviewCards = reviewCards,
                todayEpochDay = todayEpochDay(),
                completedSteps = completed
            )
        }

    val learningStats: LearningStats
        get() = StatsCalculator.calculate(
            records = dailyStats,
            reviewCards = reviewCards,
            completedDayIds = completedDayIds,
            catalog = catalog,
            todayEpochDay = todayEpochDay()
        )

    fun finishOnboarding(stage: Stage, minutes: StudyMinutes, name: String) {
        currentStage = stage
        studyMinutes = minutes
        userName = name.trim()
        onboardingDone = true
        prefs.currentStage = stage.level
        prefs.studyMinutes = minutes
        prefs.userName = userName
        prefs.onboardingDone = true
    }

    fun restartOnboarding() {
        tts.stop()
        speech.stop()
        activeOverlay = ActiveOverlay.None
        onboardingDone = false
        prefs.onboardingDone = false
    }

    fun updateStage(stage: Stage) {
        currentStage = stage
        prefs.currentStage = stage.level
    }

    fun updateStudyMinutes(minutes: StudyMinutes) {
        studyMinutes = minutes
        prefs.studyMinutes = minutes
    }

    fun updateUserName(name: String) {
        userName = name.trim()
        prefs.userName = userName
    }

    fun updateSpeechRate(rate: Float) {
        speechRate = rate.coerceIn(0.65f, 1.3f)
        prefs.speechRate = speechRate
        tts.setSpeechRate(speechRate)
    }

    fun updateAiConfig(config: AiConfig) {
        aiConfig = config
        prefs.saveAiConfig(config)
    }

    fun selectActiveDay(dayId: String) {
        activeDayId = dayId
        prefs.activeDayId = dayId
    }

    fun recordSpokenSentence(count: Int = 1) {
        db.addStudyActivity(todayEpochDay(), minutesDelta = 0, spokenDelta = count)
        dailyStats = db.getAllDailyStats()
    }

    fun recordStudyMinutes(minutes: Int) {
        if (minutes <= 0) return
        db.addStudyActivity(todayEpochDay(), minutesDelta = minutes)
        dailyStats = db.getAllDailyStats()
    }

    fun recordAiSessionCompleted() {
        db.addStudyActivity(todayEpochDay(), minutesDelta = 5, aiSessionDelta = 1)
        dailyStats = db.getAllDailyStats()
    }

    fun markStepDone(dayPack: DayPack, step: DayStep, minutesSpent: Int) {
        val today = todayEpochDay()
        db.markDayStepCompleted(dayPack.id, step, today)
        if (minutesSpent > 0) {
            db.addStudyActivity(today, minutesDelta = minutesSpent)
        }
        if (step == DayStep.EXPRESSIONS_GRAMMAR) {
            // 오늘 배운 핵심 표현을 SRS 복습 카드에 등록
            val existingIds = reviewCards.map { it.cardId }.toSet()
            val toEnroll = if (todayPlan.includeExtraExpressions) dayPack.allExpressions else dayPack.expressions
            for (expr in toEnroll) {
                if (expr.id !in existingIds) {
                    val card = SrsEngine.createExpressionCard(
                        cardId = expr.id,
                        english = expr.english,
                        meaningKo = expr.meaningKo,
                        contextKo = expr.situationKo,
                        stage = expr.stage,
                        todayEpochDay = today
                    )
                    db.upsertReviewCard(card)
                }
            }
            // 오늘 배운 단어도 복습 카드로
            for (w in dayPack.words) {
                if (w.id !in existingIds) {
                    db.upsertReviewCard(SrsEngine.createWordCard(w.id, w.english, w.meaningKo, wordHint(w), w.stage, today))
                }
            }
        }
        reloadFromDb()
    }

    fun enrollExpressionCard(expr: ExpressionItem) {
        if (reviewCards.any { it.cardId == expr.id }) return
        val card = SrsEngine.createExpressionCard(
            cardId = expr.id,
            english = expr.english,
            meaningKo = expr.meaningKo,
            contextKo = expr.situationKo,
            stage = expr.stage,
            todayEpochDay = todayEpochDay()
        )
        db.upsertReviewCard(card)
        reloadFromDb()
    }

    fun submitReviewRating(card: ReviewCardState, rating: ReviewRating) {
        val updated = SrsEngine.review(card, rating, todayEpochDay())
        db.upsertReviewCard(updated)
        reloadFromDb()
    }

    fun saveAiCorrectionAsReviewCard(correction: AiCorrection) {
        val id = "corr_${UUID.randomUUID().toString().take(8)}"
        val card = SrsEngine.createCorrectionCard(
            id = id,
            originalEn = correction.originalEn,
            correctedEn = correction.correctedEn,
            explanationKo = correction.explanationKo,
            stage = currentStage.level,
            todayEpochDay = todayEpochDay()
        )
        db.upsertReviewCard(card)
        reloadFromDb()
    }

    fun openStep(dayPack: DayPack, step: DayStep) {
        tts.stop()
        speech.stop()
        activeOverlay = when (step) {
            DayStep.REVIEW -> ActiveOverlay.ReviewFlow(dayPack)
            DayStep.DIALOGUE_LISTEN -> ActiveOverlay.DialogueListenFlow(dayPack)
            DayStep.EXPRESSIONS_GRAMMAR -> ActiveOverlay.ExpressionsGrammarFlow(dayPack)
            DayStep.DIALOGUE_PRACTICE -> ActiveOverlay.DialoguePracticeFlow(dayPack)
            DayStep.AI_ROLEPLAY -> ActiveOverlay.AiRoleplayFlow(dayPack = dayPack, freeTopic = null)
            DayStep.SHORT_READING -> ActiveOverlay.ShortReadingFlow(dayPack)
        }
    }

    fun openFreeTalk(topic: FreeTalkTopic) {
        tts.stop()
        speech.stop()
        activeOverlay = ActiveOverlay.AiRoleplayFlow(dayPack = null, freeTopic = topic)
    }

    fun closeOverlay() {
        tts.stop()
        speech.stop()
        activeOverlay = ActiveOverlay.None
    }

    fun buildAiContext(dayPack: DayPack?, freeTopic: FreeTalkTopic?, turn: Int): AiRoleplayContext {
        val maxTurns = todayPlan.aiMaxTurns
        return if (dayPack != null) {
            val targets = dayPack.aiRoleplay.targetExpressionIds.mapNotNull { catalog.findExpression(it)?.english }
            AiRoleplayContext(
                stage = currentStage,
                scenarioKo = dayPack.aiRoleplay.scenarioKo,
                roleAiKo = dayPack.aiRoleplay.roleAiKo,
                roleUserKo = dayPack.aiRoleplay.roleUserKo,
                userName = userName,
                targetExpressions = targets,
                currentTurn = turn,
                maxTurns = maxTurns
            )
        } else {
            val topic = freeTopic ?: ContentCatalog.defaultFreeTalkTopics.first()
            AiRoleplayContext(
                stage = currentStage,
                scenarioKo = topic.scenarioKo,
                roleAiKo = "다정한 영어 회화 선생님 에마(Emma)",
                roleUserKo = "영어로 자유롭게 이야기하는 학습자",
                userName = userName,
                targetExpressions = emptyList(),
                currentTurn = turn,
                maxTurns = maxTurns
            )
        }
    }

    fun resetAllProgress() {
        tts.stop()
        speech.stop()
        db.clearAllProgress()
        prefs.resetLearningPrefs()
        activeDayId = null
        currentStage = Stage.STAGE_1
        reloadFromDb()
    }

    fun shutdown() {
        tts.shutdown()
        speech.stop()
        db.close()
    }
}
