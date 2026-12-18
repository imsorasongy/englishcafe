package com.englishroad.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.englishroad.app.state.ActiveOverlay
import com.englishroad.app.state.AppStore
import com.englishroad.app.ui.components.FlowTopBar
import com.englishroad.app.ui.components.LanternButton
import com.englishroad.app.ui.components.MicSpeakButton
import com.englishroad.app.ui.components.SunsetWaveBackground
import com.englishroad.app.ui.theme.SunsetColors
import com.englishroad.core.diagnose.EnDiagnose
import com.englishroad.core.diagnose.EnPracticeQ
import com.englishroad.core.diagnose.EnSlip
import com.englishroad.core.diagnose.EnWeakSpot
import com.englishroad.core.diagnose.EnWeakness
import com.englishroad.core.speech.SpeechScorer
import com.englishroad.core.srs.CardType
import kotlin.random.Random

/** 약점 제목 한 줄. */
fun weakTitle(s: EnWeakSpot): String = when (s.slip) {
    EnSlip.END_S -> "끝의 -s 소리를 자주 빠뜨려요"
    EnSlip.END_ED -> "끝의 -ed 소리를 자주 빠뜨려요"
    EnSlip.TH -> "th 소리가 ㅅ·ㄷ처럼 나요"
    EnSlip.RL -> "r과 l이 자주 바뀌어 들려요"
    EnSlip.VB -> "v가 ㅂ처럼 들려요"
    EnSlip.FP -> "f가 ㅍ처럼 들려요"
    EnSlip.ZJ -> "z가 ㅈ처럼 들려요"
    EnSlip.MISSED -> "문장에서 낱말을 자주 빠뜨려요"
    EnSlip.CLOSE -> "다른 낱말처럼 들릴 때가 많아요"
    EnSlip.CONFUSABLE -> "자주 헷갈리는 짝을 틀려요"
    EnSlip.FAMILY -> "같은 뿌리의 다른 품사를 골라요"
    EnSlip.LOOKALIKE -> "철자·소리 비슷한 말과 헷갈려요"
    EnSlip.SYNONYM -> "뜻 비슷한 말과 헷갈려요"
    EnSlip.TENSE -> "회화에서 시제를 자주 틀려요"
    EnSlip.ARTICLE -> "회화에서 a·the를 자주 틀려요"
    EnSlip.PREP -> "회화에서 전치사를 자주 틀려요"
    EnSlip.VERB_FORM -> "회화에서 동사 모양을 자주 틀려요"
    EnSlip.WORD_ORDER -> "회화에서 낱말 순서가 자주 어색해요"
    EnSlip.UNKNOWN -> ""
}

private fun practiceHow(slip: EnSlip): String = when (slip) {
    EnSlip.TH, EnSlip.RL, EnSlip.VB, EnSlip.FP, EnSlip.ZJ, EnSlip.END_S, EnSlip.END_ED ->
        "두 소리 중 들린 쪽을 고르고, 그 소리가 든 낱말을 말해 봐요. 귀로 구별돼야 입으로도 나와요."
    EnSlip.MISSED, EnSlip.CLOSE -> "전에 틀렸던 문장을 듣고 그대로 다시 말해요."
    EnSlip.TENSE, EnSlip.ARTICLE, EnSlip.PREP, EnSlip.VERB_FORM, EnSlip.WORD_ORDER -> "에마와 대화하다 틀린 내 문장이에요. 맞는 쪽을 고르고, 고친 문장을 소리 내어 말해요."
    else -> "헷갈린 둘을 번갈아 풀어요. 섞어서 풀면 차이가 눈에 들어와요."
}

