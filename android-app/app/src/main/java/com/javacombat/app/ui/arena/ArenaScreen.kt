package com.javacombat.app.ui.arena

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.javacombat.app.audio.Haptics
import com.javacombat.app.audio.SoundEngine
import com.javacombat.app.engine.ArenaEvent
import com.javacombat.app.engine.ArenaExecutionResult
import com.javacombat.app.engine.ArenaJavaInterpreter
import com.javacombat.app.engine.TranslatedJavaError
import com.javacombat.app.model.ArenaLevel
import com.javacombat.app.model.ParsonsBlock
import com.javacombat.app.ui.app.AppViewModel
import com.javacombat.app.ui.theme.AppIcons
import com.javacombat.app.ui.theme.CodeBlockCard
import com.javacombat.app.ui.theme.ObsidianButton
import com.javacombat.app.ui.theme.ObsidianCard
import com.javacombat.app.ui.theme.ObsidianColors
import com.javacombat.app.ui.theme.ObsidianMotion
import com.javacombat.app.ui.theme.PillTag
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.TabRow
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.squircle.squircleBackground
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.squircle.squircleClip

private val JAVA_QUICK_KEYS: List<Pair<String, String>> = listOf(
    ";" to ";",
    "{" to "{",
    "}" to "}",
    "(" to "(",
    ")" to ")",
    "\"" to "\"",
    "." to ".",
    "=" to " = ",
    "==" to " == ",
    "!=" to " != ",
    "moveRight" to "hero.moveRight();",
    "moveLeft" to "hero.moveLeft();",
    "moveUp" to "hero.moveUp();",
    "moveDown" to "hero.moveDown();",
    "collectGem" to "hero.collectGem();",
    "attack" to "hero.attack(\"right\");",
    "unlockDoor" to "hero.unlockDoor();",
    "say" to "hero.say(\"\");",
    "for" to "for (int i = 0; i < 3; i++) {\n    \n}",
    "if" to "if () {\n    \n}",
    "println" to "System.out.println(\"\");",
)

