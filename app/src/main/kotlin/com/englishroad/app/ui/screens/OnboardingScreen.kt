package com.englishroad.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.englishroad.app.state.AppStore
import com.englishroad.app.ui.components.EmmaAvatar
import com.englishroad.app.ui.components.LanternButton
import com.englishroad.app.ui.components.MicSpeakButton
import com.englishroad.app.ui.components.SpeakerIconButton
import com.englishroad.app.ui.components.SunsetWaveBackground
import com.englishroad.app.ui.theme.SunsetColors
import com.englishroad.core.model.PlacementQuestionType
import com.englishroad.core.model.Stage
import com.englishroad.core.placement.PlacementAnswer
import com.englishroad.core.placement.PlacementResult
import com.englishroad.core.placement.PlacementTestEngine
import com.englishroad.core.planner.StudyMinutes
import com.englishroad.core.speech.SpeechScorer

private enum class OnboardingPhase {
    INTRO,
    SETUP,
    PLACEMENT,
    RESULT
}

@Composable
fun OnboardingScreen(
    store: AppStore,
    onRequestMicPermission: ((Boolean) -> Unit) -> Unit
) {
    var phase by remember { mutableStateOf(OnboardingPhase.INTRO) }
    var introPage by remember { mutableIntStateOf(0) }
    var chosenMinutes by remember { mutableStateOf(store.studyMinutes) }
    var nameInput by remember { mutableStateOf(store.userName) }

    val questions = store.placementQuestions
    var qIndex by remember { mutableIntStateOf(0) }
    val answers = remember { mutableStateListOf<PlacementAnswer>() }
    var placementResult by remember { mutableStateOf<PlacementResult?>(null) }
    var chosenStage by remember { mutableStateOf(Stage.STAGE_1) }

    val isSpeaking by store.tts.isSpeaking.collectAsState()
    val speakingText by store.tts.speakingText.collectAsState()
    val isListening by store.speech.isListening.collectAsState()
    val speechError by store.speech.errorKo.collectAsState()

    SunsetWaveBackground {
        when (phase) {
            OnboardingPhase.INTRO -> {
                val slides = listOf(
                    Triple(
                        "안녕하세요, 에마예요!",
                        "Hi! I'm Emma. Ready to speak English?",
                        "시험 점수가 아니라 실제로 듣고 말하는 영어 회화 앱, EnglishRoad에 오신 걸 환영해요."
                    ),
                    Triple(
                        "하루 한 편, 오늘의 상황 대화",
                        "One real conversation every day.",
                        "카페·길·식당·약국 등 오늘의 대화 한 편에서 꼭 필요한 덩어리 표현과 발음을 자연스럽게 익혀요."
                    ),
                    Triple(
                        "듣고, 따라 말하고, 에마와 실전 회화",
                        "Listen, shadow, and chat with me!",
                        "음성 인식으로 말하기를 점검하고, 마지막엔 에마 선생님과 역할극으로 입을 열어 봐요."
                    )
                )
                val (title, enLine, desc) = slides[introPage]

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Text(
                            text = "건너뛰기",
                            fontSize = 13.sp,
                            color = SunsetColors.TextSecondary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    store.tts.stop()
                                    phase = OnboardingPhase.SETUP
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        EmmaAvatar(
                            isSpeaking = isSpeaking,
                            speakingText = speakingText,
                            size = 132.dp
                        )
                        Spacer(Modifier.height(20.dp))
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = SunsetColors.CardBg,
                            border = BorderStroke(1.dp, SunsetColors.CardBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SpeakerIconButton(
                                    onClick = { store.tts.speak(enLine, isMale = false) },
                                    size = 32.dp
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = enLine,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SunsetColors.LanternOrange
                                )
                            }
                        }
                        Spacer(Modifier.height(22.dp))
                        Text(
                            text = title,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = SunsetColors.TextPrimary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = desc,
                            fontSize = 14.sp,
                            lineHeight = 22.sp,
                            color = SunsetColors.TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            slides.indices.forEach { idx ->
                                Box(
                                    modifier = Modifier
                                        .height(7.dp)
                                        .width(if (idx == introPage) 24.dp else 7.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (idx == introPage) SunsetColors.LanternOrange
                                            else SunsetColors.CardBorder
                                        )
                                )
                            }
                        }
                        Spacer(Modifier.height(18.dp))
                        LanternButton(
                            text = if (introPage < slides.lastIndex) "다음" else "공부 계획 정하기",
                            onClick = {
                                store.tts.stop()
                                if (introPage < slides.lastIndex) {
                                    introPage++
                                } else {
                                    phase = OnboardingPhase.SETUP
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            OnboardingPhase.SETUP -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = "하루에 얼마나 말하고 들을까요?",
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold,
                            color = SunsetColors.TextPrimary
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "고른 시간에 맞춰 복습량과 AI 대화 길이를 조절해요.",
                            fontSize = 13.sp,
                            color = SunsetColors.TextSecondary
                        )
                        Spacer(Modifier.height(20.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StudyMinutes.entries.forEach { item ->
                                val selected = item == chosenMinutes
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { chosenMinutes = item },
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (selected) SunsetColors.LanternOrange.copy(alpha = 0.2f)
                                    else SunsetColors.CardBg,
                                    border = BorderStroke(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) SunsetColors.LanternOrange else SunsetColors.CardBorder
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 16.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = item.labelKo,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) SunsetColors.LanternOrange else SunsetColors.TextPrimary
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "AI ${item.aiMaxTurns}턴",
                                            fontSize = 11.sp,
                                            color = SunsetColors.TextSecondary
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(26.dp))
                        Text(
                            text = "에마 선생님이 부를 이름 (선택)",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SunsetColors.TextPrimary
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = { nameInput = it },
                            placeholder = { Text("예: Minji 또는 민지", color = SunsetColors.TextMuted) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = SunsetColors.LanternOrange,
                                unfocusedBorderColor = SunsetColors.CardBorder,
                                focusedTextColor = SunsetColors.TextPrimary,
                                unfocusedTextColor = SunsetColors.TextPrimary
                            )
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        LanternButton(
                            text = "짧은 말하기·듣기 테스트 시작",
                            onClick = {
                                answers.clear()
                                qIndex = 0
                                phase = OnboardingPhase.PLACEMENT
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "테스트 없이 1단계부터 바로 시작하기",
                            fontSize = 13.sp,
                            color = SunsetColors.TextSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    store.finishOnboarding(Stage.STAGE_1, chosenMinutes, nameInput)
                                }
                                .padding(vertical = 10.dp)
                        )
                    }
                }
            }

            OnboardingPhase.PLACEMENT -> {
                val question = questions[qIndex]
                var lastScoreText by remember(qIndex) { mutableStateOf<String?>(null) }

                fun recordAndAdvance(passed: Boolean, score: Int) {
                    store.tts.stop()
                    store.speech.stop()
                    answers.add(PlacementAnswer(question.id, question.stage, passed, score))
                    // 현재 단계의 두 문항을 모두 마쳤고 실패했다면 바로 결과로 조기 종료
                    val stageQuestions = questions.filter { it.stage == question.stage }
                    val answeredInStage = answers.filter { it.stage == question.stage }
                    val failedEarly = answeredInStage.size == stageQuestions.size &&
                        answeredInStage.count { it.passed } < stageQuestions.size

                    if (qIndex >= questions.lastIndex || failedEarly) {
                        val res = PlacementTestEngine.evaluate(questions, answers)
                        placementResult = res
                        chosenStage = res.recommendedStage
                        phase = OnboardingPhase.RESULT
                    } else {
                        qIndex++
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "시작 단계 확인 · ${question.stage}단계",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = SunsetColors.LanternOrange
                            )
                            Text(
                                text = "${qIndex + 1} / ${questions.size}",
                                fontSize = 13.sp,
                                color = SunsetColors.TextSecondary
                            )
                        }
                        Spacer(Modifier.height(14.dp))

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            color = SunsetColors.CardBg,
                            border = BorderStroke(1.dp, SunsetColors.CardBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = if (question.type == PlacementQuestionType.LISTENING) "듣기 확인" else "말하기 확인",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SunsetColors.LanternPink
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = question.promptKo,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SunsetColors.TextPrimary,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(16.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    SpeakerIconButton(
                                        onClick = { store.tts.speak(question.audioTextEn) },
                                        size = 48.dp
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        text = "눌러서 영어 듣기",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SunsetColors.LanternOrange
                                    )
                                }

                                if (question.type == PlacementQuestionType.SPEAKING) {
                                    Spacer(Modifier.height(16.dp))
                                    Text(
                                        text = question.targetSpeechEn,
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SunsetColors.TextPrimary,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = question.translationKo,
                                        fontSize = 13.sp,
                                        color = SunsetColors.TextSecondary,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(18.dp))

                        if (question.type == PlacementQuestionType.LISTENING) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                question.optionsKo.forEachIndexed { idx, opt ->
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                val ok = idx == question.correctIndex
                                                recordAndAdvance(ok, if (ok) 100 else 0)
                                            },
                                        shape = RoundedCornerShape(14.dp),
                                        color = SunsetColors.CardBg,
                                        border = BorderStroke(1.dp, SunsetColors.CardBorder)
                                    ) {
                                        Text(
                                            text = opt,
                                            fontSize = 14.sp,
                                            color = SunsetColors.TextPrimary,
                                            modifier = Modifier.padding(16.dp)
                                        )
                                    }
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                MicSpeakButton(
                                    isListening = isListening,
                                    labelKo = "마이크 누르고 따라 말하기",
                                    onClick = {
                                        if (isListening) {
                                            store.speech.stop()
                                        } else {
                                            onRequestMicPermission { granted ->
                                                if (granted) {
                                                    store.tts.stop()
                                                    store.speech.startListening { candidates ->
                                                        val res = SpeechScorer.score(
                                                            question.targetSpeechEn,
                                                            candidates,
                                                            passThreshold = 70
                                                        )
                                                        lastScoreText = "${res.score}점 · ${res.feedbackKo}"
                                                        if (res.passed) {
                                                            recordAndAdvance(true, res.score)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                lastScoreText?.let {
                                    Text(text = it, fontSize = 13.sp, color = SunsetColors.LanternOrange)
                                }
                                speechError?.let {
                                    Text(text = it, fontSize = 12.sp, color = SunsetColors.WarningCoral)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable { recordAndAdvance(false, 0) },
                                        shape = RoundedCornerShape(12.dp),
                                        color = SunsetColors.CardBg,
                                        border = BorderStroke(1.dp, SunsetColors.CardBorder)
                                    ) {
                                        Text(
                                            text = "조금 어려워요",
                                            fontSize = 13.sp,
                                            color = SunsetColors.TextSecondary,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(vertical = 12.dp)
                                        )
                                    }
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable { recordAndAdvance(true, 80) },
                                        shape = RoundedCornerShape(12.dp),
                                        color = SunsetColors.CardBg,
                                        border = BorderStroke(1.dp, SunsetColors.CardBorder)
                                    ) {
                                        Text(
                                            text = "말할 수 있어요 (조용한 곳)",
                                            fontSize = 12.sp,
                                            color = SunsetColors.SuccessMint,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(vertical = 12.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Text(
                        text = "여기서 테스트 끝내고 결과 보기",
                        fontSize = 13.sp,
                        color = SunsetColors.TextMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val res = PlacementTestEngine.evaluate(questions, answers)
                                placementResult = res
                                chosenStage = res.recommendedStage
                                phase = OnboardingPhase.RESULT
                            }
                            .padding(vertical = 8.dp)
                    )
                }
            }

            OnboardingPhase.RESULT -> {
                val res = placementResult
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(Modifier.height(10.dp))
                    EmmaAvatar(isSpeaking = false, size = 86.dp)
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "추천 시작 단계: ${res?.recommendedStage?.level ?: 1}단계",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = SunsetColors.LanternOrange
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = res?.summaryKo ?: "1단계 생존 회화부터 함께 시작해요!",
                        fontSize = 14.sp,
                        color = SunsetColors.TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = "원하면 다른 단계를 골라서 시작할 수도 있어요",
                        fontSize = 12.sp,
                        color = SunsetColors.TextMuted
                    )
                    Spacer(Modifier.height(10.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Stage.entries.forEach { st ->
                            val selected = st == chosenStage
                            val hasContent = store.catalog.daysForStage(st.level).isNotEmpty()
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { chosenStage = st },
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) SunsetColors.LanternOrange.copy(alpha = 0.18f) else SunsetColors.CardBg,
                                border = BorderStroke(
                                    if (selected) 2.dp else 1.dp,
                                    if (selected) SunsetColors.LanternOrange else SunsetColors.CardBorder
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${st.level}단계",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) SunsetColors.LanternOrange else SunsetColors.TextPrimary
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = st.titleKo,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = SunsetColors.TextPrimary
                                        )
                                        Text(
                                            text = if (hasContent) st.descriptionKo else "${st.descriptionKo} (준비 중 · 1단계로 연습)",
                                            fontSize = 11.sp,
                                            color = SunsetColors.TextSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(22.dp))
                    LanternButton(
                        text = "EnglishRoad 시작하기",
                        onClick = { store.finishOnboarding(chosenStage, chosenMinutes, nameInput) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