/** 고르기 문제 하나(듣고 고르기·뜻 보고 고르기·빈칸). */
@Composable
private fun ChoiceCard(store: AppStore, q: EnPracticeQ, onAnswer: (Boolean) -> Unit) {
    var picked by remember(q) { mutableStateOf<String?>(null) }
    LaunchedEffect(q) { if (q.kind == EnPracticeQ.Kind.LISTEN) store.tts.speak(q.audio) }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(SunsetColors.CardBg)
            .border(1.dp, SunsetColors.CardBorder, RoundedCornerShape(20.dp)).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (q.kind == EnPracticeQ.Kind.LISTEN) {
            Text(q.prompt, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = SunsetColors.TextPrimary)
            Text("🔊 다시 듣기", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = SunsetColors.SoftSky,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(SunsetColors.SoftSky.copy(alpha = 0.14f))
                    .clickable { store.tts.speak(q.audio) }.padding(horizontal = 12.dp, vertical = 7.dp))
        } else {
            Text(if (q.prompt.contains("_____")) "빈칸에 알맞은 말은?" else "이 뜻의 영어는?", fontSize = 13.sp, color = SunsetColors.TextMuted)
            Text(q.prompt, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = SunsetColors.TextPrimary)
            if (q.promptKo.isNotBlank() && q.prompt.contains("_____")) Text(q.promptKo, fontSize = 12.5.sp, color = SunsetColors.TextSecondary)
        }
        q.options.forEach { o ->
            val shown = picked != null
            val bg = when {
                shown && o == q.answer -> Color(0xFFE3F3EA)
                shown && o == picked -> Color(0xFFF9E1DC)
                else -> SunsetColors.CardBgElevated
            }
            Text(o, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = SunsetColors.TextPrimary,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(bg)
                    .clickable(enabled = picked == null) {
                        picked = o
                        if (q.kind == EnPracticeQ.Kind.LISTEN) {
                            // 두 소리를 이어서 들려줌
                            store.tts.speak(q.options.joinToString(". "))
                        } else if (o == q.answer) store.tts.speak(q.audio)
                    }
                    .padding(horizontal = 14.dp, vertical = 12.dp))
        }
        if (picked != null) {
            val ok = picked == q.answer
            Text(if (ok) "맞았어요" else "들린 것은 ${q.answer}", fontSize = 14.sp, fontWeight = FontWeight.Bold,
                color = if (ok) SunsetColors.SuccessMint else SunsetColors.WarningCoral)
            if (q.note.isNotBlank()) Text(q.note, fontSize = 13.sp, color = SunsetColors.TextSecondary)
            LanternButton("다음", { onAnswer(ok) }, Modifier.fillMaxWidth())
        }
    }
}

/** 말하기 문제 하나: 듣고 따라 말하면 알아들은 대로 채점. */
@Composable
private fun SayCard(store: AppStore, q: EnPracticeQ, onRequestMicPermission: ((Boolean) -> Unit) -> Unit, onDone: (Boolean) -> Unit) {
    val isListening by store.speech.isListening.collectAsState()
    val speechError by store.speech.errorKo.collectAsState()
    var result by remember(q) { mutableStateOf<com.englishroad.core.speech.SpeechScoreResult?>(null) }
    LaunchedEffect(q) { store.tts.speak(q.audio) }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(SunsetColors.CardBg)
            .border(1.dp, SunsetColors.CardBorder, RoundedCornerShape(20.dp)).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("듣고 따라 말해 보세요", fontSize = 13.sp, color = SunsetColors.TextMuted)
        Text(q.prompt, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = SunsetColors.TextPrimary)
        if (q.note.isNotBlank()) Text(q.note, fontSize = 12.5.sp, color = SunsetColors.TextSecondary)
        Text("🔊 다시 듣기", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = SunsetColors.SoftSky,
            modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(SunsetColors.SoftSky.copy(alpha = 0.14f))
                .clickable { store.tts.speak(q.audio) }.padding(horizontal = 12.dp, vertical = 7.dp))
        MicSpeakButton(isListening = isListening, labelKo = "말하기", onClick = {
            if (isListening) store.speech.finish() else onRequestMicPermission { ok ->
                if (ok) { store.tts.stop(); store.speech.startListening { c -> result = store.scoreSpeech(q.key, q.answer, c, "practice") } }
            }
        }, modifier = Modifier.fillMaxWidth())
        speechError?.let { Text(it, fontSize = 12.sp, color = SunsetColors.WarningCoral) }
        result?.let { r ->
            Text(if (r.passed) "잘 들렸어요 (${r.score}점)" else "알아들은 말: ${r.matchedCandidate.ifBlank { "없음" }}",
                fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (r.passed) SunsetColors.SuccessMint else SunsetColors.WarningCoral)
            r.tipsKo.take(2).forEach { Text(it, fontSize = 12.5.sp, color = SunsetColors.TextSecondary) }
        }
        LanternButton(if (result == null) "건너뛰기" else "다음", { onDone(result?.passed == true) }, Modifier.fillMaxWidth())
    }
}

