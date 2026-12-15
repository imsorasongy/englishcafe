package com.englishroad.app.ui.screens

import kotlinx.coroutines.launch
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.englishroad.app.state.AppStore
import com.englishroad.app.ui.components.LanternButton
import com.englishroad.app.ui.theme.SunsetColors
import com.englishroad.core.ai.AiConfig
import com.englishroad.core.ai.AiProvider
import com.englishroad.core.model.Stage
import com.englishroad.core.planner.StudyMinutes

@Composable
fun SettingsScreen(store: AppStore) {
    var provider by remember(store.aiConfig) { mutableStateOf(store.aiConfig.provider) }
    var apiKey by remember(store.aiConfig) { mutableStateOf(store.aiConfig.apiKey) }
    var baseUrl by remember(store.aiConfig) { mutableStateOf(store.aiConfig.baseUrl) }
    var model by remember(store.aiConfig) { mutableStateOf(store.aiConfig.model) }
    var showKey by remember { mutableStateOf(false) }
    var savedNotice by remember { mutableStateOf<String?>(null) }
    var showResetConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "설정",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = SunsetColors.TextPrimary
        )

        // 하루 공부 시간
        SettingsCard(title = "하루 공부 시간 (복습량 · AI 대화 길이 조절)") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StudyMinutes.entries.forEach { item ->
                    val selected = store.studyMinutes == item
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { store.updateStudyMinutes(item) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) SunsetColors.LanternOrange.copy(alpha = 0.22f) else SunsetColors.NightBg,
                        border = BorderStroke(1.dp, if (selected) SunsetColors.LanternOrange else SunsetColors.CardBorder)
                    ) {
                        Text(
                            text = item.labelKo,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) SunsetColors.LanternOrange else SunsetColors.TextSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 10.dp)
                        )
                    }
                }
            }
        }

        // 학습 단계
        SettingsCard(title = "학습 단계") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Stage.entries.forEach { st ->
                    val selected = store.currentStage == st
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { store.updateStage(st) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) SunsetColors.LanternOrange.copy(alpha = 0.22f) else SunsetColors.NightBg,
                        border = BorderStroke(1.dp, if (selected) SunsetColors.LanternOrange else SunsetColors.CardBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "${st.level}단계",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) SunsetColors.LanternOrange else SunsetColors.TextPrimary
                            )
                            Text(
                                text = st.shortTitleKo,
                                fontSize = 10.sp,
                                color = SunsetColors.TextSecondary
                            )
                        }
                    }
                }
            }
        }

        // 음성 속도 & TTS
        SettingsCard(title = "영어 음성 속도 (${"%.2f".format(store.speechRate)}x)") {
            Slider(
                value = store.speechRate,
                onValueChange = { store.updateSpeechRate(it) },
                valueRange = 0.70f..1.25f,
                colors = SliderDefaults.colors(
                    thumbColor = SunsetColors.LanternOrange,
                    activeTrackColor = SunsetColors.LanternOrange
                )
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(onClick = { store.tts.speak("Hello! Let's practice English together today.") }) {
                    Text("테스트 듣기 ▶", color = SunsetColors.LanternOrange)
                }
                TextButton(onClick = { store.tts.openTtsInstallSettings() }) {
                    Text("음성 데이터 설치", color = SunsetColors.SoftSky)
                }
            }
        }

        // AI 대화 연결 (사용자 API 키 직접 입력, 폰 안에만 저장)
        SettingsCard(title = "AI 선생님 대화 연결 (API 키는 폰 안에만 저장)") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AiProvider.entries.forEach { p ->
                    val selected = provider == p
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                provider = p
                                baseUrl = p.defaultBaseUrl
                                model = p.defaultModel
                                savedNotice = null
                            },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) SunsetColors.LanternPink.copy(alpha = 0.22f) else SunsetColors.NightBg,
                        border = BorderStroke(1.dp, if (selected) SunsetColors.LanternPink else SunsetColors.CardBorder)
                    ) {
                        Text(
                            text = when (p) {
                                AiProvider.GEMINI -> "Gemini"
                                AiProvider.CLAUDE -> "Claude"
                                AiProvider.OPENAI_COMPAT -> "OpenAI형식"
                                AiProvider.PHONE -> "폰 AI"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) SunsetColors.LanternPink else SunsetColors.TextSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 10.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            if (provider == AiProvider.PHONE) {
                PhoneAiPanel()
            } else {
            OutlinedTextField(
                value = apiKey,
                onValueChange = {
                    apiKey = it
                    savedNotice = null
                },
                label = { Text("API 키", fontSize = 12.sp, color = SunsetColors.TextMuted) },
                placeholder = { Text("본인의 API 키를 붙여 넣으세요", fontSize = 12.sp, color = SunsetColors.TextMuted) },
                singleLine = true,
                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    Text(
                        text = if (showKey) "숨김" else "보기",
                        fontSize = 11.sp,
                        color = SunsetColors.LanternOrange,
                        modifier = Modifier
                            .clickable { showKey = !showKey }
                            .padding(end = 10.dp)
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = SunsetColors.LanternOrange,
                    unfocusedBorderColor = SunsetColors.CardBorder,
                    focusedTextColor = SunsetColors.TextPrimary,
                    unfocusedTextColor = SunsetColors.TextPrimary
                )
            )

            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = model,
                onValueChange = { model = it },
                label = { Text("모델 이름", fontSize = 12.sp, color = SunsetColors.TextMuted) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = SunsetColors.LanternOrange,
                    unfocusedBorderColor = SunsetColors.CardBorder,
                    focusedTextColor = SunsetColors.TextPrimary,
                    unfocusedTextColor = SunsetColors.TextPrimary
                )
            )

            if (provider == AiProvider.OPENAI_COMPAT) {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    label = { Text("API 주소 (chat/completions)", fontSize = 12.sp, color = SunsetColors.TextMuted) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SunsetColors.LanternOrange,
                        unfocusedBorderColor = SunsetColors.CardBorder,
                        focusedTextColor = SunsetColors.TextPrimary,
                        unfocusedTextColor = SunsetColors.TextPrimary
                    )
                )
            }

            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LanternButton(
                    text = "AI 설정 저장",
                    onClick = {
                        store.updateAiConfig(
                            AiConfig(
                                provider = provider,
                                apiKey = apiKey.trim(),
                                baseUrl = baseUrl.trim().ifBlank { provider.defaultBaseUrl },
                                model = model.trim().ifBlank { provider.defaultModel }
                            )
                        )
                        savedNotice = "폰 내부에 안전하게 저장했어요."
                    },
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = {
                        apiKey = ""
                        store.updateAiConfig(AiConfig(provider = provider, apiKey = "", baseUrl = provider.defaultBaseUrl, model = provider.defaultModel))
                        savedNotice = "저장된 API 키를 지웠어요."
                    }
                ) {
                    Text("키 지우기", color = SunsetColors.WarningCoral, fontSize = 12.sp)
                }
            }
            savedNotice?.let {
                Spacer(Modifier.height(4.dp))
                Text(text = it, fontSize = 12.sp, color = SunsetColors.SuccessMint)
            }
        }

        // 기타 관리
        SettingsCard(title = "테스트 및 기록 관리") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(onClick = { store.restartOnboarding() }) {
                    Text("레벨 테스트 다시 보기", color = SunsetColors.LanternOrange)
                }
                TextButton(onClick = { showResetConfirm = true }) {
                    Text("학습 기록 지우기", color = SunsetColors.WarningCoral)
                }
            }
        }

        Text(
            text = "잉글리시 카페 · 모든 학습 기록은 기기 안에만 저장됩니다.",
            fontSize = 11.sp,
            color = SunsetColors.TextMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp)
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = SunsetColors.CardBg,
            title = { Text("학습 기록을 모두 지울까요?", color = SunsetColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "복습 카드, 완료한 하루 묶음, 통계와 배지가 모두 초기화됩니다. (AI API 키는 유지됩니다.)",
                    color = SunsetColors.TextSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        store.resetAllProgress()
                        showResetConfirm = false
                    }
                ) {
                    Text("지우기", color = SunsetColors.WarningCoral)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text("취소", color = SunsetColors.TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = SunsetColors.CardBg,
        border = BorderStroke(1.dp, SunsetColors.CardBorder)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = SunsetColors.TextPrimary
            )
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}


