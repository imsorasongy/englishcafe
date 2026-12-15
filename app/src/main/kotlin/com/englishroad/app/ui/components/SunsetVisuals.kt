package com.englishroad.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.englishroad.app.ui.theme.SunsetColors
import com.englishroad.core.model.Stage
import com.englishroad.core.speech.LipSyncEngine
import com.englishroad.core.speech.MouthShape
import kotlinx.coroutines.delay

@Composable
fun SunsetWaveBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(SunsetColors.NightSkyBrush)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // 은은한 저녁 노을 글로우
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        SunsetColors.LanternPink.copy(alpha = 0.12f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.85f, h * 0.08f),
                    radius = w * 0.7f
                ),
                radius = w * 0.7f,
                center = Offset(w * 0.85f, h * 0.08f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        SunsetColors.LanternOrange.copy(alpha = 0.09f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.15f, h * 0.25f),
                    radius = w * 0.55f
                ),
                radius = w * 0.55f,
                center = Offset(w * 0.15f, h * 0.25f)
            )

            // 옅은 물결 무늬 3겹
            val waveYs = listOf(h * 0.28f, h * 0.58f, h * 0.82f)
            waveYs.forEachIndexed { idx, baseY ->
                val path = Path().apply {
                    moveTo(0f, baseY)
                    cubicTo(
                        w * 0.28f, baseY - 26f - idx * 8f,
                        w * 0.68f, baseY + 28f + idx * 6f,
                        w, baseY - 12f
                    )
                }
                drawPath(
                    path = path,
                    color = Color.White.copy(alpha = 0.045f),
                    style = Stroke(width = 1.6f)
                )
            }
        }
        content()
    }
}