/** 약점 연습 화면. */
@Composable
fun WeakPracticeScreen(store: AppStore, slipName: String, onRequestMicPermission: ((Boolean) -> Unit) -> Unit) {
    val spot = remember { store.weakSpots().firstOrNull { it.slip.name == slipName } }
    val rnd = remember { Random(System.nanoTime()) }
    val qs = remember { mutableStateListOf<EnPracticeQ>().apply { spot?.let { addAll(EnWeakness.practice(it, store.catalog.allWords, rnd)) } } }
    val original = remember { qs.size }
    val retried = remember { HashSet<EnPracticeQ>() }
    var i by remember { mutableIntStateOf(0) }
    var right by remember { mutableIntStateOf(0) }
    DisposableEffect(Unit) { onDispose { store.tts.stop(); store.speech.stop() } }
    SunsetWaveBackground {
        Column(Modifier.fillMaxSize()) {
            FlowTopBar("약점 연습", if (qs.isEmpty()) "" else "${minOf(i + 1, qs.size)} / ${qs.size}", onBack = { store.closeOverlay() })
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState(), true).padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val q = qs.getOrNull(i)
                when {
                    spot == null || qs.isEmpty() -> DoneBox("연습할 문제를 만들지 못했어요.") { store.closeOverlay() }
                    q == null -> {
                        LaunchedEffect(Unit) { store.practiceDone() }
                        DoneBox("${original}문제 중 ${right}개 맞혔어요.") { store.closeOverlay() }
                    }
                    else -> {
                        if (i == 0) InfoBox(weakTitle(spot), practiceHow(spot.slip))
                        val next: (Boolean) -> Unit = { ok ->
                            if (ok && q !in retried) right++
                            // 틀린 고르기 문제는 네 문제 뒤에 한 번 더(소리는 다시 섞어서)
                            if (!ok && q !in retried && q.kind != EnPracticeQ.Kind.SAY) {
                                val again = if (q.kind == EnPracticeQ.Kind.LISTEN) q.copy(audio = q.options.random(rnd), options = q.options.shuffled(rnd)).let { it.copy(answer = it.audio) } else q.copy(options = q.options.shuffled(rnd))
                                retried += again
                                qs.add(minOf(i + 5, qs.size), again)
                            }
                            i++
                        }
                        if (q.kind == EnPracticeQ.Kind.SAY) SayCard(store, q, onRequestMicPermission, next) else ChoiceCard(store, q, next)
                    }
                }
            }
        }
    }
}

/** 틀린 단어 다시 보기: 처음에 빈칸으로 틀린 것을 이번엔 뜻 보고 고르기로. */
@Composable
fun GhostReviewScreen(store: AppStore) {
    val rnd = remember { Random(System.nanoTime()) }
    val qs = remember {
        store.ghostDue().shuffled(rnd).take(20).mapNotNull { id ->
            val w = store.catalog.findWord(id) ?: return@mapNotNull null
            EnWeakness.meaningQ(w, store.catalog.allWords.filter { it.stage == w.stage }.shuffled(rnd).take(20), store.catalog.allWords, rnd)
        }
    }
    var i by remember { mutableIntStateOf(0) }
    var right by remember { mutableIntStateOf(0) }
    DisposableEffect(Unit) { onDispose { store.tts.stop() } }
    SunsetWaveBackground {
        Column(Modifier.fillMaxSize()) {
            FlowTopBar("틀린 단어 다시 보기", if (qs.isEmpty()) "" else "${minOf(i + 1, qs.size)} / ${qs.size}", onBack = { store.closeOverlay() })
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState(), true).padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val q = qs.getOrNull(i)
                if (q == null) DoneBox(if (qs.isEmpty()) "오늘 다시 볼 단어가 없어요." else "${qs.size}개 중 ${right}개 맞혔어요. 맞힌 것은 며칠 뒤에 한 번 더, 틀린 것은 내일 다시 나와요.") { store.closeOverlay() }
                else {
                    if (i == 0) InfoBox("지난번에 틀린 단어", "이번에는 다른 문제로 확인해요.")
                    ChoiceCard(store, q) { ok ->
                        store.catalog.findWord(q.key)?.let { w ->
                            val chosen = if (ok) w else store.catalog.allWords.firstOrNull { it.english == q.options.firstOrNull { o -> o != q.answer } } ?: w
                            store.recordWordPick(w, chosen, emptyList(), 0, "ghost")
                        }
                        if (ok) right++
                        store.ghostResult(q.key, ok)
                        i++
                    }
                }
            }
        }
    }
}

