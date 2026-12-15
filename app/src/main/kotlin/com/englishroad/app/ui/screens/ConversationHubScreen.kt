package com.englishroad.app.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.englishroad.app.state.AppStore
import com.englishroad.app.state.BottomTab
import com.englishroad.app.ui.components.EmmaAvatar
import com.englishroad.app.ui.theme.SunsetColors
import com.englishroad.core.content.ContentCatalog
import com.englishroad.core.planner.DayStep

/**
 * 회화 탭: 에마 선생님과 상황 역할극 & 자유 대화
 */
@Composable
fun ConversationHubScreen(store: AppStore) {
    val isSpeaking by store.tts.isSpeaking.collectAsState()
    val speakingText by store.tts.speakingText.collectAsState()
    var nameDraft by remember(store.userName) { mutableStateOf(store.userName) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 에마 선생님 카드
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = SunsetColors.CardBg,
            border = BorderStroke(1.dp, SunsetColors.CardBorder)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    EmmaAvatar(
                        isSpeaking = isSpeaking,
                        speakingText = speakingText,
                        size = 66.dp,
                        modifier = Modifier.clickable {
                            store.tts.speak("Hi! Pick any situation or topic and let's talk in English!")
                        }
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "에마 선생님과 영어 회화",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = SunsetColors.TextPrimary
                        )
                        Text(
                            text = if (store.aiConfig.isConfigured)
                                "${store.aiConfig.provider.labelKo} 연결됨 · ${store.currentStage.level}단계 맞춤 회화"
                            else "설정에서 API 키를 넣으면 AI 회화가 열려요",
                            fontSize = 12.sp,
                            color = if (store.aiConfig.isConfigured) SunsetColors.SuccessMint else SunsetColors.LanternOrange
                        )
                    }
                }

                if (!store.aiConfig.isConfigured) {
                    TextButton(onClick = { store.selectedTab = BottomTab.SETTINGS }) {
                        Text("설정 > AI 대화 키 입력하러 가기 ▶", color = SunsetColors.LanternOrange, fontSize = 13.sp)
                    }
                }

                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = {
                        nameDraft = it
                        store.updateUserName(it)
                    },
                    label = { Text("에마가 부를 내 이름 (비우면 대화에서 물어봐요)", fontSize = 11.sp, color = SunsetColors.TextMuted) },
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
        }

        // 자유 대화 주제
        Text(
            text = "자유 대화 주제",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = SunsetColors.TextPrimary
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ContentCatalog.defaultFreeTalkTopics.forEach { topic ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { store.openFreeTalk(topic) },
                    shape = RoundedCornerShape(16.dp),
                    color = SunsetColors.CardBg,
                    border = BorderStroke(1.dp, SunsetColors.CardBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = topic.titleKo,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = SunsetColors.TextPrimary
                            )
                            Text(
                                text = topic.subtitleKo,
                                fontSize = 12.sp,
                                color = SunsetColors.TextSecondary
                            )
                        }
                        Text("시작 ▶", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = SunsetColors.LanternOrange)
                    }
                }
            }
        }

        // 1단계 상황 역할극 10선
        Text(
            text = "상황별 역할극 (오늘의 표현 연습)",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = SunsetColors.TextPrimary
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            store.catalog.allDays.forEach { day ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { store.openStep(day, DayStep.AI_ROLEPLAY) },
                    shape = RoundedCornerShape(16.dp),
                    color = SunsetColors.CardBg,
                    border = BorderStroke(1.dp, SunsetColors.CardBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Day ${day.dayNumber} · ${day.titleKo}",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = SunsetColors.TextPrimary
                            )
                            Text(
                                text = day.aiRoleplay.scenarioKo,
                                fontSize = 12.sp,
                                color = SunsetColors.TextSecondary
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text("역할극 ▶", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = SunsetColors.LanternPink)
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
    }
}
