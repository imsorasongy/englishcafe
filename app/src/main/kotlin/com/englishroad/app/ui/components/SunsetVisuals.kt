package com.englishroad.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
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
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.englishroad.app.ui.theme.SunsetColors
import com.englishroad.core.model.Stage
import com.englishroad.core.speech.LipSyncEngine
import kotlin.random.Random
import com.englishroad.core.speech.MouthShape
import kotlinx.coroutines.delay

/** 카페 벽지 바탕: 크림색 + 옅은 세로 줄 + 작은 커피콩·커피잔 무늬 */
@Composable
fun SunsetWaveBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(SunsetColors.NightBg)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val tile = 36.dp.toPx()
            val line = Color(0xFFEADBC6)
            val motif = Color(0xFFE2CDB2)
            val sw = 0.65.dp.toPx()
            var x = 0f
            while (x < size.width) {
                drawRect(line, topLeft = Offset(x, 0f), size = Size(0.6.dp.toPx(), size.height))
                x += tile
            }
            var row = 0
            var y = 0f
            while (y < size.height + tile) {
                var cx = 0f
                var col = 0
                while (cx < size.width + tile) {
                    if ((row + col) % 2 == 0) {
                        // 커피콩
                        val c = Offset(cx + tile * 0.5f, y + tile * 0.5f)
                        rotate(30f, pivot = c) {
                            drawOval(motif, topLeft = Offset(c.x - tile * 0.06f, c.y - tile * 0.085f), size = Size(tile * 0.12f, tile * 0.17f), style = Stroke(sw))
                        }
                        drawLine(motif, Offset(c.x - tile * 0.035f, c.y - tile * 0.05f), Offset(c.x + tile * 0.035f, c.y + tile * 0.05f), sw)
                    } else {
                        // 작은 커피잔
                        val l = cx + tile * 0.33f
                        val t = y + tile * 0.45f
                        val cw = tile * 0.3f
                        val cup = Path().apply {
                            moveTo(l, t); lineTo(l + cw, t); lineTo(l + cw * 0.85f, t + cw * 0.6f)
                            lineTo(l + cw * 0.15f, t + cw * 0.6f); close()
                        }
                        drawPath(cup, motif, style = Stroke(sw))
                        drawArc(motif, -90f, 180f, false, topLeft = Offset(l + cw * 0.85f, t + cw * 0.08f), size = Size(cw * 0.3f, cw * 0.3f), style = Stroke(sw))
                    }
                    cx += tile
                    col++
                }
                y += tile
                row++
            }
        }
        content()
    }
}

/** 숨쉬기(아주 살짝 위아래) 값 0~1 */
@Composable
fun rememberBreath(): Float {
    val t = rememberInfiniteTransition(label = "breath")
    val v by t.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breathV"
    )
    return v
}

/**
 * 에마 선생님 동그란 얼굴(그림). 말하는 동안 테두리가 등불색으로 빛나고 살짝 움직임.
 * showScenicBackdrop: 뒤에 카페 배경을 깔지.
 */

/** 에마 입·눈 조각 위치(768 그림 기준). Codex가 그린 그림에서 잘라낸 것. */
private val EMMA_MOUTH = intArrayOf(338, 260, 108, 68)
private val EMMA_EYE = intArrayOf(304, 172, 172, 52)

/** 에마의 지금 입·눈 그림. 말하는 동안 글자에 맞춰 입을 바꾸고, 가끔 눈을 깜빡임. */
class EmmaFaceState(val mouth: ImageBitmap?, val eye: ImageBitmap?)