/** 여러 번 틀린 카드: 같은 카드를 또 돌리지 않고 그림·예문·헷갈린 말과 비교로 다시 익힘. */
@Composable
fun LeechFlowScreen(store: AppStore) {
    val cards = remember { store.leeches() }
    val rows = remember { store.recentAttempts() }
    var i by remember { mutableIntStateOf(0) }
    DisposableEffect(Unit) { onDispose { store.tts.stop() } }
    SunsetWaveBackground {
        Column(Modifier.fillMaxSize()) {
            FlowTopBar("외우는 방법 바꾸기", if (cards.isEmpty()) "" else "${minOf(i + 1, cards.size)} / ${cards.size}", onBack = { store.closeOverlay() })
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState(), true).padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val c = cards.getOrNull(i)
                if (c == null) DoneBox(if (cards.isEmpty()) "오늘 다시 익힐 것이 없어요." else "${cards.size}개를 새로 익혔어요. 내일 복습에 다시 나와요.") { store.closeOverlay() }
                else {
                    Text("${c.lapses}번 틀렸어요. 이번에는 다른 길로 익혀 봐요.", fontSize = 13.sp, color = SunsetColors.TextMuted)
                    val w = if (c.cardType == CardType.WORD) store.catalog.findWord(c.cardId) else null
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(SunsetColors.CardBg)
                            .border(1.dp, SunsetColors.CardBorder, RoundedCornerShape(20.dp)).padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (w != null && com.englishroad.app.ui.components.WordPic(w.id, 92.dp)) Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(c.english, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = SunsetColors.TextPrimary,
                                    modifier = Modifier.clickable { store.tts.speak(c.english) })
                                if (w != null && w.ipa.isNotBlank()) Text(w.ipa, fontSize = 13.sp, color = SunsetColors.TextMuted)
                                Text(c.meaningKo, fontSize = 15.sp, color = SunsetColors.TextSecondary)
                            }
                        }
                        if (w != null) {
                            if (w.exampleEn.isNotBlank()) {
                                Text(w.exampleEn, fontSize = 15.sp, color = SunsetColors.TextPrimary, modifier = Modifier.clickable { store.tts.speak(w.exampleEn) })
                                Text(w.exampleKo, fontSize = 12.5.sp, color = SunsetColors.TextSecondary)
                            }
                            if (w.collocations.isNotEmpty()) Text("함께 쓰는 말: " + w.collocations.take(4).joinToString(" · "), fontSize = 13.sp, color = SunsetColors.TextSecondary)
                            if (w.tipKo.isNotBlank()) Text(w.tipKo, fontSize = 13.sp, color = SunsetColors.TextSecondary)
                        } else if (c.contextKo.isNotBlank()) Text(c.contextKo, fontSize = 13.sp, color = SunsetColors.TextSecondary)
                    }
                    // 헷갈렸던 말과 비교
                    if (w != null) {
                        val others = remember(c.cardId) {
                            val picked = rows.filter { it.key == c.cardId && !it.ok }.map { it.given.lowercase() }.toSet()
                            store.catalog.allWords.filter { o -> o.id != w.id && (o.english.lowercase() in picked || EnDiagnose.relation(w, o) == EnSlip.CONFUSABLE) }
                                .distinctBy { it.english.lowercase() }.take(3)
                        }
                        if (others.isNotEmpty()) InfoBox("헷갈리기 쉬운 말과 비교", others.joinToString("\n") { "${it.english}: ${it.meaningKo}" + if (it.exampleEn.isNotBlank()) "\n   ${it.exampleEn}" else "" })
                    }
                    LanternButton("다시 익혔어요", { store.leechDone(c); i++ }, Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun InfoBox(title: String, body: String) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(SunsetColors.CardBg)
            .border(1.dp, SunsetColors.CardBorder, RoundedCornerShape(16.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(title, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, color = SunsetColors.TextPrimary)
        Text(body, fontSize = 13.sp, color = SunsetColors.TextSecondary, lineHeight = 19.sp)
    }
}

@Composable
private fun DoneBox(text: String, onClose: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 40.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(text, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = SunsetColors.LanternOrange)
        LanternButton("닫기", onClose, Modifier.fillMaxWidth())
    }
}

