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
            val ctx = store.buildAiContext(dayPack, freeTopic, turn = if (lastTurn) maxTurns else nextTurn)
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
                reply.correction?.let { corr ->
                    savedCorrections.add(corr)
                    // 고쳐 받은 문장은 자동으로 복습 카드에 등록!
                    store.saveAiCorrectionAsReviewCard(corr)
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
                    store.tts.speak(reply.replyEn, isMale = false) { scope.launch { kotlinx.coroutines.delay(700); show() } }
                    scope.launch { kotlinx.coroutines.delay(25_000); show() }
                } else {
                    store.tts.speak(reply.replyEn, isMale = false)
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
                    store.speech.startListening({ candidates ->
                        val best = candidates.firstOrNull().orEmpty()
                        if (best.isNotBlank()) sendMessage(best, candidates)
                    }, continuous = true)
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
                CallPill("${turnCount.coerceAtMost(maxTurns)} / $maxTurns") {}
            }
            if (targetExprStrings.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    targetExprStrings.forEach { expr ->
                        val used = usedTargets.any { it.equals(expr, ignoreCase = true) }
                        Text(
                            text = if (used) "✓ $expr" else expr,
                            fontSize = 10.5.sp,
                            color = if (used) Color(0xFF7BE0A6) else Color(0xFFFFF4E6),
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0x993B2A20)).clickable { store.tts.speak(expr) }.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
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
            lastAi?.correction?.takeIf { !isListening && !isSending }?.let { corr ->
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xCCFBE3CC)).clickable { store.tts.speak(corr.correctedEn) }.padding(horizontal = 11.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("✏️ ", fontSize = 12.sp)
                    Column {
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
    onSpeak: (String) -> Unit,
    onDone: () -> Unit
) {
    androidx.activity.compose.BackHandler(onBack = onDone)
    SunsetWaveBackground {
        Column(Modifier.fillMaxSize()) {
            FlowTopBar(title = "에마와 대화 끝!", subtitle = "${turns}번 주고받았어요", onBack = onDone)
            Column(
                Modifier.weight(1f).verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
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
                        if (corrections.isEmpty()) "고칠 곳 없이 자연스러웠어요!" else "에마가 고쳐 준 말 · 복습 카드에 저장됨",
                        fontSize = 14.sp, fontWeight = FontWeight.Bold, color = SunsetColors.TextPrimary
                    )
                    corrections.forEach { c ->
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
            }
            LanternButton(
                text = "다 했어요",
                onClick = onDone,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp).navigationBarsPadding()
            )
        }
    }
}