@Composable
fun rememberEmmaFace(isSpeaking: Boolean, text: String): EmmaFaceState {
    val m = mapOf(
        "a1" to ImageBitmap.imageResource(R.drawable.emma_m_a1),
        "a2" to ImageBitmap.imageResource(R.drawable.emma_m_a2),
        "e" to ImageBitmap.imageResource(R.drawable.emma_m_e),
        "i" to ImageBitmap.imageResource(R.drawable.emma_m_i),
        "o" to ImageBitmap.imageResource(R.drawable.emma_m_o),
        "u" to ImageBitmap.imageResource(R.drawable.emma_m_u),
        "half" to ImageBitmap.imageResource(R.drawable.emma_m_half)
    )
    val eyeHalf = ImageBitmap.imageResource(R.drawable.emma_eye_half)
    val eyeClosed = ImageBitmap.imageResource(R.drawable.emma_eye_closed)
    var mouth by remember { mutableStateOf<ImageBitmap?>(null) }
    var eye by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(isSpeaking, text) {
        if (!isSpeaking) { mouth = null; return@LaunchedEffect }
        val frames = LipSyncEngine.buildFrames(text.ifBlank { "Hello, how are you doing today?" })
        var big = false
        // 소리가 끝날 때까지(말하는 중이 꺼질 때까지) 되풀이
        while (true) {
            for (fr in frames) {
                mouth = when (fr.shape) {
                    MouthShape.CLOSED -> null
                    MouthShape.HALF -> m["half"]
                    MouthShape.WIDE_A -> { big = !big; if (big) m["a2"] else m["a1"] }
                    MouthShape.SMILE_E -> m["e"]
                    MouthShape.ROUND_O -> m["o"]
                    MouthShape.SMALL_U -> m["u"]
                    MouthShape.SOFT_F -> m["i"]
                }
                delay(fr.durationMs)
            }
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(2400L + Random.nextLong(3200L))
            eye = eyeHalf; delay(55); eye = eyeClosed; delay(90); eye = eyeHalf; delay(55); eye = null
            if (Random.nextInt(4) == 0) { delay(180); eye = eyeHalf; delay(50); eye = eyeClosed; delay(80); eye = eyeHalf; delay(50); eye = null }
        }
    }
    return EmmaFaceState(mouth, eye)
}

/** 768 에마 그림을 (ox, oy)에 한 변 scale*768 크기로 그렸을 때, 그 위에 입·눈 조각을 얹음. */
fun androidx.compose.ui.graphics.drawscope.DrawScope.drawEmmaFace(face: EmmaFaceState, ox: Float, oy: Float, scale: Float) {
    fun put(img: ImageBitmap?, r: IntArray) {
        if (img == null) return
        drawImage(
            img,
            dstOffset = IntOffset((ox + r[0] * scale).toInt(), (oy + r[1] * scale).toInt()),
            dstSize = IntSize((r[2] * scale).toInt() + 1, (r[3] * scale).toInt() + 1)
        )
    }
    put(face.eye, EMMA_EYE)
    put(face.mouth, EMMA_MOUTH)
}

/** 홈 등에서 쓰는 에마 전신 그림(입·눈 움직임 포함). */
@Composable
fun EmmaFigure(isSpeaking: Boolean, speakingText: String, modifier: Modifier = Modifier) {
    val emma = ImageBitmap.imageResource(R.drawable.emma_full)
    val face = rememberEmmaFace(isSpeaking, speakingText)
    Canvas(modifier = modifier) {
        val side = minOf(size.width, size.height)
        val ox = (size.width - side) / 2f
        val oy = size.height - side
        drawImage(emma, dstOffset = IntOffset(ox.toInt(), oy.toInt()), dstSize = IntSize(side.toInt(), side.toInt()))
        drawEmmaFace(face, ox, oy, side / 768f)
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
    val emma = ImageBitmap.imageResource(R.drawable.emma_full)
    val room = ImageBitmap.imageResource(R.drawable.cafe_room)
    val b = rememberBreath()
    val face = rememberEmmaFace(isSpeaking, speakingText)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .border(
                width = if (isSpeaking) 3.dp else 1.5.dp,
                brush = if (isSpeaking) SunsetColors.LanternBrush else Brush.linearGradient(listOf(SunsetColors.CardBorder, SunsetColors.CardBorder)),
                shape = CircleShape
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (showScenicBackdrop) {
                drawImage(room, srcOffset = IntOffset(380, 120), srcSize = IntSize(420, 420), dstSize = IntSize(this.size.width.toInt(), this.size.height.toInt()))
            } else {
                drawRect(Color(0xFFF3E3CF))
            }
            // 얼굴 둘레(768 그림 기준) 정사각형을 원에 맞춤
            val lift = (b * 2f + if (isSpeaking) 1.5f else 0f).dp.toPx()
            drawImage(
                emma,
                srcOffset = IntOffset(204, 40),
                srcSize = IntSize(360, 360),
                dstOffset = IntOffset(0, (-lift).toInt()),
                dstSize = IntSize(this.size.width.toInt(), (this.size.height).toInt())
            )
            val sc = this.size.width / 360f
            drawEmmaFace(face, -204 * sc, -40 * sc - lift, sc)
        }
    }
}

