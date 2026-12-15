package com.englishroad.app.ui.screens

import androidx.compose.foundation.BorderStroke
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
    GRAMMAR("문법"),
    MY_CARDS("내 복습")
}

@Composable
fun LibraryScreen(store: AppStore) {
    var selectedTab by remember { mutableStateOf(LibraryTab.EXPRESSIONS) }
    var searchQuery by remember { mutableStateOf("") }

    var detailExprIdx by remember { mutableStateOf<Int?>(null) }
    var detailGrammar by remember { mutableStateOf<GrammarItem?>(null) }
    var detailDay by remember { mutableStateOf<DayPack?>(null) }

    val filteredDialogues = remember(searchQuery) { store.catalog.searchDialogues(searchQuery) }
    val filteredExpressions = remember(searchQuery) { store.catalog.searchExpressions(searchQuery) }
    val filteredGrammar = remember(searchQuery) { store.catalog.searchGrammar(searchQuery) }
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
        // 상단 고정 헤더 + 카테고리 탭 + 검색
        Text(
            text = "라이브러리",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = SunsetColors.TextPrimary
        )
        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LibraryTab.entries.forEach { tab ->
                val active = selectedTab == tab
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { selectedTab = tab },
                    shape = RoundedCornerShape(14.dp),
                    color = if (active) SunsetColors.LanternOrange.copy(alpha = 0.22f) else SunsetColors.CardBg,
                    border = BorderStroke(1.dp, if (active) SunsetColors.LanternOrange else SunsetColors.CardBorder)
                ) {
                    Text(
                        text = tab.labelKo,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (active) SunsetColors.LanternOrange else SunsetColors.TextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 10.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("영어 표현, 한국어 뜻, 상황 검색", fontSize = 13.sp, color = SunsetColors.TextMuted) },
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
                                if (isDone) {
                                    Text("완료", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = SunsetColors.SuccessMint)
                                }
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
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (card.cardType == CardType.CORRECTION) "AI 교정 문장" else "익힌 표현",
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
