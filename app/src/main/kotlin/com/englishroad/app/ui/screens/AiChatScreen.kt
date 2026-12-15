package com.englishroad.app.ui.screens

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
    val title = dayPack?.let { "5. AI 역할극 · ${it.titleKo}" } ?: "에마와 자유 대화 · ${freeTopic?.titleKo ?: ""}"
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
    var subtitleMode by remember { mutableStateOf(SubtitleMode.EN_KO) }
    var sessionFinished by remember { mutableStateOf(false) }

    val isSpeaking by store.tts.isSpeaking.collectAsState()
    val speakingText by store.tts.speakingText.collectAsState()
    val isListening by store.speech.isListening.collectAsState()
    val speechError by store.speech.errorKo.collectAsState()

    val listState = rememberLazyListState()

    LaunchedEffect(Unit) {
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
        if (clean.isBlank() || isSending) return
        apiError = null
        textInput = ""

        val nextTurn = turnCount + 1
        val historySnapshot = messages.toList()
        messages.add(AiChatMessage(isUser = true, textEn = clean))
        store.recordSpokenSentence(1)
        isSending = true

        scope.launch {
            val ctx = store.buildAiContext(dayPack, freeTopic, turn = nextTurn)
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
                store.tts.speak(reply.replyEn, isMale = false)
                if (turnCount >= maxTurns) {
                    sessionFinished = true
                    store.recordAiSessionCompleted()
                    dayPack?.let { store.markStepDone(it, DayStep.AI_ROLEPLAY, minutesSpent = 5) }
                }
            }.onFailure { err ->
                apiError = err.message ?: "AI 응답을 받지 못했어요."
            }
        }
    }

    val latestHints = messages.lastOrNull { !it.isUser }?.hints.orEmpty()

    SunsetWaveBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            FlowTopBar(
                title = title,
                subtitle = "$turnCount / $maxTurns 턴 · ${store.aiConfig.provider.labelKo}",
                onBack = { store.closeOverlay() }
            )

            // 상단 영상통화 스타일 에마 프레임
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(20.dp),
                color = SunsetColors.CardBg,
                border = BorderStroke(1.dp, SunsetColors.CardBorder)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        EmmaAvatar(
                            isSpeaking = isSpeaking,
                            speakingText = speakingText,
                            size = 66.dp,
                            modifier = Modifier.clickable {
                                val lastAi = messages.lastOrNull { !it.isUser }?.textEn ?: openingEn
                                store.tts.speak(lastAi, isMale = false)
                            }
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "에마 선생님 (Emma)",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = SunsetColors.TextPrimary
                            )
                            Text(
                                text = subtitle,
                                fontSize = 12.sp,
                                color = SunsetColors.TextSecondary,
                                maxLines = 2
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                SubtitleMode.entries.forEach { mode ->
                                    val selected = subtitleMode == mode
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(
                                                if (selected) SunsetColors.LanternOrange.copy(alpha = 0.22f)
                                                else SunsetColors.NightBg
                                            )
                                            .clickable { subtitleMode = mode }
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                    ) {
                                        Text(
                                            text = mode.labelKo,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (selected) SunsetColors.LanternOrange else SunsetColors.TextMuted
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 오늘 목표 표현 체크리스트
                    if (targetExprStrings.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            targetExprStrings.forEach { expr ->
                                val used = usedTargets.any { it.equals(expr, ignoreCase = true) }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            if (used) SunsetColors.SuccessMint.copy(alpha = 0.22f)
                                            else SunsetColors.NightBg
                                        )
                                        .clickable { store.tts.speak(expr) }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = if (used) "✓ $expr" else expr,
                                        fontSize = 11.sp,
                                        color = if (used) SunsetColors.SuccessMint else SunsetColors.TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // API 키가 없을 때 친절한 안내 배너 (앱의 나머지 공부는 막지 않음)
            if (!store.aiConfig.isConfigured) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = SunsetColors.LanternOrange.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, SunsetColors.LanternOrange.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "AI 대화는 설정에서 API 키(Gemini·Claude·OpenAI)를 넣으면 바로 시작돼요.",
                            fontSize = 12.sp,
                            color = SunsetColors.TextPrimary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(
                                onClick = {
                                    store.closeOverlay()
                                    store.selectedTab = BottomTab.SETTINGS
                                }
                            ) {
                                Text("설정에서 키 넣기", color = SunsetColors.LanternOrange, fontSize = 12.sp)
                            }
                            if (dayPack != null) {
                                TextButton(
                                    onClick = {
                                        store.markStepDone(dayPack, DayStep.AI_ROLEPLAY, minutesSpent = 0)
                                        store.openStep(dayPack, DayStep.SHORT_READING)
                                    }
                                ) {
                                    Text("건너뛰고 짧은 읽기로 ▶", color = SunsetColors.SoftSky, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }

            // 대화 로그
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(messages) { msg ->
                    ChatBubbleItem(
                        msg = msg,
                        subtitleMode = subtitleMode,
                        onSpeak = { store.tts.speak(it) }
                    )
                }

                if (isSending) {
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(6.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = SunsetColors.LanternOrange
                            )
                            Text("에마 선생님이 대답을 생각하고 있어요...", fontSize = 12.sp, color = SunsetColors.TextSecondary)
                        }
                    }
                }

                if (sessionFinished) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = SunsetColors.CardBg,
                            border = BorderStroke(1.dp, SunsetColors.SuccessMint)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "회화 완료! 정말 잘하셨어요!",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SunsetColors.SuccessMint
                                )
                                Text(
                                    text = "목표 표현 ${usedTargets.size}/${targetExprStrings.size} 사용 · 교정 복습 카드 ${savedCorrections.size}장 자동 저장됨",
                                    fontSize = 12.sp,
                                    color = SunsetColors.TextSecondary
                                )
                                LanternButton(
                                    text = if (dayPack != null) "6. 짧은 읽기로 가기" else "회화 마치기",
                                    onClick = {
                                        if (dayPack != null) store.openStep(dayPack, DayStep.SHORT_READING)
                                        else store.closeOverlay()
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }

            // 오류 표시
            (apiError ?: speechError)?.let { err ->
                Text(
                    text = err,
                    fontSize = 12.sp,
                    color = SunsetColors.WarningCoral,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                )
            }

            // 다음 할 말 힌트 2개
            if (latestHints.isNotEmpty() && !sessionFinished) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    latestHints.take(2).forEach { hint ->
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    store.tts.speak(hint)
                                    textInput = hint
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = SunsetColors.CardBg,
                            border = BorderStroke(1.dp, SunsetColors.CardBorder)
                        ) {
                            Text(
                                text = "힌트: $hint",
                                fontSize = 11.sp,
                                color = SunsetColors.SoftSky,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                maxLines = 2
                            )
                        }
                    }
                }
            }

            // 하단 입력 바 (마이크 + 텍스트 입력)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SunsetColors.NightDeep.copy(alpha = 0.9f))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(
                            if (isListening) SunsetColors.WarningCoral else SunsetColors.LanternOrange
                        )
                        .clickable {
                            if (isListening) {
                                store.speech.stop()
                            } else {
                                onRequestMicPermission { ok ->
                                    if (ok) {
                                        store.tts.stop()
                                        store.speech.startListening { candidates ->
                                            val best = candidates.firstOrNull().orEmpty()
                                            if (best.isNotBlank()) {
                                                sendMessage(best, candidates)
                                            }
                                        }
                                    }
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    SunsetLineIcon(LineIconType.MIC, Color(0xFF231730), size = 22.dp)
                }

                OutlinedTextField(
                    value = textInput,
                    onValueChange = { textInput = it },
                    placeholder = { Text("영어로 말하거나 직접 쓰세요", fontSize = 13.sp, color = SunsetColors.TextMuted) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SunsetColors.LanternOrange,
                        unfocusedBorderColor = SunsetColors.CardBorder,
                        focusedTextColor = SunsetColors.TextPrimary,
                        unfocusedTextColor = SunsetColors.TextPrimary
                    )
                )

                LanternButton(
                    text = "전송",
                    enabled = textInput.isNotBlank() && !isSending,
                    onClick = { sendMessage(textInput) }
                )
            }
        }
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