/** 영상통화용 큰 에마: 카페 실내 배경 + 상반신, 숨쉬기. */
@Composable
fun EmmaCallView(
    isSpeaking: Boolean,
    modifier: Modifier = Modifier,
    speakingText: String = ""
) {
    val face = rememberEmmaFace(isSpeaking, speakingText)
    val emma = ImageBitmap.imageResource(R.drawable.emma_full)
    val room = ImageBitmap.imageResource(R.drawable.cafe_room)
    val b = rememberBreath()
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // 배경: 화면을 꽉 채우게 가운데 기준으로 자름
        val rs = maxOf(w / room.width, h / room.height)
        val rw = (w / rs).toInt()
        val rh = (h / rs).toInt()
        drawImage(room, srcOffset = IntOffset((room.width - rw) / 2, (room.height - rh) / 2), srcSize = IntSize(rw, rh), dstSize = IntSize(w.toInt(), h.toInt()))
        // 에마: 아래에 붙여 폭의 1.1배
        // 세로로 긴 전체화면이면 키에 맞춰 크게(얼굴이 화면 위쪽 1/3쯤 오게)
        val ew = maxOf(w * 1.1f, h * 0.85f)
        val eh = ew * emma.height / emma.width
        val lift = (b * 3f).dp.toPx()
        val ex = (w - ew) / 2
        val ey = h - eh - lift + 6.dp.toPx()
        drawImage(
            emma,
            dstOffset = IntOffset(ex.toInt(), ey.toInt()),
            dstSize = IntSize(ew.toInt(), eh.toInt())
        )
        drawEmmaFace(face, ex, ey, ew / 768f)
        // 아래쪽을 크림색으로 부드럽게
        drawRect(
            Brush.verticalGradient(listOf(Color.Transparent, SunsetColors.NightBg), startY = h * 0.62f, endY = h),
        )
    }
}

/** 대화 등장인물 얼굴(그림). 성별과 이름에 따라 4명 중 하나. */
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
    val pick = (name.hashCode() and 1) == 0
    val res = if (isMale) (if (pick) R.drawable.face_m1 else R.drawable.face_m2)
    else (if (pick) R.drawable.face_f1 else R.drawable.face_f2)

    Column(
        modifier = modifier.offset(y = bounceY.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            painter = painterResource(res),
            contentDescription = name,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(58.dp)
                .clip(CircleShape)
                .background(Color(0xFFF1E2CF))
                .border(
                    width = if (isActive) 2.5.dp else 1.dp,
                    brush = if (isActive) SunsetColors.LanternBrush else Brush.linearGradient(
                        listOf(SunsetColors.CardBorder, SunsetColors.CardBorder)
                    ),
                    shape = CircleShape
                )
        )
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
                                    color = if (isCurrent) Color.White else SunsetColors.TextPrimary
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
            color = if (enabled) Color.White else SunsetColors.TextMuted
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
            tint = Color.White,
            size = 20.dp
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = if (isListening) "듣는 중... (누르면 멈춤)" else labelKo,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
    }
}