@Composable
fun EmmaAvatar(
    isSpeaking: Boolean,
    speakingText: String = "",
    modifier: Modifier = Modifier,
    size: Dp = 76.dp,
    showScenicBackdrop: Boolean = true
) {
    var isBlinking by remember { mutableStateOf(false) }
    var mouthShape by remember { mutableStateOf(MouthShape.CLOSED) }

    // 자연스러운 눈 깜빡임
    LaunchedEffect(Unit) {
        while (true) {
            delay(3200L)
            isBlinking = true
            delay(130L)
            isBlinking = false
        }
    }

    // 말할 때 입 모양 립싱크
    LaunchedEffect(isSpeaking, speakingText) {
        if (!isSpeaking) {
            mouthShape = MouthShape.CLOSED
            return@LaunchedEffect
        }
        val frames = LipSyncEngine.buildFrames(
            speakingText.ifBlank { "Hello there, nice to talk with you today!" }
        )
        while (isSpeaking) {
            for (frame in frames) {
                if (!isSpeaking) break
                mouthShape = frame.shape
                delay(frame.durationMs)
            }
        }
        mouthShape = MouthShape.CLOSED
    }

    val breatheTransition = rememberInfiniteTransition(label = "emmaBreathe")
    val breatheOffset by breatheTransition.animateFloat(
        initialValue = 0f,
        targetValue = 2.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathe"
    )

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .border(
                width = if (isSpeaking) 2.5.dp else 1.5.dp,
                brush = if (isSpeaking) SunsetColors.LanternBrush else Brush.linearGradient(
                    listOf(SunsetColors.CardBorder, SunsetColors.LanternOrange.copy(alpha = 0.5f))
                ),
                shape = CircleShape
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val dy = breatheOffset

            // 배경: 해 질 녘 거실 창가 빛
            if (showScenicBackdrop) {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF39417E), Color(0xFF794D7B), Color(0xFFE08C79))
                    )
                )
                // 작은 저녁 창문 빛
                drawCircle(
                    color = SunsetColors.LanternOrange.copy(alpha = 0.35f),
                    radius = w * 0.28f,
                    center = Offset(w * 0.78f, h * 0.26f)
                )
            } else {
                drawRect(color = SunsetColors.CardBgElevated)
            }

            // 뒷머리 (따뜻한 짙은 밤색 단발)
            drawOval(
                color = Color(0xFF4A2E2B),
                topLeft = Offset(cx - w * 0.34f, h * 0.14f + dy),
                size = Size(w * 0.68f, h * 0.66f)
            )

            // 어깨와 따뜻한 니트 옷
            drawOval(
                brush = Brush.horizontalGradient(
                    listOf(Color(0xFFE88B72), Color(0xFFD96D8C))
                ),
                topLeft = Offset(cx - w * 0.38f, h * 0.70f + dy),
                size = Size(w * 0.76f, h * 0.44f)
            )

            // 목
            drawRoundRect(
                color = Color(0xFFF3C6A8),
                topLeft = Offset(cx - w * 0.08f, h * 0.61f + dy),
                size = Size(w * 0.16f, h * 0.15f),
                cornerRadius = CornerRadius(10f, 10f)
            )

            // 얼굴
            drawOval(
                color = Color(0xFFFAD3B8),
                topLeft = Offset(cx - w * 0.25f, h * 0.22f + dy),
                size = Size(w * 0.50f, h * 0.46f)
            )

            // 앞머리
            val bangs = Path().apply {
                moveTo(cx - w * 0.27f, h * 0.39f + dy)
                quadraticTo(cx - w * 0.12f, h * 0.16f + dy, cx + w * 0.06f, h * 0.24f + dy)
                quadraticTo(cx + w * 0.22f, h * 0.22f + dy, cx + w * 0.27f, h * 0.38f + dy)
                quadraticTo(cx + w * 0.25f, h * 0.14f + dy, cx, h * 0.15f + dy)
                quadraticTo(cx - w * 0.26f, h * 0.15f + dy, cx - w * 0.27f, h * 0.39f + dy)
                close()
            }
            drawPath(bangs, color = Color(0xFF563531))

            // 볼터치
            drawCircle(
                color = SunsetColors.LanternPink.copy(alpha = 0.28f),
                radius = w * 0.055f,
                center = Offset(cx - w * 0.14f, h * 0.50f + dy)
            )
            drawCircle(
                color = SunsetColors.LanternPink.copy(alpha = 0.28f),
                radius = w * 0.055f,
                center = Offset(cx + w * 0.14f, h * 0.50f + dy)
            )

            // 눈
            val eyeY = h * 0.43f + dy
            val leftEyeX = cx - w * 0.105f
            val rightEyeX = cx + w * 0.105f
            if (isBlinking) {
                drawLine(
                    color = Color(0xFF2B2028),
                    start = Offset(leftEyeX - w * 0.04f, eyeY),
                    end = Offset(leftEyeX + w * 0.04f, eyeY),
                    strokeWidth = w * 0.025f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = Color(0xFF2B2028),
                    start = Offset(rightEyeX - w * 0.04f, eyeY),
                    end = Offset(rightEyeX + w * 0.04f, eyeY),
                    strokeWidth = w * 0.025f,
                    cap = StrokeCap.Round
                )
            } else {
                drawCircle(color = Color(0xFF2B2028), radius = w * 0.036f, center = Offset(leftEyeX, eyeY))
                drawCircle(color = Color(0xFF2B2028), radius = w * 0.036f, center = Offset(rightEyeX, eyeY))
                drawCircle(color = Color.White, radius = w * 0.013f, center = Offset(leftEyeX - w * 0.01f, eyeY - w * 0.012f))
                drawCircle(color = Color.White, radius = w * 0.013f, center = Offset(rightEyeX - w * 0.01f, eyeY - w * 0.012f))
            }

            // 입 모양 (립싱크)
            val mouthY = h * 0.56f + dy
            when (mouthShape) {
                MouthShape.CLOSED -> {
                    val smile = Path().apply {
                        moveTo(cx - w * 0.065f, mouthY)
                        quadraticTo(cx, mouthY + h * 0.04f, cx + w * 0.065f, mouthY)
                    }
                    drawPath(smile, color = Color(0xFFC05D66), style = Stroke(width = w * 0.024f, cap = StrokeCap.Round))
                }
                MouthShape.HALF, MouthShape.SOFT_F -> {
                    drawOval(
                        color = Color(0xFFB74C5A),
                        topLeft = Offset(cx - w * 0.055f, mouthY - h * 0.01f),
                        size = Size(w * 0.11f, h * 0.04f)
                    )
                }
                MouthShape.WIDE_A -> {
                    drawOval(
                        color = Color(0xFFA63E4D),
                        topLeft = Offset(cx - w * 0.065f, mouthY - h * 0.015f),
                        size = Size(w * 0.13f, h * 0.08f)
                    )
                }
                MouthShape.SMILE_E -> {
                    drawOval(
                        color = Color(0xFFB74C5A),
                        topLeft = Offset(cx - w * 0.08f, mouthY - h * 0.01f),
                        size = Size(w * 0.16f, h * 0.045f)
                    )
                }
                MouthShape.ROUND_O -> {
                    drawCircle(
                        color = Color(0xFFA63E4D),
                        radius = w * 0.045f,
                        center = Offset(cx, mouthY + h * 0.018f)
                    )
                }
                MouthShape.SMALL_U -> {
                    drawCircle(
                        color = Color(0xFFA63E4D),
                        radius = w * 0.032f,
                        center = Offset(cx, mouthY + h * 0.015f)
                    )
                }
            }
        }
    }
}

