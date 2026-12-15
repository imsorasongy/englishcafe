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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.englishroad.app.state.AppStore
import com.englishroad.app.ui.components.EmmaAvatar
import com.englishroad.app.ui.components.LanternButton
import com.englishroad.app.ui.components.LineIconType
import com.englishroad.app.ui.components.StoneRoadStages
import com.englishroad.app.ui.components.SunsetLineIcon
import com.englishroad.app.ui.theme.SunsetColors
import com.englishroad.core.planner.DayStep

/**
 * 홈(오늘) 화면 — 스크롤 없이 한 화면에 깔끔하게 들어오도록 구성
 */
@Composable
fun TodayScreen(store: AppStore) {
    val plan = store.todayPlan
    val dayPack = plan.dayPack
    val stats = store.learningStats
    val isSpeaking by store.tts.isSpeaking.collectAsState()
    val speakingText by store.tts.speakingText.collectAsState()
    var showDayPicker by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // 1. 상단 에마 배너 + 오늘의 상황
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = SunsetColors.CardBg.copy(alpha = 0.95f),
            border = BorderStroke(1.dp, SunsetColors.CardBorder)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                Color(0xFF2E356B),
                                Color(0xFF3E356C),
                                Color(0xFF533A6B)
                            )
                        )
                    )
                    .padding(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    EmmaAvatar(
                        isSpeaking = isSpeaking,
                        speakingText = speakingText,
                        size = 64.dp,
                        modifier = Modifier.clickable {
                            store.tts.speak("Hi! Today's topic is ${dayPack.titleEn}. Let's practice together!")
                        }
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(SunsetColors.LanternOrange.copy(alpha = 0.22f))
                                    .clickable { showDayPicker = true }
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "Day ${dayPack.dayNumber} ▾",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SunsetColors.LanternOrange
                                )
                            }
                            Text(
                                text = "${stats.streakDays}일 연속 · ${plan.studyMinutes.labelKo}",
                                fontSize = 11.sp,
                                color = SunsetColors.TextSecondary
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = dayPack.titleKo,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = SunsetColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = dayPack.titleEn,
                            fontSize = 12.sp,
                            color = SunsetColors.LanternPink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 2. 돌길 위 "나의 영어 길" (1~5단계)
        StoneRoadStages(
            currentStage = store.currentStage,
            onStageTap = { stage -> store.updateStage(stage) }
        )

        // 3. 오늘의 하루 묶음 6단계 (2x3 아이콘 그리드 — 한눈에 들어옴)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "오늘의 6단계 흐름",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = SunsetColors.TextSecondary
                )
                Text(
                    text = "${plan.completedSteps.size} / 6 완료",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SunsetColors.LanternOrange
                )
            }

            val topRow = listOf(DayStep.REVIEW, DayStep.DIALOGUE_LISTEN, DayStep.EXPRESSIONS_GRAMMAR)
            val bottomRow = listOf(DayStep.DIALOGUE_PRACTICE, DayStep.AI_ROLEPLAY, DayStep.SHORT_READING)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                topRow.forEach { step ->
                    StepTileCard(
                        step = step,
                        isDone = step in plan.completedSteps,
                        isNext = step == plan.nextStep,
                        badgeText = when (step) {
                            DayStep.REVIEW -> if (plan.reviewCards.isEmpty()) "없음" else "${plan.reviewCards.size}장"
                            DayStep.DIALOGUE_LISTEN -> "${dayPack.dialogue.lines.size}줄"
                            DayStep.EXPRESSIONS_GRAMMAR -> "${if (plan.includeExtraExpressions) dayPack.allExpressions.size else dayPack.expressions.size}표현"
                            else -> ""
                        },
                        onClick = { store.openStep(dayPack, step) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                bottomRow.forEach { step ->
                    StepTileCard(
                        step = step,
                        isDone = step in plan.completedSteps,
                        isNext = step == plan.nextStep,
                        badgeText = when (step) {
                            DayStep.DIALOGUE_PRACTICE -> "섀도잉·역할"
                            DayStep.AI_ROLEPLAY -> "${plan.aiMaxTurns}턴"
                            DayStep.SHORT_READING -> if (plan.recommendReading) "선택" else "가볍게"
                            else -> ""
                        },
                        onClick = { store.openStep(dayPack, step) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 4. 하단 바로 시작 CTA 버튼
        LanternButton(
            text = "${plan.nextStep.order}. ${plan.nextStep.titleKo} 시작하기",
            onClick = { store.openStep(dayPack, plan.nextStep) },
            modifier = Modifier.fillMaxWidth()
        )
    }

    if (showDayPicker) {
        val allDays = store.catalog.allDays
        AlertDialog(
            onDismissRequest = { showDayPicker = false },
            containerColor = SunsetColors.CardBg,
            title = {
                Text(
                    text = "공부할 하루 묶음 고르기",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = SunsetColors.TextPrimary
                )
            },
            text = {
                LazyColumn(
                    modifier = Modifier.height(320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(allDays) { day ->
                        val isCurrent = day.id == dayPack.id
                        val isCompleted = day.id in store.completedDayIds
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    store.selectActiveDay(day.id)
                                    showDayPicker = false
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isCurrent) SunsetColors.LanternOrange.copy(alpha = 0.2f)
                            else SunsetColors.NightBg,
                            border = BorderStroke(
                                1.dp,
                                if (isCurrent) SunsetColors.LanternOrange else SunsetColors.CardBorder
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Day ${day.dayNumber}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SunsetColors.LanternOrange
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = day.titleKo,
                                    fontSize = 14.sp,
                                    color = SunsetColors.TextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isCompleted) {
                                    Text("완료", fontSize = 11.sp, color = SunsetColors.SuccessMint)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDayPicker = false }) {
                    Text("닫기", color = SunsetColors.LanternOrange)
                }
            }
        )
    }
}

@Composable
private fun StepTileCard(
    step: DayStep,
    isDone: Boolean,
    isNext: Boolean,
    badgeText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val iconType = when (step) {
        DayStep.REVIEW -> LineIconType.REVIEW
        DayStep.DIALOGUE_LISTEN -> LineIconType.HEADPHONES
        DayStep.EXPRESSIONS_GRAMMAR -> LineIconType.CARDS
        DayStep.DIALOGUE_PRACTICE -> LineIconType.ROLEPLAY
        DayStep.AI_ROLEPLAY -> LineIconType.CHAT
        DayStep.SHORT_READING -> LineIconType.BOOK
    }

    val borderBrush = if (isNext) SunsetColors.LanternBrush
    else Brush.linearGradient(
        listOf(
            if (isDone) SunsetColors.SuccessMint.copy(alpha = 0.6f) else SunsetColors.CardBorder,
            if (isDone) SunsetColors.SuccessMint.copy(alpha = 0.6f) else SunsetColors.CardBorder
        )
    )

    Box(
        modifier = modifier
            .height(94.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (isNext) SunsetColors.CardBgElevated else SunsetColors.CardBg.copy(alpha = 0.92f)
            )
            .border(
                width = if (isNext) 1.8.dp else 1.dp,
                brush = borderBrush,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 9.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${step.order}",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isNext) SunsetColors.LanternOrange else SunsetColors.TextMuted
                )
                if (isDone) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(SunsetColors.SuccessMint.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        SunsetLineIcon(LineIconType.CHECK, SunsetColors.SuccessMint, size = 11.dp)
                    }
                } else {
                    Text(
                        text = badgeText,
                        fontSize = 10.sp,
                        color = if (isNext) SunsetColors.LanternPink else SunsetColors.TextMuted,
                        maxLines = 1
                    )
                }
            }

            SunsetLineIcon(
                type = iconType,
                tint = when {
                    isNext -> SunsetColors.LanternOrange
                    isDone -> SunsetColors.SuccessMint
                    else -> SunsetColors.TextPrimary
                },
                size = 24.dp
            )

            Text(
                text = step.shortTitleKo,
                fontSize = 12.sp,
                fontWeight = if (isNext) FontWeight.Bold else FontWeight.SemiBold,
                color = if (isNext) SunsetColors.LanternOrange else SunsetColors.TextPrimary,
                maxLines = 1
            )
        }
    }
}
