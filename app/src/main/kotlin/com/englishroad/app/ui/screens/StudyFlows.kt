package com.englishroad.app.ui.screens

import androidx.compose.foundation.relocation.bringIntoViewRequester

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.englishroad.app.audio.SpokenLineRequest
import com.englishroad.app.state.AppStore
import com.englishroad.app.ui.components.FlowTopBar
import com.englishroad.app.ui.components.LanternButton
import com.englishroad.app.ui.components.MicSpeakButton
import com.englishroad.app.ui.components.SpeakerAvatar
import com.englishroad.app.ui.components.SpeakerIconButton
import com.englishroad.app.ui.components.SunsetWaveBackground
import com.englishroad.app.ui.theme.SunsetColors
import com.englishroad.core.model.DayPack
import com.englishroad.core.model.ExpressionItem
import com.englishroad.core.planner.DayStep
import com.englishroad.core.speech.SpeechScoreResult
import com.englishroad.core.speech.SpeechScorer
import com.englishroad.core.srs.CardType
import com.englishroad.core.srs.ReviewRating
import kotlinx.coroutines.launch

/** 새로 나타난 내용이나 결과가 보이게 화면을 내림. key가 바뀌면 다시 내리고, null이면(아직 결과가 없으면) 가만히 둠. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun Modifier.bringOnShow(key: Any? = Unit): Modifier {
    val r = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    LaunchedEffect(key) { if (key != null) { kotlinx.coroutines.delay(100); r.bringIntoView() } }
    return this.bringIntoViewRequester(r)
}

/** key(카드·문제 번호)가 바뀌면 맨 위부터 시작하는 스크롤. */
@Composable
private fun rememberPageScroll(vararg key: Any?): androidx.compose.foundation.ScrollState =
    remember(*key) { androidx.compose.foundation.ScrollState(0) }

/**
 * 1단계: 지난 표현 복습 (간격 반복 · 한국어 보고 영어로 말하기 위주)
 */
