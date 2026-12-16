package com.englishroad.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import com.englishroad.app.R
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.englishroad.app.state.AppStore
import com.englishroad.app.ui.components.SpeakerIconButton
import com.englishroad.app.ui.theme.SunsetColors
import com.englishroad.core.model.DayPack
import com.englishroad.core.model.GrammarItem
import com.englishroad.core.planner.DayStep
import com.englishroad.core.srs.CardType

private enum class LibraryTab(val labelKo: String) {
    DIALOGUES("대화"),
    EXPRESSIONS("표현"),
    WORDS("단어장"),
    GRAMMAR("문법"),
    MY_CARDS("내 표현장")
}

@Composable
fun LibraryScreen(store: AppStore) {
    var selectedTab by remember { mutableStateOf(LibraryTab.DIALOGUES) }
    var stageFilter by remember { mutableStateOf(store.currentStage.level) }
    var searchQuery by remember { mutableStateOf("") }

    var wordFilter by remember { mutableIntStateOf(0) } // 0 별표, 1 자주 틀림, 2 모든 단어
    var detailExprIdx by remember { mutableStateOf<Int?>(null) }
    var detailGrammar by remember { mutableStateOf<GrammarItem?>(null) }
    var detailDay by remember { mutableStateOf<DayPack?>(null) }

    val filteredDialogues = remember(searchQuery, stageFilter) { store.catalog.searchDialogues(searchQuery).filter { it.stage == stageFilter } }
    val filteredExpressions = remember(searchQuery, stageFilter) { store.catalog.searchExpressions(searchQuery).filter { it.stage == stageFilter } }
    val starredWordList = remember(searchQuery, store.starredWords) {
        store.catalog.searchWords(searchQuery).filter { store.isStarred(it.id) }
    }
    val weakWordList = remember(searchQuery, store.reviewCards) {
        val weakIds = store.reviewCards.filter { it.cardType == CardType.WORD && it.lapses >= 1 }.map { it.cardId }.toSet()
        store.catalog.searchWords(searchQuery).filter { it.id in weakIds }
    }
    val allWordList = remember(searchQuery, stageFilter) { store.catalog.searchWords(searchQuery, stageFilter) }
    val shownWords = when (wordFilter) { 0 -> starredWordList; 1 -> weakWordList; else -> allWordList }
    val filteredGrammar = remember(searchQuery, stageFilter) { store.catalog.searchGrammar(searchQuery).filter { it.stage == stageFilter } }
    val filteredCards = remember(searchQuery, store.reviewCards) {
        val q = searchQuery.trim().lowercase()
        store.reviewCards.filter {
            q.isEmpty() || it.english.lowercase().contains(q) || it.meaningKo.lowercase().contains(q)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        // 위쪽 고정: 제목, 검색, 단계, 그림 탭
        Text(
            text = "라이브러리",
            fontSize = 22.sp,
            fontWeight = FontWeight.ExtraBold,
            color = SunsetColors.TextPrimary
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("🔍 표현·대화 검색", fontSize = 13.sp, color = SunsetColors.TextMuted) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = SunsetColors.LanternOrange,
                unfocusedBorderColor = SunsetColors.CardBorder,
                focusedContainerColor = SunsetColors.CardBg,
                unfocusedContainerColor = SunsetColors.CardBg,
                focusedTextColor = SunsetColors.TextPrimary,
                unfocusedTextColor = SunsetColors.TextPrimary
            )
        )
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            com.englishroad.core.model.Stage.entries.forEach { st ->
                val on = st.level == stageFilter
                Text(
                    text = "${st.level} ${st.shortTitleKo}",
                    fontSize = 12.sp,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                    color = if (on) SunsetColors.Latte else SunsetColors.TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (on) SunsetColors.Espresso else SunsetColors.CardBgElevated)
                        .clickable { stageFilter = st.level }
                        .padding(vertical = 7.dp)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LibraryTab.entries.forEach { tab ->
                val active = selectedTab == tab
                val (icon, count) = when (tab) {
                    LibraryTab.DIALOGUES -> R.drawable.ic_listen to filteredDialogues.size
                    LibraryTab.EXPRESSIONS -> R.drawable.ic_expressions to filteredExpressions.size
                    LibraryTab.GRAMMAR -> R.drawable.ic_read to filteredGrammar.size
                    LibraryTab.WORDS -> R.drawable.ic_words to starredWordList.size
                    LibraryTab.MY_CARDS -> R.drawable.ic_review to filteredCards.size
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(SunsetColors.CardBg)
                        .border(if (active) 2.dp else 1.dp, if (active) Color(0xFFD98E4A) else SunsetColors.CardBorder, RoundedCornerShape(14.dp))
                        .clickable { selectedTab = tab }
                        .padding(vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Image(painter = painterResource(icon), contentDescription = null, modifier = Modifier.size(42.dp))
                    Text(tab.labelKo, fontSize = 12.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal, color = SunsetColors.TextPrimary)
                    Text("$count", fontSize = 10.5.sp, color = SunsetColors.TextMuted)
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // 아래 목록만 스크롤
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            when (selectedTab) {
                LibraryTab.DIALOGUES -> {
                    items(filteredDialogues) { day ->
                        val isDone = day.id in store.completedDayIds
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { detailDay = day },
                            shape = RoundedCornerShape(16.dp),
                            color = SunsetColors.CardBg,
                            border = BorderStroke(1.dp, SunsetColors.CardBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(SunsetColors.LanternOrange.copy(alpha = 0.18f))
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = "Day ${day.dayNumber}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SunsetColors.LanternOrange
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = day.titleKo,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SunsetColors.TextPrimary
                                    )
                                    Text(
                                        text = "${day.titleEn} · 표현 ${day.allExpressions.size}개",
                                        fontSize = 12.sp,
                                        color = SunsetColors.TextSecondary
                                    )
                                }
                                val isToday = day.id == store.todayPlan.dayPack.id
                                val (label, fg, bg) = when {
                                    isDone -> Triple("완료", SunsetColors.SuccessMint, Color(0xFFE3F3EA))
                                    isToday -> Triple("오늘", SunsetColors.LanternOrange, Color(0xFFFBE3CC))
                                    else -> Triple("새로", SunsetColors.TextSecondary, SunsetColors.CardBgElevated)
                                }
                                Text(
                                    label,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = fg,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(bg)
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                LibraryTab.EXPRESSIONS -> {
                    itemsIndexed(filteredExpressions) { idx, expr ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { detailExprIdx = idx },
                            shape = RoundedCornerShape(16.dp),
                            color = SunsetColors.CardBg,
                            border = BorderStroke(1.dp, SunsetColors.CardBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // 표현 카드 왼쪽 작은 스피커 아이콘
                                SpeakerIconButton(
                                    onClick = { store.tts.speak(expr.english) },
                                    size = 34.dp
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = expr.english,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = SunsetColors.TextPrimary
                                        )
                                        Text(
                                            text = "Day ${expr.dayNumber}",
                                            fontSize = 10.sp,
                                            color = SunsetColors.TextMuted
                                        )
                                    }
                                    Text(
                                        text = expr.meaningKo,
                                        fontSize = 13.sp,
                                        color = SunsetColors.LanternOrange
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(SunsetColors.LanternPink.copy(alpha = 0.16f))
                                        .padding(horizontal = 7.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = expr.pronunciationTip.category.badgeText,
                                        fontSize = 10.sp,
                                        color = SunsetColors.LanternPink
                                    )
                                }
                            }
                        }
                    }
                }

                LibraryTab.GRAMMAR -> {
                    items(filteredGrammar) { g ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { detailGrammar = g },
                            shape = RoundedCornerShape(16.dp),
                            color = SunsetColors.CardBg,
                            border = BorderStroke(1.dp, SunsetColors.CardBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Day ${g.dayNumber} · ${g.titleKo}",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SunsetColors.TextPrimary
                                )
                                Text(
                                    text = g.patternEn,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SunsetColors.LanternOrange
                                )
                                Text(
                                    text = g.explanationKo,
                                    fontSize = 12.sp,
                                    color = SunsetColors.TextSecondary,
                                    maxLines = 2
                                )
                            }
                        }
                    }
                }

                LibraryTab.WORDS -> {
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("★ 별표 ${starredWordList.size}", "자주 틀림 ${weakWordList.size}", "모든 단어 ${allWordList.size}").forEachIndexed { i, label ->
                                val on = wordFilter == i
                                Text(
                                    text = label,
                                    fontSize = 12.sp,
                                    fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                                    color = if (on) SunsetColors.Latte else SunsetColors.TextSecondary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (on) SunsetColors.Espresso else SunsetColors.CardBgElevated)
                                        .clickable { wordFilter = i }
                                        .padding(vertical = 7.dp)
                                )
                            }
                        }
                    }
                    if (shownWords.isNotEmpty()) {
                        item {
                            com.englishroad.app.ui.components.LanternButton(
                                text = (if (wordFilter == 0) "★ 단어장만" else if (wordFilter == 1) "자주 틀린 단어만" else "이 단계 단어") + " 복습하기 (${shownWords.size})",
                                onClick = { store.openWordbookReview(shownWords, if (wordFilter == 0) "단어장 복습" else if (wordFilter == 1) "자주 틀린 단어 복습" else "단어 복습") },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else {
                        item {
                            Text(
                                text = when (wordFilter) {
                                    0 -> "아직 단어장이 비어 있어요.\n'표현·단어 배우기'나 복습 카드에서 ☆를 누르면 여기에 모여요."
                                    1 -> "자주 틀린 단어가 아직 없어요."
                                    else -> "이 단계에는 아직 단어가 없어요."
                                },
                                fontSize = 13.sp,
                                color = SunsetColors.TextSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(24.dp)
                            )
                        }
                    }
                    items(shownWords, key = { it.id }) { w ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = SunsetColors.CardBg,
                            border = BorderStroke(1.dp, SunsetColors.CardBorder)
                        ) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                // 왼쪽에 단어 그림. 그림이 없는 단어는 자리만 비워 글자 줄을 맞춤
                                if (!com.englishroad.app.ui.components.WordPic(w.id, 64.dp)) Spacer(Modifier.width(64.dp))
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(w.english, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = SunsetColors.TextPrimary)
                                        if (w.pos.isNotBlank()) Text(w.pos, fontSize = 10.sp, color = SunsetColors.TextMuted)
                                    }
                                    Text(w.meaningKo, fontSize = 13.sp, color = SunsetColors.LanternOrange)
                                    Text("${w.stage}단계 Day ${w.dayNumber} · ${w.dayTitleKo}", fontSize = 10.5.sp, color = SunsetColors.TextMuted)
                                }
                                Spacer(Modifier.width(8.dp))
                                SpeakerIconButton(onClick = { store.tts.speak(w.english) }, size = 34.dp)
                                Spacer(Modifier.width(2.dp))
                                val on = store.isStarred(w.id)
                                Text(
                                    if (on) "★" else "☆",
                                    fontSize = 22.sp,
                                    color = Color(0xFFD9A100),
                                    modifier = Modifier.clip(RoundedCornerShape(50)).clickable { store.toggleStar(w.id) }.padding(6.dp)
                                )
                            }
                        }
                    }
                }

                LibraryTab.MY_CARDS -> {
                    if (filteredCards.isEmpty()) {
                        item {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = SunsetColors.CardBg,
                                border = BorderStroke(1.dp, SunsetColors.CardBorder)
                            ) {
                                Text(
                                    text = "아직 복습 카드가 없어요.\n오늘의 표현을 익히거나 AI 선생님에게 교정을 받으면 여기에 차곡차곡 쌓여요.",
                                    fontSize = 13.sp,
                                    color = SunsetColors.TextSecondary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(24.dp)
                                )
                            }
                        }
                    } else {
                        items(filteredCards) { card ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = SunsetColors.CardBg,
                                border = BorderStroke(1.dp, SunsetColors.CardBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    SpeakerIconButton(onClick = { store.tts.speak(card.english) }, size = 34.dp)
                                    Spacer(Modifier.width(10.dp))
                                    if (card.cardType == CardType.WORD && com.englishroad.app.ui.components.WordPic(card.cardId, 56.dp)) Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = when (card.cardType) { CardType.CORRECTION -> "AI 교정 문장"; CardType.WORD -> "단어"; else -> "익힌 표현" },
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (card.cardType == CardType.CORRECTION) SunsetColors.LanternPink else SunsetColors.SuccessMint
                                        )
                                        Text(
                                            text = card.english,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = SunsetColors.TextPrimary
                                        )
                                        Text(
                                            text = card.meaningKo,
                                            fontSize = 12.sp,
                                            color = SunsetColors.TextSecondary
                                        )
                                    }
                                    Text(
                                        text = "${card.intervalDays}일 간격",
                                        fontSize = 11.sp,
                                        color = SunsetColors.TextMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // 표현 상세 다이얼로그 (이전/다음 이동 지원)
    detailExprIdx?.let { idx ->
        val expr = filteredExpressions.getOrNull(idx)
        if (expr != null) {
            AlertDialog(
                onDismissRequest = { detailExprIdx = null },
                containerColor = SunsetColors.CardBg,
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SpeakerIconButton(onClick = { store.tts.speak(expr.english) }, size = 36.dp)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(expr.english, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = SunsetColors.LanternOrange)
                            Text(expr.meaningKo, fontSize = 13.sp, color = SunsetColors.TextPrimary)
                        }
                    }
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(expr.situationKo, fontSize = 13.sp, color = SunsetColors.TextSecondary)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SunsetColors.NightBg
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    "발음 팁 (${expr.pronunciationTip.category.labelKo}): ${expr.pronunciationTip.focusText}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SunsetColors.LanternPink
                                )
                                Text(expr.pronunciationTip.tipKo, fontSize = 12.sp, color = SunsetColors.TextPrimary)
                            }
                        }
                        expr.examples.forEach { ex ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { store.tts.speak(ex.en) }
                            ) {
                                SpeakerIconButton(onClick = { store.tts.speak(ex.en) }, size = 28.dp)
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(ex.en, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = SunsetColors.TextPrimary)
                                    Text(ex.ko, fontSize = 11.sp, color = SunsetColors.TextSecondary)
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    Row {
                        if (idx > 0) {
                            TextButton(onClick = { detailExprIdx = idx - 1 }) {
                                Text("◀ 이전", color = SunsetColors.TextSecondary)
                            }
                        }
                        if (idx < filteredExpressions.lastIndex) {
                            TextButton(onClick = { detailExprIdx = idx + 1 }) {
                                Text("다음 ▶", color = SunsetColors.LanternOrange)
                            }
                        }
                        TextButton(onClick = { detailExprIdx = null }) {
                            Text("닫기", color = SunsetColors.TextPrimary)
                        }
                    }
                }
            )
        }
    }

    // 문법 상세
    detailGrammar?.let { g ->
        AlertDialog(
            onDismissRequest = { detailGrammar = null },
            containerColor = SunsetColors.CardBg,
            title = {
                Text(g.titleKo, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = SunsetColors.TextPrimary)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(g.patternEn, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = SunsetColors.LanternOrange)
                    Text(g.explanationKo, fontSize = 13.sp, color = SunsetColors.TextSecondary)
                    g.examples.forEach { ex ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SpeakerIconButton(onClick = { store.tts.speak(ex.en) }, size = 28.dp)
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(ex.en, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = SunsetColors.TextPrimary)
                                Text(ex.ko, fontSize = 11.sp, color = SunsetColors.TextSecondary)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { detailGrammar = null }) {
                    Text("닫기", color = SunsetColors.LanternOrange)
                }
            }
        )
    }

    // 대화 상세 → 바로 복습 또는 역할극 이동
    detailDay?.let { day ->
        AlertDialog(
            onDismissRequest = { detailDay = null },
            containerColor = SunsetColors.CardBg,
            title = {
                Text("Day ${day.dayNumber} · ${day.titleKo}", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = SunsetColors.TextPrimary)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(day.dialogue.situationKo, fontSize = 13.sp, color = SunsetColors.TextSecondary)
                    Text(
                        "핵심 표현: ${day.expressions.joinToString(", ") { it.english }}",
                        fontSize = 12.sp,
                        color = SunsetColors.LanternOrange
                    )
                }
            },
            confirmButton = {
                Row {
                    TextButton(onClick = {
                        detailDay = null
                        store.selectActiveDay(day.id)
                        store.openStep(day, DayStep.DIALOGUE_PRACTICE)
                    }) {
                        Text("대본·역할극", color = SunsetColors.LanternOrange)
                    }
                    TextButton(onClick = {
                        detailDay = null
                        store.openStep(day, DayStep.AI_ROLEPLAY)
                    }) {
                        Text("AI 회화", color = SunsetColors.LanternPink)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { detailDay = null }) {
                    Text("닫기", color = SunsetColors.TextSecondary)
                }
            }
        )
    }
}