@Composable
fun ArenaScreen(viewModel: AppViewModel) {
    val arenas by viewModel.arenas.collectAsState()
    val levelProgress by viewModel.levelProgress.collectAsState()
    val activeArenaId by viewModel.activeArenaId.collectAsState()
    val imeOpen by viewModel.arenaImeVisible.collectAsState()
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    val level = remember(arenas, activeArenaId) {
        arenas.firstOrNull { it.id == activeArenaId } ?: arenas.firstOrNull()
    }

    if (level == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("暂无关卡数据", color = ObsidianColors.TextMuted)
        }
        return
    }

    var modeTab by remember { mutableIntStateOf(0) } // 0=Lv.1 积木, 1=Lv.2 填空, 2=Lv.3 代码
    var showLevelPicker by remember { mutableStateOf(false) }
    var showHintSheet by remember { mutableStateOf(false) }
    var showDiagSheet by remember { mutableStateOf(false) }
    var lastDiagnostic by remember { mutableStateOf<TranslatedJavaError?>(null) }
    var lastResult by remember { mutableStateOf<ArenaExecutionResult?>(null) }
    var fastPlayback by remember { mutableStateOf(false) }
    var liveCommandText by remember { mutableStateOf("") }
    val syntaxTransformation = remember { JavaSyntaxVisualTransformation() }

    val nextArena = remember(arenas, level.id) {
        val idx = arenas.indexOfFirst { it.id == level.id }
        if (idx >= 0 && idx < arenas.lastIndex) arenas[idx + 1] else null
    }

    // Parsons block state (shared between Lv.1 & Lv.2)
    val poolBlocks = remember { mutableStateListOf<ParsonsBlock>() }
    val chosenBlocks = remember { mutableStateListOf<ParsonsBlock>() }
    val blankValues = remember { mutableStateMapOf<String, String>() }
    var distractorWarning by remember { mutableStateOf("") }
    var showBlankHints by remember { mutableStateOf(false) }

    // Lv.3 Editor state
    var editorValue by remember { mutableStateOf(TextFieldValue(level.starterCode)) }

    // Live Canvas playback state
    val collectedGems = remember { mutableStateListOf<String>() }
    val openedDoors = remember { mutableStateListOf<String>() }
    val defeatedEnemies = remember { mutableStateListOf<String>() }
    val enemiesHp = remember { mutableStateMapOf<String, Int>() }
    val liveVars = remember { mutableStateMapOf<String, String>() }
    var speech by remember { mutableStateOf("") }
    var activeEvent by remember { mutableStateOf<ArenaEvent?>(null) }
    var eventSeq by remember { mutableIntStateOf(0) }
    var passedBanner by remember { mutableStateOf(false) }
    var playbackJob by remember { mutableStateOf<Job?>(null) }
    var isRunning by remember { mutableStateOf(false) }

    fun resetStage(lvl: ArenaLevel) {
        playbackJob?.cancel()
        isRunning = false
        liveCommandText = ""
        collectedGems.clear()
        openedDoors.clear()
        defeatedEnemies.clear()
        enemiesHp.clear()
        lvl.enemies.forEach { enemiesHp["${it.x},${it.y}"] = it.hp }
        liveVars.clear()
        speech = ""
        passedBanner = false
        eventSeq += 1
        val sx = lvl.grid.indexOfFirst { it.contains('S') }.let { r ->
            if (r >= 0) lvl.grid[r].indexOf('S') to r else 1 to 1
        }
        activeEvent = ArenaEvent("spawn", sx.first, sx.second, "")
    }

    fun resetBlocks(lvl: ArenaLevel) {
        poolBlocks.clear()
        chosenBlocks.clear()
        blankValues.clear()
        distractorWarning = ""
        val all = (lvl.parsons.blocks + lvl.parsons.distractors).shuffled()
        poolBlocks.addAll(all)
    }

    LaunchedEffect(level.id) {
        resetStage(level)
        resetBlocks(level)
        editorValue = TextFieldValue(level.starterCode)
        lastResult = null
        lastDiagnostic = null
    }

    fun insertAtCursor(snippet: String) {
        val text = editorValue.text
        val sel = editorValue.selection
        val start = sel.start.coerceIn(0, text.length)
        val end = sel.end.coerceIn(start, text.length)
        val newText = text.substring(0, start) + snippet + text.substring(end)
        val cursorOffset = when (snippet) {
            "hero.unlockDoor();" -> start + snippet.length - 2
            "hero.say(\"\");" -> start + snippet.length - 3
            "System.out.println(\"\");" -> start + snippet.length - 3
            "if () {\n    \n}" -> start + 4
            else -> start + snippet.length
        }
        editorValue = TextFieldValue(newText, TextRange(cursorOffset.coerceIn(0, newText.length)))
        viewModel.sound.play(SoundEngine.Sfx.TICK)
        Haptics.tap(view)
    }

    fun runCode(code: String, tier: Int) {
        resetStage(level)
        isRunning = true
        viewModel.sound.play(SoundEngine.Sfx.CLICK)
        val res = ArenaJavaInterpreter.execute(level, code)
        lastResult = res
        lastDiagnostic = res.diagnostic

        playbackJob = scope.launch {
            for (ev in res.events) {
                eventSeq += 1
                activeEvent = ev
                liveCommandText = when (ev.type) {
                    "move" -> "hero.move(${ev.detail})"
                    "gem" -> "hero.collectGem() ✓"
                    "attack" -> "hero.attack() ⚔"
                    "kill" -> "击败目标！"
                    "unlock" -> "hero.unlockDoor() 🔓"
                    "summon" -> "hero.summon(${ev.detail})"
                    "say" -> "输出: ${ev.detail}"
                    "var" -> ev.detail
                    "blocked" -> "受阻: ${ev.detail}"
                    "error" -> "报错中断"
                    else -> ""
                }
                liveVars.clear()
                liveVars.putAll(ev.vars)
                when (ev.type) {
                    "move" -> viewModel.sound.play(SoundEngine.Sfx.STEP)
                    "gem" -> {
                        collectedGems.add("${ev.x},${ev.y}")
                        viewModel.sound.play(SoundEngine.Sfx.GEM)
                        Haptics.confirm(view)
                    }
                    "attack" -> {
                        val k = "${ev.x},${ev.y}"
                        val prevHp = enemiesHp[k]
                        if (prevHp != null && prevHp > 0) enemiesHp[k] = prevHp - 1
                        viewModel.sound.play(SoundEngine.Sfx.ATTACK)
                        Haptics.heavy(view)
                    }
                    "kill" -> {
                        val k = "${ev.x},${ev.y}"
                        enemiesHp[k] = 0
                        defeatedEnemies.add(k)
                        viewModel.sound.play(SoundEngine.Sfx.CRIT)
                        Haptics.heavy(view)
                    }
                    "unlock" -> {
                        openedDoors.add("${ev.x},${ev.y}")
                        viewModel.sound.play(SoundEngine.Sfx.SPELL)
                        Haptics.confirm(view)
                    }
                    "summon" -> viewModel.sound.play(SoundEngine.Sfx.SPELL)
                    "say" -> speech = ev.detail
                    "blocked", "error" -> {
                        speech = ev.detail
                        viewModel.sound.play(SoundEngine.Sfx.ERROR)
                        Haptics.reject(view)
                    }
                }
                val baseMs = if (ev.type == "move") 280L else if (ev.type == "var") 80L else 360L
                delay(if (fastPlayback) (baseMs / 2L).coerceAtLeast(45L) else baseMs)
            }
            isRunning = false
            liveCommandText = ""
            if (res.diagnostic != null) {
                showDiagSheet = true
            } else if (res.passed) {
                passedBanner = true
                viewModel.sound.play(SoundEngine.Sfx.VICTORY)
                Haptics.confirm(view)
                val (xp, leveledUp) = viewModel.repository.recordArenaResult(level, code, true, res.stars, tier)
                viewModel.showToast(if (leveledUp) "通关 +$xp XP · 升级了！" else "通关成功！获得 $xp XP · ${"★".repeat(res.stars)}")
            } else {
                viewModel.repository.recordArenaResult(level, code, false, 0, tier)
                val reason = when {
                    !res.reachedGoal -> "未抵达终点传送门 G（当前位于 (${res.finalX},${res.finalY})）"
                    else -> "继续加油！"
                }
                viewModel.showToast(reason)
            }
        }
    }

    fun assembleParsons(fillBlankAuto: Boolean): String {
        val body = chosenBlocks.joinToString("\n") { b ->
            val indent = "    ".repeat(b.indent.coerceAtLeast(0))
            val raw = if (b.blankAnswer != null) {
                val fill = if (fillBlankAuto) b.blankAnswer else (blankValues[b.id] ?: "").trim()
                b.display.replace("____", fill)
            } else {
                b.display
            }
            indent + raw
        }
        return if (level.parsons.wrapperPrefix.isNotBlank()) {
            "${level.parsons.wrapperPrefix}\n$body\n${level.parsons.wrapperSuffix}"
        } else {
            body
        }
    }

    val curProgress = levelProgress[level.id]
    val topCanvasWeight by animateFloatAsState(
        targetValue = if (imeOpen && modeTab == 2) 0.24f else 0.40f,
        animationSpec = ObsidianMotion.standardTween(260),
        label = "arenaCanvasWeight",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .imePadding(),
    ) {
        // TOP ~40% (compresses smoothly to ~24% when soft keyboard opens on Lv.3)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(topCanvasWeight)
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .squircleClip(24.dp)
                .squircleBorder(1.dp, ObsidianColors.InnerHighlight, 24.dp),
        ) {
            ArenaCanvas(
                level = level,
                collectedGems = collectedGems.toSet(),
                openedDoors = openedDoors.toSet(),
                defeatedEnemies = defeatedEnemies.toSet(),
                enemiesHp = enemiesHp.toMap(),
                speech = speech,
                activeEvent = activeEvent,
                eventSeq = eventSeq,
                passed = passedBanner,
            )

            // Top overlay bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .squircleClip(99.dp)
                        .squircleBackground(Color(0xCC0D101B), 99.dp)
                        .squircleBorder(1.dp, ObsidianColors.InnerHighlight, 99.dp)
                        .clickable {
                            viewModel.sound.play(SoundEngine.Sfx.MODAL_OPEN)
                            showLevelPicker = true
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(AppIcons.ListView, contentDescription = "选关", tint = ObsidianColors.Amber, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = level.title,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = ObsidianColors.TextPrimary,
                        maxLines = 1,
                    )
                    if (curProgress?.passed == true) {
                        Spacer(Modifier.width(6.dp))
                        Text("★".repeat(curProgress.stars.coerceIn(1, 3)), fontSize = 11.sp, color = ObsidianColors.Amber)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    PillTag(
                        text = if (fastPlayback) "2x" else "1x",
                        color = if (fastPlayback) ObsidianColors.Amber else ObsidianColors.TextSecondary,
                        backgroundColor = Color(0xCC0D101B),
                        fontSize = 10.sp,
                        onClick = {
                            fastPlayback = !fastPlayback
                            viewModel.sound.play(SoundEngine.Sfx.TICK)
                        },
                    )
                    IconButton(
                        onClick = { resetStage(level); viewModel.sound.play(SoundEngine.Sfx.CLICK) },
                        backgroundColor = Color(0xCC0D101B),
                        cornerRadius = 12.dp,
                        minWidth = 34.dp,
                        minHeight = 34.dp,
                    ) {
                        Icon(AppIcons.Reset, contentDescription = "重置舞台", tint = ObsidianColors.TextSecondary, modifier = Modifier.size(16.dp))
                    }
                    IconButton(
                        onClick = { viewModel.sound.play(SoundEngine.Sfx.MODAL_OPEN); showHintSheet = true },
                        backgroundColor = Color(0xCC0D101B),
                        cornerRadius = 12.dp,
                        minWidth = 34.dp,
                        minHeight = 34.dp,
                    ) {
                        Icon(AppIcons.Info, contentDescription = "提示", tint = ObsidianColors.Sky, modifier = Modifier.size(16.dp))
                    }
                    IconButton(
                        onClick = { viewModel.setAssistantVisible(true, view) },
                        backgroundColor = Color(0xCC0D101B),
                        cornerRadius = 12.dp,
                        minWidth = 34.dp,
                        minHeight = 34.dp,
                    ) {
                        Icon(AppIcons.Help, contentDescription = "助教", tint = ObsidianColors.Amber, modifier = Modifier.size(16.dp))
                    }
                }
            }

            // Bottom live command / variables / Next Level pill
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (liveCommandText.isNotBlank()) {
                        PillTag(liveCommandText, ObsidianColors.Green, backgroundColor = Color(0xDD0B1020), fontSize = 10.sp)
                    } else if (liveVars.isNotEmpty()) {
                        liveVars.entries.take(3).forEach { (k, v) ->
                            PillTag("$k=$v", ObsidianColors.Sky, backgroundColor = Color(0xCC0B1020), fontSize = 10.sp)
                        }
                    } else {
                        Text(
                            text = level.goal,
                            fontSize = 11.sp,
                            color = Color(0xDDEBEBF5),
                            maxLines = 1,
                            modifier = Modifier
                                .squircleClip(99.dp)
                                .squircleBackground(Color(0xBB090C16), 99.dp)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
                AnimatedVisibility(
                    visible = passedBanner && nextArena != null,
                    enter = scaleIn(ObsidianMotion.standardTween(280), initialScale = 0.80f) +
                        fadeIn(ObsidianMotion.standardTween(220)),
                    exit = scaleOut(ObsidianMotion.standardTween(180), targetScale = 0.85f) +
                        fadeOut(ObsidianMotion.standardTween(160)),
                ) {
                    if (nextArena != null) {
                        Row {
                            Spacer(Modifier.width(6.dp))
                            PillTag(
                                text = "下一关 →",
                                color = ObsidianColors.Background,
                                backgroundColor = ObsidianColors.Green,
                                borderColor = ObsidianColors.Green,
                                fontSize = 11.sp,
                                onClick = { viewModel.openArena(nextArena.id) },
                            )
                        }
                    }
                }
            }
        }

        // BOTTOM ~60% (expands smoothly to ~76% when soft keyboard opens on Lv.3)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f - topCanvasWeight)
                .padding(horizontal = 12.dp)
                .navigationBarsPadding()
                .padding(bottom = if (imeOpen) 4.dp else 80.dp),
        ) {
            TabRow(
                tabs = listOf("Lv.1 积木", "Lv.2 填空", "Lv.3 代码"),
                selectedTabIndex = modeTab,
                onTabSelected = {
                    modeTab = it
                    viewModel.sound.play(SoundEngine.Sfx.CLICK)
                },
                modifier = Modifier.fillMaxWidth(),
                minWidth = 80.dp,
                maxWidth = 140.dp,
            )
            Spacer(Modifier.height(8.dp))

            AnimatedContent(
                targetState = modeTab,
                transitionSpec = {
                    val forward = targetState >= initialState
                    val enter = slideInHorizontally(ObsidianMotion.standardTween(280)) {
                        if (forward) it / 8 else -it / 8
                    } + scaleIn(ObsidianMotion.standardTween(280), initialScale = 0.96f) +
                        fadeIn(ObsidianMotion.standardTween(220))
                    val exit = slideOutHorizontally(ObsidianMotion.standardTween(220)) {
                        if (forward) -it / 10 else it / 10
                    } + scaleOut(ObsidianMotion.standardTween(220), targetScale = 0.97f) +
                        fadeOut(ObsidianMotion.standardTween(160))
                    enter togetherWith exit
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                label = "arenaModeTab",
            ) { tabMode ->
            Column(modifier = Modifier.fillMaxSize()) {
            when (tabMode) {
                0, 1 -> {
                    val isFillMode = tabMode == 1
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (distractorWarning.isNotEmpty()) {
                            item {
                                ObsidianCard(
                                    containerColor = ObsidianColors.Red.copy(alpha = 0.14f),
                                    borderColor = ObsidianColors.Red.copy(alpha = 0.45f),
                                    contentPadding = PaddingValues(10.dp),
                                ) {
                                    Text(distractorWarning, fontSize = 11.sp, color = ObsidianColors.Red)
                                }
                            }
                        }

                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (isFillMode) "已选积木（填入横线空格后运行）" else "已选积木（点击调整顺序，无需拖拽）",
                                    fontSize = 11.sp,
                                    color = ObsidianColors.TextMuted,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (isFillMode) {
                                        Text(
                                            text = if (showBlankHints) "隐藏提示" else "填空提示",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = ObsidianColors.Sky,
                                            modifier = Modifier.clickable { showBlankHints = !showBlankHints },
                                        )
                                    }
                                    Text(
                                        text = "重置",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = ObsidianColors.Amber,
                                        modifier = Modifier.clickable { resetBlocks(level) },
                                    )
                                }
                            }
                        }

                        if (chosenBlocks.isEmpty()) {
                            item {
                                ObsidianCard(containerColor = ObsidianColors.Card, contentPadding = PaddingValues(16.dp)) {
                                    Text("点击下方「积木池」中的代码块加入这里", fontSize = 12.sp, color = ObsidianColors.TextTertiary)
                                }
                            }
                        } else {
                            itemsIndexed(chosenBlocks, key = { idx, b -> "${b.id}_$idx" }) { idx, block ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .squircleClip(14.dp)
                                        .squircleBackground(
                                            if (block.distractor) ObsidianColors.Red.copy(0.14f) else ObsidianColors.CardHigh,
                                            14.dp,
                                        )
                                        .squircleBorder(
                                            1.dp,
                                            if (block.distractor) ObsidianColors.Red.copy(0.55f) else ObsidianColors.InnerHighlight,
                                            14.dp,
                                        )
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            "${idx + 1}. ",
                                            fontSize = 11.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = ObsidianColors.TextTertiary,
                                        )
                                        Text(
                                            text = if (!isFillMode && block.blankAnswer != null) block.display.replace("____", block.blankAnswer) else block.display,
                                            fontSize = 12.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = ObsidianColors.TextPrimary,
                                            modifier = Modifier.weight(1f),
                                        )
                                        IconButton(
                                            onClick = {
                                                if (idx > 0) {
                                                    val tmp = chosenBlocks[idx]
                                                    chosenBlocks[idx] = chosenBlocks[idx - 1]
                                                    chosenBlocks[idx - 1] = tmp
                                                    viewModel.sound.play(SoundEngine.Sfx.TICK)
                                                }
                                            },
                                            minWidth = 34.dp,
                                            minHeight = 34.dp,
                                        ) {
                                            Icon(AppIcons.ExpandLess, contentDescription = "上移", tint = ObsidianColors.TextSecondary, modifier = Modifier.size(16.dp))
                                        }
                                        IconButton(
                                            onClick = {
                                                if (idx < chosenBlocks.lastIndex) {
                                                    val tmp = chosenBlocks[idx]
                                                    chosenBlocks[idx] = chosenBlocks[idx + 1]
                                                    chosenBlocks[idx + 1] = tmp
                                                    viewModel.sound.play(SoundEngine.Sfx.TICK)
                                                }
                                            },
                                            minWidth = 34.dp,
                                            minHeight = 34.dp,
                                        ) {
                                            Icon(AppIcons.ExpandMore, contentDescription = "下移", tint = ObsidianColors.TextSecondary, modifier = Modifier.size(16.dp))
                                        }
                                        IconButton(
                                            onClick = {
                                                val removed = chosenBlocks.removeAt(idx)
                                                poolBlocks.add(removed)
                                                viewModel.sound.play(SoundEngine.Sfx.TICK)
                                            },
                                            minWidth = 34.dp,
                                            minHeight = 34.dp,
                                        ) {
                                            Icon(AppIcons.Delete, contentDescription = "移除", tint = ObsidianColors.Red, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                    if (isFillMode && block.blankAnswer != null) {
                                        Spacer(Modifier.height(4.dp))
                                        TextField(
                                            value = blankValues[block.id] ?: "",
                                            onValueChange = { blankValues[block.id] = it },
                                            label = if (showBlankHints) "提示：${block.blankAnswer}" else "填入 ____ 处的 Java 代码",
                                            useLabelAsPlaceholder = true,
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            Spacer(Modifier.height(4.dp))
                            Text("积木池（点击加入 · 避开陷阱干扰项）", fontSize = 11.sp, color = ObsidianColors.TextMuted)
                        }

                        items(poolBlocks, key = { it.id }) { block ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .squircleClip(14.dp)
                                    .squircleBackground(ObsidianColors.Card, 14.dp)
                                    .squircleBorder(1.dp, ObsidianColors.InnerHighlight, 14.dp)
                                    .clickable {
                                        poolBlocks.remove(block)
                                        chosenBlocks.add(block)
                                        distractorWarning = if (block.distractor) {
                                            "陷阱提醒：${block.reason ?: "该代码块存在语法或逻辑错误，建议移除！"}"
                                        } else {
                                            ""
                                        }
                                        viewModel.sound.play(if (block.distractor) SoundEngine.Sfx.ERROR else SoundEngine.Sfx.CLICK)
                                        Haptics.tap(view)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(AppIcons.Add, contentDescription = null, tint = ObsidianColors.Green, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (!isFillMode && block.blankAnswer != null) block.display.replace("____", block.blankAnswer) else block.display,
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = ObsidianColors.Sky,
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (lastDiagnostic != null) {
                            ObsidianButton(
                                text = "查看诊断",
                                onClick = { showDiagSheet = true },
                                accent = ObsidianColors.Red.copy(alpha = 0.25f),
                                textColor = ObsidianColors.Red,
                            )
                        }
                        ObsidianButton(
                            text = if (isRunning) "执行中…" else "运行并出招",
                            onClick = { runCode(assembleParsons(fillBlankAuto = !isFillMode), if (isFillMode) 2 else 1) },
                            modifier = Modifier.weight(1f),
                            enabled = chosenBlocks.isNotEmpty() && !isRunning,
                            accent = ObsidianColors.Green,
                            textColor = ObsidianColors.Background,
                        )
                    }
                }

                else -> {
                    // Lv.3 Full Code Editor with line numbers + fixed Java Quick-Symbol Bar above IME
                    val errLine = lastDiagnostic?.line
                    Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("HeroAction.java · 离线 Java 解释器", fontSize = 11.sp, color = ObsidianColors.TextMuted)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    "填入参考解",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ObsidianColors.Sky,
                                    modifier = Modifier.clickable {
                                        editorValue = TextFieldValue(level.solutionCode)
                                        viewModel.sound.play(SoundEngine.Sfx.CLICK)
                                    },
                                )
                                Text(
                                    "恢复初始",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ObsidianColors.Amber,
                                    modifier = Modifier.clickable {
                                        editorValue = TextFieldValue(level.starterCode)
                                        lastDiagnostic = null
                                        viewModel.sound.play(SoundEngine.Sfx.CLICK)
                                    },
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))

                        // Line-numbered monospace editor
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .squircleClip(16.dp)
                                .squircleBackground(ObsidianColors.CodeBg, 16.dp)
                                .squircleBorder(1.dp, if (errLine != null) ObsidianColors.Red.copy(0.65f) else ObsidianColors.InnerHighlight, 16.dp)
                                .verticalScroll(rememberScrollState())
                                .padding(10.dp),
                        ) {
                            val lineCount = editorValue.text.count { it == '\n' } + 1
                            Row(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(end = 8.dp)) {
                                    for (ln in 1..lineCount) {
                                        Text(
                                            text = "$ln",
                                            fontSize = 12.sp,
                                            lineHeight = 19.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = if (errLine == ln) ObsidianColors.Red else ObsidianColors.TextTertiary,
                                            modifier = Modifier.background(
                                                if (errLine == ln) ObsidianColors.Red.copy(alpha = 0.18f) else Color.Transparent,
                                            ),
                                        )
                                    }
                                }
                                BasicTextField(
                                    value = editorValue,
                                    onValueChange = { editorValue = it },
                                    textStyle = TextStyle(
                                        color = ObsidianColors.TextPrimary,
                                        fontSize = 12.sp,
                                        lineHeight = 19.sp,
                                        fontFamily = FontFamily.Monospace,
                                    ),
                                    cursorBrush = SolidColor(ObsidianColors.Amber),
                                    visualTransformation = syntaxTransformation,
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 160.dp),
                                )
                            }
                        }

                        Spacer(Modifier.height(6.dp))

                        // Fixed Java Quick-Symbol Bar right above IME
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .squircleClip(12.dp)
                                .squircleBackground(ObsidianColors.CardHigh, 12.dp)
                                .squircleBorder(1.dp, ObsidianColors.InnerHighlight, 12.dp)
                                .padding(horizontal = 6.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            JAVA_QUICK_KEYS.forEach { (label, snippet) ->
                                Box(
                                    modifier = Modifier
                                        .squircleClip(9.dp)
                                        .squircleBackground(ObsidianColors.Card, 9.dp)
                                        .squircleBorder(1.dp, Color.White.copy(alpha = 0.1f), 9.dp)
                                        .clickable { insertAtCursor(snippet) }
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = ObsidianColors.Sky,
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (lastDiagnostic != null) {
                                ObsidianButton(
                                    text = "中文诊断",
                                    onClick = { showDiagSheet = true },
                                    accent = ObsidianColors.Red.copy(alpha = 0.25f),
                                    textColor = ObsidianColors.Red,
                                )
                            }
                            ObsidianButton(
                                text = if (isRunning) "执行中…" else "运行代码（1.5x XP）",
                                onClick = { runCode(editorValue.text, 3) },
                                modifier = Modifier.weight(1f),
                                enabled = !isRunning,
                                accent = ObsidianColors.Blue,
                            )
                        }
                    }
                }
            }
            }
            }
        }
    }

    // Level Picker OverlayBottomSheet
    OverlayBottomSheet(
        show = showLevelPicker,
        title = "选择 2D 战场关卡（${arenas.size} 关）",
        backgroundColor = ObsidianColors.SheetBg,
        onDismissRequest = { showLevelPicker = false },
        endAction = {
            IconButton(onClick = { showLevelPicker = false }) {
                Icon(AppIcons.Close, contentDescription = "关闭", tint = ObsidianColors.TextSecondary)
            }
        },
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 260.dp, max = 500.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(arenas, key = { it.id }) { a ->
                val lp = levelProgress[a.id]
                val selected = a.id == level.id
                ObsidianCard(
                    containerColor = if (selected) Color(0xFF132642) else ObsidianColors.CardHigh,
                    borderColor = if (selected) ObsidianColors.Blue.copy(0.6f) else ObsidianColors.InnerHighlight,
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(13.dp),
                    onClick = {
                        showLevelPicker = false
                        viewModel.openArena(a.id)
                    },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(a.title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = ObsidianColors.TextPrimary)
                            Text("单元 ${if (a.isExtension) "E${a.unitId - 100}" else a.unitId} · ${a.subtitle}", fontSize = 11.sp, color = ObsidianColors.TextMuted)
                        }
                        if (lp?.passed == true) {
                            PillTag("★".repeat(lp.stars.coerceIn(1, 3)), ObsidianColors.Amber)
                        } else {
                            PillTag("+${a.xp} XP", ObsidianColors.Green, fontSize = 10.sp)
                        }
                    }
                }
            }
        }
    }

    // Hints OverlayBottomSheet
    OverlayBottomSheet(
        show = showHintSheet,
        title = "过关目标与提示",
        backgroundColor = ObsidianColors.SheetBg,
        onDismissRequest = { showHintSheet = false },
        endAction = {
            IconButton(onClick = { showHintSheet = false }) {
                Icon(AppIcons.Close, contentDescription = "关闭", tint = ObsidianColors.TextSecondary)
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ObsidianCard(containerColor = ObsidianColors.CardHigh, contentPadding = PaddingValues(12.dp)) {
                Text("关卡目标", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ObsidianColors.Green)
                Spacer(Modifier.height(4.dp))
                Text(level.goal, fontSize = 13.sp, lineHeight = 19.sp, color = ObsidianColors.TextPrimary)
            }
            level.hints.forEachIndexed { idx, h ->
                ObsidianCard(containerColor = ObsidianColors.CardHigh, contentPadding = PaddingValues(12.dp)) {
                    Text("提示 ${idx + 1}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ObsidianColors.Amber)
                    Spacer(Modifier.height(3.dp))
                    Text(h, fontSize = 12.sp, lineHeight = 18.sp, color = ObsidianColors.TextSecondary)
                }
            }
            lastResult?.consoleOutput?.takeIf { it.isNotEmpty() }?.let { outs ->
                CodeBlockCard(code = outs.joinToString("\n"), label = "控制台输出")
            }
        }
    }

    // 24-Rule Chinese Error Diagnostic OverlayBottomSheet
    OverlayBottomSheet(
        show = showDiagSheet && lastDiagnostic != null,
        title = "中文报错诊断",
        backgroundColor = ObsidianColors.SheetBg,
        onDismissRequest = { showDiagSheet = false },
        endAction = {
            IconButton(onClick = { showDiagSheet = false }) {
                Icon(AppIcons.Close, contentDescription = "关闭", tint = ObsidianColors.TextSecondary)
            }
        },
    ) {
        val d = lastDiagnostic
        if (d != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ObsidianCard(
                    containerColor = ObsidianColors.Red.copy(alpha = 0.14f),
                    borderColor = ObsidianColors.Red.copy(alpha = 0.45f),
                    contentPadding = PaddingValues(14.dp),
                ) {
                    Text(
                        text = (d.line?.let { "第 $it 行 · " } ?: "") + d.title,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black,
                        color = ObsidianColors.Red,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(d.explanation, fontSize = 13.sp, lineHeight = 19.sp, color = ObsidianColors.TextPrimary)
                }
                ObsidianCard(
                    containerColor = ObsidianColors.Green.copy(alpha = 0.12f),
                    borderColor = ObsidianColors.Green.copy(alpha = 0.40f),
                    contentPadding = PaddingValues(14.dp),
                ) {
                    Text("修复建议", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ObsidianColors.Green)
                    Spacer(Modifier.height(4.dp))
                    Text(d.fixHint, fontSize = 12.sp, lineHeight = 18.sp, color = ObsidianColors.TextPrimary)
                }
                CodeBlockCard(code = d.raw, label = "原始诊断信息")
                ObsidianButton(
                    text = "返回修改代码",
                    onClick = { showDiagSheet = false },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
