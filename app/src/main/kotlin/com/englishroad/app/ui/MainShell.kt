package com.englishroad.app.ui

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.englishroad.app.state.ActiveOverlay
import com.englishroad.app.state.AppStore
import com.englishroad.app.state.BottomTab
import com.englishroad.app.ui.components.LineIconType
import com.englishroad.app.ui.components.LevelUpDialog
import com.englishroad.app.ui.components.SunsetLineIcon
import com.englishroad.app.ui.components.SunsetWaveBackground
import com.englishroad.app.ui.screens.AiChatScreen
import com.englishroad.app.ui.screens.GhostReviewScreen
import com.englishroad.app.ui.screens.LeechFlowScreen
import com.englishroad.app.ui.screens.WeakPracticeScreen
import com.englishroad.app.ui.screens.ConversationHubScreen
import com.englishroad.app.ui.screens.DialogueListenFlowScreen
import com.englishroad.app.ui.screens.DialoguePracticeFlowScreen
import com.englishroad.app.ui.screens.ExpressionsGrammarFlowScreen
import com.englishroad.app.ui.screens.LibraryScreen
import com.englishroad.app.ui.screens.OnboardingScreen
import com.englishroad.app.ui.screens.ReviewFlowScreen
import com.englishroad.app.ui.screens.SettingsScreen
import com.englishroad.app.ui.screens.ShortReadingFlowScreen
import com.englishroad.app.ui.screens.StatsScreen
import com.englishroad.app.ui.screens.TodayScreen
import com.englishroad.app.ui.theme.SunsetColors

@Composable
fun EnglishRoadAppRoot(
    store: AppStore,
    onRequestMicPermission: ((Boolean) -> Unit) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SunsetColors.NightBg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        val levelNow = store.learningStats.level
        if (store.onboardingDone && levelNow > store.lastSeenLevel && store.activeOverlay == ActiveOverlay.None) {
            LevelUpDialog(level = levelNow, newBadges = emptyList(), onDismiss = { store.acknowledgeLevel(levelNow) })
        }
        if (!store.onboardingDone) {
            OnboardingScreen(
                store = store,
                onRequestMicPermission = onRequestMicPermission
            )
        } else {
            when (val overlay = store.activeOverlay) {
                is ActiveOverlay.ReviewFlow -> ReviewFlowScreen(store, overlay.dayPack, onRequestMicPermission)
                is ActiveOverlay.DialogueListenFlow -> DialogueListenFlowScreen(store, overlay.dayPack)
                is ActiveOverlay.ExpressionsGrammarFlow -> ExpressionsGrammarFlowScreen(store, overlay.dayPack, onRequestMicPermission)
                is ActiveOverlay.DialoguePracticeFlow -> DialoguePracticeFlowScreen(store, overlay.dayPack, onRequestMicPermission)
                is ActiveOverlay.ShortReadingFlow -> ShortReadingFlowScreen(store, overlay.dayPack)
                is ActiveOverlay.WordbookReview -> ReviewFlowScreen(store, null, onRequestMicPermission, cards = overlay.cards, titleKo = overlay.titleKo)
                ActiveOverlay.GhostReview -> GhostReviewScreen(store)
                is ActiveOverlay.WeakPractice -> WeakPracticeScreen(store, overlay.slip, onRequestMicPermission)
                ActiveOverlay.LeechFlow -> LeechFlowScreen(store)
                is ActiveOverlay.AiRoleplayFlow -> AiChatScreen(store, overlay.dayPack, overlay.freeTopic, onRequestMicPermission)
                ActiveOverlay.None -> {
                    SunsetWaveBackground {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Box(modifier = Modifier.weight(1f)) {
                                when (store.selectedTab) {
                                    BottomTab.TODAY -> TodayScreen(store)
                                    BottomTab.LIBRARY -> LibraryScreen(store)
                                    BottomTab.AI_CHAT -> ConversationHubScreen(store)
                                    BottomTab.STATS -> StatsScreen(store)
                                    BottomTab.SETTINGS -> SettingsScreen(store)
                                }
                            }
                            LanternBottomBar(
                                selectedTab = store.selectedTab,
                                onSelectTab = { tab ->
                                    store.tts.stop()
                                    store.speech.stop()
                                    store.selectedTab = tab
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 하단 메뉴: 오늘 / 라이브러리 / 회화 / 통계 / 설정
 * 선 아이콘 + 지금 화면만 등불색 알약(gradient pill)으로 표시
 */
@Composable
private fun LanternBottomBar(
    selectedTab: BottomTab,
    onSelectTab: (BottomTab) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(SunsetColors.Espresso)
            .padding(horizontal = 8.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomTab.entries.forEach { tab ->
                val isSelected = tab == selectedTab
                val icon = when (tab) {
                    BottomTab.TODAY -> LineIconType.HOME
                    BottomTab.LIBRARY -> LineIconType.LIBRARY
                    BottomTab.AI_CHAT -> LineIconType.CHAT
                    BottomTab.STATS -> LineIconType.STATS
                    BottomTab.SETTINGS -> LineIconType.SETTINGS
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .then(
                            if (isSelected) Modifier.background(SunsetColors.LanternBrush)
                            else Modifier
                        )
                        .clickable { onSelectTab(tab) }
                        .padding(horizontal = if (isSelected) 14.dp else 10.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        SunsetLineIcon(
                            type = icon,
                            tint = if (isSelected) Color.White else Color(0xFFC9B39C),
                            size = 20.dp,
                            strokeWidth = if (isSelected) 2.3f else 1.8f
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = tab.labelKo,
                            fontSize = 10.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) Color.White else Color(0xFFC9B39C)
                        )
                    }
                }
            }
        }
    }
}
