package com.englishroad.app.ui.components

import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.text.withStyle
import com.englishroad.app.R
import com.englishroad.app.ui.theme.SunsetColors
import com.englishroad.core.stats.BadgeId
import com.englishroad.core.stats.CafeLevel

/** 배지 그림 */
fun badgeImage(id: BadgeId): Int = when (id) {
    BadgeId.FIRST_DAY -> R.drawable.badge_first
    BadgeId.STREAK_3 -> R.drawable.badge_streak3
    BadgeId.STREAK_7 -> R.drawable.badge_streak7
    BadgeId.STREAK_30 -> R.drawable.badge_streak30
    BadgeId.SPOKEN_20 -> R.drawable.badge_spoken20
    BadgeId.SPOKEN_100 -> R.drawable.badge_spoken100
    BadgeId.SPOKEN_500 -> R.drawable.badge_spoken500
    BadgeId.EXPRESSIONS_25 -> R.drawable.badge_expr25
    BadgeId.EXPRESSIONS_100 -> R.drawable.badge_expr100
    BadgeId.AI_FIRST -> R.drawable.badge_ai1
    BadgeId.AI_10 -> R.drawable.badge_ai10
    BadgeId.STAGE_1_CLEAR -> R.drawable.badge_stage1
}

/** 카페 레벨 그림(1~6) */
fun levelImage(level: Int): Int = when (level.coerceIn(1, 6)) {
    1 -> R.drawable.level1
    2 -> R.drawable.level2
    3 -> R.drawable.level3
    4 -> R.drawable.level4
    5 -> R.drawable.level5
    else -> R.drawable.level6
}

/** 아직 못 받은 배지·레벨은 흐린 회색 */
val LockedFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

@Composable
fun CafeImage(res: Int, modifier: Modifier = Modifier, locked: Boolean = false) {
    Image(
        painter = painterResource(res),
        contentDescription = null,
        colorFilter = if (locked) LockedFilter else null,
        alpha = if (locked) 0.35f else 1f,
        modifier = modifier
    )
}

/** 레벨업 축하 창: 박수 치는 에마 + 새 레벨 그림 */
@Composable
fun LevelUpDialog(level: Int, newBadges: List<BadgeId>, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Image(
                    painter = painterResource(R.drawable.emma_clap),
                    contentDescription = "박수 치는 에마",
                    modifier = Modifier
                        .size(230.dp)
                        .offset(y = 18.dp)
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(SunsetColors.CardBg)
                        .padding(start = 18.dp, end = 18.dp, top = 26.dp, bottom = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Text("LEVEL UP!", fontSize = 13.sp, fontWeight = FontWeight.Black, color = SunsetColors.LanternOrange, letterSpacing = 3.sp)
                    Text("Lv.$level ${CafeLevel.titleOf(level)}", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = SunsetColors.TextPrimary)
                    Text("꾸준히 말한 덕분이에요. 정말 잘했어요!", fontSize = 12.5.sp, color = SunsetColors.TextSecondary, textAlign = TextAlign.Center)
                    if (newBadges.isNotEmpty()) {
                        Text(
                            text = "🎁 새 배지: " + newBadges.joinToString(" · ") { "「${it.titleKo}」" },
                            fontSize = 12.sp,
                            color = Color(0xFF8A4E22),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFFBE9D6))
                                .padding(10.dp)
                        )
                    }
                    LanternButton(text = "계속하기", onClick = onDismiss, modifier = Modifier.fillMaxWidth())
                }
            }
            CafeImage(
                levelImage(level),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 196.dp, end = 14.dp)
                    .size(72.dp)
            )
        }
    }
}

/** 배지·카페 레벨 모아 보기 */
@Composable
fun BadgeCollectionScreen(unlocked: Set<BadgeId>, level: Int, onBack: () -> Unit) {
    SunsetWaveBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            FlowTopBar(title = "배지", subtitle = "${unlocked.size} / ${BadgeId.entries.size} 모음", onBack = onBack)
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BadgeId.entries.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { id ->
                            val got = id in unlocked
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(SunsetColors.CardBg)
                                    .padding(vertical = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                CafeImage(badgeImage(id), Modifier.size(46.dp), locked = !got)
                                Text(id.titleKo, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = if (got) SunsetColors.TextPrimary else SunsetColors.TextMuted)
                                Text(id.descriptionKo, fontSize = 9.5.sp, color = SunsetColors.TextMuted, textAlign = TextAlign.Center, maxLines = 1)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(0.dp))
                Text("카페 레벨", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = SunsetColors.TextPrimary)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    (1..6).forEach { n ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (n == level) Color(0xFFFBE3CC) else Color.Transparent)
                                .padding(4.dp)
                        ) {
                            CafeImage(levelImage(n), Modifier.size(46.dp), locked = n > level)
                            Text(CafeLevel.titleOf(n).replace(" 바리스타", ""), fontSize = 10.sp, color = SunsetColors.TextSecondary)
                        }
                    }
                }
            }
        }
    }
}

/**
 * 말하기 결과: 점수, 목표 문장을 낱말별 색으로(초록 잘함 · 주황 비슷하게 들림 · 빨강 빠짐), 틀린 부분 설명.
 * 들린 말을 그대로 늘어놓지 않음.
 */
@Composable
fun SpeakFeedback(res: com.englishroad.core.speech.SpeechScoreResult, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SunsetColors.NightBg)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = "${res.score}점 · ${res.feedbackKo}",
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            color = if (res.passed) SunsetColors.SuccessMint else SunsetColors.LanternOrange
        )
        if (res.marks.isNotEmpty() && res.marks.any { it.status != com.englishroad.core.speech.WordStatus.OK }) {
            Text(
                text = androidx.compose.ui.text.buildAnnotatedString {
                    res.marks.forEachIndexed { i, m ->
                        if (i > 0) append(" ")
                        val style = when (m.status) {
                            com.englishroad.core.speech.WordStatus.OK -> androidx.compose.ui.text.SpanStyle(color = SunsetColors.SuccessMint)
                            com.englishroad.core.speech.WordStatus.CLOSE -> androidx.compose.ui.text.SpanStyle(color = Color(0xFFD9822B), fontWeight = FontWeight.Bold, textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline)
                            com.englishroad.core.speech.WordStatus.MISSED -> androidx.compose.ui.text.SpanStyle(color = SunsetColors.WarningCoral, fontWeight = FontWeight.Bold, background = Color(0x22D0594A))
                        }
                        withStyle(style) { append(m.word) }
                    }
                },
                fontSize = 15.sp,
                lineHeight = 21.sp
            )
            res.tipsKo.forEach { tip ->
                Text("• $tip", fontSize = 12.5.sp, lineHeight = 17.sp, color = SunsetColors.TextPrimary)
            }
        }
    }
}
