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
    /** 틀린 단어 다시 보기 */
    data object GhostReview : ActiveOverlay
    /** 약점 하나 연습(까닭 이름) */
    data class WeakPractice(val slip: String) : ActiveOverlay
    /** 여러 번 틀린 카드를 다른 방법으로 익히기 */
    data object LeechFlow : ActiveOverlay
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
        var cards = db.getAllReviewCards()
        // 같은 AI 교정 문장이 여러 장 쌓였으면 하나만 남김
        val dups = SrsEngine.duplicateCorrectionIds(cards)
        if (dups.isNotEmpty()) { db.deleteReviewCards(dups); cards = db.getAllReviewCards() }
        reviewCards = cards
        completedStepsByDay = db.getAllCompletedSteps()
        dailyStats = db.getAllDailyStats()
    }

    val completedDayIds: Set<String>
        // 복습을 뺀 모든 단계(짧은 읽기 포함)를 마쳐야 그 Day를 끝낸 것으로 침
        get() = completedStepsByDay.filterValues { steps ->
            DayStep.entries.all { it == DayStep.REVIEW || it in steps }
        }.keys

    val activeDayPack: DayPack
        get() {
            val stageDays = catalog.daysForStage(currentStage.level).ifEmpty { catalog.allDays }
            // 마친 Day는 그날 하루 동안은 그대로 두고, 날이 바뀌면 다음 Day로
            val keep = activeDayId?.takeIf { it !in completedDayIds || prefs.dayHoldUntil >= todayEpochDay() }
            return DailyPlanner.selectActiveDay(stageDays, completedDayIds, keep)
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
        prefs.dayHoldUntil = todayEpochDay()
    }

    /** 오늘 Day를 다 마친 뒤, 다음 Day를 바로 시작. */
    val nextDayPack: DayPack?
        get() {
            val stageDays = catalog.daysForStage(currentStage.level).ifEmpty { catalog.allDays }
            val cur = activeDayPack
            return stageDays.dropWhile { it.id != cur.id }.drop(1).firstOrNull { it.id !in completedDayIds }
                ?: stageDays.firstOrNull { it.id !in completedDayIds && it.id != cur.id }
        }

    fun startNextDay() {
        nextDayPack?.let { selectActiveDay(it.id) }
    }

    // ───── 푼 문제·말한 문장 기록(틀린 까닭 찾기) ─────

    /**
     * 말한 문장을 채점하고 기록함. 틀린 까닭이 최근에도 여러 번 있었으면 설명 끝에 그 횟수를 붙여 줌.
     * key: 카드·대사 id, src: 어느 화면인지.
     */
    fun scoreSpeech(key: String, target: String, candidates: List<String>, src: String): com.englishroad.core.speech.SpeechScoreResult {
        val res = com.englishroad.core.speech.SpeechScorer.score(target, candidates)
        val today = todayEpochDay()
        db.addAttempt(System.currentTimeMillis(), today, key, "SPEAK", res.passed, res.matchedCandidate, target,
            res.slips.joinToString(","), "", "", res.score, 0, src)
        attemptsCache = null
        val again = res.slips.mapNotNull { com.englishroad.core.diagnose.EnSlip.of(it) }
            .filter { it != com.englishroad.core.diagnose.EnSlip.CLOSE }
            .mapNotNull { s -> db.slipCount(s.name, today - 13).takeIf { it >= 3 }?.let { "최근 2주 동안 '${s.label}' 실수가 ${it}번 있었어요." } }
            .take(1)
        return if (again.isEmpty()) res else res.copy(tipsKo = res.tipsKo + again)
    }

    /** 단어 빈칸 문제 하나. 틀렸으면 까닭을 돌려줌. */
    fun recordWordPick(right: com.englishroad.core.model.WordItem, chosen: com.englishroad.core.model.WordItem,
                       options: List<com.englishroad.core.model.WordItem>, ms: Long, src: String = "word"): com.englishroad.core.diagnose.EnWhy? {
        val ok = right.id == chosen.id
        val why = if (ok) null else com.englishroad.core.diagnose.EnDiagnose.why(right, chosen)
        val tested = options.filter { it.id != right.id }.mapNotNull { com.englishroad.core.diagnose.EnDiagnose.relation(right, it)?.name }.distinct()
        db.addAttempt(System.currentTimeMillis(), todayEpochDay(), right.id, "WORD", ok, chosen.english, right.english,
            why?.slip?.name.orEmpty(), why?.note.orEmpty(), tested.joinToString(","), 0, ms, src)
        // 틀린 단어는 '다시 보기'에 넣음(다음 날 → 3일 → 일주일, 뜻 보고 고르기로)
        if (!ok && src == "word") db.setGhost(right.id, 0, todayEpochDay() + 1)
        attemptsCache = null
        weakVersion++
        return why
    }

    // ───── 약점 공부 ─────
    /** 약점 관련 화면을 다시 그리게 하는 값 */
    var weakVersion by mutableStateOf(0)
        private set
    private var attemptsCache: Pair<Long, List<com.englishroad.core.diagnose.EnAttemptRow>>? = null

    fun recentAttempts(): List<com.englishroad.core.diagnose.EnAttemptRow> {
        attemptsCache?.takeIf { it.first == todayEpochDay() }?.let { return it.second }
        val rows = db.attemptsSince(todayEpochDay() - 13)
        attemptsCache = todayEpochDay() to rows
        return rows
    }

    fun weakSpots(): List<com.englishroad.core.diagnose.EnWeakSpot> = com.englishroad.core.diagnose.EnWeakness.analyze(recentAttempts())

    /** 최근 사흘 단어 정답률이 80% 아래면 오늘 새 표현을 덜 냄. */
    fun lowAccuracy(): Boolean = (com.englishroad.core.diagnose.EnWeakness.accuracy(recentAttempts(), todayEpochDay()) ?: 1.0) < 0.8

    fun ghostDue(): List<String> = db.ghosts().filter { it.value.second <= todayEpochDay() }.keys.filter { catalog.findWord(it) != null }

    fun ghostResult(key: String, ok: Boolean) {
        val stage = db.ghosts()[key]?.first ?: 0
        val days = listOf(1, 3, 7)
        if (!ok) db.setGhost(key, 0, todayEpochDay() + 1)
        else if (stage + 1 >= days.size) db.deleteGhost(key)
        else db.setGhost(key, stage + 1, todayEpochDay() + days[stage + 1])
        weakVersion++
    }

    private fun leechMap(): Map<String, Long> = prefs.leechHandled.split(';').mapNotNull { e ->
        e.split('=').takeIf { it.size == 2 }?.let { it[0] to (it[1].toLongOrNull() ?: 0L) }
    }.toMap()

    /** 오늘 다시 익힐 카드(여섯 번 넘게 틀린 것, 일주일 안에 한 것은 빼고 하루 세 개). */
    fun leeches(): List<ReviewCardState> {
        val m = leechMap()
        val left = (3 - m.count { it.value == todayEpochDay() }).coerceAtLeast(0)
        return reviewCards.filter { it.lapses >= SrsEngine.LEECH_LAPSES && (m[it.cardId]?.let { d -> todayEpochDay() - d >= 7 } ?: true) }
            .sortedByDescending { it.lapses }.take(left)
    }

    fun leechDone(card: ReviewCardState) {
        val t = todayEpochDay()
        db.upsertReviewCard(card.copy(nextReviewEpochDay = t + 1, intervalDays = 1, lastReviewedEpochDay = t, stability = minOf(maxOf(card.stability, 1.0), 1.0)))
        if (card.lapses >= 10 && card.cardType == com.englishroad.core.srs.CardType.WORD && !isStarred(card.cardId)) toggleStar(card.cardId)
        prefs.leechHandled = (leechMap().filter { t - it.value < 30 } + (card.cardId to t)).entries.joinToString(";") { "${it.key}=${it.value}" }
        reloadFromDb()
        weakVersion++
    }

    fun practiceDone() { prefs.practiceDay = todayEpochDay(); weakVersion++ }
    fun practicedToday(): Boolean = prefs.practiceDay == todayEpochDay()

    // ───── AI 회화와 약점 ─────
    /** 이번 대화에서 다룰 약점(한두 개). */
    fun talkWeaks(): List<com.englishroad.core.diagnose.EnTalkWeak> =
        com.englishroad.core.diagnose.EnTalk.pick(weakSpots(), ghostDue(), { catalog.findWord(it) })

    /** 대화에서 약점을 맞게 씀: 기록하고, 복습 카드는 '알맞음', 다시 보기는 한 단계 넘김. */
    fun creditTalkWeak(w: com.englishroad.core.diagnose.EnTalkWeak, said: String) {
        val t = todayEpochDay()
        val keys = com.englishroad.core.diagnose.EnTalk.creditKeys(w, said) { catalog.findWord(it) }
        val ghosts = db.ghosts()
        keys.ifEmpty { listOf("talk") }.forEach { k ->
            db.addAttempt(System.currentTimeMillis(), t, k, com.englishroad.core.diagnose.TALK_QTYPE, true, said, "", "", "", w.slip.name, 0, 0,
                com.englishroad.core.diagnose.TALK_SRC)
            reviewCards.firstOrNull { it.cardId == k }?.let { submitReviewRating(it, com.englishroad.core.srs.ReviewRating.GOOD) }
            if (k in ghosts) ghostResult(k, true)
        }
        attemptsCache = null
        weakVersion++
    }

    fun openWeak(o: ActiveOverlay) { tts.stop(); speech.stop(); activeOverlay = o }

    /** 대화·읽기 내용 문제 하나. */
    fun recordComprehension(key: String, question: String, chosen: String, right: String, ok: Boolean, src: String) {
        db.addAttempt(System.currentTimeMillis(), todayEpochDay(), key, "COMP", ok, chosen, right, "", question, "", 0, 0, src)
    }

    /** 최근 days일 동안 이 까닭으로 틀린 횟수. */
    fun slipCount(slip: com.englishroad.core.diagnose.EnSlip, days: Int = 14): Int = db.slipCount(slip.name, todayEpochDay() - days + 1)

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
        val wasDone = dayPack.id in completedDayIds
        db.markDayStepCompleted(dayPack.id, step, today)
        // 공부한 Day를 붙잡아 둠(마친 단계가 생겨도 다른 Day로 튀지 않게)
        activeDayId = dayPack.id
        prefs.activeDayId = dayPack.id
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
        if (!wasDone && dayPack.id in completedDayIds) prefs.dayHoldUntil = today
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
        // 발음이 다르게 알아들린 것: 말 실수가 아니라 말하기(소리) 기록으로만, 복습 카드는 안 만듦
        if (correction.sound) {
            db.addAttempt(System.currentTimeMillis(), todayEpochDay(), "talk", "SPEAK", false, correction.originalEn, correction.correctedEn,
                correction.slip.ifBlank { com.englishroad.core.diagnose.EnSlip.CLOSE.name }, correction.explanationKo, "", 0, 0,
                com.englishroad.core.diagnose.TALK_SRC)
            attemptsCache = null
            weakVersion++
            return
        }
        // 말 실수: 까닭과 함께 기록해서 내 약점·약점 연습으로 이어지게
        db.addAttempt(System.currentTimeMillis(), todayEpochDay(), "talk", com.englishroad.core.diagnose.TALK_QTYPE, false, correction.originalEn, correction.correctedEn,
            correction.slip, correction.explanationKo, "", 0, 0, com.englishroad.core.diagnose.TALK_SRC)
        attemptsCache = null
        weakVersion++
        // 이미 같은 문장의 교정 카드가 있으면 새로 만들지 않음
        val key = SrsEngine.normalizeSentence(correction.correctedEn)
        if (key.isBlank() || reviewCards.any { it.cardType == com.englishroad.core.srs.CardType.CORRECTION && SrsEngine.normalizeSentence(it.english) == key }) return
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
