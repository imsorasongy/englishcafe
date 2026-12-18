package com.englishroad.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.englishroad.app.state.AppStore
import com.englishroad.app.state.BottomTab
import com.englishroad.app.ui.components.EmmaAvatar
import com.englishroad.app.ui.components.EmmaCallView
import com.englishroad.app.ui.components.FlowTopBar
import com.englishroad.app.ui.components.LanternButton
import com.englishroad.app.ui.components.LineIconType
import com.englishroad.app.ui.components.SpeakerIconButton
import com.englishroad.app.ui.components.SunsetLineIcon
import com.englishroad.app.ui.components.SunsetWaveBackground
import com.englishroad.app.ui.theme.SunsetColors
import com.englishroad.core.ai.AiChatMessage
import com.englishroad.core.ai.AiCorrection
import com.englishroad.core.model.DayPack
import com.englishroad.core.model.FreeTalkTopic
import com.englishroad.core.planner.DayStep
import kotlinx.coroutines.launch

private enum class SubtitleMode(val labelKo: String) {
    OFF("자막 끄기"),
    EN("영어"),
    EN_KO("영어+한국어")
}

/**
 * 5단계 AI 선생님과 역할극 / 회화 탭 자유 대화 공용 화면
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiChatScreen(
    store: AppStore,
    dayPack: DayPack?,
    freeTopic: FreeTalkTopic?,
    onRequestMicPermission: ((Boolean) -> Unit) -> Unit
) {
    val scope = rememberCoroutineScope()
    val maxTurns = store.todayPlan.aiMaxTurns
    val targetExprStrings = remember(dayPack) {
        dayPack?.aiRoleplay?.targetExpressionIds?.mapNotNull { store.catalog.findExpression(it)?.english }
            ?: emptyList()
    }
    val targetMeanings = remember(dayPack) {
        dayPack?.aiRoleplay?.targetExpressionIds?.mapNotNull { store.catalog.findExpression(it) }?.associate { it.english to it.meaningKo } ?: emptyMap()
    }
    var showTargets by remember { mutableStateOf(false) }
    val openingEn = dayPack?.aiRoleplay?.openingEn ?: freeTopic?.openingEn ?: "Hi! How is your day going?"
    val openingKo = dayPack?.aiRoleplay?.openingKo ?: freeTopic?.openingKo ?: "안녕! 오늘 하루 어때?"
    val title = dayPack?.let { "AI 역할극 · ${it.titleKo}" } ?: "에마와 자유 대화 · ${freeTopic?.titleKo ?: ""}"
    val subtitle = dayPack?.aiRoleplay?.scenarioKo ?: freeTopic?.subtitleKo ?: ""

    val messages = remember {
        mutableStateListOf(
            AiChatMessage(
                isUser = false,
                textEn = openingEn,
                translationKo = openingKo,
                hints = targetExprStrings.take(2)
            )
        )
    }
    val usedTargets = remember { mutableStateListOf<String>() }
    val savedCorrections = remember { mutableStateListOf<AiCorrection>() }
    // 이번 대화에서 다룰 약점(폰 AI는 작은 모델이라 빼고): 맞게 쓴 횟수, 짚어 준 횟수, 복습에 올렸는지
    val weak = remember { if (store.aiConfig.provider == com.englishroad.core.ai.AiProvider.PHONE) emptyList() else store.talkWeaks() }
    val weakOk = remember { mutableStateMapOf<Int, Int>() }
    val weakCoached = remember { mutableStateMapOf<Int, Int>() }
    val credited = remember { HashSet<Int>() }
    // 에마가 말로 짚어 준 교정(화면에는 띄우지 않음)
    val quiet = remember { mutableStateListOf<AiCorrection>() }
    var coachNoVoice by remember { mutableStateOf("") }

    var turnCount by remember { mutableIntStateOf(0) }
    var textInput by remember { mutableStateOf("") }
    var isSending by remember { mutableStateOf(false) }
    var apiError by remember { mutableStateOf<String?>(null) }
    var subtitleMode by remember { mutableStateOf(SubtitleMode.OFF) }
    var sessionFinished by remember { mutableStateOf(false) }
    var showSummary by remember { mutableStateOf(false) }

    val isSpeaking by store.tts.isSpeaking.collectAsState()
    val speakingTextNow by store.tts.speakingText.collectAsState()
    val speakingText by store.tts.speakingText.collectAsState()
    val isListening by store.speech.isListening.collectAsState()
    val speechError by store.speech.errorKo.collectAsState()
    val heardNow by store.speech.partialText.collectAsState()

    val listState = rememberLazyListState()

    LaunchedEffect(Unit) {
        // 화면이 열리면 버튼 없이 에마가 먼저 영어로 말을 검
        kotlinx.coroutines.delay(450)
        store.tts.speak(openingEn, isMale = false)
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            store.tts.stop()
            store.speech.stop()
        }
    }

    /** 약점을 짚어 줄 말이 있으면 한국어로 먼저 말하고, 다 말한 뒤 영어 대답. */
    fun speakReply(coach: String, en: String, onDone: (() -> Unit)? = null) {
        if (coach.isNotBlank()) {
            val spoke = store.tts.speakKo(coach) { scope.launch { kotlinx.coroutines.delay(250); store.tts.speak(en, isMale = false, onComplete = onDone) } }
            if (spoke) return
            // 폰에 한국어 목소리가 없으면 글로라도 보여 줌
            coachNoVoice = coach
        }
        store.tts.speak(en, isMale = false, onComplete = onDone)
    }

    fun sendMessage(userText: String, candidates: List<String> = emptyList()) {
        val clean = userText.trim()
        if (clean.isBlank() || isSending || sessionFinished) return
        apiError = null
        textInput = ""

        val nextTurn = turnCount + 1
        // 작별 인사를 하면 이번이 마지막 턴(에마도 인사하고 끝냄)
        val saysBye = Regex("""\b(bye|goodbye|see you|see ya|gotta go|got to go|have to go|talk (to you )?later|good night|take care)\b""", RegexOption.IGNORE_CASE).containsMatchIn(clean)
        val lastTurn = saysBye || nextTurn >= maxTurns
        val historySnapshot = messages.toList()
        messages.add(AiChatMessage(isUser = true, textEn = clean))
        store.recordSpokenSentence(1)
        isSending = true

        scope.launch {
            val ctx = store.buildAiContext(dayPack, freeTopic, turn = if (lastTurn) maxTurns else nextTurn).copy(weak = weak)
            val result = store.aiClient.sendTurn(
                config = store.aiConfig,
                context = ctx,
                history = historySnapshot,
                userText = clean,
                speechCandidates = candidates
            )
            isSending = false
            result.onSuccess { reply ->
                turnCount = nextTurn
                reply.usedTargetExpressions.forEach { used ->
                    if (used !in usedTargets) usedTargets.add(used)
                }
                coachNoVoice = ""
                reply.correction?.let { corr ->
                    savedCorrections.add(corr)
                    // 고쳐 받은 문장은 자동으로 복습 카드에 등록!(발음이 다르게 들린 것은 빼고)
                    store.saveAiCorrectionAsReviewCard(corr)
                    if (corr.weak in 1..weak.size && reply.coachKo.isNotBlank()) {
                        quiet.add(corr)
                        weakCoached[corr.weak - 1] = (weakCoached[corr.weak - 1] ?: 0) + 1
                    }
                }
                reply.weakOk.map { it - 1 }.filter { it in weak.indices }.distinct().forEach { i ->
                    weakOk[i] = (weakOk[i] ?: 0) + 1
                    // 복습 '알맞음'은 한 대화에 한 번만
                    if (credited.add(i)) store.creditTalkWeak(weak[i], clean)
                }
                messages.add(
                    AiChatMessage(
                        isUser = false,
                        textEn = reply.replyEn,
                        translationKo = reply.replyKo,
                        correction = reply.correction,
                        hints = reply.hints,
                        usedTargetExpressions = reply.usedTargetExpressions
                    )
                )
                if (lastTurn) {
                    // 에마가 작별 인사를 마치면 정리 화면을 띄움(사용자가 '다 했어요'를 눌러 끝냄)
                    sessionFinished = true
                    store.recordAiSessionCompleted()
                    dayPack?.let { store.markStepDone(it, DayStep.AI_ROLEPLAY, minutesSpent = 5) }
                    var shown = false
                    val show = { if (!shown) { shown = true; showSummary = true } }
                    speakReply(reply.coachKo, reply.replyEn) { scope.launch { kotlinx.coroutines.delay(700); show() } }
                    scope.launch { kotlinx.coroutines.delay(25_000); show() }
                } else {
                    speakReply(reply.coachKo, reply.replyEn)
                }
            }.onFailure { err ->
                apiError = err.message ?: "AI 응답을 받지 못했어요."
            }
        }
    }

    val latestHints = messages.lastOrNull { !it.isUser }?.hints.orEmpty()

    var showLog by remember { mutableStateOf(false) }
    var typing by remember { mutableStateOf(false) }
    val lastAi = messages.lastOrNull { !it.isUser }
    var peek by remember(lastAi) { mutableStateOf(false) }

    fun startMic() {
        if (isListening) {
            store.speech.finish()
        } else {
            onRequestMicPermission { ok ->
                if (ok) {
                    store.tts.stop()
                    // 말하다 멈춰도 계속 들음. 다 말하고 마이크를 다시 눌러야 에마에게 보냄
                    store.speech.startListening(continuous = true) { candidates ->
                        val best = candidates.firstOrNull().orEmpty()
                        if (best.isNotBlank()) sendMessage(best, candidates)
                    }
                }
            }
        }
    }

    // 대화가 끝나면 정리 화면: 나눈 대화 수, 쓴 표현, 고쳐 받은 문장 → '다 했어요'
    if (showSummary) {
        AiSessionSummary(
            turns = turnCount,
            usedTargets = usedTargets.toList(),
            targets = targetExprStrings,
            corrections = savedCorrections.toList(),
            weakLines = remember(showSummary) { weakSummary(store, weak, weakOk, weakCoached, savedCorrections) },
            onPractice = { store.openWeak(com.englishroad.app.state.ActiveOverlay.WeakPractice(it)) },
            onSpeak = { store.tts.speak(it) },
            onDone = { store.closeOverlay() }
        )
        return
    }

    // 전체화면 영상통화: 에마가 화면을 꽉 채우고, 아래에 자막·힌트·마이크
    Box(modifier = Modifier.fillMaxSize().background(SunsetColors.Espresso)) {
        EmmaCallView(
            isSpeaking = isSpeaking,
            modifier = Modifier
                .fillMaxSize()
                .clickable { store.tts.speak(lastAi?.textEn ?: openingEn, isMale = false) },
            speakingText = speakingTextNow
        )
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(0.45f)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xEE3B2A20), Color(0xFF3B2A20))))
        )

        // 위: 닫기 · 상태 · 턴 · 목표 표현
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                CallPill("✕") { store.closeOverlay() }
                Spacer(Modifier.width(8.dp))
                Row(
                    modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(Color(0xAA3B2A20)).padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFF7BE0A6)))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isSpeaking) "에마 선생님 · 말하는 중" else if (isListening) "듣고 있어요…" else "에마 선생님", fontSize = 11.5.sp, color = Color.White, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.weight(1f))
                // 써 볼 표현은 작은 버튼으로. 누르면 아래에 목록
                if (targetExprStrings.isNotEmpty()) {
                    val n = targetExprStrings.count { e -> usedTargets.any { it.equals(e, ignoreCase = true) } }
                    CallPill("표현 $n/${targetExprStrings.size}") { showTargets = !showTargets }
                    Spacer(Modifier.width(6.dp))
                }
                CallPill("${turnCount.coerceAtMost(maxTurns)} / $maxTurns") {}
            }
            if (showTargets && targetExprStrings.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(0xE63B2A20)).padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("이번 대화에서 써 볼 표현", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Text("닫기", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp, modifier = Modifier.clickable { showTargets = false }.padding(6.dp))
                    }
                    targetExprStrings.forEach { expr ->
                        val used = usedTargets.any { it.equals(expr, ignoreCase = true) }
                        Row(Modifier.fillMaxWidth().clickable { store.tts.speak(expr) }.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(if (used) "✓" else "·", color = if (used) Color(0xFF7BE0A6) else Color.White.copy(alpha = 0.5f), fontWeight = FontWeight.Bold, modifier = Modifier.width(18.dp))
                            Text(expr, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text("  " + (targetMeanings[expr] ?: ""), color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp, maxLines = 1, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // 아래: 안내·자막·힌트·버튼
        Column(
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!store.aiConfig.isConfigured) {
                Column(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xF2FFFAF3)).padding(12.dp)
                ) {
                    Text("AI 대화는 설정에서 API 키(Gemini·Claude·OpenAI)를 넣으면 바로 시작돼요.", fontSize = 12.sp, color = SunsetColors.TextPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { store.closeOverlay(); store.selectedTab = BottomTab.SETTINGS }) {
                            Text("설정에서 키 넣기", color = SunsetColors.LanternOrange, fontSize = 12.sp)
                        }
                        if (dayPack != null) {
                            TextButton(onClick = {
                                store.markStepDone(dayPack, DayStep.AI_ROLEPLAY, minutesSpent = 0)
                                store.closeOverlay()
                            }) { Text("이번엔 건너뛰기", color = SunsetColors.SoftSky, fontSize = 12.sp) }
                        }
                    }
                }
            }

            // 방금 받은 교정(있을 때만 짧게). 다음 말을 시작하면 지워짐
            if (coachNoVoice.isNotBlank() && !isListening && !isSending) {
                Text(coachNoVoice, fontSize = 13.sp, color = Color.White,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xCC3B2A20)).padding(horizontal = 11.dp, vertical = 7.dp))
            }
            lastAi?.correction?.takeIf { !isListening && !isSending && it !in quiet }?.let { corr ->
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xCCFBE3CC)).clickable { store.tts.speak(corr.correctedEn) }.padding(horizontal = 11.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(if (corr.sound) "🔈 " else "✏️ ", fontSize = 12.sp)
                    Column {
                        // 발음이 다르게 알아들린 것은 실수가 아니라 소리 문제로
                        if (corr.sound) Text("이렇게 들렸어요: ${corr.originalEn}", fontSize = 10.5.sp, color = SunsetColors.TextSecondary, maxLines = 1)
                        Text(corr.correctedEn, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = SunsetColors.TextPrimary)
                        Text(corr.explanationKo, fontSize = 10.5.sp, color = SunsetColors.TextSecondary, maxLines = 2)
                    }
                }
            }

            // 말하는 동안 내가 한 말을 보여 줌
            if (isListening) {
                Text(
                    if (heardNow.isBlank()) "듣고 있어요… 다 말하면 마이크를 다시 눌러요" else "나  $heardNow",
                    fontSize = 13.sp, color = Color.White,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xAA3B2A20)).padding(horizontal = 11.dp, vertical = 7.dp)
                )
            }

            if (isSending) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = SunsetColors.Latte)
                    Text("에마 선생님이 대답을 생각하고 있어요…", fontSize = 12.sp, color = Color(0xFFE8CDB0))
                }
            }

            // 자막: 기본은 꺼짐, '잠깐 보기'를 누르면 방금 한 말이 잠깐 뜸
            val subText = lastAi?.textEn ?: openingEn
            val subKo = lastAi?.translationKo.orEmpty()
            if (subtitleMode != SubtitleMode.OFF || peek) {
                Column(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xD93B2A20)).clickable { peek = false }.padding(horizontal = 13.dp, vertical = 9.dp)
                ) {
                    Text(subText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFFFF4E6))
                    if (subKo.isNotBlank() && (subtitleMode == SubtitleMode.EN_KO || peek)) {
                        Text(subKo, fontSize = 12.sp, color = Color(0xFFE8CDB0))
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "자막: " + subtitleMode.labelKo.removePrefix("자막 "),
                    fontSize = 11.5.sp,
                    color = Color(0xFFE8CDB0),
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable {
                        subtitleMode = SubtitleMode.entries[(subtitleMode.ordinal + 1) % SubtitleMode.entries.size]
                    }.padding(horizontal = 6.dp, vertical = 3.dp)
                )
                if (subtitleMode == SubtitleMode.OFF) {
                    Text(
                        text = if (peek) "자막 닫기" else "잠깐 보기",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = SunsetColors.Latte,
                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { peek = !peek }.padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
            }

            (apiError ?: speechError)?.let { err ->
                Text(err, fontSize = 12.sp, color = Color(0xFFFFB4A6))
            }

            if (latestHints.isNotEmpty() && !sessionFinished) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    latestHints.take(2).forEach { hint ->
                        Text(
                            text = "💡 $hint",
                            fontSize = 11.5.sp,
                            color = Color(0xFF7A4A28),
                            maxLines = 2,
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(Color(0xE6FFFAF3))
                                .clickable { store.tts.speak(hint); textInput = hint; typing = true }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            if (typing && !sessionFinished) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = textInput,
                        onValueChange = { textInput = it },
                        placeholder = { Text("영어로 쓰세요", fontSize = 13.sp, color = SunsetColors.TextMuted) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = SunsetColors.LanternOrange,
                            unfocusedBorderColor = SunsetColors.CardBorder,
                            focusedContainerColor = SunsetColors.CardBg,
                            unfocusedContainerColor = SunsetColors.CardBg,
                            focusedTextColor = SunsetColors.TextPrimary,
                            unfocusedTextColor = SunsetColors.TextPrimary
                        )
                    )
                    LanternButton(text = "전송", enabled = textInput.isNotBlank() && !isSending, onClick = { sendMessage(textInput) })
                }
            }

            // 💬 대화 기록 · 🎙 마이크 · ⌨ 글로 쓰기 (끝나면 숨김)
            if (!sessionFinished) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(26.dp)) {
                CallRoundButton("💬", 52.dp) { showLog = true }
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(CircleShape)
                        .background(if (isListening) Brush.linearGradient(listOf(SunsetColors.WarningCoral, SunsetColors.WarningCoral)) else SunsetColors.LanternBrush)
                        .clickable { startMic() },
                    contentAlignment = Alignment.Center
                ) {
                    if (isListening) Box(Modifier.size(24.dp).clip(RoundedCornerShape(4.dp)).background(Color.White))
                    else SunsetLineIcon(LineIconType.MIC, Color.White, size = 32.dp)
                }
                CallRoundButton("⌨", 52.dp) { typing = !typing }
            }
        }

        // 대화 기록 창
        if (showLog) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x993B2A20))
                    .clickable { showLog = false }
            ) {
                Spacer(Modifier.fillMaxHeight(0.25f))
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                        .background(SunsetColors.NightBg)
                        .clickable(enabled = false) {}
                        .padding(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("대화 기록", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = SunsetColors.TextPrimary, modifier = Modifier.weight(1f))
                        TextButton(onClick = { showLog = false }) { Text("닫기", color = SunsetColors.LanternOrange) }
                    }
                    LazyColumn(state = listState, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(messages) { msg ->
                            ChatBubbleItem(msg = msg, subtitleMode = subtitleMode, onSpeak = { store.tts.speak(it) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CallPill(text: String, onClick: () -> Unit) {
    Text(
        text = text,
        fontSize = 12.sp,
        color = Color(0xFFFFF4E6),
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(Color(0xAA3B2A20)).clickable { onClick() }.padding(horizontal = 11.dp, vertical = 6.dp)
    )
}

@Composable
private fun CallRoundButton(label: String, size: androidx.compose.ui.unit.Dp, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Color(0x33FFFAF3))
            .border(1.dp, Color(0x55FFFFFF), CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontSize = 20.sp)
    }
}

@Composable
private fun ChatBubbleItem(
    msg: AiChatMessage,
    subtitleMode: SubtitleMode,
    onSpeak: (String) -> Unit
) {
    var peekTemp by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (msg.isUser) Alignment.End else Alignment.Start
    ) {
        // 교정 카드 (AI 응답에 교정이 포함된 경우)
        msg.correction?.let { corr ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .padding(bottom = 6.dp),
                shape = RoundedCornerShape(14.dp),
                color = SunsetColors.LanternPink.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, SunsetColors.LanternPink.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "에마의 짧은 교정 · 복습 카드에 자동 저장됨",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = SunsetColors.LanternPink
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SpeakerIconButton(onClick = { onSpeak(corr.correctedEn) }, size = 28.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = corr.correctedEn,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = SunsetColors.TextPrimary
                        )
                    }
                    Text(
                        text = corr.explanationKo,
                        fontSize = 11.sp,
                        color = SunsetColors.TextSecondary
                    )
                }
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .clickable {
                    if (!msg.isUser && subtitleMode == SubtitleMode.OFF) {
                        peekTemp = !peekTemp
                    }
                    onSpeak(msg.textEn)
                },
            shape = RoundedCornerShape(16.dp),
            color = if (msg.isUser) SunsetColors.LanternOrange.copy(alpha = 0.22f) else SunsetColors.CardBg,
            border = BorderStroke(
                1.dp,
                if (msg.isUser) SunsetColors.LanternOrange.copy(alpha = 0.55f) else SunsetColors.CardBorder
            )
        ) {
            Column(modifier = Modifier.padding(13.dp)) {
                if (msg.isUser || subtitleMode != SubtitleMode.OFF || peekTemp) {
                    Text(
                        text = msg.textEn,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SunsetColors.TextPrimary
                    )
                    if (!msg.isUser && msg.translationKo.isNotBlank() && (subtitleMode == SubtitleMode.EN_KO || peekTemp)) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = msg.translationKo,
                            fontSize = 12.sp,
                            color = SunsetColors.TextSecondary
                        )
                    }
                } else {
                    Text(
                        text = "🔊 눌러서 다시 듣기 / 자막 잠깐 보기",
                        fontSize = 12.sp,
                        color = SunsetColors.LanternOrange
                    )
                }
            }
        }
    }
}