@Composable
fun SpeakerAvatar(
    name: String,
    roleKo: String,
    isMale: Boolean,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val bounceTransition = rememberInfiniteTransition(label = "speakerBounce")
    val bounceY by bounceTransition.animateFloat(
        initialValue = 0f,
        targetValue = if (isActive) -4f else 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(360, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bounce"
    )

    Column(
        modifier = modifier.offset(y = bounceY.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(58.dp)
                .clip(CircleShape)
                .border(
                    width = if (isActive) 2.5.dp else 1.dp,
                    brush = if (isActive) SunsetColors.LanternBrush else Brush.linearGradient(
                        listOf(SunsetColors.CardBorder, SunsetColors.CardBorder)
                    ),
                    shape = CircleShape
                )
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val cx = w / 2f
                drawRect(color = if (isMale) Color(0xFF2E3B6B) else Color(0xFF473369))
                // 어깨
                drawOval(
                    color = if (isMale) Color(0xFF5D89C7) else Color(0xFFD8799B),
                    topLeft = Offset(cx - w * 0.36f, h * 0.68f),
                    size = Size(w * 0.72f, h * 0.42f)
                )
                // 머리카락
                drawOval(
                    color = if (isMale) Color(0xFF282B3A) else Color(0xFF3E2930),
                    topLeft = Offset(cx - w * 0.30f, h * 0.14f),
                    size = Size(w * 0.60f, if (isMale) h * 0.40f else h * 0.58f)
                )
                // 얼굴
                drawOval(
                    color = Color(0xFFF6D0B4),
                    topLeft = Offset(cx - w * 0.24f, h * 0.24f),
                    size = Size(w * 0.48f, h * 0.44f)
                )
                // 눈
                drawCircle(Color(0xFF252028), w * 0.032f, Offset(cx - w * 0.09f, h * 0.44f))
                drawCircle(Color(0xFF252028), w * 0.032f, Offset(cx + w * 0.09f, h * 0.44f))
                // 입
                if (isActive) {
                    drawOval(
                        color = Color(0xFFB94D5C),
                        topLeft = Offset(cx - w * 0.055f, h * 0.55f),
                        size = Size(w * 0.11f, h * 0.055f)
                    )
                } else {
                    drawLine(
                        color = Color(0xFFB95D66),
                        start = Offset(cx - w * 0.05f, h * 0.57f),
                        end = Offset(cx + w * 0.05f, h * 0.57f),
                        strokeWidth = w * 0.025f,
                        cap = StrokeCap.Round
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = name,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (isActive) SunsetColors.LanternOrange else SunsetColors.TextPrimary
        )
        Text(
            text = roleKo,
            fontSize = 10.sp,
            color = SunsetColors.TextMuted
        )
    }
}

@Composable
fun StoneRoadStages(
    currentStage: Stage,
    onStageTap: ((Stage) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = SunsetColors.CardBg.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, SunsetColors.CardBorder.copy(alpha = 0.7f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "나의 영어 길",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SunsetColors.TextSecondary
                )
                Text(
                    text = "${currentStage.level}단계 · ${currentStage.titleKo}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = SunsetColors.LanternOrange
                )
            }
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                // 돌길 곡선 배경
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val y = size.height * 0.42f
                    val path = Path().apply {
                        moveTo(size.width * 0.08f, y + 4f)
                        cubicTo(
                            size.width * 0.30f, y - 10f,
                            size.width * 0.70f, y + 12f,
                            size.width * 0.92f, y - 4f
                        )
                    }
                    drawPath(
                        path = path,
                        color = SunsetColors.CardBorder,
                        style = Stroke(width = 7f, cap = StrokeCap.Round)
                    )
                    val activeFraction = ((currentStage.level - 1) / 4f).coerceIn(0f, 1f)
                    if (activeFraction > 0f) {
                        drawLine(
                            brush = SunsetColors.LanternBrush,
                            start = Offset(size.width * 0.08f, y + 2f),
                            end = Offset(size.width * (0.08f + 0.84f * activeFraction), y),
                            strokeWidth = 7f,
                            cap = StrokeCap.Round
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Stage.entries.forEach { stage ->
                        val isCurrent = stage == currentStage
                        val isReached = stage.level <= currentStage.level
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(enabled = onStageTap != null) { onStageTap?.invoke(stage) }
                                .padding(horizontal = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (isCurrent) 28.dp else 22.dp)
                                    .clip(CircleShape)
                                    .background(
                                        brush = if (isCurrent) SunsetColors.LanternBrush
                                        else Brush.linearGradient(
                                            listOf(
                                                if (isReached) SunsetColors.LanternOrange.copy(alpha = 0.35f)
                                                else SunsetColors.NightBg,
                                                if (isReached) SunsetColors.LanternPink.copy(alpha = 0.35f)
                                                else SunsetColors.NightBg
                                            )
                                        )
                                    )
                                    .border(
                                        width = 1.5.dp,
                                        color = if (isReached) SunsetColors.LanternOrange else SunsetColors.CardBorder,
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${stage.level}",
                                    fontSize = if (isCurrent) 12.sp else 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isCurrent) Color(0xFF231730) else SunsetColors.TextPrimary
                                )
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = stage.shortTitleKo,
                                fontSize = 10.sp,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                color = if (isCurrent) SunsetColors.LanternOrange else SunsetColors.TextMuted,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}

enum class LineIconType {
    HOME,
    LIBRARY,
    CHAT,
    STATS,
    SETTINGS,
    SPEAKER,
    MIC,
    REVIEW,
    HEADPHONES,
    CARDS,
    ROLEPLAY,
    BOOK,
    CHECK,
    BACK,
    NEXT
}

@Composable
fun SunsetLineIcon(
    type: LineIconType,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    strokeWidth: Float = 2.1f
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = strokeWidth * density
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)

        when (type) {
            LineIconType.HOME -> {
                val p = Path().apply {
                    moveTo(w * 0.14f, h * 0.46f)
                    lineTo(w * 0.50f, h * 0.16f)
                    lineTo(w * 0.86f, h * 0.46f)
                    moveTo(w * 0.24f, h * 0.44f)
                    lineTo(w * 0.24f, h * 0.84f)
                    lineTo(w * 0.76f, h * 0.84f)
                    lineTo(w * 0.76f, h * 0.44f)
                }
                drawPath(p, color = tint, style = stroke)
            }
            LineIconType.LIBRARY -> {
                drawRoundRect(tint, Offset(w * 0.16f, h * 0.18f), Size(w * 0.32f, h * 0.64f), CornerRadius(4f, 4f), stroke)
                drawRoundRect(tint, Offset(w * 0.52f, h * 0.18f), Size(w * 0.32f, h * 0.64f), CornerRadius(4f, 4f), stroke)
                drawLine(tint, Offset(w * 0.24f, h * 0.36f), Offset(w * 0.40f, h * 0.36f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.60f, h * 0.36f), Offset(w * 0.76f, h * 0.36f), sw, StrokeCap.Round)
            }
            LineIconType.CHAT -> {
                val p = Path().apply {
                    moveTo(w * 0.20f, h * 0.22f)
                    lineTo(w * 0.80f, h * 0.22f)
                    quadraticTo(w * 0.88f, h * 0.22f, w * 0.88f, h * 0.32f)
                    lineTo(w * 0.88f, h * 0.62f)
                    quadraticTo(w * 0.88f, h * 0.72f, w * 0.78f, h * 0.72f)
                    lineTo(w * 0.44f, h * 0.72f)
                    lineTo(w * 0.24f, h * 0.86f)
                    lineTo(w * 0.26f, h * 0.72f)
                    lineTo(w * 0.20f, h * 0.72f)
                    quadraticTo(w * 0.12f, h * 0.72f, w * 0.12f, h * 0.62f)
                    lineTo(w * 0.12f, h * 0.32f)
                    quadraticTo(w * 0.12f, h * 0.22f, w * 0.20f, h * 0.22f)
                    close()
                }
                drawPath(p, color = tint, style = stroke)
            }
            LineIconType.STATS -> {
                drawLine(tint, Offset(w * 0.14f, h * 0.82f), Offset(w * 0.86f, h * 0.82f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.28f, h * 0.82f), Offset(w * 0.28f, h * 0.52f), sw * 1.3f, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.50f, h * 0.82f), Offset(w * 0.50f, h * 0.28f), sw * 1.3f, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.72f, h * 0.82f), Offset(w * 0.72f, h * 0.42f), sw * 1.3f, StrokeCap.Round)
            }
            LineIconType.SETTINGS -> {
                drawCircle(tint, w * 0.17f, Offset(w * 0.5f, h * 0.5f), style = stroke)
                drawCircle(tint, w * 0.34f, Offset(w * 0.5f, h * 0.5f), style = stroke)
                drawLine(tint, Offset(w * 0.5f, h * 0.08f), Offset(w * 0.5f, h * 0.16f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.5f, h * 0.84f), Offset(w * 0.5f, h * 0.92f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.08f, h * 0.5f), Offset(w * 0.16f, h * 0.5f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.84f, h * 0.5f), Offset(w * 0.92f, h * 0.5f), sw, StrokeCap.Round)
            }
            LineIconType.SPEAKER -> {
                val cone = Path().apply {
                    moveTo(w * 0.16f, h * 0.38f)
                    lineTo(w * 0.34f, h * 0.38f)
                    lineTo(w * 0.56f, h * 0.20f)
                    lineTo(w * 0.56f, h * 0.80f)
                    lineTo(w * 0.34f, h * 0.62f)
                    lineTo(w * 0.16f, h * 0.62f)
                    close()
                }
                drawPath(cone, color = tint, style = stroke)
                val wave1 = Path().apply {
                    moveTo(w * 0.68f, h * 0.36f)
                    quadraticTo(w * 0.78f, h * 0.50f, w * 0.68f, h * 0.64f)
                }
                val wave2 = Path().apply {
                    moveTo(w * 0.78f, h * 0.25f)
                    quadraticTo(w * 0.92f, h * 0.50f, w * 0.78f, h * 0.75f)
                }
                drawPath(wave1, color = tint, style = stroke)
                drawPath(wave2, color = tint, style = stroke)
            }
            LineIconType.MIC -> {
                drawRoundRect(
                    tint,
                    Offset(w * 0.36f, h * 0.14f),
                    Size(w * 0.28f, h * 0.44f),
                    CornerRadius(w * 0.14f, w * 0.14f),
                    stroke
                )
                val arc = Path().apply {
                    moveTo(w * 0.22f, h * 0.48f)
                    quadraticTo(w * 0.22f, h * 0.72f, w * 0.50f, h * 0.72f)
                    quadraticTo(w * 0.78f, h * 0.72f, w * 0.78f, h * 0.48f)
                }
                drawPath(arc, color = tint, style = stroke)
                drawLine(tint, Offset(w * 0.50f, h * 0.72f), Offset(w * 0.50f, h * 0.88f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.34f, h * 0.88f), Offset(w * 0.66f, h * 0.88f), sw, StrokeCap.Round)
            }
            LineIconType.REVIEW -> {
                val arc = Path().apply {
                    moveTo(w * 0.82f, h * 0.46f)
                    cubicTo(w * 0.80f, h * 0.18f, w * 0.24f, h * 0.16f, w * 0.20f, h * 0.48f)
                    cubicTo(w * 0.18f, h * 0.78f, w * 0.66f, h * 0.86f, w * 0.78f, h * 0.66f)
                }
                drawPath(arc, tint, style = stroke)
                drawLine(tint, Offset(w * 0.72f, h * 0.44f), Offset(w * 0.84f, h * 0.48f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.84f, h * 0.34f), Offset(w * 0.84f, h * 0.48f), sw, StrokeCap.Round)
            }
            LineIconType.HEADPHONES -> {
                val band = Path().apply {
                    moveTo(w * 0.18f, h * 0.60f)
                    cubicTo(w * 0.18f, h * 0.16f, w * 0.82f, h * 0.16f, w * 0.82f, h * 0.60f)
                }
                drawPath(band, tint, style = stroke)
                drawRoundRect(tint, Offset(w * 0.14f, h * 0.54f), Size(w * 0.16f, h * 0.28f), CornerRadius(6f, 6f), stroke)
                drawRoundRect(tint, Offset(w * 0.70f, h * 0.54f), Size(w * 0.16f, h * 0.28f), CornerRadius(6f, 6f), stroke)
            }
            LineIconType.CARDS -> {
                drawRoundRect(tint, Offset(w * 0.16f, h * 0.28f), Size(w * 0.56f, h * 0.54f), CornerRadius(6f, 6f), stroke)
                val back = Path().apply {
                    moveTo(w * 0.30f, h * 0.26f)
                    lineTo(w * 0.30f, h * 0.18f)
                    lineTo(w * 0.84f, h * 0.18f)
                    lineTo(w * 0.84f, h * 0.68f)
                    lineTo(w * 0.74f, h * 0.68f)
                }
                drawPath(back, tint, style = stroke)
            }
            LineIconType.ROLEPLAY -> {
                drawCircle(tint, w * 0.14f, Offset(w * 0.34f, h * 0.34f), style = stroke)
                drawCircle(tint, w * 0.12f, Offset(w * 0.68f, h * 0.38f), style = stroke)
                val body1 = Path().apply {
                    moveTo(w * 0.14f, h * 0.80f)
                    quadraticTo(w * 0.34f, h * 0.56f, w * 0.54f, h * 0.80f)
                }
                val body2 = Path().apply {
                    moveTo(w * 0.54f, h * 0.80f)
                    quadraticTo(w * 0.70f, h * 0.60f, w * 0.86f, h * 0.80f)
                }
                drawPath(body1, tint, style = stroke)
                drawPath(body2, tint, style = stroke)
            }
            LineIconType.BOOK -> {
                drawRoundRect(tint, Offset(w * 0.18f, h * 0.16f), Size(w * 0.64f, h * 0.68f), CornerRadius(6f, 6f), stroke)
                drawLine(tint, Offset(w * 0.32f, h * 0.36f), Offset(w * 0.68f, h * 0.36f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.32f, h * 0.52f), Offset(w * 0.68f, h * 0.52f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.32f, h * 0.68f), Offset(w * 0.54f, h * 0.68f), sw, StrokeCap.Round)
            }
            LineIconType.CHECK -> {
                val p = Path().apply {
                    moveTo(w * 0.20f, h * 0.52f)
                    lineTo(w * 0.42f, h * 0.74f)
                    lineTo(w * 0.82f, h * 0.28f)
                }
                drawPath(p, tint, style = stroke)
            }
            LineIconType.BACK -> {
                val p = Path().apply {
                    moveTo(w * 0.62f, h * 0.22f)
                    lineTo(w * 0.32f, h * 0.50f)
                    lineTo(w * 0.62f, h * 0.78f)
                }
                drawPath(p, tint, style = stroke)
            }
            LineIconType.NEXT -> {
                val p = Path().apply {
                    moveTo(w * 0.38f, h * 0.22f)
                    lineTo(w * 0.68f, h * 0.50f)
                    lineTo(w * 0.38f, h * 0.78f)
                }
                drawPath(p, tint, style = stroke)
            }
        }
    }
}

@Composable
fun SpeakerIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(SunsetColors.LanternOrange.copy(alpha = 0.16f))
            .border(1.dp, SunsetColors.LanternOrange.copy(alpha = 0.45f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        SunsetLineIcon(
            type = LineIconType.SPEAKER,
            tint = SunsetColors.LanternOrange,
            size = 18.dp
        )
    }
}

@Composable
fun LanternButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(
                brush = if (enabled) SunsetColors.LanternBrush
                else Brush.linearGradient(listOf(SunsetColors.CardBgElevated, SunsetColors.CardBgElevated))
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = if (enabled) Color(0xFF231730) else SunsetColors.TextMuted
        )
    }
}