/** 오늘 화면의 약점 공부 줄(있을 때만). */
@Composable
fun WeakTodayRows(store: AppStore, before: () -> Unit = {}) {
    val v = store.weakVersion
    val cardsKey = store.reviewCards
    val ghosts = remember(v) { store.ghostDue().size }
    val spot = remember(v) { store.weakSpots().firstOrNull() }
    val leeches = remember(v, cardsKey) { store.leeches().size }
    val rows = buildList {
        if (ghosts > 0) add(Triple("틀린 단어 다시 보기 · ${ghosts}개", "지난번 틀린 것을 다른 문제로", ActiveOverlay.GhostReview as ActiveOverlay))
        if (spot != null && !store.practicedToday()) add(Triple(weakTitle(spot), "${spot.line} · 연습하기", ActiveOverlay.WeakPractice(spot.slip.name)))
        if (leeches > 0) add(Triple("외우는 방법 바꾸기 · ${leeches}개", "여섯 번 넘게 틀린 것을 다른 길로", ActiveOverlay.LeechFlow))
    }
    if (rows.isEmpty()) return
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(SunsetColors.CardBg)
            .border(1.dp, SunsetColors.LanternOrange.copy(alpha = 0.35f), RoundedCornerShape(16.dp)).padding(horizontal = 13.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        rows.forEach { (title, why, o) ->
            Row(Modifier.fillMaxWidth().clickable { before(); store.openWeak(o) }, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = SunsetColors.TextPrimary)
                    Text(why, fontSize = 11.5.sp, color = SunsetColors.TextSecondary)
                }
                Text("›", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = SunsetColors.LanternOrange)
            }
        }
    }
}

/** 통계 화면의 내 약점 카드. */
@Composable
fun WeakStatsCard(store: AppStore) {
    val v = store.weakVersion
    val spots = remember(v) { store.weakSpots() }
    val leeches = remember(v, store.reviewCards) { store.leeches() }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(SunsetColors.CardBg)
            .border(1.dp, SunsetColors.CardBorder, RoundedCornerShape(16.dp)).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("내 약점", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = SunsetColors.TextPrimary)
            Text("최근 2주", fontSize = 11.sp, color = SunsetColors.TextMuted)
        }
        if (spots.isEmpty()) Text("아직 눈에 띄는 약점이 없어요. 문제를 풀고 말할수록 여기에 모여요.", fontSize = 12.5.sp, color = SunsetColors.TextSecondary)
        spots.take(4).forEach { s ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(weakTitle(s), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = SunsetColors.TextPrimary)
                    Text("${s.line} · ${s.example}", fontSize = 11.sp, color = SunsetColors.TextMuted, maxLines = 1)
                }
                Text("연습 ›", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = Color.White,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(SunsetColors.LanternOrange)
                        .clickable { store.openWeak(ActiveOverlay.WeakPractice(s.slip.name)) }.padding(horizontal = 10.dp, vertical = 6.dp))
            }
        }
        if (leeches.isNotEmpty()) {
            Text("외우는 방법을 바꿀 것: " + leeches.joinToString(", ") { it.english }, fontSize = 12.5.sp, color = SunsetColors.TextSecondary)
            Text("다른 방법으로 익히기 ›", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = SunsetColors.LanternOrange,
                modifier = Modifier.clickable { store.openWeak(ActiveOverlay.LeechFlow) })
        }
    }
}
