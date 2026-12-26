package com.javacombat.app.ui.trial

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.offset
import com.javacombat.app.ui.theme.AnimatedCounterText
import com.javacombat.app.ui.theme.DualLayerHealthBar
import com.javacombat.app.ui.theme.ShakeBox

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.javacombat.app.audio.Haptics
import com.javacombat.app.audio.SoundEngine
import com.javacombat.app.model.ExamPaper
import com.javacombat.app.model.GradeResult
import com.javacombat.app.model.QUESTION_TYPE_LABELS
import com.javacombat.app.model.Question
import com.javacombat.app.ui.app.AppViewModel
import com.javacombat.app.ui.theme.CodeBlockCard
import com.javacombat.app.ui.theme.EmptyStateCard
import com.javacombat.app.ui.theme.FilterChipPill
import com.javacombat.app.ui.theme.ObsidianButton
import com.javacombat.app.ui.theme.ObsidianCard
import com.javacombat.app.ui.theme.ObsidianColors
import com.javacombat.app.ui.theme.PillTag
import com.javacombat.app.ui.theme.RichText
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Close
import top.yukonga.miuix.kmp.icon.extended.Filter
import top.yukonga.miuix.kmp.icon.extended.Help
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.squircle.squircleBackground
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.squircle.squircleClip

private enum class SpellKind(val label: String) {
    LENS("排错透镜"),
    BOOK("语法圣典"),
    REWIND("时光回溯"),
}