@Composable
fun FlowTopBar(
    title: String,
    subtitle: String = "",
    onBack: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(SunsetColors.CardBg)
                .border(1.dp, SunsetColors.CardBorder, CircleShape)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center
        ) {
            SunsetLineIcon(LineIconType.BACK, SunsetColors.TextPrimary, size = 18.dp)
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = SunsetColors.TextPrimary
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = SunsetColors.TextSecondary
                )
            }
        }
    }
}

@Composable
fun MicSpeakButton(
    isListening: Boolean,
    labelKo: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pulse = rememberInfiniteTransition(label = "micPulse")
    val alpha by pulse.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "pulseAlpha"
    )
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(
                brush = if (isListening) Brush.horizontalGradient(
                    listOf(SunsetColors.WarningCoral, SunsetColors.LanternPink)
                ) else SunsetColors.LanternBrush
            )
            .border(
                width = if (isListening) 2.dp else 0.dp,
                color = Color.White.copy(alpha = if (isListening) alpha else 0f),
                shape = RoundedCornerShape(24.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        SunsetLineIcon(
            type = LineIconType.MIC,
            tint = Color(0xFF231730),
            size = 20.dp
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = if (isListening) "듣는 중... (누르면 멈춤)" else labelKo,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF231730)
        )
    }
}
