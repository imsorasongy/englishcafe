package com.englishroad.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.englishroad.app.state.AppStore
import com.englishroad.app.ui.theme.SunsetColors
import kotlin.math.max

@Composable
fun StatsScreen(store: AppStore) {
    val stats = store.learningStats

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "나의 학습 통계",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = SunsetColors.TextPrimary
        )

        // 핵심 지표 4칸 (2x2)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatSummaryTile("연속 학습", "${stats.streakDays}일", SunsetColors.LanternOrange, Modifier.weight(1f))
            StatSummaryTile("총 공부 시간", "${stats.totalMinutes}분", SunsetColors.LanternPink, Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatSummaryTile("말한 문장", "${stats.totalSpokenSentences}문장", SunsetColors.SuccessMint, Modifier.weight(1f))
            StatSummaryTile("익힌 표현", "${stats.learnedExpressionCount}개", SunsetColors.SoftSky, Modifier.weight(1f))
        }

        // 최근 14일 막대 그래프
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = SunsetColors.CardBg,
            border = BorderStroke(1.dp, SunsetColors.CardBorder)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "최근 14일 공부 시간",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = SunsetColors.TextPrimary
                    )
                    Text(
                        text = "단위: 분",
                        fontSize = 11.sp,
                        color = SunsetColors.TextMuted
                    )
                }
                Spacer(Modifier.height(14.dp))
                val maxMin = max(30, stats.last14Days.maxOfOrNull { it.minutesStudied } ?: 30)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                ) {
                    val count = stats.last14Days.size.coerceAtLeast(1)
                    val slotW = size.width / count
                    val barW = slotW * 0.56f
                    val baseY = size.height - 8f

                    // 바닥 기준선
                    drawLine(
                        color = SunsetColors.CardBorder,
                        start = Offset(0f, baseY),
                        end = Offset(size.width, baseY),
                        strokeWidth = 2f
                    )

                    stats.last14Days.forEachIndexed { idx, dayBar ->
                        val ratio = (dayBar.minutesStudied.toFloat() / maxMin.toFloat()).coerceIn(0f, 1f)
                        val barH = max(6f, (baseY - 10f) * ratio)
                        val x = idx * slotW + (slotW - barW) / 2f
                        drawRoundRect(
                            brush = if (dayBar.minutesStudied > 0) Brush.verticalGradient(
                                listOf(SunsetColors.LanternOrange, SunsetColors.LanternPink)
                            ) else Brush.verticalGradient(
                                listOf(SunsetColors.CardBgElevated, SunsetColors.CardBgElevated)
                            ),
                            topLeft = Offset(x, baseY - barH),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(6f, 6f)
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("14일 전", fontSize = 10.sp, color = SunsetColors.TextMuted)
                    Text("7일 전", fontSize = 10.sp, color = SunsetColors.TextMuted)
                    Text("오늘", fontSize = 10.sp, color = SunsetColors.LanternOrange)
                }
            }
        }

        // 단계별 진도
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = SunsetColors.CardBg,
            border = BorderStroke(1.dp, SunsetColors.CardBorder)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "단계별 진도",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = SunsetColors.TextPrimary
                )
                stats.stageProgress.forEach { sp ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${sp.stage.level}단계 · ${sp.stage.titleKo}",
                                fontSize = 13.sp,
                                color = SunsetColors.TextPrimary
                            )
                            Text(
                                text = if (sp.totalDays > 0) "${sp.completedDays} / ${sp.totalDays}일" else "준비 중",
                                fontSize = 12.sp,
                                color = if (sp.totalDays > 0) SunsetColors.LanternOrange else SunsetColors.TextMuted
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(SunsetColors.NightBg)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(sp.fraction)
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(SunsetColors.LanternBrush)
                            )
                        }
                    }
                }
            }
        }

        // 배지
        Text(
            text = "배지 (${stats.badges.count { it.unlocked }} / ${stats.badges.size})",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = SunsetColors.TextPrimary
        )

        stats.badges.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { badge ->
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        color = if (badge.unlocked) SunsetColors.LanternOrange.copy(alpha = 0.16f) else SunsetColors.CardBg,
                        border = BorderStroke(
                            1.dp,
                            if (badge.unlocked) SunsetColors.LanternOrange else SunsetColors.CardBorder
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (badge.unlocked) "★" else "☆",
                                fontSize = 20.sp,
                                color = if (badge.unlocked) SunsetColors.LanternOrange else SunsetColors.TextMuted
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = badge.id.titleKo,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (badge.unlocked) SunsetColors.TextPrimary else SunsetColors.TextMuted,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = badge.id.descriptionKo,
                                fontSize = 11.sp,
                                color = SunsetColors.TextSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun StatSummaryTile(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = SunsetColors.CardBg,
        border = BorderStroke(1.dp, SunsetColors.CardBorder)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(text = label, fontSize = 12.sp, color = SunsetColors.TextSecondary)
            Spacer(Modifier.height(4.dp))
            Text(text = value, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = accent)
        }
    }
}