/** 폰 AI(Gemini Nano) 상태 확인·모델 받기·시험해 보기 (니혼고로드와 같은 방식) */
@Composable
private fun PhoneAiPanel() {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var state by remember { mutableStateOf(com.englishroad.app.ai.PhoneAi.State.CHECKING) }
    var name by remember { mutableStateOf("") }
    var got by remember { mutableStateOf(0L) }
    var msg by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var busy by remember { mutableStateOf(false) }
    suspend fun recheck() {
        state = com.englishroad.app.ai.PhoneAi.state()
        if (state == com.englishroad.app.ai.PhoneAi.State.READY) name = com.englishroad.app.ai.PhoneAi.modelName()
    }
    androidx.compose.runtime.LaunchedEffect(Unit) { recheck() }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("폰 안의 구글 AI(Gemini Nano)로 에마와 대화해요. 키·인터넷이 필요 없고 대화가 폰 밖으로 나가지 않아요. 최신 폰(갤럭시 S25, 픽셀 9 이상 등)만 되고, 큰 AI보다 대답이 단순할 수 있어요.", fontSize = 12.sp, color = SunsetColors.TextSecondary, lineHeight = 17.sp)
        when (state) {
            com.englishroad.app.ai.PhoneAi.State.CHECKING -> Text("이 폰에서 되는지 확인하는 중…", fontSize = 13.sp, color = SunsetColors.TextPrimary)
            com.englishroad.app.ai.PhoneAi.State.UNAVAILABLE -> {
                val core = remember { com.englishroad.app.ai.PhoneAi.aicoreVersion(ctx) }
                Text("지금은 폰 AI를 쓸 수 없어요.", fontSize = 13.sp, color = SunsetColors.WarningCoral)
                Text(
                    if (core == null) "구글 AICore 앱이 없어요. Play 스토어에서 'AICore'를 설치하거나 업데이트해 주세요."
                    else "AICore 앱은 있어요(버전 $core). 막 설치·업데이트했다면 와이파이와 충전기를 연결한 채 잠시 뒤 다시 확인해 주세요.",
                    fontSize = 12.5.sp, color = SunsetColors.TextPrimary, lineHeight = 17.sp
                )
                Text("폰: ${android.os.Build.MODEL} · 안드로이드 ${android.os.Build.VERSION.RELEASE} · ${com.englishroad.app.ai.PhoneAi.lastCheck}", fontSize = 11.sp, color = SunsetColors.TextMuted)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = {
                        val id = com.englishroad.app.ai.PhoneAi.AICORE
                        try {
                            ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("market://details?id=$id")).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                        } catch (_: android.content.ActivityNotFoundException) {
                            ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://play.google.com/store/apps/details?id=$id")).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                    }) { Text("AICore 업데이트", color = SunsetColors.LanternOrange, fontSize = 13.sp) }
                    TextButton(onClick = {
                        state = com.englishroad.app.ai.PhoneAi.State.CHECKING
                        scope.launch { recheck() }
                    }) { Text("다시 확인", color = SunsetColors.LanternOrange, fontSize = 13.sp) }
                }
            }
            com.englishroad.app.ai.PhoneAi.State.DOWNLOADABLE -> {
                Text("이 폰에서 쓸 수 있어요. 처음 한 번 구글 AI 모델을 받아야 해요(앱 크기는 늘지 않아요).", fontSize = 13.sp, color = SunsetColors.TextPrimary)
                LanternButton(text = "폰 AI 받기", onClick = {
                    state = com.englishroad.app.ai.PhoneAi.State.DOWNLOADING
                    scope.launch {
                        try {
                            com.englishroad.app.ai.PhoneAi.download().collect { s ->
                                when (s) {
                                    is com.google.mlkit.genai.common.DownloadStatus.DownloadProgress -> got = s.totalBytesDownloaded
                                    is com.google.mlkit.genai.common.DownloadStatus.DownloadFailed -> msg = false to "받지 못했어요: ${s.e.message ?: ""}"
                                    else -> {}
                                }
                            }
                        } catch (e: Throwable) {
                            msg = false to "받지 못했어요: ${e.message ?: ""}"
                        }
                        recheck()
                    }
                }, modifier = Modifier.fillMaxWidth())
            }
            com.englishroad.app.ai.PhoneAi.State.DOWNLOADING -> Text(
                if (got > 0) "받는 중… ${got / 1_000_000}MB" else "받는 중… (와이파이에서 몇 분 걸릴 수 있어요)", fontSize = 13.sp, color = SunsetColors.TextPrimary
            )
            com.englishroad.app.ai.PhoneAi.State.READY -> {
                Text("✓ 이 폰에서 바로 쓸 수 있어요" + if (name.isNotBlank()) " ($name)" else "", fontSize = 13.sp, color = SunsetColors.SuccessMint)
                LanternButton(text = if (busy) "에마가 생각하는 중…" else "시험해 보기", onClick = {
                    if (busy) return@LanternButton
                    busy = true; msg = null
                    scope.launch {
                        try {
                            val t0 = System.currentTimeMillis()
                            val r = com.englishroad.app.ai.PhoneAi.send(
                                "You are Emma, a friendly English teacher. Reply in 1-2 short English sentences, then add a Korean translation on a new line.",
                                emptyList(), "Hi Emma! How are you today?"
                            )
                            val sec = (System.currentTimeMillis() - t0) / 100 / 10f
                            msg = true to "$r\n(${sec}초 걸림)"
                        } catch (e: Throwable) {
                            msg = false to (e.message ?: "대답을 받지 못했어요.")
                        } finally { busy = false }
                    }
                }, modifier = Modifier.fillMaxWidth())
            }
        }
        msg?.let { (ok, m) -> Text(m, color = if (ok) SunsetColors.TextPrimary else SunsetColors.WarningCoral, fontSize = 13.sp) }
    }
}
