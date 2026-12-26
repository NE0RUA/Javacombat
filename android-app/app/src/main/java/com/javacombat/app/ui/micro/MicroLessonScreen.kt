package com.javacombat.app.ui.micro

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.javacombat.app.audio.Haptics
import com.javacombat.app.audio.SoundEngine
import com.javacombat.app.ui.app.AppViewModel
import com.javacombat.app.ui.theme.AppIcons
import com.javacombat.app.ui.theme.CodeBlockCard
import com.javacombat.app.ui.theme.ObsidianButton
import com.javacombat.app.ui.theme.ObsidianCard
import com.javacombat.app.ui.theme.ObsidianColors
import com.javacombat.app.ui.theme.ObsidianMotion
import com.javacombat.app.ui.theme.ObsidianProgressBar
import com.javacombat.app.ui.theme.PillTag
import com.javacombat.app.ui.theme.ProgressiveBlurTopScrim
import com.javacombat.app.ui.theme.RichText
import com.javacombat.app.ui.theme.rememberBlurBackdrop
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.TabRow
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.utils.overScrollVertical
import kotlin.math.abs

@Composable
fun MicroLessonScreen(viewModel: AppViewModel) {
    val curriculum by viewModel.curriculum.collectAsState()
    val favoriteIds by viewModel.favoriteCardIds.collectAsState()
    val activeUnitId by viewModel.activeMicroUnitId.collectAsState()
    val activeCardId by viewModel.activeMicroCardId.collectAsState()
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val allEntries = remember(curriculum) {
        curriculum.allUnits().flatMap { u -> u.cards.map { c -> u to c } }
    }
    val currentIndex = remember(allEntries, activeUnitId, activeCardId) {
        val byCard = if (activeCardId != null) allEntries.indexOfFirst { it.second.id == activeCardId } else -1
        if (byCard >= 0) byCard
        else allEntries.indexOfFirst { it.first.id == activeUnitId }.coerceAtLeast(0)
    }

    val currentPair = allEntries.getOrNull(currentIndex)
    var showToc by remember { mutableStateOf(false) }
    var headerHeightPx by remember { mutableIntStateOf(0) }
    val headerHeightDp = with(density) { headerHeightPx.toDp() }
    val topBackdrop = rememberBlurBackdrop(ObsidianColors.Background)

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 2 })
    var lastSettledPage by remember { mutableIntStateOf(0) }

    LaunchedEffect(currentPair?.second?.id) {
        if (pagerState.currentPage != 0) pagerState.scrollToPage(0)
        lastSettledPage = 0
    }

    LaunchedEffect(pagerState.settledPage) {
        if (pagerState.settledPage != lastSettledPage) {
            lastSettledPage = pagerState.settledPage
            viewModel.sound.play(SoundEngine.Sfx.PAGE_TURN)
            Haptics.tap(view)
        }
    }

    if (currentPair == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("暂无微课内容", color = ObsidianColors.TextMuted)
        }
        return
    }

    val (unit, card) = currentPair
    val isFav = favoriteIds.containsKey(card.id)
    val unitCards = unit.cards
    val indexInUnit = unitCards.indexOfFirst { it.id == card.id }.coerceAtLeast(0)

    // Spring overshoot pop on favorite star toggle
    val favScale = remember { Animatable(1f) }
    LaunchedEffect(isFav) {
        favScale.snapTo(0.72f)
        favScale.animateTo(1f, animationSpec = spring(dampingRatio = 0.42f, stiffness = 520f))
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Full-bleed scrollable layer sampled by top progressive blur scrim
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (topBackdrop != null) Modifier.layerBackdrop(topBackdrop) else Modifier),
        ) {
            AnimatedContent(
                targetState = currentIndex,
                transitionSpec = {
                    val forward = targetState >= initialState
                    val enter = slideInHorizontally(ObsidianMotion.standardTween(320)) {
                        if (forward) it / 6 else -it / 6
                    } + scaleIn(ObsidianMotion.standardTween(320), initialScale = 0.94f) +
                        fadeIn(ObsidianMotion.standardTween(240))
                    val exit = slideOutHorizontally(ObsidianMotion.standardTween(240)) {
                        if (forward) -it / 8 else it / 8
                    } + scaleOut(ObsidianMotion.standardTween(240), targetScale = 0.96f) +
                        fadeOut(ObsidianMotion.standardTween(180))
                    enter togetherWith exit
                },
                modifier = Modifier.fillMaxSize(),
                label = "microCardSwitch",
            ) { idx ->
                val (entryUnit, entryCard) = allEntries.getOrNull(idx) ?: currentPair
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                ) { page ->
                    val pageOffset = pagerState.getOffsetDistanceInPages(page)
                    val absOffset = abs(pageOffset).coerceIn(0f, 1f)
                    val pageMod = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val s = 1f - absOffset * 0.08f
                            scaleX = s
                            scaleY = s
                            rotationY = pageOffset * -10f
                            alpha = 1f - absOffset * 0.40f
                            cameraDistance = 14f * density.density
                        }
                        .padding(horizontal = 16.dp)

                    if (page == 0) {
                        Column(
                            modifier = pageMod
                                .overScrollVertical()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Spacer(Modifier.height(headerHeightDp + 10.dp))
                            if (entryCard.plainExplain.isNotBlank()) {
                                ObsidianCard(
                                    containerColor = ObsidianColors.Sky.copy(alpha = 0.10f),
                                    borderColor = ObsidianColors.Sky.copy(alpha = 0.30f),
                                    contentPadding = PaddingValues(14.dp),
                                ) {
                                    Text("大白话理解", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ObsidianColors.Sky)
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = entryCard.plainExplain,
                                        fontSize = 13.sp,
                                        lineHeight = 20.sp,
                                        color = ObsidianColors.TextPrimary,
                                    )
                                }
                            }

                            InteractiveMicroLab(
                                card = entryCard,
                                unitId = entryUnit.id,
                                onPlayClick = {
                                    viewModel.sound.play(SoundEngine.Sfx.CLICK)
                                    Haptics.tap(view)
                                },
                                onPlayGem = {
                                    viewModel.sound.play(SoundEngine.Sfx.GEM)
                                    Haptics.confirm(view)
                                },
                                onPlayError = {
                                    viewModel.sound.play(SoundEngine.Sfx.ERROR)
                                    Haptics.reject(view)
                                },
                            )

                            ObsidianButton(
                                text = "右滑或点此 → 查看 4 色考点精讲",
                                onClick = {
                                    viewModel.sound.play(SoundEngine.Sfx.PAGE_TURN)
                                    scope.launch { pagerState.animateScrollToPage(1) }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                accent = ObsidianColors.CardHigh,
                            )
                            Spacer(
                                Modifier
                                    .navigationBarsPadding()
                                    .height(154.dp),
                            )
                        }
                    } else {
                        Column(
                            modifier = pageMod
                                .overScrollVertical()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Spacer(Modifier.height(headerHeightDp + 10.dp))
                            // 4-color legend
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                PillTag("重点", ObsidianColors.Amber, fontSize = 10.sp)
                                PillTag("结论", ObsidianColors.Green, fontSize = 10.sp)
                                PillTag("易错", ObsidianColors.Red, fontSize = 10.sp)
                                PillTag("语法", ObsidianColors.Sky, fontSize = 10.sp)
                            }

                            ObsidianCard(contentPadding = PaddingValues(14.dp)) {
                                entryCard.bullets.forEachIndexed { bIdx, bullet ->
                                    Row(modifier = Modifier.padding(bottom = if (bIdx < entryCard.bullets.lastIndex) 10.dp else 0.dp)) {
                                        Text("▸ ", fontSize = 13.sp, color = ObsidianColors.Amber, fontWeight = FontWeight.Black)
                                        RichText(bullet, modifier = Modifier.weight(1f))
                                    }
                                }
                            }

                            if (entryCard.codeExample.isNotBlank()) {
                                CodeBlockCard(code = entryCard.codeExample, label = "代码示例")
                            }

                            if (entryCard.trap.isNotBlank()) {
                                ObsidianCard(
                                    containerColor = ObsidianColors.Red.copy(alpha = 0.11f),
                                    borderColor = ObsidianColors.Red.copy(alpha = 0.35f),
                                    contentPadding = PaddingValues(14.dp),
                                ) {
                                    Text("高频考场陷阱", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ObsidianColors.Red)
                                    Spacer(Modifier.height(4.dp))
                                    RichText(entryCard.trap, color = Color(0xFFFFD8D5))
                                }
                            }

                            ObsidianButton(
                                text = "去试炼本单元真题（${entryUnit.questionIds.size} 题）",
                                onClick = { viewModel.openTrial(unitId = entryUnit.id) },
                                modifier = Modifier.fillMaxWidth(),
                                accent = ObsidianColors.Amber,
                                textColor = ObsidianColors.Background,
                            )
                            Spacer(
                                Modifier
                                    .navigationBarsPadding()
                                    .height(154.dp),
                            )
                        }
                    }
                }
            }
        }

        // Overlapping Progressive-Blur Header Scrim (no hard cut when scrolling cards under header)
        ProgressiveBlurTopScrim(
            backdrop = topBackdrop,
            overhang = 20.dp,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .onSizeChanged { headerHeightPx = it.height },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp),
            ) {
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(
                        onClick = {
                            viewModel.sound.play(SoundEngine.Sfx.MODAL_OPEN)
                            showToc = true
                        },
                        backgroundColor = ObsidianColors.Card.copy(alpha = 0.85f),
                        cornerRadius = 14.dp,
                    ) {
                        Icon(AppIcons.ListView, contentDescription = "目录", tint = ObsidianColors.Amber, modifier = Modifier.size(20.dp))
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = unit.templeName.ifBlank { unit.title },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ObsidianColors.Amber,
                            maxLines = 1,
                        )
                        Text(
                            text = "卡 ${currentIndex + 1}/${allEntries.size} · 本章 ${indexInUnit + 1}/${unitCards.size}",
                            fontSize = 10.sp,
                            color = ObsidianColors.TextMuted,
                        )
                    }
                    IconButton(
                        onClick = { viewModel.toggleFavoriteCard(card.id, unit.id, view) },
                        backgroundColor = if (isFav) ObsidianColors.Amber.copy(alpha = 0.22f) else ObsidianColors.Card.copy(alpha = 0.85f),
                        cornerRadius = 14.dp,
                    ) {
                        Icon(
                            imageVector = if (isFav) AppIcons.FavoritesFill else AppIcons.Favorites,
                            contentDescription = if (isFav) "取消收藏" else "收藏到魔典",
                            tint = if (isFav) ObsidianColors.Amber else ObsidianColors.TextSecondary,
                            modifier = Modifier
                                .size(20.dp)
                                .graphicsLayer {
                                    scaleX = favScale.value
                                    scaleY = favScale.value
                                },
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Card Title & Exam Tag
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (card.examTag.isNotBlank()) {
                        PillTag(card.examTag, ObsidianColors.Red, fontSize = 10.sp)
                    }
                    PillTag(
                        text = if (pagerState.currentPage == 0) "第 1 页 · 互动示范" else "第 2 页 · 考点精讲",
                        color = ObsidianColors.Sky,
                        fontSize = 10.sp,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = card.title,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    color = ObsidianColors.TextPrimary,
                    lineHeight = 26.sp,
                )
                Spacer(Modifier.height(10.dp))

                // Progress + Page Switcher TabRow
                ObsidianProgressBar(
                    progress = ((currentIndex * 2 + pagerState.currentPage + 1).toFloat() / (allEntries.size * 2).coerceAtLeast(1)),
                    color = ObsidianColors.Sky,
                    height = 4.dp,
                )
                Spacer(Modifier.height(10.dp))
                TabRow(
                    tabs = listOf("第 1 页 · 互动示范", "第 2 页 · 考点精讲"),
                    selectedTabIndex = pagerState.currentPage,
                    onTabSelected = { target ->
                        viewModel.sound.play(SoundEngine.Sfx.PAGE_TURN)
                        scope.launch { pagerState.animateScrollToPage(target) }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    minWidth = 100.dp,
                    maxWidth = 200.dp,
                )
                Spacer(Modifier.height(6.dp))
            }
        }

        // Prev / Next Card Bar pinned cleanly above HyperOS 4 GlassNavigationBar
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 84.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            IconButton(
                onClick = {
                    if (currentIndex > 0) {
                        val (pu, pc) = allEntries[currentIndex - 1]
                        viewModel.sound.play(SoundEngine.Sfx.PAGE_TURN)
                        viewModel.setLastCard(pc.id, pu.id)
                    }
                },
                enabled = currentIndex > 0,
                backgroundColor = ObsidianColors.Card.copy(alpha = 0.92f),
                cornerRadius = 14.dp,
            ) {
                Icon(
                    AppIcons.ChevronBackward,
                    contentDescription = "上一张",
                    tint = if (currentIndex > 0) ObsidianColors.TextPrimary else ObsidianColors.TextTertiary,
                )
            }
            ObsidianButton(
                text = if (currentIndex < allEntries.lastIndex) "下一张知识点" else "已到最后一张 · 去试炼",
                onClick = {
                    if (currentIndex < allEntries.lastIndex) {
                        val (nu, nc) = allEntries[currentIndex + 1]
                        viewModel.sound.play(SoundEngine.Sfx.PAGE_TURN)
                        viewModel.setLastCard(nc.id, nu.id)
                    } else {
                        viewModel.openTrial(unitId = unit.id)
                    }
                },
                modifier = Modifier.weight(1f),
                accent = ObsidianColors.Blue,
            )
            IconButton(
                onClick = {
                    if (currentIndex < allEntries.lastIndex) {
                        val (nu, nc) = allEntries[currentIndex + 1]
                        viewModel.sound.play(SoundEngine.Sfx.PAGE_TURN)
                        viewModel.setLastCard(nc.id, nu.id)
                    }
                },
                enabled = currentIndex < allEntries.lastIndex,
                backgroundColor = ObsidianColors.Card.copy(alpha = 0.92f),
                cornerRadius = 14.dp,
            ) {
                Icon(
                    AppIcons.ChevronForward,
                    contentDescription = "下一张",
                    tint = if (currentIndex < allEntries.lastIndex) ObsidianColors.TextPrimary else ObsidianColors.TextTertiary,
                )
            }
        }

        // TOC OverlayBottomSheet listing all 12 units & 48 cards
        OverlayBottomSheet(
            show = showToc,
            title = "微课目录（${allEntries.size} 张精讲卡）",
            backgroundColor = ObsidianColors.SheetBg,
            onDismissRequest = { showToc = false },
            endAction = {
                IconButton(onClick = { showToc = false }) {
                    Icon(AppIcons.Close, contentDescription = "关闭", tint = ObsidianColors.TextSecondary)
                }
            },
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 280.dp, max = 520.dp)
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(curriculum.allUnits(), key = { it.id }) { u ->
                    ObsidianCard(
                        containerColor = ObsidianColors.CardHigh,
                        cornerRadius = 16.dp,
                        contentPadding = PaddingValues(12.dp),
                    ) {
                        Text(u.templeName.ifBlank { u.title }, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = ObsidianColors.Amber)
                        Spacer(Modifier.height(6.dp))
                        u.cards.forEach { c ->
                            val selected = c.id == card.id
                            val faved = favoriteIds.containsKey(c.id)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ObsidianButton(
                                    text = (if (faved) "★ " else "") + c.title,
                                    onClick = {
                                        showToc = false
                                        viewModel.sound.play(SoundEngine.Sfx.PAGE_TURN)
                                        viewModel.setLastCard(c.id, u.id)
                                    },
                                    modifier = Modifier.weight(1f),
                                    accent = if (selected) ObsidianColors.Blue else ObsidianColors.Card,
                                    minHeight = 40.dp,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