@Composable
fun TrialScreen(viewModel: AppViewModel) {
    val curriculum by viewModel.curriculum.collectAsState()
    val allQuestions by viewModel.questions.collectAsState()
    val papers by viewModel.papers.collectAsState()
    val dueQuestions by viewModel.dueQuestions.collectAsState()
    val launchReq by viewModel.trialLaunch.collectAsState()
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    var filterUnitId by remember { mutableStateOf<Int?>(null) }
    var filterType by remember { mutableStateOf<String?>(null) }
    var dueOnly by remember { mutableStateOf(false) }
    var activePaper by remember { mutableStateOf<ExamPaper?>(null) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var showSyntaxSheet by remember { mutableStateOf(false) }
    var showExplainSheet by remember { mutableStateOf(false) }
    var zoomBitmap by remember { mutableStateOf<ImageBitmap?>(null) }

    val sessionQuestions = remember { mutableStateListOf<Question>() }
    var qIdx by remember { mutableIntStateOf(0) }
    var heroHp by remember { mutableIntStateOf(100) }
    var bossHp by remember { mutableIntStateOf(100) }
    var bossMaxHp by remember { mutableIntStateOf(100) }
    var combo by remember { mutableIntStateOf(0) }
    var finished by remember { mutableStateOf(false) }

    // Exam mode counters
    var examCorrect by remember { mutableIntStateOf(0) }
    val examWrongIds = remember { mutableStateListOf<String>() }
    var examElapsedSec by remember { mutableIntStateOf(0) }

    // Spell inventory (per round)
    var lensLeft by remember { mutableIntStateOf(3) }
    var bookLeft by remember { mutableIntStateOf(2) }
    var rewindLeft by remember { mutableIntStateOf(2) }

    // Per-question state
    var textInput by remember { mutableStateOf("") }
    var gradeResult by remember { mutableStateOf<GradeResult?>(null) }
    var usedHint by remember { mutableStateOf(false) }
    var eliminatedKey by remember { mutableStateOf<String?>(null) }
    var spellUsedThisQ by remember { mutableStateOf<SpellKind?>(null) }
    var hintBanner by remember { mutableStateOf<String?>(null) }
    var loadedImages by remember { mutableStateOf<List<ImageBitmap>>(emptyList()) }
    var questionShake by remember { mutableIntStateOf(0) }
    var spellShake by remember { mutableIntStateOf(0) }
    var heroLunge by remember { mutableStateOf(false) }
    var bossLunge by remember { mutableStateOf(false) }
    var duelCallout by remember { mutableStateOf("") }

    BackHandler(enabled = zoomBitmap != null || showFilterSheet || showSyntaxSheet || showExplainSheet) {
        when {
            zoomBitmap != null -> zoomBitmap = null
            showSyntaxSheet -> showSyntaxSheet = false
            showExplainSheet -> showExplainSheet = false
            showFilterSheet -> showFilterSheet = false
        }
    }

    fun resetTurn() {
        textInput = ""
        gradeResult = null
        usedHint = false
        eliminatedKey = null
        spellUsedThisQ = null
        hintBanner = null
        showExplainSheet = false
        duelCallout = ""
    }

    fun startSession(unitId: Int?, type: String?, isDue: Boolean, paper: ExamPaper?) {
        filterUnitId = unitId
        filterType = type
        dueOnly = isDue
        activePaper = paper

        val list = if (paper != null) {
            viewModel.repository.getQuestionsForPaper(paper)
        } else {
            viewModel.repository.getFilteredQuestions(unitId = unitId, type = type, dueOnly = isDue)
        }
        sessionQuestions.clear()
        sessionQuestions.addAll(list)
        qIdx = 0
        heroHp = 100
        bossMaxHp = (list.size * 100).coerceAtLeast(100)
        bossHp = bossMaxHp
        combo = 0
        finished = false
        examCorrect = 0
        examWrongIds.clear()
        examElapsedSec = 0
        lensLeft = 3
        bookLeft = 2
        rewindLeft = 2
        resetTurn()
    }

    LaunchedEffect(launchReq?.seq) {
        val req = launchReq
        if (req != null) {
            startSession(req.unitId, req.type, req.dueOnly, req.paper)
        } else if (sessionQuestions.isEmpty() && allQuestions.isNotEmpty()) {
            startSession(null, null, false, null)
        }
    }

    // Exam timer when paper mode is active
    LaunchedEffect(activePaper?.id, finished) {
        if (activePaper != null && !finished && sessionQuestions.isNotEmpty()) {
            while (!finished) {
                delay(1000)
                examElapsedSec += 1
            }
        }
    }

    val curQ = sessionQuestions.getOrNull(qIdx)

    LaunchedEffect(curQ?.id) {
        loadedImages = emptyList()
        val paths = curQ?.images.orEmpty()
        if (paths.isNotEmpty()) {
            val loaded = paths.mapNotNull { viewModel.repository.loadMediaBitmap(it) }
            loadedImages = loaded
        }
    }

    val unitMeta = remember(curriculum, curQ?.unitId) {
        curriculum.allUnits().firstOrNull { it.id == curQ?.unitId }
    }
    val syntaxCard = remember(unitMeta, curQ?.kpId) {
        unitMeta?.cards?.firstOrNull { it.id == curQ?.kpId } ?: unitMeta?.cards?.firstOrNull()
    }

    fun submit(answer: String?, forceCorrect: Boolean? = null) {
        val q = curQ ?: return
        if (gradeResult != null) return
        scope.launch {
            val res = viewModel.answerQuestion(q, answer, usedHint = usedHint, forceCorrect = forceCorrect)
            gradeResult = res
            if (res.correct) {
                combo += 1
                examCorrect += 1
                val dmg = (100 * (1.0 + (combo * 0.15).coerceAtMost(1.0))).toInt()
                bossHp = (bossHp - dmg).coerceAtLeast(0)
                heroLunge = true
                duelCallout = if (combo >= 3) "暴击 -$dmg!" else "斩击 -$dmg"
                if (combo >= 3) viewModel.sound.play(SoundEngine.Sfx.CRIT)
                else viewModel.sound.play(SoundEngine.Sfx.ATTACK)
                Haptics.confirm(view)
                delay(280)
                heroLunge = false
            } else {
                combo = 0
                examWrongIds.add(q.id)
                heroHp = (heroHp - 12).coerceAtLeast(10)
                bossLunge = true
                questionShake += 1
                duelCallout = "受击 -12 HP"
                viewModel.sound.play(SoundEngine.Sfx.HURT)
                Haptics.reject(view)
                delay(280)
                bossLunge = false
            }
            if (res.leveledUp) {
                viewModel.sound.play(SoundEngine.Sfx.LEVEL_UP)
                viewModel.showToast("恭喜升级到 Lv.${res.newLevel}！")
            }
            showExplainSheet = true
        }
    }

    fun useLens() {
        val q = curQ ?: return
        if (spellUsedThisQ != null) {
            spellShake += 1
            Haptics.reject(view)
            viewModel.sound.play(SoundEngine.Sfx.ERROR)
            viewModel.showToast("本题已用过「${spellUsedThisQ!!.label}」，每题限用 1 个法术")
            return
        }
        if (lensLeft <= 0 || gradeResult != null) {
            spellShake += 1
            Haptics.reject(view)
            viewModel.sound.play(SoundEngine.Sfx.ERROR)
            viewModel.showToast(if (lensLeft <= 0) "排错透镜次数已用完" else "请在作答前使用")
            return
        }
        if ((q.type == "mcq" || q.type == "bug_hunt") && q.options.size >= 3) {
            val wrong = q.options.firstOrNull { !it.key.equals(q.answer, ignoreCase = true) }
            if (wrong != null) {
                eliminatedKey = wrong.key
                lensLeft -= 1
                spellUsedThisQ = SpellKind.LENS
                usedHint = true
                viewModel.sound.play(SoundEngine.Sfx.SPELL)
                hintBanner = "排错透镜已排除干扰项：${wrong.key}"
                return
            }
        } else if ((q.type == "fill" || q.type == "code_trace") && q.answer.isNotBlank()) {
            lensLeft -= 1
            spellUsedThisQ = SpellKind.LENS
            usedHint = true
            viewModel.sound.play(SoundEngine.Sfx.SPELL)
            hintBanner = "排错透镜提示：首字符「${q.answer.first()}」，共 ${q.answer.length} 个字符"
            return
        }
        spellShake += 1
        Haptics.reject(view)
        viewModel.sound.play(SoundEngine.Sfx.ERROR)
        viewModel.showToast("当前题型不适用排错透镜（未消耗次数）")
    }

    fun useBook() {
        if (spellUsedThisQ != null) {
            spellShake += 1
            Haptics.reject(view)
            viewModel.sound.play(SoundEngine.Sfx.ERROR)
            viewModel.showToast("本题已用过「${spellUsedThisQ!!.label}」")
            return
        }
        if (bookLeft <= 0 || gradeResult != null || syntaxCard == null) {
            spellShake += 1
            Haptics.reject(view)
            viewModel.sound.play(SoundEngine.Sfx.ERROR)
            viewModel.showToast("当前不可使用语法圣典（未消耗次数）")
            return
        }
        bookLeft -= 1
        spellUsedThisQ = SpellKind.BOOK
        usedHint = true
        viewModel.sound.play(SoundEngine.Sfx.SPELL)
        showSyntaxSheet = true
    }

    fun useRewind() {
        if (spellUsedThisQ != null) {
            spellShake += 1
            Haptics.reject(view)
            viewModel.sound.play(SoundEngine.Sfx.ERROR)
            viewModel.showToast("本题已用过「${spellUsedThisQ!!.label}」")
            return
        }
        val gr = gradeResult
        if (rewindLeft <= 0 || gr == null || gr.correct) {
            spellShake += 1
            Haptics.reject(view)
            viewModel.sound.play(SoundEngine.Sfx.ERROR)
            viewModel.showToast("时光回溯仅在答错后可用（未消耗次数）")
            return
        }
        rewindLeft -= 1
        spellUsedThisQ = SpellKind.REWIND
        usedHint = true
        heroHp = (heroHp + 12).coerceAtMost(100)
        gradeResult = null
        showExplainSheet = false
        duelCallout = "回溯 +12 HP"
        viewModel.sound.play(SoundEngine.Sfx.SPELL)
        hintBanner = "时光已回溯！已返还 12 HP，请重新作答"
    }

    fun nextQuestion() {
        viewModel.sound.play(SoundEngine.Sfx.CLICK)
        if (qIdx >= sessionQuestions.lastIndex) {
            finished = true
            viewModel.sound.play(SoundEngine.Sfx.VICTORY)
            val paper = activePaper
            if (paper != null) {
                scope.launch {
                    val xp = viewModel.repository.recordExamAttempt(paper, examCorrect, examWrongIds.toList(), examElapsedSec)
                    viewModel.showToast("交卷成功！+$xp XP")
                }
            }
        } else {
            qIdx += 1
            resetTurn()
        }
    }

    val modeTitle = when {
        activePaper != null -> activePaper!!.title
        dueOnly -> "FSRS 错题队列"
        filterUnitId != null -> "单元 $filterUnitId 试炼"
        else -> "全部真题（${allQuestions.size}）"
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 16.dp),
        ) {
            Spacer(Modifier.height(6.dp))
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(modeTitle, fontSize = 15.sp, fontWeight = FontWeight.Black, color = ObsidianColors.TextPrimary, maxLines = 1)
                    Text(
                        text = if (sessionQuestions.isEmpty()) "0 题"
                        else "第 ${qIdx + 1}/${sessionQuestions.size} 题" +
                            if (activePaper != null) " · 用时 ${examElapsedSec / 60}:${"%02d".format(examElapsedSec % 60)}" else "",
                        fontSize = 11.sp,
                        color = ObsidianColors.TextMuted,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(
                        onClick = { viewModel.sound.play(SoundEngine.Sfx.MODAL_OPEN); showFilterSheet = true },
                        backgroundColor = ObsidianColors.Card,
                        cornerRadius = 14.dp,
                    ) {
                        Icon(MiuixIcons.Filter, contentDescription = "筛选题库", tint = ObsidianColors.Amber, modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        onClick = { viewModel.setAssistantVisible(true, view) },
                        backgroundColor = ObsidianColors.Card,
                        cornerRadius = 14.dp,
                    ) {
                        Icon(MiuixIcons.Help, contentDescription = "助教", tint = ObsidianColors.Sky, modifier = Modifier.size(18.dp))
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Animated Hero vs Boss Duel Stage + Dual-Layer HP Bars
            val heroOffset by animateDpAsState(
                targetValue = if (heroLunge) 26.dp else 0.dp,
                animationSpec = spring(dampingRatio = 0.55f, stiffness = 520f),
                label = "heroLunge",
            )
            val bossOffset by animateDpAsState(
                targetValue = if (bossLunge) (-26).dp else 0.dp,
                animationSpec = spring(dampingRatio = 0.55f, stiffness = 520f),
                label = "bossLunge",
            )
            ObsidianCard(contentPadding = PaddingValues(12.dp), cornerRadius = 20.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.offset(x = heroOffset),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .squircleClip(9.dp)
                                .squircleBackground(ObsidianColors.Blue.copy(0.24f), 9.dp)
                                .squircleBorder(1.dp, ObsidianColors.Blue, 9.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("勇", fontSize = 11.sp, fontWeight = FontWeight.Black, color = ObsidianColors.Sky)
                        }
                        AnimatedCounterText(value = heroHp, prefix = "HP ", suffix = "%", color = ObsidianColors.Green, fontSize = 11.sp)
                    }
                    PillTag(
                        text = duelCallout.ifEmpty {
                            if (combo >= 3) "暴击 x${"%.1f".format((1 + combo * 0.2).coerceAtMost(2.0))}" else "连击 $combo"
                        },
                        color = when {
                            duelCallout.startsWith("受击") -> ObsidianColors.Red
                            duelCallout.startsWith("暴击") || combo >= 3 -> ObsidianColors.Amber
                            duelCallout.startsWith("斩击") -> ObsidianColors.Green
                            else -> ObsidianColors.Sky
                        },
                        fontSize = 10.sp,
                    )
                    Row(
                        modifier = Modifier.offset(x = bossOffset),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        AnimatedCounterText(
                            value = (bossHp * 100 / bossMaxHp.coerceAtLeast(1)).coerceIn(0, 100),
                            suffix = "%",
                            color = ObsidianColors.Red,
                            fontSize = 11.sp,
                        )
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .squircleClip(9.dp)
                                .squircleBackground(ObsidianColors.Red.copy(0.22f), 9.dp)
                                .squircleBorder(1.dp, ObsidianColors.Red, 9.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("王", fontSize = 11.sp, fontWeight = FontWeight.Black, color = ObsidianColors.Red)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DualLayerHealthBar(
                        progress = heroHp / 100f,
                        color = ObsidianColors.Green,
                        modifier = Modifier.weight(1f),
                        height = 8.dp,
                    )
                    DualLayerHealthBar(
                        progress = bossHp.toFloat() / bossMaxHp.coerceAtLeast(1),
                        color = ObsidianColors.Red,
                        modifier = Modifier.weight(1f),
                        height = 8.dp,
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            if (sessionQuestions.isEmpty()) {
                EmptyStateCard(
                    title = if (dueOnly) "太棒了！错题队列已清空" else "当前筛选暂无题目",
                    subtitle = if (dueOnly) "继续挑战主线圣殿或模考卷吧！" else "点击右上角筛选图标切换单元或题型。",
                    actionText = "浏览全部 641 题",
                    onAction = { startSession(null, null, false, null) },
                )
            } else if (finished) {
                val total = sessionQuestions.size.coerceAtLeast(1)
                val pct = (examCorrect * 100) / total
                EmptyStateCard(
                    title = if (activePaper != null) "交卷完成 · $pct 分" else "本轮试炼通关！",
                    subtitle = "答对 $examCorrect / ${sessionQuestions.size} 题 · 答错题目已自动收录进 FSRS 封印魔典。",
                    actionText = "再战一轮",
                    onAction = { startSession(filterUnitId, filterType, dueOnly, activePaper) },
                )
            } else if (curQ != null) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Question Card wrapped in ShakeBox for wrong-answer impact
                    ShakeBox(shakeTrigger = questionShake) {
                    ObsidianCard(contentPadding = PaddingValues(16.dp), cornerRadius = 22.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                PillTag(QUESTION_TYPE_LABELS[curQ.type] ?: curQ.type, ObsidianColors.Amber, fontSize = 10.sp)
                                PillTag("单元 ${if (curQ.isExtension) "E${curQ.unitId - 100}" else curQ.unitId}", ObsidianColors.Blue, fontSize = 10.sp)
                            }
                            if (curQ.source.isNotBlank()) {
                                Text(curQ.source, fontSize = 10.sp, color = ObsidianColors.TextTertiary)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = curQ.stem,
                            fontSize = 14.sp,
                            lineHeight = 22.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ObsidianColors.TextPrimary,
                        )
                        curQ.codeSnippet?.takeIf { it.isNotBlank() }?.let { snippet ->
                            Spacer(Modifier.height(10.dp))
                            CodeBlockCard(code = snippet)
                        }

                        // Bundled lossless WebP exam screenshots (tap to zoom)
                        if (loadedImages.isNotEmpty()) {
                            Spacer(Modifier.height(12.dp))
                            loadedImages.forEach { bmp ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .squircleClip(14.dp)
                                        .squircleBackground(Color.White, 14.dp)
                                        .squircleBorder(1.dp, ObsidianColors.InnerHighlight, 14.dp)
                                        .clickable { zoomBitmap = bmp }
                                        .padding(4.dp),
                                ) {
                                    Image(
                                        bitmap = bmp,
                                        contentDescription = "原卷代码截图，点击放大",
                                        contentScale = ContentScale.FillWidth,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    PillTag(
                                        text = "点击全屏缩放",
                                        color = ObsidianColors.Sky,
                                        backgroundColor = Color(0xCC0D101B),
                                        fontSize = 10.sp,
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(6.dp),
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                            }
                        }
                    }
                    }

                    if (!hintBanner.isNullOrBlank()) {
                        ObsidianCard(
                            containerColor = ObsidianColors.Purple.copy(alpha = 0.16f),
                            borderColor = ObsidianColors.Purple.copy(alpha = 0.45f),
                            contentPadding = PaddingValues(12.dp),
                        ) {
                            Text(hintBanner!!, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = ObsidianColors.TextPrimary)
                        }
                    }

                    // Answer Input Area for all 7 Question Types
                    when (curQ.type) {
                        "mcq", "bug_hunt", "tf" -> {
                            curQ.options.forEach { opt ->
                                val eliminated = eliminatedKey == opt.key
                                val gr = gradeResult
                                val isAnswer = opt.key.equals(curQ.answer, ignoreCase = true) ||
                                    (curQ.type == "tf" && ((opt.key == "T" && curQ.answer == "true") || (opt.key == "F" && curQ.answer == "false")))
                                val bg = when {
                                    eliminated -> ObsidianColors.Card.copy(alpha = 0.4f)
                                    gr != null && isAnswer -> ObsidianColors.Green.copy(alpha = 0.22f)
                                    gr != null && !gr.correct -> ObsidianColors.Card
                                    else -> ObsidianColors.CardHigh
                                }
                                val border = when {
                                    eliminated -> ObsidianColors.SubtleDivider
                                    gr != null && isAnswer -> ObsidianColors.Green
                                    else -> ObsidianColors.InnerHighlight
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 52.dp)
                                        .squircleClip(16.dp)
                                        .squircleBackground(bg, 16.dp)
                                        .squircleBorder(1.dp, border, 16.dp)
                                        .clickable(enabled = !eliminated && gr == null) {
                                            submit(opt.key)
                                        }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    PillTag(
                                        text = opt.key,
                                        color = if (eliminated) ObsidianColors.TextTertiary else ObsidianColors.Amber,
                                        fontSize = 11.sp,
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = opt.text + if (eliminated) "（已排除）" else "",
                                        fontSize = 13.sp,
                                        color = if (eliminated) ObsidianColors.TextTertiary else ObsidianColors.TextPrimary,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                        "fill", "code_trace", "short_answer" -> {
                            TextField(
                                value = textInput,
                                onValueChange = { textInput = it },
                                label = if (curQ.type == "short_answer") "输入核心要点后判题" else "输入答案（忽略大小写与全角标点）",
                                useLabelAsPlaceholder = true,
                                singleLine = curQ.type != "short_answer",
                                enabled = gradeResult == null,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            ObsidianButton(
                                text = "提交判定",
                                onClick = { submit(textInput) },
                                enabled = textInput.isNotBlank() && gradeResult == null,
                                modifier = Modifier.fillMaxWidth(),
                                accent = ObsidianColors.Blue,
                            )
                        }
                        else -> {
                            // coding question
                            curQ.referenceCode?.takeIf { it.isNotBlank() }?.let { ref ->
                                CodeBlockCard(code = ref, label = "参考实现（离线只读）")
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ObsidianButton(
                                    text = "已掌握",
                                    onClick = { submit("done", forceCorrect = true) },
                                    enabled = gradeResult == null,
                                    modifier = Modifier.weight(1f),
                                    accent = ObsidianColors.Green,
                                    textColor = ObsidianColors.Background,
                                )
                                ObsidianButton(
                                    text = "加入错题复习",
                                    onClick = { submit("review", forceCorrect = false) },
                                    enabled = gradeResult == null,
                                    modifier = Modifier.weight(1f),
                                    accent = ObsidianColors.Red.copy(0.28f),
                                    textColor = ObsidianColors.Red,
                                )
                            }
                        }
                    }

                    if (gradeResult != null) {
                        ObsidianButton(
                            text = if (qIdx < sessionQuestions.lastIndex) "查看解析 / 下一题" else "完成并查看结算",
                            onClick = {
                                if (!showExplainSheet) showExplainSheet = true
                                else nextQuestion()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            accent = if (gradeResult!!.correct) ObsidianColors.Green else ObsidianColors.Amber,
                            textColor = ObsidianColors.Background,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                }

                // 3 Bottom Tactical Spell Cards
                ShakeBox(shakeTrigger = spellShake) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(top = 8.dp, bottom = 84.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SpellCard("排错透镜", "x$lensLeft", ObsidianColors.Sky, spellUsedThisQ == SpellKind.LENS, Modifier.weight(1f)) { useLens() }
                        SpellCard("语法圣典", "x$bookLeft", ObsidianColors.Amber, spellUsedThisQ == SpellKind.BOOK, Modifier.weight(1f)) { useBook() }
                        SpellCard("时光回溯", "x$rewindLeft", ObsidianColors.Purple, spellUsedThisQ == SpellKind.REWIND, Modifier.weight(1f)) { useRewind() }
                    }
                }
            }
        }

        // Filter & Exam Papers OverlayBottomSheet
        OverlayBottomSheet(
            show = showFilterSheet,
            title = "筛选题库与模考卷",
            backgroundColor = ObsidianColors.SheetBg,
            onDismissRequest = { showFilterSheet = false },
            endAction = {
                IconButton(onClick = { showFilterSheet = false }) {
                    Icon(MiuixIcons.Close, contentDescription = "关闭", tint = ObsidianColors.TextSecondary)
                }
            },
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 260.dp, max = 520.dp)
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Text("快捷模式", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ObsidianColors.TextMuted)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChipPill("全部 (${allQuestions.size})", !dueOnly && filterUnitId == null && activePaper == null, {
                            showFilterSheet = false; startSession(null, filterType, false, null)
                        })
                        FilterChipPill("错题队列 (${dueQuestions.size})", dueOnly, {
                            showFilterSheet = false; startSession(null, null, true, null)
                        }, accent = ObsidianColors.Red)
                    }
                }
                item {
                    Text("按题型筛选", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ObsidianColors.TextMuted)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FilterChipPill("全部", filterType == null, {
                            showFilterSheet = false; startSession(filterUnitId, null, dueOnly, null)
                        })
                        QUESTION_TYPE_LABELS.forEach { (k, label) ->
                            FilterChipPill(label, filterType == k, {
                                showFilterSheet = false; startSession(filterUnitId, k, dueOnly, null)
                            }, accent = ObsidianColors.Amber)
                        }
                    }
                }
                item {
                    Text("按单元筛选", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ObsidianColors.TextMuted)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        curriculum.allUnits().forEach { u ->
                            FilterChipPill(
                                text = if (u.isExtension) "E${u.id - 100}" else "单元${u.id}",
                                selected = filterUnitId == u.id && activePaper == null,
                                onClick = { showFilterSheet = false; startSession(u.id, filterType, false, null) },
                                accent = ObsidianColors.Sky,
                            )
                        }
                    }
                }
                item {
                    Text("真题模考卷（${papers.size} 套）", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ObsidianColors.TextMuted)
                }
                items(papers, key = { it.id }) { paper ->
                    ObsidianCard(
                        containerColor = ObsidianColors.CardHigh,
                        cornerRadius = 14.dp,
                        contentPadding = PaddingValues(12.dp),
                        onClick = { showFilterSheet = false; startSession(null, null, false, paper) },
                    ) {
                        Text(paper.title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ObsidianColors.TextPrimary)
                        Text("${paper.questionIds.size} 题 · ${paper.durationMinutes} 分钟", fontSize = 11.sp, color = ObsidianColors.TextMuted)
                    }
                }
            }
        }

        // Syntax Card OverlayBottomSheet (Book Spell)
        OverlayBottomSheet(
            show = showSyntaxSheet && syntaxCard != null,
            title = "语法圣典 · 速记卡",
            backgroundColor = ObsidianColors.SheetBg,
            onDismissRequest = { showSyntaxSheet = false },
            endAction = {
                IconButton(onClick = { showSyntaxSheet = false }) {
                    Icon(MiuixIcons.Close, contentDescription = "关闭", tint = ObsidianColors.TextSecondary)
                }
            },
        ) {
            val sc = syntaxCard
            if (sc != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(sc.title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = ObsidianColors.Amber)
                    sc.bullets.forEach { b ->
                        RichText("▸ $b")
                    }
                    if (sc.trap.isNotBlank()) {
                        ObsidianCard(containerColor = ObsidianColors.Red.copy(0.12f), borderColor = ObsidianColors.Red.copy(0.4f), contentPadding = PaddingValues(12.dp)) {
                            RichText(sc.trap, color = Color(0xFFFFD8D5))
                        }
                    }
                }
            }
        }

        // Answer Explanation OverlayBottomSheet
        OverlayBottomSheet(
            show = showExplainSheet && gradeResult != null,
            title = if (gradeResult?.correct == true) "回答正确！" else "回答有误 · 已收录错题本",
            backgroundColor = ObsidianColors.SheetBg,
            onDismissRequest = { showExplainSheet = false },
            endAction = {
                IconButton(onClick = { showExplainSheet = false }) {
                    Icon(MiuixIcons.Close, contentDescription = "关闭", tint = ObsidianColors.TextSecondary)
                }
            },
        ) {
            val gr = gradeResult
            if (gr != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ObsidianCard(
                        containerColor = (if (gr.correct) ObsidianColors.Green else ObsidianColors.Red).copy(alpha = 0.14f),
                        borderColor = (if (gr.correct) ObsidianColors.Green else ObsidianColors.Red).copy(alpha = 0.45f),
                        contentPadding = PaddingValues(14.dp),
                    ) {
                        Text(
                            text = if (gr.correct) "+${gr.xpGained} XP · 连击 $combo" else "标准答案：${gr.expected}",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Black,
                            color = if (gr.correct) ObsidianColors.Green else ObsidianColors.Red,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(gr.explanation, fontSize = 13.sp, lineHeight = 19.sp, color = ObsidianColors.TextPrimary)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!gr.correct && rewindLeft > 0 && spellUsedThisQ == null) {
                            ObsidianButton(
                                text = "时光回溯",
                                onClick = { useRewind() },
                                accent = ObsidianColors.Purple,
                            )
                        }
                        ObsidianButton(
                            text = if (qIdx < sessionQuestions.lastIndex) "下一题" else "查看结算",
                            onClick = { nextQuestion() },
                            modifier = Modifier.weight(1f),
                            accent = ObsidianColors.Blue,
                        )
                    }
                }
            }
        }

        // Full-Screen Pinch-Zoom Viewer Overlay
        zoomBitmap?.let { bmp ->
            ZoomableImageViewer(bitmap = bmp, onDismiss = { zoomBitmap = null })
        }
    }
}

@Composable
private fun SpellCard(
    label: String,
    count: String,
    accent: Color,
    used: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .squircleClip(16.dp)
            .squircleBackground(if (used) accent.copy(0.24f) else ObsidianColors.Card, 16.dp)
            .squircleBorder(1.dp, if (used) accent else ObsidianColors.InnerHighlight, 16.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = accent, maxLines = 1)
        Text(count, fontSize = 10.sp, color = ObsidianColors.TextMuted)
    }
}
