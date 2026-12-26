package com.javacombat.app.ui.grimoire

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.javacombat.app.audio.Haptics
import com.javacombat.app.audio.SoundEngine
import com.javacombat.app.data.FsrsEngine
import com.javacombat.app.model.QUESTION_TYPE_LABELS
import com.javacombat.app.ui.app.AppViewModel
import com.javacombat.app.ui.theme.AnimatedCounterText
import com.javacombat.app.ui.theme.AppIcons
import com.javacombat.app.ui.theme.EmptyStateCard
import com.javacombat.app.ui.theme.ObsidianButton
import com.javacombat.app.ui.theme.ObsidianCard
import com.javacombat.app.ui.theme.ObsidianColors
import com.javacombat.app.ui.theme.ObsidianMotion
import com.javacombat.app.ui.theme.PillTag
import com.javacombat.app.ui.theme.ReadinessArcGauge
import com.javacombat.app.ui.theme.RichText
import com.javacombat.app.ui.theme.rememberBlurBackdrop
import com.javacombat.app.ui.theme.staggeredEntrance
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.TabRow
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.squircle.squircleBackground
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.utils.overScrollVertical

@Composable
fun GrimoireScreen(viewModel: AppViewModel) {
    val radar by viewModel.radar.collectAsState()
    val dueQuestions by viewModel.dueQuestions.collectAsState()
    val favorites by viewModel.favorites.collectAsState()
    val wrongKps by viewModel.wrongKps.collectAsState()
    val questionProgress by viewModel.questionProgress.collectAsState()
    val view = LocalView.current

    val scrollBehavior = MiuixScrollBehavior()
    val listState = rememberLazyListState()
    val topBackdrop = rememberBlurBackdrop(ObsidianColors.Background)
    val contentScrolled by remember(listState) {
        derivedStateOf { listState.canScrollBackward }
    }
    var innerTab by remember { mutableIntStateOf(0) } // 0 错题队列, 1 收藏考点, 2 薄弱排行
    var showClearConfirm by remember { mutableStateOf(false) }
    var showFullMatrix by remember { mutableStateOf(false) }
    val expandedKps = remember { mutableStateListOf<String>() }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            popupHost = {},
            topBar = {
                GlassTopAppBar(
                    title = "封印魔典",
                    largeTitle = "封印魔典",
                    subtitle = "FSRS 记忆雷达 · 错题与收藏",
                    isContentScrolled = contentScrolled,
                    expandable = true,
                    progressiveBlur = true,
                    backdrop = topBackdrop,
                    scrollBehavior = scrollBehavior,
                    bandOverhang = 24.dp,
                    defaultWindowInsetsPadding = true,
                    actions = {
                        GlassIconButton(
                            onClick = {
                                if (dueQuestions.isNotEmpty() || wrongKps.isNotEmpty()) {
                                    viewModel.sound.play(SoundEngine.Sfx.MODAL_OPEN)
                                    showClearConfirm = true
                                }
                            },
                        ) {
                            Icon(
                                AppIcons.Delete,
                                contentDescription = "清空错题记录",
                                tint = if (dueQuestions.isNotEmpty() || wrongKps.isNotEmpty()) ObsidianColors.Red else ObsidianColors.TextTertiary,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        GlassIconButton(onClick = { viewModel.setAssistantVisible(true, view) }) {
                            Icon(AppIcons.Help, contentDescription = "助教", tint = ObsidianColors.Amber)
                        }
                    },
                )
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (topBackdrop != null) Modifier.layerBackdrop(topBackdrop) else Modifier),
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .overScrollVertical()
                        .nestedScroll(scrollBehavior.nestedScrollConnection),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = innerPadding.calculateTopPadding() + 8.dp,
                        bottom = 10.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Top KPI Card with ReadinessArcGauge & AnimatedCounterText
                    item {
                        ObsidianCard(
                            modifier = Modifier.staggeredEntrance(0),
                            cornerRadius = 22.dp,
                            contentPadding = PaddingValues(14.dp),
                        ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ReadinessArcGauge(percent = radar.overallReadiness, size = 72.dp, label = "总准备度")
                            KpiBox("累计已答", radar.totalAnswered, "", ObsidianColors.Blue, Modifier.weight(1f))
                            KpiBox("正确率", radar.accuracyPercent, "%", ObsidianColors.Green, Modifier.weight(1f))
                            KpiBox("收藏", favorites.size, "", ObsidianColors.Amber, Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(10.dp))
                        ObsidianButton(
                            text = if (dueQuestions.isEmpty()) "暂无待复习错题" else "一键攻克错题（${dueQuestions.size} 题）",
                            onClick = { viewModel.openTrial(dueOnly = true) },
                            enabled = dueQuestions.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth(),
                            accent = ObsidianColors.Red,
                        )
                    }
                }

                // 9-Unit Mastery Heatmap Matrix (3x3 summary + toggleable 9x7 detail grid)
                item {
                    ObsidianCard(
                        modifier = Modifier.staggeredEntrance(1),
                        cornerRadius = 22.dp,
                        contentPadding = PaddingValues(14.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("9 大主线单元掌握度热力矩阵", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = ObsidianColors.TextPrimary)
                            PillTag(
                                text = if (showFullMatrix) "收起明细" else "9×7 明细",
                                color = ObsidianColors.Sky,
                                fontSize = 10.sp,
                                onClick = {
                                    showFullMatrix = !showFullMatrix
                                    viewModel.sound.play(SoundEngine.Sfx.TICK)
                                },
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        AnimatedContent(
                            targetState = showFullMatrix,
                            transitionSpec = {
                                (scaleIn(ObsidianMotion.standardTween(260), initialScale = 0.96f) + fadeIn(ObsidianMotion.standardTween(220))) togetherWith
                                    (scaleOut(ObsidianMotion.standardTween(190), targetScale = 0.96f) + fadeOut(ObsidianMotion.standardTween(160)))
                            },
                            label = "heatmapSwitch",
                        ) { full ->
                        if (!full) {
                            val chunks = radar.units.chunked(3)
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                chunks.forEach { row ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        row.forEach { u ->
                                            val tileColor = when {
                                                u.mastery >= 75 -> ObsidianColors.Green
                                                u.mastery >= 40 -> ObsidianColors.Amber
                                                u.attempted > 0 -> ObsidianColors.Red
                                                else -> Color(0xFF4C536A)
                                            }
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .squircleClip(14.dp)
                                                    .squircleBackground(tileColor.copy(alpha = 0.16f), 14.dp)
                                                    .squircleBorder(1.dp, tileColor.copy(alpha = 0.42f), 14.dp)
                                                    .clickable {
                                                        Haptics.tap(view)
                                                        viewModel.openTrial(unitId = u.unitId)
                                                    }
                                                    .padding(vertical = 10.dp, horizontal = 6.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                            ) {
                                                Text("单元 ${u.unitId}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ObsidianColors.TextPrimary)
                                                AnimatedCounterText(value = u.mastery, suffix = "%", fontSize = 17.sp, fontWeight = FontWeight.Black, color = tileColor)
                                                Text("${u.attempted}/${u.total}", fontSize = 9.sp, color = ObsidianColors.TextMuted)
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            // Full 9-unit x 7-question-type tappable heatmap matrix
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Box(modifier = Modifier.width(48.dp)) {
                                            Text("单元", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ObsidianColors.TextMuted)
                                        }
                                        FsrsEngine.ALL_TYPES.forEach { tp ->
                                            Text(
                                                text = QUESTION_TYPE_LABELS[tp] ?: tp,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = ObsidianColors.TextMuted,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.width(46.dp),
                                            )
                                        }
                                    }
                                    radar.units.forEach { u ->
                                        val rowMap = radar.matrix[u.unitId].orEmpty()
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = "U${u.unitId}",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = ObsidianColors.TextPrimary,
                                                modifier = Modifier.width(48.dp),
                                            )
                                            FsrsEngine.ALL_TYPES.forEach { tp ->
                                                val cell = rowMap[tp]
                                                val m = cell?.mastery
                                                val total = cell?.total ?: 0
                                                val cellColor = when {
                                                    total == 0 -> Color(0xFF1F2433)
                                                    (m ?: 0) >= 80 -> ObsidianColors.Green
                                                    (m ?: 0) >= 40 -> ObsidianColors.Amber
                                                    (cell?.attempted ?: 0) > 0 -> ObsidianColors.Red
                                                    else -> Color(0xFF4C536A)
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .width(46.dp)
                                                        .height(32.dp)
                                                        .squircleClip(8.dp)
                                                        .squircleBackground(cellColor.copy(alpha = if (total == 0) 0.25f else 0.22f), 8.dp)
                                                        .squircleBorder(1.dp, cellColor.copy(alpha = if (total == 0) 0.1f else 0.45f), 8.dp)
                                                        .clickable(enabled = total > 0) {
                                                            Haptics.tap(view)
                                                            viewModel.openTrial(unitId = u.unitId, type = tp)
                                                        },
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Text(
                                                        text = if (total == 0) "-" else "${m ?: 0}%",
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (total == 0) ObsidianColors.TextTertiary else cellColor,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        }
                    }
                }

                // Section Tab Switcher
                item {
                    TabRow(
                        tabs = listOf("错题队列(${dueQuestions.size})", "收藏考点(${favorites.size})", "薄弱排行(${wrongKps.size})"),
                        selectedTabIndex = innerTab,
                        onTabSelected = {
                            innerTab = it
                            viewModel.sound.play(SoundEngine.Sfx.TICK)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .staggeredEntrance(2),
                        minWidth = 86.dp,
                        maxWidth = 140.dp,
                    )
                }

                when (innerTab) {
                    0 -> {
                        if (dueQuestions.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    title = "错题队列已清零",
                                    subtitle = "试炼中答错或使用提示卡的题目会自动收录进 FSRS 待复习队列。",
                                )
                            }
                        } else {
                            items(dueQuestions, key = { it.id }) { q ->
                                val wrongCount = questionProgress[q.id]?.wrongCount ?: 0
                                ObsidianCard(
                                    containerColor = ObsidianColors.Card,
                                    cornerRadius = 16.dp,
                                    contentPadding = PaddingValues(13.dp),
                                    onClick = { viewModel.openTrial(dueOnly = true) },
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            PillTag(QUESTION_TYPE_LABELS[q.type] ?: q.type, ObsidianColors.Red, fontSize = 10.sp)
                                            PillTag("单元 ${q.unitId}", ObsidianColors.Blue, fontSize = 10.sp)
                                        }
                                        Text("错 $wrongCount 次", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ObsidianColors.Amber)
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(q.stem, fontSize = 12.sp, lineHeight = 18.sp, color = ObsidianColors.TextPrimary, maxLines = 2)
                                }
                            }
                        }
                    }

                    1 -> {
                        if (favorites.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    title = "还没有收藏的微课考点",
                                    subtitle = "在「微课」页面右上角点击星标按钮即可收藏到这里随时复习。",
                                )
                            }
                        } else {
                            items(favorites, key = { it.cardId }) { item ->
                                ObsidianCard(cornerRadius = 18.dp, contentPadding = PaddingValues(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        PillTag(item.unitTitle.substringBefore('·').trim(), ObsidianColors.Sky, fontSize = 10.sp)
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                "去复习",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = ObsidianColors.Blue,
                                                modifier = Modifier.clickable { viewModel.openMicro(item.unitId, item.cardId) },
                                            )
                                            Text(
                                                "取消",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = ObsidianColors.Red,
                                                modifier = Modifier.clickable { viewModel.toggleFavoriteCard(item.cardId, item.unitId, view) },
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(item.card.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = ObsidianColors.TextPrimary)
                                    Spacer(Modifier.height(4.dp))
                                    item.card.bullets.take(2).forEach { b ->
                                        RichText("▸ $b", fontSize = 12.sp, lineHeight = 18.sp)
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        if (wrongKps.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    title = "暂无薄弱考点统计",
                                    subtitle = "多刷几道真题，这里会按出错次数自动为你排序最薄弱的考点。",
                                )
                            }
                        } else {
                            items(wrongKps.withIndex().toList(), key = { it.value.kpId }) { (rank, g) ->
                                val expanded = expandedKps.contains(g.kpId)
                                ObsidianCard(
                                    cornerRadius = 18.dp,
                                    contentPadding = PaddingValues(14.dp),
                                    onClick = {
                                        if (expanded) expandedKps.remove(g.kpId)
                                        else expandedKps.add(g.kpId)
                                        viewModel.sound.play(SoundEngine.Sfx.TICK)
                                    },
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        PillTag(
                                            text = "#${rank + 1}",
                                            color = if (rank == 0) Color.White else ObsidianColors.Amber,
                                            backgroundColor = if (rank == 0) ObsidianColors.Red else ObsidianColors.Amber.copy(0.2f),
                                            fontSize = 11.sp,
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(g.card.title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = ObsidianColors.TextPrimary)
                                            Text("${g.templeName} · 错题 ${g.wrongQuestionCount} 道", fontSize = 11.sp, color = ObsidianColors.TextMuted)
                                        }
                                        PillTag("错 ${g.totalWrongCount} 次", ObsidianColors.Red, fontSize = 10.sp)
                                    }
                                    if (expanded) {
                                        Spacer(Modifier.height(10.dp))
                                        if (g.card.trap.isNotBlank()) {
                                            RichText(g.card.trap, fontSize = 12.sp, color = Color(0xFFFFD8D5))
                                            Spacer(Modifier.height(8.dp))
                                        }
                                        g.questions.take(4).forEach { wq ->
                                            Text(
                                                "• [错${wq.wrongCount}次] ${wq.stem.take(65)}",
                                                fontSize = 11.sp,
                                                lineHeight = 16.sp,
                                                color = ObsidianColors.TextSecondary,
                                                modifier = Modifier.padding(vertical = 2.dp),
                                            )
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        ObsidianButton(
                                            text = "查看该考点微课",
                                            onClick = { viewModel.openMicro(g.unitId, g.kpId) },
                                            modifier = Modifier.fillMaxWidth(),
                                            accent = ObsidianColors.Blue,
                                            minHeight = 38.dp,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Spacer(
                        modifier = Modifier
                            .navigationBarsPadding()
                            .height(96.dp),
                    )
                }
            }
            }
        }

        // Two-Step Clear Wrong Queue OverlayBottomSheet Confirmation
        OverlayBottomSheet(
            show = showClearConfirm,
            title = "确认清空错题记录？",
            backgroundColor = ObsidianColors.SheetBg,
            onDismissRequest = { showClearConfirm = false },
            endAction = {
                IconButton(onClick = { showClearConfirm = false }) {
                    Icon(AppIcons.Close, contentDescription = "关闭", tint = ObsidianColors.TextSecondary)
                }
            },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ObsidianCard(
                    containerColor = ObsidianColors.Red.copy(alpha = 0.12f),
                    borderColor = ObsidianColors.Red.copy(alpha = 0.40f),
                    contentPadding = PaddingValues(14.dp),
                ) {
                    Text(
                        "此操作将清空所有 FSRS 待复习错题与薄弱排行记录，但会完整保留你的经验值（XP）、等级、战场通关星级以及已收藏考点。",
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        color = ObsidianColors.TextPrimary,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ObsidianButton(
                        text = "取消",
                        onClick = { showClearConfirm = false },
                        modifier = Modifier.weight(1f),
                        accent = ObsidianColors.CardHigh,
                    )
                    ObsidianButton(
                        text = "确认清空",
                        onClick = {
                            showClearConfirm = false
                            viewModel.clearWrongQueue(view)
                        },
                        modifier = Modifier.weight(1f),
                        accent = ObsidianColors.Red,
                    )
                }
            }
        }
    }
}

@Composable
private fun KpiBox(label: String, value: Int, suffix: String, color: Color, modifier: Modifier) {
    Column(
        modifier = modifier
            .squircleClip(16.dp)
            .squircleBackground(Color.White.copy(alpha = 0.04f), 16.dp)
            .squircleBorder(1.dp, ObsidianColors.InnerHighlight, 16.dp)
            .padding(vertical = 12.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AnimatedCounterText(value = value, suffix = suffix, fontSize = 18.sp, fontWeight = FontWeight.Black, color = color)
        Spacer(Modifier.height(2.dp))
        Text(label, fontSize = 10.sp, color = ObsidianColors.TextMuted, maxLines = 1)
    }
}
