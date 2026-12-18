package com.englishroad.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.englishroad.app.state.AppStore
import com.englishroad.app.ui.components.BadgeCollectionScreen
import com.englishroad.app.ui.components.CafeImage
import com.englishroad.app.ui.components.badgeImage
import com.englishroad.app.ui.components.levelImage
import com.englishroad.app.ui.theme.SunsetColors
import com.englishroad.core.stats.BadgeId
import com.englishroad.core.stats.CafeLevel

/** 통계: 카페 레벨, 숫자 4개, 최근 14일, 단계 진도, 배지 — 한 화면에 */
@Composable
fun StatsScreen(store: AppStore) {
    val stats = store.learningStats
    val unlocked = stats.badges.filter { it.unlocked }.map { it.id }.toSet()

    if (store.showBadgeCollection) {
        BadgeCollectionScreen(unlocked = unlocked, level = stats.level, onBack = { store.showBadgeCollection = false })
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(androidx.compose.foundation.rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Text("통계", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = SunsetColors.TextPrimary)
        WeakStatsCard(store)

        // 1. 카페 레벨 카드
        val next = CafeLevel.nextThreshold(stats.level)
        val start = CafeLevel.thresholds[stats.level - 1]
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(SunsetColors.Espresso)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CafeImage(levelImage(stats.level), Modifier.size(60.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Lv.${stats.level}", fontSize = 11.sp, color = Color(0xFFE8CDB0))
                Text(stats.levelTitleKo, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFFF4E6))
                Spacer(Modifier.height(5.dp))
                val frac = if (next == null) 1f else ((stats.xp - start).toFloat() / (next - start)).coerceIn(0f, 1f)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF5A4434))
                ) {
                    Box(Modifier.fillMaxWidth(frac).fillMaxHeight().background(SunsetColors.LanternBrush))
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (next == null) "${stats.xp} XP · 최고 레벨!" else "${stats.xp} / $next XP · 다음: ${CafeLevel.titleOf(stats.level + 1)}",
                    fontSize = 11.sp,
                    color = Color(0xFFE8CDB0)
                )
            }
        }

        // 2. 숫자 4개
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Kpi(badgeImage(BadgeId.STREAK_7), "${stats.streakDays}일", "연속", Modifier.weight(1f))
            Kpi(badgeImage(BadgeId.SPOKEN_100), "${stats.totalSpokenSentences}", "말한 문장", Modifier.weight(1f))
            Kpi(badgeImage(BadgeId.EXPRESSIONS_25), "${stats.learnedExpressionCount}", "익힌 표현", Modifier.weight(1f))
            Kpi(badgeImage(BadgeId.AI_FIRST), "${stats.totalAiSessions}회", "에마와 대화", Modifier.weight(1f))
        }

        // 3. 최근 14일
        CafeCard {
            val avg = stats.last14Days.map { it.minutesStudied }.average().toInt()
            CardHead("최근 14일", "하루 평균 ${avg}분")
            val maxMin = maxOf(30, stats.last14Days.maxOfOrNull { it.minutesStudied } ?: 0)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                stats.last14Days.forEachIndexed { i, d ->
                    val isToday = i == stats.last14Days.lastIndex
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight((d.minutesStudied.toFloat() / maxMin).coerceIn(0.05f, 1f))
                            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                            .background(
                                if (isToday) Brush.verticalGradient(listOf(Color(0xFFE3A35A), Color(0xFFC26B3A)))
                                else Brush.verticalGradient(listOf(Color(0xFFD9B48C), Color(0xFFB88A62)))
                            )
                    )
                }
            }
        }

        // 4. 단계 진도
        CafeCard {
            CardHead("단계 진도", "")
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                stats.stageProgress.forEach { p ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(46.dp)) {
                            Canvas(Modifier.size(46.dp)) {
                                val sw = 4.5.dp.toPx()
                                val inset = sw / 2
                                drawArc(Color(0xFFEAD9C4), 0f, 360f, false, topLeft = Offset(inset, inset), size = Size(size.width - sw, size.height - sw), style = Stroke(sw))
                                drawArc(Color(0xFFC26B3A), -90f, 360f * p.fraction, false, topLeft = Offset(inset, inset), size = Size(size.width - sw, size.height - sw), style = Stroke(sw, cap = StrokeCap.Round))
                            }
                            Text("${(p.fraction * 100).toInt()}%", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = SunsetColors.TextPrimary)
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(p.stage.shortTitleKo, fontSize = 11.sp, color = SunsetColors.TextSecondary)
                    }
                }
            }
        }

        // 5. 배지
        CafeCard(Modifier.clickable { store.showBadgeCollection = true }) {
            CardHead("배지", "${unlocked.size} / ${BadgeId.entries.size} · 모두 보기 ›")
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                val got = BadgeId.entries.filter { it in unlocked }.take(5)
                got.forEach { CafeImage(badgeImage(it), Modifier.size(46.dp)) }
                repeat(6 - got.size) {
                    Box(
                        Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFF0E2D0)),
                        contentAlignment = Alignment.Center
                    ) { Text("🔒", fontSize = 15.sp) }
                }
            }
        }
    }
}

@Composable
private fun Kpi(icon: Int, value: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(SunsetColors.CardBg)
            .border(1.dp, SunsetColors.CardBorder, RoundedCornerShape(14.dp))
            .padding(vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CafeImage(icon, Modifier.size(32.dp))
        Text(value, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = SunsetColors.TextPrimary, maxLines = 1)
        Text(label, fontSize = 10.5.sp, color = SunsetColors.TextMuted, maxLines = 1)
    }
}

@Composable
private fun CafeCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SunsetColors.CardBg)
            .border(1.dp, SunsetColors.CardBorder, RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) { content() }
}

@Composable
private fun CardHead(title: String, note: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 7.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = SunsetColors.TextPrimary)
        if (note.isNotEmpty()) Text(note, fontSize = 11.sp, color = SunsetColors.TextMuted)
    }
}
