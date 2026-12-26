package com.javacombat.app.ui.map

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.javacombat.app.audio.Haptics
import com.javacombat.app.audio.SoundEngine
import com.javacombat.app.data.FsrsEngine
import com.javacombat.app.model.CodingLab
import com.javacombat.app.model.CurriculumUnit
import com.javacombat.app.ui.app.AppViewModel
import com.javacombat.app.ui.theme.AnimatedCounterText
import com.javacombat.app.ui.theme.AppIcons
import com.javacombat.app.ui.theme.CodeBlockCard
import com.javacombat.app.ui.theme.HairlineDivider
import com.javacombat.app.ui.theme.ObsidianButton
import com.javacombat.app.ui.theme.ObsidianCard
import com.javacombat.app.ui.theme.ObsidianColors
import com.javacombat.app.ui.theme.ObsidianProgressBar
import com.javacombat.app.ui.theme.PillTag
import com.javacombat.app.ui.theme.ReadinessArcGauge
import com.javacombat.app.ui.theme.parseHexColor
import com.javacombat.app.ui.theme.rememberBlurBackdrop
import com.javacombat.app.ui.theme.shimmerSheen
import com.javacombat.app.ui.theme.staggeredEntrance
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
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
fun MapScreen(viewModel: AppViewModel) {
    val curriculum by viewModel.curriculum.collectAsState()
    val profile by viewModel.profile.collectAsState()
    val radar by viewModel.radar.collectAsState()
    val dueQuestions by viewModel.dueQuestions.collectAsState()
    val questionProgress by viewModel.questionProgress.collectAsState()
    val levelProgress by viewModel.levelProgress.collectAsState()
    val arenas by viewModel.arenas.collectAsState()
    val papers by viewModel.papers.collectAsState()
    val labs by viewModel.labs.collectAsState()
    val examAttempts by viewModel.examAttempts.collectAsState()
    val view = LocalView.current

    val scrollBehavior = MiuixScrollBehavior()
    val listState = rememberLazyListState()
    val topBackdrop = rememberBlurBackdrop(ObsidianColors.Background)
    val contentScrolled by remember(listState) {
        derivedStateOf { listState.canScrollBackward }
    }

    var selectedUnit by remember { mutableStateOf<CurriculumUnit?>(null) }
    var showPapersSheet by remember { mutableStateOf(false) }
    var showLabsSheet by remember { mutableStateOf(false) }
    var selectedLab by remember { mutableStateOf<CodingLab?>(null) }

    val curLevelXpFloor = FsrsEngine.xpForLevel(profile.level)
    val nextLevelXpCeil = FsrsEngine.xpForLevel(profile.level + 1)
    val levelFrac = ((profile.xp - curLevelXpFloor).toFloat() / (nextLevelXpCeil - curLevelXpFloor).coerceAtLeast(1)).coerceIn(0f, 1f)
    val totalClearedArenas = levelProgress.values.count { it.kind == "arena" && it.passed }

    val lastUnit = curriculum.allUnits().firstOrNull { it.id == profile.lastUnitId } ?: curriculum.mainline.firstOrNull()
    val lastArena = arenas.firstOrNull { it.id == profile.lastArenaId } ?: arenas.firstOrNull()

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            popupHost = {},
            topBar = {
                GlassTopAppBar(
                    title = "修行大陆",
                    largeTitle = "修行大陆",
                    subtitle = "100% 离线 · Java 真题与 2D 战场",
                    isContentScrolled = contentScrolled,
                    expandable = true,
                    progressiveBlur = true,
                    backdrop = topBackdrop,
                    scrollBehavior = scrollBehavior,
                    bandOverhang = 24.dp,
                    defaultWindowInsetsPadding = true,
                    actions = {
                        GlassIconButton(onClick = {
                            viewModel.toggleSound()
                            Haptics.tap(view)
                        }) {
                            Icon(
                                imageVector = if (profile.soundEnabled) AppIcons.VolumeUp else AppIcons.VolumeOff,
                                contentDescription = "音效开关",
                                tint = if (profile.soundEnabled) ObsidianColors.Green else ObsidianColors.TextMuted,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        GlassIconButton(onClick = { viewModel.setAssistantVisible(true, view) }) {
                            Icon(
                                imageVector = AppIcons.Help,
                                contentDescription = "随身助教",
                                tint = ObsidianColors.Amber,
                            )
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
                    // Hero KPI Dashboard with ReadinessArcGauge & AnimatedCounterText
                    item {
                        ObsidianCard(
                            modifier = Modifier.staggeredEntrance(0),
                            cornerRadius = 24.dp,
                            containerColor = ObsidianColors.Card,
                            borderColor = Color.White.copy(alpha = 0.11f),
                            contentPadding = PaddingValues(16.dp),
                        ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Lv.${profile.level} 见习魔导士",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Black,
                                    color = ObsidianColors.TextPrimary,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "${profile.xp} XP · 距升级还差 ${(nextLevelXpCeil - profile.xp).coerceAtLeast(0)} XP",
                                    fontSize = 12.sp,
                                    color = ObsidianColors.TextMuted,
                                )
                                Spacer(Modifier.height(10.dp))
                                ObsidianProgressBar(progress = levelFrac, color = ObsidianColors.Blue, height = 7.dp)
                            }
                            Spacer(Modifier.width(12.dp))
                            ReadinessArcGauge(percent = radar.overallReadiness, size = 70.dp)
                        }
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            StatTile("经验值", profile.xp, "", ObsidianColors.Amber, Modifier.weight(1f))
                            StatTile("战场通关", totalClearedArenas, "/${arenas.size}", ObsidianColors.Green, Modifier.weight(1f))
                            StatTile("正确率", radar.accuracyPercent, "%", ObsidianColors.Sky, Modifier.weight(1f))
                            StatTile("待复习", dueQuestions.size, "", ObsidianColors.Red, Modifier.weight(1f))
                        }
                    }
                }

                // Continue Quick Entry
                item {
                    ObsidianCard(
                        modifier = Modifier
                            .staggeredEntrance(1)
                            .shimmerSheen(tint = ObsidianColors.Sky.copy(alpha = 0.30f), durationMillis = 3600),
                        cornerRadius = 22.dp,
                        containerColor = Color(0xFF10203A),
                        borderColor = ObsidianColors.Blue.copy(alpha = 0.38f),
                        onClick = {
                            Haptics.tap(view)
                            if (lastArena != null) viewModel.openArena(lastArena.id)
                            else if (lastUnit != null) viewModel.openMicro(lastUnit.id)
                        },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .squircleClip(16.dp)
                                    .squircleBackground(ObsidianColors.Blue, 16.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = AppIcons.Play,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "继续闯关",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                )
                                Text(
                                    text = lastArena?.let { "${it.title} · ${it.subtitle}" }
                                        ?: lastUnit?.title ?: "开始 Java 修行之旅",
                                    fontSize = 12.sp,
                                    color = Color(0xFFB7D4FF),
                                    maxLines = 1,
                                )
                            }
                            Icon(
                                imageVector = AppIcons.ChevronForward,
                                contentDescription = null,
                                tint = ObsidianColors.Sky,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                // Offline Resources Quick Hub: Exam Papers (21) & Labs (38)
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .staggeredEntrance(2),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ObsidianCard(
                            modifier = Modifier.weight(1f),
                            cornerRadius = 18.dp,
                            contentPadding = PaddingValues(14.dp),
                            onClick = {
                                viewModel.sound.play(SoundEngine.Sfx.MODAL_OPEN)
                                showPapersSheet = true
                            },
                        ) {
                            PillTag("全真模考", ObsidianColors.Purple, fontSize = 10.sp)
                            Spacer(Modifier.height(6.dp))
                            Text("${papers.size} 套真题试卷", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = ObsidianColors.TextPrimary)
                            Text("12 模考 + 9 单元卷", fontSize = 11.sp, color = ObsidianColors.TextMuted)
                        }
                        ObsidianCard(
                            modifier = Modifier.weight(1f),
                            cornerRadius = 18.dp,
                            contentPadding = PaddingValues(14.dp),
                            onClick = {
                                viewModel.sound.play(SoundEngine.Sfx.MODAL_OPEN)
                                showLabsSheet = true
                            },
                        ) {
                            PillTag("实训参考", ObsidianColors.Amber, fontSize = 10.sp)
                            Spacer(Modifier.height(6.dp))
                            Text("${labs.size} 道实训题库", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = ObsidianColors.TextPrimary)
                            Text("离线骨架与参考解", fontSize = 11.sp, color = ObsidianColors.TextMuted)
                        }
                    }
                }

                // 9 Mainline Temples (Miuix grouped squircle card list)
                item {
                    SmallTitle(
                        text = "主线必考圣殿（${curriculum.mainline.size}）",
                        textColor = ObsidianColors.TextMuted,
                        insideMargin = PaddingValues(start = 4.dp, top = 6.dp, bottom = 2.dp),
                    )
                    Card(
                        cornerRadius = 22.dp,
                        colors = CardDefaults.defaultColors(
                            color = ObsidianColors.Card,
                            contentColor = ObsidianColors.TextPrimary,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .staggeredEntrance(3)
                            .squircleBorder(1.dp, ObsidianColors.InnerHighlight, 22.dp),
                    ) {
                        curriculum.mainline.forEachIndexed { idx, unit ->
                            val doneQ = unit.questionIds.count { (questionProgress[it]?.attempts ?: 0) > 0 }
                            val mastery = radar.units.firstOrNull { it.unitId == unit.id }?.mastery ?: 0
                            val doneArenas = unit.arenaIds.count { levelProgress[it]?.passed == true }
                            UnitListRow(
                                unit = unit,
                                mastery = mastery,
                                doneQuestions = doneQ,
                                doneArenas = doneArenas,
                                onClick = {
                                    viewModel.sound.play(SoundEngine.Sfx.MODAL_OPEN)
                                    Haptics.tap(view)
                                    selectedUnit = unit
                                },
                            )
                            if (idx < curriculum.mainline.lastIndex) {
                                HairlineDivider(modifier = Modifier.padding(horizontal = 16.dp))
                            }
                        }
                    }
                }

                // 3 Extension Realms
                item {
                    SmallTitle(
                        text = "拓展秘境（${curriculum.extensions.size} · 非必考）",
                        textColor = ObsidianColors.TextMuted,
                        insideMargin = PaddingValues(start = 4.dp, top = 6.dp, bottom = 2.dp),
                    )
                    Card(
                        cornerRadius = 22.dp,
                        colors = CardDefaults.defaultColors(
                            color = ObsidianColors.Card,
                            contentColor = ObsidianColors.TextPrimary,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .staggeredEntrance(4)
                            .squircleBorder(1.dp, ObsidianColors.InnerHighlight, 22.dp),
                    ) {
                        curriculum.extensions.forEachIndexed { idx, unit ->
                            val doneQ = unit.questionIds.count { (questionProgress[it]?.attempts ?: 0) > 0 }
                            val doneArenas = unit.arenaIds.count { levelProgress[it]?.passed == true }
                            val mastery = if (unit.questionIds.isEmpty()) 0 else {
                                ((unit.questionIds.count { questionProgress[it]?.lastCorrect == true }.toFloat() / unit.questionIds.size) * 100).toInt()
                            }
                            UnitListRow(
                                unit = unit,
                                mastery = mastery,
                                doneQuestions = doneQ,
                                doneArenas = doneArenas,
                                onClick = {
                                    viewModel.sound.play(SoundEngine.Sfx.MODAL_OPEN)
                                    Haptics.tap(view)
                                    selectedUnit = unit
                                },
                            )
                            if (idx < curriculum.extensions.lastIndex) {
                                HairlineDivider(modifier = Modifier.padding(horizontal = 16.dp))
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

        // Unit Action Bottom Sheet
        val unitSnap = selectedUnit
        OverlayBottomSheet(
            show = selectedUnit != null,
            title = unitSnap?.templeName ?: "单元入口",
            backgroundColor = ObsidianColors.SheetBg,
            onDismissRequest = { selectedUnit = null },
            endAction = {
                IconButton(onClick = { selectedUnit = null }) {
                    Icon(AppIcons.Close, contentDescription = "关闭", tint = ObsidianColors.TextSecondary)
                }
            },
        ) {
            if (unitSnap != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(unitSnap.title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = ObsidianColors.TextPrimary)
                    Text(unitSnap.summary, fontSize = 12.sp, lineHeight = 18.sp, color = ObsidianColors.TextSecondary)
                    Spacer(Modifier.height(4.dp))
                    ObsidianButton(
                        text = "进入微课精讲（${unitSnap.cards.size} 张卡）",
                        onClick = {
                            selectedUnit = null
                            viewModel.openMicro(unitSnap.id)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        accent = ObsidianColors.Sky,
                        textColor = ObsidianColors.Background,
                    )
                    if (unitSnap.arenaIds.isNotEmpty()) {
                        ObsidianButton(
                            text = "挑战 2D 战场（${unitSnap.arenaIds.size} 关）",
                            onClick = {
                                val firstArena = unitSnap.arenaIds.first()
                                selectedUnit = null
                                viewModel.openArena(firstArena)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            accent = ObsidianColors.Green,
                            textColor = ObsidianColors.Background,
                        )
                    }
                    ObsidianButton(
                        text = "开启真题试炼（${unitSnap.questionIds.size} 题）",
                        onClick = {
                            selectedUnit = null
                            viewModel.openTrial(unitId = unitSnap.id)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        accent = ObsidianColors.Amber,
                        textColor = ObsidianColors.Background,
                    )
                }
            }
        }

        // Exam Papers Bottom Sheet (21 Papers)
        OverlayBottomSheet(
            show = showPapersSheet,
            title = "全真模考卷（${papers.size} 套）",
            backgroundColor = ObsidianColors.SheetBg,
            onDismissRequest = { showPapersSheet = false },
            endAction = {
                IconButton(onClick = { showPapersSheet = false }) {
                    Icon(AppIcons.Close, contentDescription = "关闭", tint = ObsidianColors.TextSecondary)
                }
            },
        ) {
            var kindTab by remember { mutableStateOf(0) }
            val filtered = remember(papers, kindTab) {
                if (kindTab == 0) papers.filter { it.kind == "exam" }
                else papers.filter { it.kind == "unit_test" }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 260.dp, max = 520.dp)
                    .padding(bottom = 16.dp),
            ) {
                TabRow(
                    tabs = listOf("模拟真题卷(12)", "单元测试卷(9)"),
                    selectedTabIndex = kindTab,
                    onTabSelected = { kindTab = it },
                    modifier = Modifier.fillMaxWidth(),
                    minWidth = 100.dp,
                    maxWidth = 190.dp,
                )
                Spacer(Modifier.height(10.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filtered, key = { it.id }) { paper ->
                        val best = examAttempts.filter { it.paperId == paper.id }.maxOfOrNull { it.score }
                        ObsidianCard(
                            containerColor = ObsidianColors.CardHigh,
                            cornerRadius = 16.dp,
                            contentPadding = PaddingValues(14.dp),
                            onClick = {
                                showPapersSheet = false
                                viewModel.openTrial(paper = paper)
                            },
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(paper.title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = ObsidianColors.TextPrimary)
                                    Text(
                                        "${paper.questionIds.size} 题 · ${paper.durationMinutes} 分钟" +
                                            if (paper.hasImages) " · 含原卷截图" else "",
                                        fontSize = 11.sp,
                                        color = ObsidianColors.TextMuted,
                                    )
                                }
                                if (best != null) {
                                    PillTag("最高 ${best}分", if (best >= 60) ObsidianColors.Green else ObsidianColors.Amber)
                                } else {
                                    PillTag("开考", ObsidianColors.Blue)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Coding Labs Bottom Sheet (38 Labs)
        OverlayBottomSheet(
            show = showLabsSheet,
            title = if (selectedLab == null) "实训题库（${labs.size} 题）" else selectedLab!!.title,
            backgroundColor = ObsidianColors.SheetBg,
            onDismissRequest = {
                if (selectedLab != null) selectedLab = null
                else showLabsSheet = false
            },
            endAction = {
                IconButton(onClick = {
                    selectedLab = null
                    showLabsSheet = false
                }) {
                    Icon(AppIcons.Close, contentDescription = "关闭", tint = ObsidianColors.TextSecondary)
                }
            },
        ) {
            val activeLab = selectedLab
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 260.dp, max = 520.dp)
                    .padding(bottom = 16.dp),
            ) {
                if (activeLab == null) {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(labs, key = { it.id }) { lab ->
                            ObsidianCard(
                                containerColor = ObsidianColors.CardHigh,
                                cornerRadius = 16.dp,
                                contentPadding = PaddingValues(13.dp),
                                onClick = {
                                    viewModel.sound.play(SoundEngine.Sfx.CLICK)
                                    selectedLab = lab
                                },
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(lab.title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = ObsidianColors.TextPrimary)
                                        Text(
                                            "单元 ${lab.unitId} · ${lab.mainClass}.java · +${lab.xp} XP",
                                            fontSize = 11.sp,
                                            color = ObsidianColors.TextMuted,
                                        )
                                    }
                                    PillTag(lab.mode.substringBefore('_').uppercase(), ObsidianColors.Sky, fontSize = 10.sp)
                                }
                            }
                        }
                    }
                } else {
                    var showSolution by remember(activeLab.id) { mutableStateOf(false) }
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        item {
                            Text(activeLab.prompt, fontSize = 13.sp, lineHeight = 19.sp, color = ObsidianColors.TextSecondary)
                        }
                        item {
                            TabRow(
                                tabs = listOf("骨架代码", "参考答案"),
                                selectedTabIndex = if (showSolution) 1 else 0,
                                onTabSelected = { showSolution = it == 1 },
                                modifier = Modifier.fillMaxWidth(),
                                minWidth = 100.dp,
                                maxWidth = 190.dp,
                            )
                        }
                        item {
                            CodeBlockCard(
                                code = if (showSolution) activeLab.solutionCode else activeLab.skeletonCode,
                                label = "${activeLab.mainClass}.java",
                            )
                        }
                        if (activeLab.expectedContains.isNotEmpty()) {
                            item {
                                ObsidianCard(containerColor = ObsidianColors.CardHigh, contentPadding = PaddingValues(12.dp)) {
                                    Text("预期输出关键词", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ObsidianColors.Green)
                                    Spacer(Modifier.height(4.dp))
                                    Text(activeLab.expectedContains.joinToString(" · "), fontSize = 12.sp, color = ObsidianColors.TextSecondary)
                                }
                            }
                        }
                        item {
                            ObsidianButton(
                                text = "返回实训列表",
                                onClick = { selectedLab = null },
                                modifier = Modifier.fillMaxWidth(),
                                accent = ObsidianColors.CardHigh,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: Int,
    suffix: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .squircleClip(14.dp)
            .squircleBackground(Color.White.copy(alpha = 0.04f), 14.dp)
            .squircleBorder(1.dp, ObsidianColors.InnerHighlight, 14.dp)
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AnimatedCounterText(value = value, suffix = suffix, fontSize = 15.sp, fontWeight = FontWeight.Black, color = accent)
        Spacer(Modifier.height(2.dp))
        Text(label, fontSize = 10.sp, color = ObsidianColors.TextMuted, maxLines = 1)
    }
}

@Composable
private fun UnitListRow(
    unit: CurriculumUnit,
    mastery: Int,
    doneQuestions: Int,
    doneArenas: Int,
    onClick: () -> Unit,
) {
    val accent = parseHexColor(unit.badgeColor, ObsidianColors.Blue)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .squircleClip(13.dp)
                .squircleBackground(accent.copy(alpha = 0.16f), 13.dp)
                .squircleBorder(1.dp, accent.copy(alpha = 0.35f), 13.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (unit.isExtension) "E${unit.id - 100}" else "${unit.id}",
                fontSize = 13.sp,
                fontWeight = FontWeight.Black,
                color = accent,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = unit.templeName.ifBlank { unit.title },
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = ObsidianColors.TextPrimary,
                    maxLines = 1,
                )
                Text(
                    text = "$mastery%",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (mastery >= 70) ObsidianColors.Green else accent,
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = "${unit.title} · 微课${unit.cards.size} · 题 $doneQuestions/${unit.questionIds.size}" +
                    if (unit.arenaIds.isNotEmpty()) " · 关 $doneArenas/${unit.arenaIds.size}" else "",
                fontSize = 11.sp,
                color = ObsidianColors.TextMuted,
                maxLines = 1,
            )
            Spacer(Modifier.height(6.dp))
            ObsidianProgressBar(
                progress = mastery / 100f,
                color = accent,
                height = 5.dp,
            )
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector = AppIcons.ChevronForward,
            contentDescription = null,
            tint = ObsidianColors.TextTertiary,
            modifier = Modifier.size(16.dp),
        )
    }
}