@Composable
fun ReviewFlowScreen(
    store: AppStore,
    dayPack: DayPack?,
    onRequestMicPermission: ((Boolean) -> Unit) -> Unit,
    cards: List<com.englishroad.core.srs.ReviewCardState>? = null,
    titleKo: String = "지난 표현 복습"
) {
    val dueCards = remember { cards ?: store.todayPlan.reviewCards }
    var cardIndex by remember { mutableIntStateOf(0) }
    var revealed by remember(cardIndex) { mutableStateOf(false) }
    var scoreResult by remember(cardIndex) { mutableStateOf<SpeechScoreResult?>(null) }

    val isListening by store.speech.isListening.collectAsState()
    val speechError by store.speech.errorKo.collectAsState()

    DisposableEffect(Unit) {
        onDispose {
            store.tts.stop()
            store.speech.stop()
        }
    }

    SunsetWaveBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            FlowTopBar(
                title = titleKo,
                subtitle = if (dueCards.isEmpty()) "오늘 복습할 카드가 없어요" else "${cardIndex + 1} / ${dueCards.size}",
                onBack = { store.closeOverlay() }
            )

            if (dueCards.isEmpty() || cardIndex >= dueCards.size) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (dueCards.isEmpty()) "오늘 복습할 표현이 아직 없어요!" else "오늘의 복습을 마쳤어요!",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = SunsetColors.LanternOrange,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (dueCards.isEmpty())
                            "오늘의 대화와 표현을 익히면 내일부터 자동으로 간격 반복 복습에 들어와요."
                        else
                            "잊을 만할 때 다시 꺼내 드리니 부담 없이 다음 단계로 가 볼까요?",
                        fontSize = 14.sp,
                        color = SunsetColors.TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    // 복습 끝에 이어서: 틀린 단어 다시 보기, 약점 연습, 외우는 방법 바꾸기(있을 때만)
                    if (dayPack != null) {
                        Spacer(Modifier.height(20.dp))
                        WeakTodayRows(store) { store.markStepDone(dayPack, DayStep.REVIEW, minutesSpent = if (dueCards.isEmpty()) 0 else 3) }
                    }
                    Spacer(Modifier.height(24.dp))
                    LanternButton(
                        text = if (dayPack != null) "오늘의 대화 듣기로 넘어가기" else "단어장으로 돌아가기",
                        onClick = {
                            if (dayPack == null) {
                                store.closeOverlay()
                            } else {
                                store.markStepDone(dayPack, DayStep.REVIEW, minutesSpent = if (dueCards.isEmpty()) 0 else 3)
                                store.openStep(dayPack, DayStep.DIALOGUE_LISTEN)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else {
                val card = dueCards[cardIndex]
                Column(modifier = Modifier.fillMaxSize().padding(20.dp)) {
                    // 카드만 스크롤되고, 정답·평가 버튼은 늘 화면 아래에 보임
                    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberPageScroll(cardIndex))) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = SunsetColors.CardBg,
                        border = BorderStroke(1.dp, SunsetColors.CardBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (card.cardType == CardType.CORRECTION)
                                            SunsetColors.LanternPink.copy(alpha = 0.22f)
                                        else SunsetColors.LanternOrange.copy(alpha = 0.18f)
                                    )
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = when (card.cardType) { CardType.CORRECTION -> "AI 교정 문장"; CardType.WORD -> "단어"; else -> "핵심 표현" },
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (card.cardType == CardType.CORRECTION) SunsetColors.LanternPink else SunsetColors.LanternOrange
                                )
                            }
                            if (card.cardType == CardType.WORD) {
                                // 복습 중에도 단어장에 바로 넣기
                                val on = store.isStarred(card.cardId)
                                Text(
                                    text = if (on) "★ 단어장에 있음" else "☆ 단어장에 넣기",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFD9A100),
                                    modifier = Modifier
                                        .padding(top = 8.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { store.toggleStar(card.cardId) }
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Spacer(Modifier.height(16.dp))
                            Text(
                                text = "한국어를 보고 영어로 말해 보세요",
                                fontSize = 12.sp,
                                color = SunsetColors.TextMuted
                            )
                            Spacer(Modifier.height(8.dp))
                            if (card.cardType == CardType.WORD && com.englishroad.app.ui.components.WordPic(card.cardId, 132.dp)) Spacer(Modifier.height(8.dp))
                            Text(
                                text = card.meaningKo,
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Bold,
                                color = SunsetColors.TextPrimary,
                                textAlign = TextAlign.Center
                            )
                            if (card.contextKo.isNotBlank()) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = card.contextKo,
                                    fontSize = 13.sp,
                                    color = SunsetColors.TextSecondary,
                                    textAlign = TextAlign.Center
                                )
                            }

                            Spacer(Modifier.height(18.dp))
                            MicSpeakButton(
                                isListening = isListening,
                                labelKo = "영어로 말해서 확인하기",
                                onClick = {
                                    if (isListening) {
                                        store.speech.finish()
                                    } else {
                                        onRequestMicPermission { ok ->
                                            if (ok) {
                                                store.tts.stop()
                                                store.speech.startListening { candidates ->
                                                    val res = store.scoreSpeech(card.cardId, card.english, candidates, "review")
                                                    scoreResult = res
                                                    revealed = true
                                                    store.recordSpokenSentence(1)
                                                }
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )

                            speechError?.let {
                                Spacer(Modifier.height(8.dp))
                                Text(text = it, fontSize = 12.sp, color = SunsetColors.WarningCoral)
                            }

                            scoreResult?.let { res ->
                                Spacer(Modifier.height(12.dp))
                                com.englishroad.app.ui.components.SpeakFeedback(res)
                            }

                            if (revealed) {
                                Spacer(Modifier.height(16.dp))
                                Surface(
                                    modifier = Modifier.fillMaxWidth().bringOnShow(true to scoreResult),
                                    shape = RoundedCornerShape(16.dp),
                                    color = SunsetColors.CardBgElevated,
                                    border = BorderStroke(1.dp, SunsetColors.LanternOrange.copy(alpha = 0.5f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        SpeakerIconButton(onClick = { store.tts.speak(card.english) })
                                        Spacer(Modifier.width(12.dp))
                                        Text(
                                            text = card.english,
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = SunsetColors.LanternOrange
                                        )
                                    }
                                }
                            }
                        }
                    }

                    }

                    Spacer(Modifier.height(16.dp))

                    if (!revealed) {
                        LanternButton(
                            text = "정답 보고 듣기",
                            onClick = {
                                revealed = true
                                store.tts.speak(card.english)
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Column {
                            Text(
                                text = "얼마나 쉽게 떠올랐나요?",
                                fontSize = 13.sp,
                                color = SunsetColors.TextSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ReviewRating.entries.forEach { rating ->
                                    val accent = when (rating) {
                                        ReviewRating.AGAIN -> SunsetColors.WarningCoral
                                        ReviewRating.HARD -> SunsetColors.LanternOrange
                                        ReviewRating.GOOD -> SunsetColors.SuccessMint
                                        ReviewRating.EASY -> SunsetColors.SoftSky
                                    }
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable {
                                                store.submitReviewRating(card, rating)
                                                cardIndex++
                                            },
                                        shape = RoundedCornerShape(14.dp),
                                        color = accent.copy(alpha = 0.16f),
                                        border = BorderStroke(1.dp, accent.copy(alpha = 0.6f))
                                    ) {
                                        Text(
                                            text = rating.labelKo,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = accent,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(vertical = 14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 2단계: 오늘의 대화 듣기 (대본 가림 → 내용 확인 질문)
 */
@Composable
fun DialogueListenFlowScreen(
    store: AppStore,
    dayPack: DayPack
) {
    val dialogue = dayPack.dialogue
    val speakersById = remember(dialogue) { dialogue.speakers.associateBy { it.id } }
    val activeLineIdx by store.tts.activeSequenceIndex.collectAsState()
    val isSpeaking by store.tts.isSpeaking.collectAsState()

    var hasListenedOnce by remember { mutableStateOf(false) }
    val selectedAnswers = remember { mutableStateMapOf<Int, Int>() }

    DisposableEffect(Unit) {
        onDispose { store.tts.stop() }
    }

    fun playDialogue() {
        val requests = dialogue.lines.map { line ->
            val sp = speakersById[line.speakerId]
            SpokenLineRequest(textEn = line.en, isMale = sp?.isMale ?: false)
        }
        store.tts.speakSequence(requests) {
            hasListenedOnce = true
        }
    }

    val activeSpeakerId = dialogue.lines.getOrNull(activeLineIdx)?.speakerId
    var qIndex by remember { mutableIntStateOf(0) }
    val showQuestions = hasListenedOnce && !isSpeaking

    SunsetWaveBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            FlowTopBar(
                title = "오늘의 대화 듣기",
                subtitle = "Day ${dayPack.dayNumber} · ${dialogue.titleKo}",
                onBack = { store.closeOverlay() }
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 화자 얼굴 + 듣기 (질문 단계에서는 작게)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = SunsetColors.CardBg,
                    border = BorderStroke(1.dp, SunsetColors.CardBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(if (showQuestions) 12.dp else 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (!showQuestions) {
                            Text(
                                text = dialogue.situationKo,
                                fontSize = 13.sp,
                                color = SunsetColors.TextSecondary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(16.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                dialogue.speakers.forEach { sp ->
                                    SpeakerAvatar(
                                        name = sp.name,
                                        roleKo = sp.roleKo,
                                        isMale = sp.isMale,
                                        isActive = isSpeaking && activeSpeakerId == sp.id
                                    )
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = if (isSpeaking && activeLineIdx >= 0)
                                    "재생 중 (${activeLineIdx + 1} / ${dialogue.lines.size}문장)"
                                else "대본 없이 귀로 먼저 들어 보세요",
                                fontSize = 12.sp,
                                color = SunsetColors.LanternOrange
                            )
                            Spacer(Modifier.height(12.dp))
                        }
                        LanternButton(
                            text = if (isSpeaking) "멈추기" else if (hasListenedOnce) "대화 다시 듣기" else "대화 듣기 ▶",
                            onClick = { if (isSpeaking) store.tts.stop() else playDialogue() },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                if (!showQuestions) {
                    Spacer(Modifier.weight(1f))
                } else {
                    // 질문을 한 장에 하나씩
                    val q = dialogue.questions[qIndex]
                    val picked = selectedAnswers[qIndex]
                    // 질문·보기·해설만 스크롤되고 '다음 질문'은 늘 아래에 보임
                    Column(
                        Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberPageScroll(qIndex)),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                    Text(
                        text = "질문 ${qIndex + 1} / ${dialogue.questions.size}",
                        fontSize = 12.sp,
                        color = SunsetColors.LanternOrange
                    )
                    Text(
                        text = q.questionKo,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = SunsetColors.TextPrimary
                    )
                    q.optionsKo.forEachIndexed { oIdx, opt ->
                        val isPicked = picked == oIdx
                        val isCorrect = oIdx == q.correctIndex
                        val bg = when {
                            picked == null -> SunsetColors.CardBg
                            isCorrect -> SunsetColors.SuccessMint.copy(alpha = 0.2f)
                            isPicked -> SunsetColors.WarningCoral.copy(alpha = 0.22f)
                            else -> SunsetColors.CardBg
                        }
                        val borderCol = when {
                            picked == null -> SunsetColors.CardBorder
                            isCorrect -> SunsetColors.SuccessMint
                            isPicked -> SunsetColors.WarningCoral
                            else -> SunsetColors.CardBorder
                        }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = picked == null) {
                                    selectedAnswers[qIndex] = oIdx
                                    store.recordComprehension(dayPack.id, q.questionKo, opt, q.optionsKo.getOrElse(q.correctIndex) { "" }, oIdx == q.correctIndex, "dialogue")
                                },
                            shape = RoundedCornerShape(14.dp),
                            color = bg,
                            border = BorderStroke(1.dp, borderCol)
                        ) {
                            Text(
                                text = opt,
                                fontSize = 14.sp,
                                color = SunsetColors.TextPrimary,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                    if (picked != null) {
                        Text(
                            text = if (picked == q.correctIndex) "정답! ${q.explanationKo}" else "다시 확인: ${q.explanationKo}",
                            fontSize = 13.sp,
                            color = if (picked == q.correctIndex) SunsetColors.SuccessMint else SunsetColors.LanternOrange,
                            modifier = Modifier.bringOnShow(qIndex)
                        )
                    }
                    }
                    val isLast = qIndex == dialogue.questions.lastIndex
                    LanternButton(
                        text = when {
                            picked == null -> "답을 골라 보세요"
                            isLast -> "핵심 표현·단어 배우러 가기"
                            else -> "다음 질문"
                        },
                        enabled = picked != null,
                        onClick = {
                            if (isLast) {
                                store.markStepDone(dayPack, DayStep.DIALOGUE_LISTEN, minutesSpent = 4)
                                store.openStep(dayPack, DayStep.EXPRESSIONS_GRAMMAR)
                            } else qIndex++
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

/**
 * 3단계: 대화 속 핵심 표현·추가 표현·문법 배우기 (발음 팁 + 듣고 따라 말하기)
 */
@Composable
fun ExpressionsGrammarFlowScreen(
    store: AppStore,
    dayPack: DayPack,
    onRequestMicPermission: ((Boolean) -> Unit) -> Unit
) {
    // 최근 사흘 단어 정답률이 80% 아래면 추가 표현은 쉬고 오늘 것만
    val includeExtras = store.todayPlan.includeExtraExpressions && !remember { store.lowAccuracy() }
    val expressions = remember(dayPack, includeExtras) {
        if (includeExtras) dayPack.allExpressions else dayPack.expressions
    }
    val grammarList = dayPack.grammarPoints
    val words = dayPack.words
    // 단어 카드를 다 본 뒤 뜻 고르기 문제(단어가 4개 이상일 때 5문제)
    val quiz = remember(dayPack) { androidx.compose.runtime.mutableStateListOf<com.englishroad.core.model.WordItem>().apply { if (words.size >= 4) addAll(words.shuffled().take(5)) } }
    // 틀린 단어는 세 문제 뒤에 뜻 보고 고르기로 한 번 더(그 자리 번호)
    val retryAt = remember(dayPack) { androidx.compose.runtime.mutableStateListOf<Int>() }
    val wordStart = expressions.size
    val quizStart = wordStart + words.size
    val grammarStart = quizStart + quiz.size
    val totalItems = grammarStart + grammarList.size
    var index by remember { mutableIntStateOf(0) }
    var speakResult by remember(index) { mutableStateOf<SpeechScoreResult?>(null) }

    val isListening by store.speech.isListening.collectAsState()
    val speechError by store.speech.errorKo.collectAsState()

    DisposableEffect(Unit) {
        onDispose {
            store.tts.stop()
            store.speech.stop()
        }
    }

    SunsetWaveBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            FlowTopBar(
                title = "표현·단어 배우기",
                subtitle = "${index + 1} / $totalItems · Day ${dayPack.dayNumber}",
                onBack = { store.closeOverlay() }
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberPageScroll(index))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (index < expressions.size) {
                    val expr = expressions[index]
                    ExpressionStudyCard(
                        expr = expr,
                        isListening = isListening,
                        speechError = speechError,
                        speakResult = speakResult,
                        onSpeakText = { store.tts.speak(it) },
                        onPracticeSpeak = { targetSentence ->
                            if (isListening) {
                                store.speech.finish()
                            } else {
                                onRequestMicPermission { ok ->
                                    if (ok) {
                                        store.tts.stop()
                                        store.speech.startListening { candidates ->
                                            val res = store.scoreSpeech(dayPack.id, targetSentence, candidates, "expression")
                                            speakResult = res
                                            store.recordSpokenSentence(1)
                                        }
                                    }
                                }
                            }
                        }
                    )
                } else if (index < quizStart) {
                    WordStudyCard(store, words[index - wordStart], words.size, index - wordStart)
                } else if (index < grammarStart) {
                    val qi = index - quizStart
                    WordQuizCard(store, quiz[qi], words, qi, quiz.size, meaningMode = qi in retryAt) {
                        if (qi !in retryAt && quiz.count { it.id == quiz[qi].id } < 2) {
                            val at = minOf(qi + 4, quiz.size)
                            for (k in retryAt.indices) if (retryAt[k] >= at) retryAt[k] = retryAt[k] + 1
                            quiz.add(at, quiz[qi]); retryAt.add(at)
                        }
                    }
                } else {
                    val grammar = grammarList[index - grammarStart]
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = SunsetColors.CardBg,
                        border = BorderStroke(1.dp, SunsetColors.CardBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(SunsetColors.SoftSky.copy(alpha = 0.22f))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "대화 속 회화 문법",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SunsetColors.SoftSky
                                )
                            }
                            Text(
                                text = grammar.titleKo,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                color = SunsetColors.TextPrimary
                            )
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = SunsetColors.NightBg,
                                border = BorderStroke(1.dp, SunsetColors.LanternOrange.copy(alpha = 0.4f))
                            ) {
                                Text(
                                    text = grammar.patternEn,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SunsetColors.LanternOrange,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                            Text(
                                text = grammar.explanationKo,
                                fontSize = 14.sp,
                                lineHeight = 21.sp,
                                color = SunsetColors.TextSecondary
                            )
                            Text(
                                text = "예문 듣고 따라 말해 보세요",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = SunsetColors.TextMuted
                            )
                            grammar.examples.forEach { ex ->
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                    color = SunsetColors.CardBgElevated
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        SpeakerIconButton(
                                            onClick = { store.tts.speak(ex.en) },
                                            size = 34.dp
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column {
                                            Text(
                                                text = ex.en,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = SunsetColors.TextPrimary
                                            )
                                            Text(
                                                text = ex.ko,
                                                fontSize = 12.sp,
                                                color = SunsetColors.TextSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 하단 이전/다음 바
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (index > 0) {
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                store.tts.stop()
                                store.speech.stop()
                                index--
                            },
                        shape = RoundedCornerShape(16.dp),
                        color = SunsetColors.CardBg,
                        border = BorderStroke(1.dp, SunsetColors.CardBorder)
                    ) {
                        Text(
                            text = "이전",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = SunsetColors.TextPrimary,
                            modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp)
                        )
                    }
                }
                LanternButton(
                    text = if (index < totalItems - 1) "다음 (${index + 1}/$totalItems)" else "따라 말하기·역할극 시작",
                    onClick = {
                        store.tts.stop()
                        store.speech.stop()
                        if (index < totalItems - 1) {
                            index++
                        } else {
                            store.markStepDone(dayPack, DayStep.EXPRESSIONS_GRAMMAR, minutesSpent = 6)
                            store.openStep(dayPack, DayStep.DIALOGUE_PRACTICE)
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun ExpressionStudyCard(
    expr: ExpressionItem,
    isListening: Boolean,
    speechError: String?,
    speakResult: SpeechScoreResult?,
    onSpeakText: (String) -> Unit,
    onPracticeSpeak: (String) -> Unit
) {
    val practiceSentence = expr.examples.firstOrNull()?.en ?: expr.english

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = SunsetColors.CardBg,
        border = BorderStroke(1.dp, SunsetColors.CardBorder)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (expr.isExtra) SunsetColors.SoftSky.copy(alpha = 0.2f)
                            else SunsetColors.LanternOrange.copy(alpha = 0.2f)
                        )
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = if (expr.isExtra) "추가 표현" else "오늘의 핵심 표현",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (expr.isExtra) SunsetColors.SoftSky else SunsetColors.LanternOrange
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(SunsetColors.LanternPink.copy(alpha = 0.2f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "발음 · ${expr.pronunciationTip.category.badgeText}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = SunsetColors.LanternPink
                    )
                }
            }

            // 표현 카드 상단: 왼쪽 작은 스피커 아이콘 + 영어 표현 + 뜻
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                SpeakerIconButton(onClick = { onSpeakText(expr.english) }, size = 40.dp)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = expr.english,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = SunsetColors.TextPrimary
                    )
                    Text(
                        text = expr.meaningKo,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SunsetColors.LanternOrange
                    )
                }
            }

            // 쓰는 상황
            Text(
                text = expr.situationKo,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = SunsetColors.TextSecondary
            )

            // 한국인 맞춤 발음 포인트
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = SunsetColors.NightBg,
                border = BorderStroke(1.dp, SunsetColors.LanternPink.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "발음 포인트 (${expr.pronunciationTip.category.labelKo}): ${expr.pronunciationTip.focusText}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = SunsetColors.LanternPink
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = expr.pronunciationTip.tipKo,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = SunsetColors.TextPrimary
                    )
                }
            }

            // 예문 (왼쪽 작은 스피커)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                expr.examples.forEach { ex ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = SunsetColors.CardBgElevated
                    ) {
                        Row(
                            modifier = Modifier.padding(11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SpeakerIconButton(onClick = { onSpeakText(ex.en) }, size = 32.dp)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = ex.en,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SunsetColors.TextPrimary
                                )
                                Text(
                                    text = ex.ko,
                                    fontSize = 12.sp,
                                    color = SunsetColors.TextSecondary
                                )
                            }
                        }
                    }
                }
            }

            // 따라 말하기 연습
            MicSpeakButton(
                isListening = isListening,
                labelKo = "첫 번째 예문 따라 말하기",
                onClick = { onPracticeSpeak(practiceSentence) },
                modifier = Modifier.fillMaxWidth()
            )
            speechError?.let {
                Text(text = it, fontSize = 12.sp, color = SunsetColors.WarningCoral)
            }
            speakResult?.let { res ->
                com.englishroad.app.ui.components.SpeakFeedback(res, Modifier.bringOnShow(res))
            }
        }
    }
}

/**
 * 4단계: 대화 복습 (① 대본 보며 듣기 → ② 섀도잉 → ③ 역할극)
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun DialoguePracticeFlowScreen(
    store: AppStore,
    dayPack: DayPack,
    onRequestMicPermission: ((Boolean) -> Unit) -> Unit
) {
    val dialogue = dayPack.dialogue
    val speakersById = remember(dialogue) { dialogue.speakers.associateBy { it.id } }
    var modeTab by remember { mutableIntStateOf(0) } // 0: 대본 듣기, 1: 섀도잉, 2: 역할극

    var shadowIndex by remember { mutableIntStateOf(0) }
    var shadowResult by remember(shadowIndex) { mutableStateOf<SpeechScoreResult?>(null) }

    var mySpeakerIdx by remember { mutableIntStateOf(1.coerceAtMost(dialogue.speakers.lastIndex)) }
    var roleLineIndex by remember(mySpeakerIdx) { mutableIntStateOf(0) }
    var roleResult by remember(roleLineIndex, mySpeakerIdx) { mutableStateOf<SpeechScoreResult?>(null) }

    val activeSeqIdx by store.tts.activeSequenceIndex.collectAsState()
    val isSpeaking by store.tts.isSpeaking.collectAsState()
    val isListening by store.speech.isListening.collectAsState()
    val speechError by store.speech.errorKo.collectAsState()

    val mySpeaker = dialogue.speakers[mySpeakerIdx]

    // 대본 듣기: 읽고 있는 줄이 화면 가운데쯤 오도록 따라 내려감
    val lineRequesters = remember(dialogue) { dialogue.lines.map { androidx.compose.foundation.relocation.BringIntoViewRequester() } }
    LaunchedEffect(activeSeqIdx, isSpeaking, modeTab) {
        if (modeTab == 0 && isSpeaking) {
            lineRequesters.getOrNull(activeSeqIdx)?.let { r -> runCatching { r.bringIntoView() } }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            store.tts.stop()
            store.speech.stop()
        }
    }

    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val pageScroll = rememberPageScroll(modeTab, shadowIndex, roleLineIndex)
    // 대본을 끝까지 다 들은 횟수: 다 들으면 아래 '섀도잉으로 이어서 하기'가 보이게 내림
    var scriptHeard by remember { mutableIntStateOf(0) }
    LaunchedEffect(scriptHeard) {
        if (scriptHeard > 0 && modeTab == 0) {
            kotlinx.coroutines.delay(300)
            pageScroll.animateScrollTo(pageScroll.maxValue)
        }
    }

    /** 역할극에서 내 대사를 듣고 채점함. */
    fun startRoleMic(line: com.englishroad.core.model.DialogueLine) {
        onRequestMicPermission { ok ->
            if (ok) {
                store.tts.stop()
                store.speech.startListening { candidates ->
                    roleResult = store.scoreSpeech(dayPack.id, line.en, candidates, "role")
                    store.recordSpokenSentence(1)
                }
            }
        }
    }

    /** 역할극 대사 읽기. 상대 대사면 다 읽고 다음 줄로, 내 대사면 다 들려준 뒤 마이크를 켬. */
    fun playRoleLine(idx: Int) {
        val line = dialogue.lines.getOrNull(idx) ?: return
        store.speech.stop()
        store.tts.speak(line.en, isMale = speakersById[line.speakerId]?.isMale ?: false) {
            scope.launch {
                kotlinx.coroutines.delay(350)
                if (modeTab != 2 || roleLineIndex != idx || store.tts.isSpeaking.value) return@launch
                if (line.speakerId != mySpeaker.id) roleLineIndex++
                else if (roleResult == null && !store.speech.isListening.value) startRoleMic(line)
            }
        }
    }
    LaunchedEffect(modeTab, roleLineIndex, mySpeakerIdx) {
        if (modeTab == 2) {
            store.speech.clearError()
            playRoleLine(roleLineIndex)
        }
    }

    SunsetWaveBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            FlowTopBar(
                title = "대화 복습",
                subtitle = dialogue.titleKo,
                onBack = { store.closeOverlay() }
            )

            // 3단 탭
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("대본 듣기", "섀도잉", "역할극").forEachIndexed { idx, label ->
                    val selected = modeTab == idx
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                store.tts.stop()
                                store.speech.stop()
                                modeTab = idx
                            },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) SunsetColors.LanternOrange.copy(alpha = 0.22f) else SunsetColors.CardBg,
                        border = BorderStroke(
                            1.dp,
                            if (selected) SunsetColors.LanternOrange else SunsetColors.CardBorder
                        )
                    ) {
                        Text(
                            text = label,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) SunsetColors.LanternOrange else SunsetColors.TextSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 10.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(pageScroll)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (modeTab) {
                    0 -> {
                        // 대본 보며 듣기
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            LanternButton(
                                text = if (isSpeaking) "멈추기" else "전체 대화 듣기 ▶",
                                onClick = {
                                    if (isSpeaking) {
                                        store.tts.stop()
                                    } else {
                                        val reqs = dialogue.lines.map { l ->
                                            SpokenLineRequest(l.en, speakersById[l.speakerId]?.isMale ?: false)
                                        }
                                        store.tts.speakSequence(reqs) { scriptHeard++ }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        dialogue.lines.forEachIndexed { idx, line ->
                            val sp = speakersById[line.speakerId]
                            val isActive = isSpeaking && activeSeqIdx == idx
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bringIntoViewRequester(lineRequesters[idx])
                                    .clickable { store.tts.speak(line.en, isMale = sp?.isMale ?: false) },
                                shape = RoundedCornerShape(16.dp),
                                color = if (isActive) SunsetColors.CardBgElevated else SunsetColors.CardBg,
                                border = BorderStroke(
                                    1.dp,
                                    if (isActive) SunsetColors.LanternOrange else SunsetColors.CardBorder
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(13.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    SpeakerIconButton(
                                        onClick = { store.tts.speak(line.en, isMale = sp?.isMale ?: false) },
                                        size = 32.dp
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${sp?.name ?: ""} (${sp?.roleKo ?: ""})",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (line.expressionIds.isNotEmpty()) SunsetColors.LanternOrange else SunsetColors.TextMuted
                                        )
                                        Text(
                                            text = line.en,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = SunsetColors.TextPrimary
                                        )
                                        Text(
                                            text = line.ko,
                                            fontSize = 12.sp,
                                            color = SunsetColors.TextSecondary
                                        )
                                    }
                                }
                            }
                        }
                        LanternButton(
                            text = "섀도잉으로 이어서 하기 ▶",
                            onClick = { store.tts.stop(); modeTab = 1 },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    1 -> {
                        // 한 문장씩 따라 말하기 (섀도잉)
                        val line = dialogue.lines[shadowIndex]
                        val sp = speakersById[line.speakerId]
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            color = SunsetColors.CardBg,
                            border = BorderStroke(1.dp, SunsetColors.CardBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "섀도잉 ${shadowIndex + 1} / ${dialogue.lines.size} · ${sp?.name ?: ""}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SunsetColors.LanternOrange
                                )
                                Text(
                                    text = line.en,
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SunsetColors.TextPrimary,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = line.ko,
                                    fontSize = 13.sp,
                                    color = SunsetColors.TextSecondary,
                                    textAlign = TextAlign.Center
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    SpeakerIconButton(
                                        onClick = { store.tts.speak(line.en, isMale = sp?.isMale ?: false) },
                                        size = 44.dp
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = "먼저 듣고 바로 따라 말하세요",
                                        fontSize = 13.sp,
                                        color = SunsetColors.TextSecondary
                                    )
                                }
                                MicSpeakButton(
                                    isListening = isListening,
                                    labelKo = "이 문장 따라 말하기",
                                    onClick = {
                                        if (isListening) {
                                            store.speech.stop()
                                        } else {
                                            onRequestMicPermission { ok ->
                                                if (ok) {
                                                    store.tts.stop()
                                                    store.speech.startListening { candidates ->
                                                        val res = store.scoreSpeech(dayPack.id, line.en, candidates, "shadow")
                                                        shadowResult = res
                                                        store.recordSpokenSentence(1)
                                                    }
                                                }
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                speechError?.let {
                                    Text(text = it, fontSize = 12.sp, color = SunsetColors.WarningCoral)
                                }
                                shadowResult?.let { res ->
                                    com.englishroad.app.ui.components.SpeakFeedback(res)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth().bringOnShow(shadowResult),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    TextButton(
                                        enabled = shadowIndex > 0,
                                        onClick = { shadowIndex-- }
                                    ) {
                                        Text("◀ 이전 문장", color = SunsetColors.TextSecondary)
                                    }
                                    TextButton(
                                        onClick = {
                                            if (shadowIndex < dialogue.lines.lastIndex) {
                                                shadowIndex++
                                            } else {
                                                modeTab = 2
                                            }
                                        }
                                    ) {
                                        Text(
                                            if (shadowIndex < dialogue.lines.lastIndex) "다음 문장 ▶" else "역할극으로 ▶",
                                            color = SunsetColors.LanternOrange
                                        )
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        // 역할극 (상대 대사는 앱이 읽고, 내 대사는 내가 직접 말하기)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "내가 맡은 역할: ${mySpeaker.name} (${mySpeaker.roleKo})",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = SunsetColors.LanternOrange
                            )
                            TextButton(
                                onClick = {
                                    store.tts.stop()
                                    store.speech.stop()
                                    mySpeakerIdx = (mySpeakerIdx + 1) % dialogue.speakers.size
                                }
                            ) {
                                Text("역할 바꾸기 ⇄", color = SunsetColors.LanternPink, fontSize = 13.sp)
                            }
                        }

                        if (roleLineIndex >= dialogue.lines.size) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                color = SunsetColors.CardBg,
                                border = BorderStroke(1.dp, SunsetColors.SuccessMint)
                            ) {
                                Column(
                                    modifier = Modifier.padding(22.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "역할극을 끝까지 해냈어요!",
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SunsetColors.SuccessMint
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = "역할을 바꿔 한 번 더 연습하거나, 이제 에마 선생님과 자유 역할극에 도전해 보세요.",
                                        fontSize = 13.sp,
                                        color = SunsetColors.TextSecondary,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(Modifier.height(14.dp))
                                    TextButton(onClick = { roleLineIndex = 0 }) {
                                        Text("처음부터 다시 하기", color = SunsetColors.LanternOrange)
                                    }
                                }
                            }
                        } else {
                            val line = dialogue.lines[roleLineIndex]
                            val sp = speakersById[line.speakerId]
                            val isMyTurn = line.speakerId == mySpeaker.id

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                dialogue.speakers.forEach { s ->
                                    SpeakerAvatar(
                                        name = s.name,
                                        roleKo = if (s.id == mySpeaker.id) "${s.roleKo} (나)" else s.roleKo,
                                        isMale = s.isMale,
                                        isActive = s.id == line.speakerId
                                    )
                                }
                            }

                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                color = SunsetColors.CardBg,
                                border = BorderStroke(
                                    1.5.dp,
                                    if (isMyTurn) SunsetColors.LanternOrange else SunsetColors.CardBorder
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = if (isMyTurn) (if (isSpeaking) "내 차례예요! 먼저 들어 보세요" else "내 차례예요! 영어로 말해 보세요") else "${sp?.name ?: ""}의 대사 (앱이 읽어요)",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isMyTurn) SunsetColors.LanternOrange else SunsetColors.SoftSky
                                    )
                                    Text(
                                        text = line.en,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SunsetColors.TextPrimary,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = line.ko,
                                        fontSize = 13.sp,
                                        color = SunsetColors.TextSecondary,
                                        textAlign = TextAlign.Center
                                    )

                                    if (isMyTurn) {
                                        MicSpeakButton(
                                            isListening = isListening,
                                            labelKo = "내 대사 말하기",
                                            onClick = {
                                                if (isListening) {
                                                    store.speech.stop()
                                                } else {
                                                    startRoleMic(line)
                                                }
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        speechError?.let {
                                            Text(text = it, fontSize = 12.sp, color = SunsetColors.WarningCoral)
                                        }
                                        roleResult?.let { res ->
                                            com.englishroad.app.ui.components.SpeakFeedback(res)
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth().bringOnShow(roleResult),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            TextButton(onClick = { playRoleLine(roleLineIndex) }) {
                                                Text("다시 들어 보기", color = SunsetColors.TextSecondary)
                                            }
                                            TextButton(onClick = { store.speech.stop(); roleLineIndex++ }) {
                                                Text("다음 대사로 ▶", color = SunsetColors.LanternOrange)
                                            }
                                        }
                                    } else {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            TextButton(onClick = { playRoleLine(roleLineIndex) }) {
                                                Text("다시 듣기", color = SunsetColors.TextSecondary)
                                            }
                                            LanternButton(
                                                text = "다음 대사 ▶",
                                                onClick = { roleLineIndex++ }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            // 하단 다음 단계 완료 버튼
            Box(modifier = Modifier.padding(16.dp)) {
                LanternButton(
                    text = "대화 복습 완료 · 5. AI 선생님 회화로 가기",
                    onClick = {
                        store.markStepDone(dayPack, DayStep.DIALOGUE_PRACTICE, minutesSpent = 6)
                        store.openStep(dayPack, DayStep.AI_ROLEPLAY)
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

/**
 * 6단계: 짧은 읽기 (선택) — 오늘 배운 표현 밑줄 + 눌러서 뜻/발음 보기
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShortReadingFlowScreen(
    store: AppStore,
    dayPack: DayPack
) {
    val reading = dayPack.reading
    val highlightedExpressions = remember(reading) {
        reading.highlightedExpressionIds.mapNotNull { store.catalog.findExpression(it) }
    }
    var showKorean by remember { mutableStateOf(false) }
    var inspectedExpr by remember { mutableStateOf<ExpressionItem?>(null) }
    val answers = remember { mutableStateMapOf<Int, Int>() }
    var rq by remember { mutableIntStateOf(-1) } // -1: 글 읽기, 0~: 질문 하나씩

    DisposableEffect(Unit) {
        onDispose { store.tts.stop() }
    }

    val underlinedText = remember(reading.bodyEn, highlightedExpressions) {
        buildAnnotatedString {
            val body = reading.bodyEn
            val lowerBody = body.lowercase()
            val ranges = mutableListOf<IntRange>()
            for (expr in highlightedExpressions) {
                val core = expr.english.replace("~", "").replace("?", "").trim().lowercase()
                if (core.length < 3) continue
                val start = lowerBody.indexOf(core)
                if (start >= 0) {
                    ranges += start until (start + core.length)
                }
            }
            val sorted = ranges.sortedBy { it.first }
            var cursor = 0
            for (r in sorted) {
                if (r.first < cursor) continue
                append(body.substring(cursor, r.first))
                withStyle(
                    SpanStyle(
                        color = SunsetColors.LanternOrange,
                        fontWeight = FontWeight.Bold,
                        textDecoration = TextDecoration.Underline
                    )
                ) {
                    append(body.substring(r.first, r.last + 1))
                }
                cursor = r.last + 1
            }
            if (cursor < body.length) {
                append(body.substring(cursor))
            }
        }
    }

    SunsetWaveBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            FlowTopBar(
                title = "짧은 읽기 (선택)",
                subtitle = "${reading.formatKo} · ${reading.titleKo}",
                onBack = { store.closeOverlay() }
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberPageScroll(rq))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (rq < 0) Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = SunsetColors.CardBg,
                    border = BorderStroke(1.dp, SunsetColors.CardBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = reading.formatKo,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SunsetColors.LanternPink
                                )
                                Text(
                                    text = reading.titleEn,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SunsetColors.TextPrimary
                                )
                            }
                            SpeakerIconButton(onClick = { store.tts.speak(reading.bodyEn) })
                        }

                        Text(
                            text = underlinedText,
                            fontSize = 15.sp,
                            lineHeight = 24.sp,
                            color = SunsetColors.TextPrimary
                        )

                        Text(
                            text = "글 속 오늘의 표현 (눌러서 뜻·발음 보기)",
                            fontSize = 11.sp,
                            color = SunsetColors.TextMuted
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            highlightedExpressions.forEach { expr ->
                                Surface(
                                    modifier = Modifier.clickable {
                                        inspectedExpr = expr
                                        store.tts.speak(expr.english)
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = SunsetColors.LanternOrange.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, SunsetColors.LanternOrange.copy(alpha = 0.5f))
                                ) {
                                    Text(
                                        text = expr.english,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SunsetColors.LanternOrange,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        TextButton(onClick = { showKorean = !showKorean }) {
                            Text(
                                text = if (showKorean) "한국어 해석 숨기기" else "한국어 해석 보기",
                                color = SunsetColors.SoftSky
                            )
                        }
                        if (showKorean) {
                            Text(
                                text = reading.bodyKo,
                                fontSize = 13.sp,
                                lineHeight = 20.sp,
                                color = SunsetColors.TextSecondary,
                                modifier = Modifier.bringOnShow()
                            )
                        }
                    }
                }

                // 짧은 이해 확인 질문 (한 장에 하나씩)
                if (rq >= 0) reading.questions.getOrNull(rq)?.let { q ->
                    val qIdx = rq
                    val picked = answers[qIdx]
                    Text("질문 ${rq + 1} / ${reading.questions.size}", fontSize = 12.sp, color = SunsetColors.LanternOrange)
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = SunsetColors.CardBg,
                        border = BorderStroke(1.dp, SunsetColors.CardBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = q.questionKo,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = SunsetColors.TextPrimary
                            )
                            q.optionsKo.forEachIndexed { oIdx, opt ->
                                val isCorrect = oIdx == q.correctIndex
                                val isPicked = picked == oIdx
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = picked == null) {
                                            answers[qIdx] = oIdx
                                            store.recordComprehension(dayPack.id, q.questionKo, opt, q.optionsKo.getOrElse(q.correctIndex) { "" }, oIdx == q.correctIndex, "reading")
                                        },
                                    shape = RoundedCornerShape(12.dp),
                                    color = when {
                                        picked == null -> SunsetColors.NightBg
                                        isCorrect -> SunsetColors.SuccessMint.copy(alpha = 0.2f)
                                        isPicked -> SunsetColors.WarningCoral.copy(alpha = 0.2f)
                                        else -> SunsetColors.NightBg
                                    },
                                    border = BorderStroke(1.dp, SunsetColors.CardBorder)
                                ) {
                                    Text(
                                        text = opt,
                                        fontSize = 13.sp,
                                        color = SunsetColors.TextPrimary,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                            if (picked != null) {
                                Text(
                                    text = q.explanationKo,
                                    fontSize = 12.sp,
                                    color = SunsetColors.SuccessMint,
                                    modifier = Modifier.bringOnShow(qIdx)
                                )
                            }
                        }
                    }
                }
            }

            Box(modifier = Modifier.padding(16.dp)) {
                val qs = reading.questions
                val finishing = qs.isEmpty() || rq == qs.lastIndex
                val waiting = rq >= 0 && answers[rq] == null
                LanternButton(
                    text = when {
                        waiting -> "답을 골라 보세요"
                        rq < 0 && qs.isNotEmpty() -> "다 읽었어요 · 질문 풀기"
                        finishing -> "오늘 공부 완료하고 홈으로 돌아가기"
                        else -> "다음 질문"
                    },
                    enabled = !waiting,
                    onClick = {
                        if (finishing && (rq >= 0 || qs.isEmpty())) {
                            store.markStepDone(dayPack, DayStep.SHORT_READING, minutesSpent = 3)
                            store.closeOverlay()
                        } else rq++
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    inspectedExpr?.let { expr ->
        AlertDialog(
            onDismissRequest = { inspectedExpr = null },
            containerColor = SunsetColors.CardBg,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SpeakerIconButton(onClick = { store.tts.speak(expr.english) }, size = 34.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(expr.english, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = SunsetColors.LanternOrange)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(expr.meaningKo, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = SunsetColors.TextPrimary)
                    Text(expr.situationKo, fontSize = 13.sp, color = SunsetColors.TextSecondary)
                    Text(
                        "발음 팁 (${expr.pronunciationTip.category.labelKo}): ${expr.pronunciationTip.tipKo}",
                        fontSize = 12.sp,
                        color = SunsetColors.LanternPink
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { inspectedExpr = null }) {
                    Text("확인", color = SunsetColors.LanternOrange)
                }
            }
        )
    }
}


/** 오늘의 단어 카드: 단어·발음·뜻·그날 문장 속 쓰임 */
@Composable
private fun WordStudyCard(store: AppStore, w: com.englishroad.core.model.WordItem, total: Int, pos: Int) {
    LaunchedEffect(w.id) { store.tts.speak(w.english) }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = SunsetColors.CardBg,
        border = BorderStroke(1.dp, SunsetColors.CardBorder)
    ) {
        Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("오늘의 단어 ${pos + 1} / $total", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = SunsetColors.LanternOrange,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(SunsetColors.LanternOrange.copy(alpha = 0.16f)).padding(horizontal = 9.dp, vertical = 4.dp))
                Spacer(Modifier.weight(1f))
                val on = store.isStarred(w.id)
                Text(if (on) "★" else "☆", fontSize = 26.sp, color = Color(0xFFD9A100),
                    modifier = Modifier.clip(RoundedCornerShape(50)).clickable { store.toggleStar(w.id) }.padding(4.dp))
            }
            val ctx = androidx.compose.ui.platform.LocalContext.current
            val hasPic = remember(w.id) { w.id in com.englishroad.app.ui.components.WordPics.ids(ctx) }
            if (hasPic) {
                // 그림 왼쪽, 단어·발음·뜻 오른쪽
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    com.englishroad.app.ui.components.WordPic(w.id, 108.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        if (w.pos.isNotBlank()) Text(w.pos, fontSize = 12.sp, color = SunsetColors.TextMuted)
                        Text(w.english, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = SunsetColors.TextPrimary)
                        if (w.ipa.isNotBlank()) Text(w.ipa, fontSize = 13.sp, color = SunsetColors.TextSecondary)
                        Text(w.meaningKo, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = SunsetColors.LanternOrange)
                        Spacer(Modifier.height(4.dp))
                        SpeakerIconButton(onClick = { store.tts.speak(w.english) }, size = 32.dp)
                    }
                }
            } else {
            if (w.pos.isNotBlank()) Text(w.pos, fontSize = 12.sp, color = SunsetColors.TextMuted)
            Text(w.english, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, color = SunsetColors.TextPrimary, textAlign = TextAlign.Center)
            if (w.ipa.isNotBlank()) Text(w.ipa, fontSize = 14.sp, color = SunsetColors.TextSecondary)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                SpeakerIconButton(onClick = { store.tts.speak(w.english) }, size = 36.dp)
            }
            Spacer(Modifier.height(10.dp))
            Text(w.meaningKo, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = SunsetColors.LanternOrange, textAlign = TextAlign.Center)
            }
            if (w.exampleEn.isNotBlank()) {
                Spacer(Modifier.height(14.dp))
                Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), color = SunsetColors.NightBg) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        SpeakerIconButton(onClick = { store.tts.speak(w.exampleEn) }, size = 32.dp)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(highlightWord(w.exampleEn, w.formInText.ifBlank { w.english }), fontSize = 14.sp, lineHeight = 20.sp, color = SunsetColors.TextPrimary)
                            if (w.exampleKo.isNotBlank()) Text(w.exampleKo, fontSize = 12.sp, color = SunsetColors.TextSecondary)
                            Text(if (w.source == "reading") "📍 오늘의 읽기" else "📍 오늘의 대화", fontSize = 10.5.sp, color = SunsetColors.TextMuted)
                        }
                    }
                }
            }
            if (w.collocations.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text("같이 쓰는 말 · " + w.collocations.joinToString(" · "), fontSize = 12.sp, color = SunsetColors.TextSecondary, modifier = Modifier.fillMaxWidth())
            }
            if (w.tipKo.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text("💡 " + w.tipKo, fontSize = 12.sp, color = SunsetColors.TextSecondary, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

/** 문장 속 단어를 캐러멜 바탕으로 강조 */
private fun highlightWord(sentence: String, form: String): androidx.compose.ui.text.AnnotatedString =
    androidx.compose.ui.text.buildAnnotatedString {
        val i = sentence.indexOf(form, ignoreCase = true)
        if (i < 0 || form.isBlank()) { append(sentence); return@buildAnnotatedString }
        append(sentence.substring(0, i))
        withStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold, background = Color(0x88F3C48D))) {
            append(sentence.substring(i, i + form.length))
        }
        append(sentence.substring(i + form.length))
    }

/** 단어 다지기: 빈칸 문장을 보고 알맞은 단어 고르기 */
@Composable
private fun WordQuizCard(store: AppStore, w: com.englishroad.core.model.WordItem, pool: List<com.englishroad.core.model.WordItem>, pos: Int, total: Int,
                         meaningMode: Boolean = false, onWrong: () -> Unit = {}) {
    // 보기에 착각을 알아보는 오답(자주 헷갈리는 짝, 같은 뿌리의 다른 품사, 철자 비슷한 말)을 두 개까지 넣음
    val options = remember(w.id, pos) { com.englishroad.core.diagnose.EnDiagnose.options(w, pool, store.catalog.allWords) }
    var picked by remember(w.id, pos) { mutableStateOf<String?>(null) }
    var why by remember(w.id, pos) { mutableStateOf<com.englishroad.core.diagnose.EnWhy?>(null) }
    val shownAt = remember(w.id) { System.currentTimeMillis() }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = SunsetColors.CardBg,
        border = BorderStroke(1.dp, SunsetColors.CardBorder)
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("단어 다지기 ${pos + 1} / $total", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = SunsetColors.SoftSky,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(SunsetColors.SoftSky.copy(alpha = 0.16f)).padding(horizontal = 9.dp, vertical = 4.dp))
            Text(if (meaningMode) "아까 틀린 단어예요. 이 뜻의 영어는?" else "빈칸에 알맞은 단어는?", fontSize = 13.sp, color = SunsetColors.TextMuted)
            // 그림이 있는 단어는 그림을 문장 옆에 같이 보여 줌
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (com.englishroad.app.ui.components.WordPic(w.id, 84.dp)) Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (meaningMode) w.meaningKo else store.wordHint(w), fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold, color = SunsetColors.TextPrimary)
                    if (!meaningMode && w.exampleKo.isNotBlank()) Text(w.exampleKo, fontSize = 12.5.sp, color = SunsetColors.TextSecondary)
                }
            }
            options.forEach { o ->
                val isAns = o.id == w.id
                val shown = picked != null
                val bg = when {
                    shown && isAns -> Color(0xFFE3F3EA)
                    shown && picked == o.id -> Color(0xFFF9E1DC)
                    else -> SunsetColors.CardBgElevated
                }
                Text(
                    text = o.english + if (shown) "  ·  " + o.meaningKo else "",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SunsetColors.TextPrimary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(bg)
                        .clickable(enabled = picked == null) {
                            picked = o.id
                            why = store.recordWordPick(w, o, options, System.currentTimeMillis() - shownAt, if (meaningMode) "retry" else "word")
                            if (!isAns) onWrong()
                            if (isAns) store.tts.speak(w.exampleEn)
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                )
            }
            if (picked != null) {
                Text(
                    if (picked == w.id) "정답이에요! 👏" else "정답은 ${w.english} (${w.meaningKo})",
                    fontSize = 14.sp, fontWeight = FontWeight.Bold,
                    color = if (picked == w.id) SunsetColors.SuccessMint else SunsetColors.WarningCoral,
                    modifier = Modifier.bringOnShow(w.id)
                )
                // 틀렸으면 무엇을 헷갈렸는지, 최근 같은 실수가 몇 번인지
                val slip = why?.slip?.takeIf { it != com.englishroad.core.diagnose.EnSlip.UNKNOWN }
                if (slip != null) {
                    Text(slip.say, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = SunsetColors.WarningCoral)
                    val n = remember(why) { store.slipCount(slip) }
                    if (n >= 2) Text("최근 2주 동안 이런 실수가 ${n}번 있었어요.", fontSize = 12.sp, color = SunsetColors.TextMuted)
                }
            }
        }
    }
}
