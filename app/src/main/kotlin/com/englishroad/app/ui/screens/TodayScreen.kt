package com.englishroad.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.englishroad.app.R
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

    val doneCount = plan.completedSteps.size
    val (bubbleEn, bubbleKo) = when {
        doneCount == 0 -> "Ready for a coffee chat?" to "커피 한잔하며 이야기해요!"
        doneCount >= 6 -> "See you tomorrow!" to "오늘 공부 끝, 내일 또 만나요!"
        else -> "You're doing great!" to "잘하고 있어요, 조금만 더!"
    }
    val today = remember { java.time.LocalDate.now() }

    Column(modifier = Modifier.fillMaxSize()) {
        // 1. 카페 카운터 그림 + 에마 + 오늘의 메뉴
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(228.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.cafe_counter),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = BiasAlignment(0.5f, 0f),
                modifier = Modifier.fillMaxSize()
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            0f to SunsetColors.NightBg,
                            0.38f to SunsetColors.NightBg.copy(alpha = 0.85f),
                            0.7f to Color.Transparent
                        )
                    )
            )
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .align(Alignment.BottomCenter)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, SunsetColors.NightBg)))
            )
            com.englishroad.app.ui.components.EmmaFigure(
                isSpeaking = isSpeaking,
                speakingText = speakingText,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 34.dp)
                    .size(220.dp)
                    .clickable {
                        store.tts.speak("Hi! Today's topic is ${dayPack.titleEn}. Let's talk together!")
                    }
            )
            Column(
                modifier = Modifier
                    .padding(start = 18.dp, top = 22.dp)
                    .width(212.dp)
            ) {
                Text(
                    text = "${today.monthValue}월 ${today.dayOfMonth}일 · 🔥 ${stats.streakDays}일째",
                    fontSize = 12.sp,
                    color = SunsetColors.TextSecondary
                )
                Text(
                    text = "오늘의 메뉴",
                    fontSize = 23.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = SunsetColors.TextPrimary
                )
                Text(
                    text = "Day ${dayPack.dayNumber} · ${dayPack.titleKo} ▾",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = SunsetColors.LanternOrange,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable { showDayPicker = true }
                )
                Spacer(Modifier.height(12.dp))
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp, 14.dp, 14.dp, 4.dp))
                        .background(Color.White)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(bubbleEn, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = SunsetColors.TextPrimary)
                    Text(bubbleKo, fontSize = 11.5.sp, color = SunsetColors.TextSecondary)
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 2. 진행 막대
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(9.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(SunsetColors.CardBorder)
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(doneCount / 6f)
                        .height(9.dp)
                        .background(SunsetColors.LanternBrush)
                )
            }
            Text(
                text = if (doneCount >= 6) "6 / 6 단계 · 오늘 공부 끝!" else "$doneCount / 6 단계 · ${store.currentStage.level}단계 ${store.currentStage.titleKo}",
                fontSize = 11.5.sp,
                color = SunsetColors.TextSecondary
            )

            Text("오늘 할 것", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = SunsetColors.TextPrimary)

            val rows = listOf(
                listOf(DayStep.REVIEW, DayStep.DIALOGUE_LISTEN, DayStep.EXPRESSIONS_GRAMMAR),
                listOf(DayStep.DIALOGUE_PRACTICE, DayStep.AI_ROLEPLAY, DayStep.SHORT_READING)
            )
            rows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    row.forEach { step ->
                        StepTileCard(
                            step = step,
                            isDone = step in plan.completedSteps,
                            isNext = step == plan.nextStep && doneCount < 6,
                            onClick = { store.openStep(dayPack, step) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            WeakTodayRows(store)

            Spacer(Modifier.weight(1f))
            val next = store.nextDayPack
            if (doneCount >= 6 && next != null) {
                // 오늘 Day는 끝. 더 하고 싶으면 다음 Day를 직접 시작
                LanternButton(
                    text = "다음 Day 미리 하기 ▶ Day ${next.dayNumber}",
                    onClick = { store.startNextDay() },
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                LanternButton(
                    text = if (doneCount >= 6) "오늘 공부 다시 보기" else "▶ 이어서: ${plan.nextStep.titleKo}",
                    onClick = { store.openStep(dayPack, plan.nextStep) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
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
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val icon = when (step) {
        DayStep.REVIEW -> R.drawable.ic_review
        DayStep.DIALOGUE_LISTEN -> R.drawable.ic_listen
        DayStep.EXPRESSIONS_GRAMMAR -> R.drawable.ic_expressions
        DayStep.DIALOGUE_PRACTICE -> R.drawable.ic_speak
        DayStep.AI_ROLEPLAY -> R.drawable.ic_ai
        DayStep.SHORT_READING -> R.drawable.ic_read
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(SunsetColors.CardBg)
            .border(
                width = if (isNext) 2.dp else 1.dp,
                color = if (isNext) Color(0xFFD98E4A) else SunsetColors.CardBorder,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(painter = painterResource(icon), contentDescription = null, modifier = Modifier.size(60.dp))
            Spacer(Modifier.height(3.dp))
            Text(
                text = step.shortTitleKo,
                fontSize = 11.5.sp,
                fontWeight = if (isNext) FontWeight.Bold else FontWeight.Normal,
                color = SunsetColors.TextPrimary,
                maxLines = 1
            )
        }
        if (isDone) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(SunsetColors.SuccessMint),
                contentAlignment = Alignment.Center
            ) {
                SunsetLineIcon(LineIconType.CHECK, Color.White, size = 11.dp)
            }
        }
    }
}