/** AI 회화가 끝난 뒤 정리 화면. '다 했어요'를 눌러야 나감. */
@Composable
private fun AiSessionSummary(
    turns: Int,
    usedTargets: List<String>,
    targets: List<String>,
    corrections: List<AiCorrection>,
    weakLines: List<WeakLine>,
    onPractice: (String) -> Unit,
    onSpeak: (String) -> Unit,
    onDone: () -> Unit
) {
    val heard = corrections.filter { it.sound }
    val fixed = corrections.filter { !it.sound }
    androidx.activity.compose.BackHandler(onBack = onDone)
    SunsetWaveBackground {
        Column(Modifier.fillMaxSize()) {
            FlowTopBar(title = "에마와 대화 끝!", subtitle = "${turns}번 주고받았어요", onBack = onDone)
            Column(
                Modifier.weight(1f).verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (weakLines.isNotEmpty()) {
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(SunsetColors.CardBg).padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("약점, 이번 대화에서는", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = SunsetColors.TextPrimary)
                        weakLines.forEach { l ->
                            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                Text(if (l.good) "✓" else "!", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    modifier = Modifier.size(22.dp).clip(CircleShape).background(if (l.good) Color(0xFF4AA877) else Color(0xFFE0889C)).padding(top = 2.dp))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(l.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = SunsetColors.TextPrimary)
                                    if (l.detail.isNotBlank()) Text(l.detail, fontSize = 12.sp, color = SunsetColors.TextSecondary)
                                    l.practice?.let { slip ->
                                        Text("${slip.label} 연습하기 ›", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = Color.White,
                                            modifier = Modifier.padding(top = 4.dp).clip(RoundedCornerShape(16.dp)).background(SunsetColors.LanternOrange)
                                                .clickable { onPractice(slip.name) }.padding(horizontal = 12.dp, vertical = 6.dp))
                                    }
                                }
                            }
                        }
                    }
                }
                if (targets.isNotEmpty()) {
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(SunsetColors.CardBg).padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("오늘의 표현 ${usedTargets.size} / ${targets.size}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = SunsetColors.TextPrimary)
                        targets.forEach { t ->
                            val used = usedTargets.any { it.equals(t, ignoreCase = true) }
                            Text(
                                (if (used) "✓ " else "· ") + t,
                                fontSize = 13.sp,
                                color = if (used) SunsetColors.LanternOrange else SunsetColors.TextMuted,
                                fontWeight = if (used) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    }
                }
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(SunsetColors.CardBg).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        if (fixed.isEmpty()) "고칠 곳 없이 자연스러웠어요!" else "에마가 고쳐 준 말 · 복습 카드에 저장됨",
                        fontSize = 14.sp, fontWeight = FontWeight.Bold, color = SunsetColors.TextPrimary
                    )
                    fixed.forEach { c ->
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0x33F3B27A)).clickable { onSpeak(c.correctedEn) }.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(c.originalEn, fontSize = 12.sp, color = SunsetColors.TextMuted)
                            Text("🔊 " + c.correctedEn, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = SunsetColors.TextPrimary)
                            Text(c.explanationKo, fontSize = 12.sp, color = SunsetColors.TextSecondary)
                        }
                    }
                }
                if (heard.isNotEmpty()) {
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(SunsetColors.CardBg).padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("잘 안 들린 말", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = SunsetColors.TextPrimary)
                        Text("말을 틀린 게 아니라 발음이 다르게 알아들린 거예요.", fontSize = 12.sp, color = SunsetColors.TextSecondary)
                        heard.forEach { c ->
                            Column(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0x33F3B27A)).clickable { onSpeak(c.correctedEn) }.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text("이렇게 들렸어요: ${c.originalEn}", fontSize = 12.sp, color = SunsetColors.TextMuted)
                                Text("🔊 " + c.correctedEn, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = SunsetColors.TextPrimary)
                                Text(c.explanationKo, fontSize = 12.sp, color = SunsetColors.TextSecondary)
                            }
                        }
                    }
                }
            }
            LanternButton(
                text = "다 했어요",
                onClick = onDone,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp).navigationBarsPadding()
            )
        }
    }
}

/** 대화 끝 약점 정리 한 줄. practice: 누르면 그 약점 연습으로. */
data class WeakLine(val good: Boolean, val title: String, val detail: String, val practice: com.englishroad.core.diagnose.EnSlip?)

private fun times(n: Int) = when (n) { 1 -> "한"; 2 -> "두"; 3 -> "세"; 4 -> "네"; else -> "$n" } + " 번"

/** 받침이 있으면 a, 없으면 b(한글로 끝나지 않으면 b). */
private fun josa(word: String, a: String, b: String): String {
    val c = word.lastOrNull { !it.isWhitespace() } ?: return b
    val code = c.code - 0xAC00
    return if (code in 0 until 11172 && code % 28 != 0) a else b
}

/** 맞게 쓴 약점(복습 '알맞음'), 또 틀린 약점과 반복되는 실수(약점 연습으로). */
private fun weakSummary(
    store: AppStore, weak: List<com.englishroad.core.diagnose.EnTalkWeak>, ok: Map<Int, Int>, coached: Map<Int, Int>, corrections: List<AiCorrection>,
): List<WeakLine> {
    val spots = store.weakSpots().map { it.slip }.toSet()
    val fixes = corrections.filter { !it.sound }
    val out = ArrayList<WeakLine>()
    weak.forEachIndexed { i, w ->
        val n = ok[i] ?: 0
        val c = coached[i] ?: 0
        val wrong = fixes.lastOrNull { it.weak == i + 1 }
        when {
            n > 0 -> out += WeakLine(true, "${w.label}, ${times(n)} 맞게 썼어요",
                (if (c > 0) "짚어 준 뒤 고쳐 말했어요 · " else "") + "복습에 '알맞음'으로 넣었어요", null)
            c > 0 -> out += WeakLine(false, "${w.label}, 이번에도 헷갈렸어요", wrong?.let { "${it.originalEn} → ${it.correctedEn}" }.orEmpty(),
                w.slip.takeIf { it in spots })
        }
    }
    fixes.filter { it.weak == 0 }.mapNotNull { f -> com.englishroad.core.diagnose.EnSlip.of(f.slip)?.takeIf { it != com.englishroad.core.diagnose.EnSlip.UNKNOWN }?.let { it to f } }
        .groupBy({ it.first }, { it.second }).forEach { (slip, fs) ->
            if (out.any { it.practice == slip }) return@forEach
            val again = slip in spots
            out += WeakLine(false, "${slip.label}${josa(slip.label, "이", "가")} ${if (again) "또 " else ""}나왔어요",
                fs.last().let { "${it.originalEn} → ${it.correctedEn}" }, slip.takeIf { again })
        }
    return out
}
