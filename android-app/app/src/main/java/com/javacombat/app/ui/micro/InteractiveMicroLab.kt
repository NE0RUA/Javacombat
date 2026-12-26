package com.javacombat.app.ui.micro

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.javacombat.app.model.MicroCard
import com.javacombat.app.ui.theme.CodeBlockCard
import com.javacombat.app.ui.theme.FilterChipPill
import com.javacombat.app.ui.theme.ObsidianButton
import com.javacombat.app.ui.theme.ObsidianCard
import com.javacombat.app.ui.theme.ObsidianColors
import com.javacombat.app.ui.theme.ObsidianMotion
import com.javacombat.app.ui.theme.PillTag
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.squircle.squircleBackground
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.squircle.squircleClip

/**
 * Native Jetpack Compose interactive diagrams mirroring InteractiveMicroLab.vue.
 * Supports all 12 modes across the 48 micro-lesson cards.
 */
@Composable
fun InteractiveMicroLab(
    card: MicroCard,
    unitId: Int,
    onPlayClick: () -> Unit,
    onPlayGem: () -> Unit,
    onPlayError: () -> Unit,
) {
    val labMode = remember(card.id, card.diagramType) {
        when (card.id) {
            "u2-c1", "u2-c2", "u2-c3", "u2-c6" -> "types_ops"
            "u2-c4" -> "control_flow"
            "e3-c2" -> "binary_search"
            else -> card.diagramType.ifBlank { "jvm_flow" }
        }
    }

    ObsidianCard(
        containerColor = ObsidianColors.Card,
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("互动教学示范", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = ObsidianColors.Amber)
            PillTag("点一点 · 眼见为实", ObsidianColors.Amber, fontSize = 10.sp)
        }
        Spacer(Modifier.height(12.dp))

        when (labMode) {
            "jvm_flow" -> JvmFlowLab(onPlayClick, onPlayError)
            "types_ops" -> TypesOpsLab(card.id, onPlayClick, onPlayGem, onPlayError)
            "control_flow" -> ControlFlowLab(onPlayClick)
            "array_dims" -> if (unitId == 101) CollectionsLab(onPlayClick, onPlayGem) else ArrayDimsLab(onPlayClick, onPlayGem, onPlayError)
            "binary_search" -> BinarySearchLab(onPlayClick, onPlayGem, onPlayError)
            "memory_stack_heap" -> MemoryStackHeapLab(onPlayClick, onPlayGem)
            "oop_polymorphism" -> OopPolymorphismLab(onPlayClick, onPlayGem, onPlayError)
            "exception_flow" -> ExceptionFlowLab(onPlayClick, onPlayGem, onPlayError)
            "string_pool" -> StringPoolLab(onPlayClick, onPlayGem, onPlayError)
            "io_streams" -> IoStreamsLab(onPlayClick, onPlayGem)
            "jdbc_pipeline" -> JdbcPipelineLab(onPlayClick, onPlayGem, onPlayError)
            "swing_layouts" -> SwingLayoutsLab(onPlayClick, onPlayGem)
            else -> JvmFlowLab(onPlayClick, onPlayError)
        }
    }
}

@Composable
private fun JvmFlowLab(onClick: () -> Unit, onError: () -> Unit) {
    val stages = listOf(
        "Hello.java" to "编写源码",
        "javac.exe" to "编译翻译",
        "Hello.class" to "通用字节码",
        "JVM 执行" to "跨平台运行",
    )
    val cmds = listOf("编写 Hello.java", "javac Hello.java", "生成 Hello.class", "java Hello")
    val outs = listOf(
        "class Hello { public static void main(String[] a) { ... } }",
        "编译成功！生成跨平台字节码 Hello.class",
        "字节码不是机器码，任何装有 JVM 的系统都能运行",
        "运行结果：Hello Java!",
    )
    var step by remember { mutableIntStateOf(0) }
    var os by remember { mutableStateOf("Windows") }
    var badSuffix by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf("Windows", "macOS", "Linux").forEach { name ->
                FilterChipPill(name, os == name, { os = name; onClick() }, accent = ObsidianColors.Purple)
            }
            FilterChipPill(
                text = if (badSuffix) "恢复正确" else "试错 .class",
                selected = badSuffix,
                onClick = { badSuffix = !badSuffix; step = 3; onError() },
                accent = ObsidianColors.Red,
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (0..1).forEach { i -> StageBox(stages[i].first, stages[i].second, i, step, false, Modifier.weight(1f)) }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (2..3).forEach { i ->
                    val sub = if (i == 3) "$os JVM" else stages[i].second
                    StageBox(stages[i].first, sub, i, step, badSuffix && i == 3, Modifier.weight(1f))
                }
            }
        }

        CodeBlockCard(
            code = "$ ${if (badSuffix && step == 3) "java Hello.class" else cmds[step]}\n" +
                if (badSuffix && step == 3) "错误：找不到主类 Hello.class（运行时不能加 .class 后缀！）" else outs[step],
            label = "终端输出",
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ObsidianButton(
                text = if (step < 3) "下一步 (${step + 1}/4)" else "重新演示",
                onClick = { step = if (step < 3) step + 1 else 0; onClick() },
                modifier = Modifier.weight(1f),
                accent = ObsidianColors.Blue,
            )
            ObsidianButton(
                text = "重置",
                onClick = { step = 0; badSuffix = false; onClick() },
                accent = ObsidianColors.CardHigh,
            )
        }
    }
}

@Composable
private fun StageBox(title: String, sub: String, idx: Int, active: Int, err: Boolean, modifier: Modifier) {
    val bg by animateColorAsState(
        when {
            err -> ObsidianColors.Red.copy(alpha = 0.18f)
            idx == active -> ObsidianColors.Amber.copy(alpha = 0.20f)
            idx < active -> ObsidianColors.Green.copy(alpha = 0.14f)
            else -> ObsidianColors.CardHigh
        },
        animationSpec = ObsidianMotion.standardTween(240),
        label = "stageBg",
    )
    val border = when {
        err -> ObsidianColors.Red
        idx == active -> ObsidianColors.Amber
        idx < active -> ObsidianColors.Green.copy(alpha = 0.55f)
        else -> ObsidianColors.InnerHighlight
    }
    Column(
        modifier = modifier
            .squircleClip(14.dp)
            .squircleBackground(bg, 14.dp)
            .squircleBorder(1.dp, border, 14.dp)
            .padding(vertical = 10.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, fontSize = 12.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace, color = ObsidianColors.TextPrimary)
        Text(sub, fontSize = 10.sp, color = ObsidianColors.TextMuted)
    }
}

@Composable
private fun TypesOpsLab(cardId: String, onClick: () -> Unit, onGem: () -> Unit, onError: () -> Unit) {
    var tab by remember(cardId) {
        mutableIntStateOf(
            when (cardId) {
                "u2-c2" -> 1
                "u2-c3", "u2-c6" -> 2
                else -> 0
            }
        )
    }
    val chips = listOf(
        Triple("_score", true, "下划线开头 + 字母，合法"),
        Triple("\$id", true, "美元符开头 + 字母，合法"),
        Triple("2abc", false, "禁止以数字开头"),
        Triple("class", false, "class 是关键字，不可作变量名"),
        Triple("my-var", false, "禁止包含减号 -"),
        Triple("String", true, "String 是类名而非关键字，语法合法（易考）"),
    )
    var selIdent by remember { mutableStateOf(chips[0]) }
    var castVal by remember { mutableStateOf(3.9f) }
    var incMode by remember { mutableIntStateOf(0) } // 0=i++, 1=++i
    var incStep by remember { mutableIntStateOf(0) }
    var concatLeft by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChipPill("标识符", tab == 0, { tab = 0; onClick() }, accent = ObsidianColors.Amber)
            FilterChipPill("强转与浮点", tab == 1, { tab = 1; onClick() }, accent = ObsidianColors.Amber)
            FilterChipPill("自增与拼接", tab == 2, { tab = 2; onClick() }, accent = ObsidianColors.Amber)
        }
        when (tab) {
            0 -> {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    chips.forEach { c ->
                        FilterChipPill(
                            text = c.first,
                            selected = selIdent.first == c.first,
                            onClick = {
                                selIdent = c
                                if (c.second) onGem() else onError()
                            },
                            accent = if (c.second) ObsidianColors.Green else ObsidianColors.Red,
                        )
                    }
                }
                ObsidianCard(
                    containerColor = (if (selIdent.second) ObsidianColors.Green else ObsidianColors.Red).copy(alpha = 0.12f),
                    borderColor = (if (selIdent.second) ObsidianColors.Green else ObsidianColors.Red).copy(alpha = 0.45f),
                    contentPadding = PaddingValues(12.dp),
                ) {
                    Text(
                        "${if (selIdent.second) "合法" else "非法"}：${selIdent.first} — ${selIdent.third}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (selIdent.second) ObsidianColors.Green else ObsidianColors.Red,
                    )
                }
            }
            1 -> {
                Text(
                    "double x = ${"%.1f".format(castVal)}  →  (int) x = ${castVal.toInt()}（直接截断不四舍五入）",
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    color = ObsidianColors.Amber,
                )
                Slider(
                    value = castVal,
                    onValueChange = { castVal = it },
                    valueRange = 1f..9.9f,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChipPill("float pi = 3.14; ✖", false, onError, accent = ObsidianColors.Red)
                    FilterChipPill("float pi = 3.14f; ✓", true, onGem, accent = ObsidianColors.Green)
                }
            }
            else -> {
                val iVal = if ((incMode == 0 && incStep >= 2) || (incMode == 1 && incStep >= 1)) 6 else 5
                val aVal = when {
                    incMode == 0 && incStep >= 1 -> "5 (先赋值)"
                    incMode == 1 && incStep >= 2 -> "6 (后赋值)"
                    else -> "?"
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChipPill("i++", incMode == 0, { incMode = 0; incStep = 0; onClick() }, accent = ObsidianColors.Sky)
                    FilterChipPill("++i", incMode == 1, { incMode = 1; incStep = 0; onClick() }, accent = ObsidianColors.Sky)
                    FilterChipPill("单步 ▶", true, { incStep = (incStep + 1) % 3; onClick() }, accent = ObsidianColors.Amber)
                }
                CodeBlockCard(
                    code = "int i = 5; int a = ${if (incMode == 0) "i++" else "++i"};\n// 当前状态: i = $iVal,  a = $aVal",
                )
                ObsidianButton(
                    text = if (concatLeft) "1 + 2 + \"a\" → \"3a\"（点我切换）" else "\"a=\" + 1 + 2 → \"a=12\"（点我切换）",
                    onClick = { concatLeft = !concatLeft; onClick() },
                    modifier = Modifier.fillMaxWidth(),
                    accent = ObsidianColors.CardHigh,
                )
            }
        }
    }
}

@Composable
private fun ControlFlowLab(onClick: () -> Unit) {
    var mode by remember { mutableIntStateOf(0) }
    var swNum by remember { mutableIntStateOf(9) }
    var hasBreak by remember { mutableStateOf(false) }
    var swStep by remember { mutableIntStateOf(0) }
    var condTrue by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChipPill("switch 穿透", mode == 0, { mode = 0; onClick() }, accent = ObsidianColors.Amber)
            FilterChipPill("while vs do-while", mode == 1, { mode = 1; onClick() }, accent = ObsidianColors.Amber)
        }
        if (mode == 0) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                listOf(9, 10, 11).forEach { n ->
                    FilterChipPill("num=$n", swNum == n, { swNum = n; swStep = 0; onClick() }, accent = ObsidianColors.Sky)
                }
                FilterChipPill(
                    if (hasBreak) "保留 break" else "删掉 break(穿透)",
                    hasBreak,
                    { hasBreak = !hasBreak; swStep = 0; onClick() },
                    accent = if (hasBreak) ObsidianColors.Green else ObsidianColors.Red,
                )
            }
            val output = buildString {
                if (swStep >= 1) {
                    if (swNum == 9) append("输出 \"A\"")
                    else if (swNum == 10) append("输出 \"B\"")
                    else append("输出 \"C\"")
                }
                if (swStep >= 2 && swNum == 9) {
                    append(if (hasBreak) " → break 退出！" else " → 穿透 case 10 输出 \"B\"")
                }
                if (swStep >= 3 && swNum <= 10) {
                    append(if (hasBreak) "（已退出）" else " → 继续穿透 default 输出 \"C\"")
                }
            }
            CodeBlockCard(
                code = "case 9: print(\"A\");${if (hasBreak) " break;" else ""}\ncase 10: print(\"B\");${if (hasBreak) " break;" else ""}\ndefault: print(\"C\");",
                label = if (output.isEmpty()) "点击下方单步执行" else output,
            )
            ObsidianButton(
                text = if (swStep < 3) "单步执行 ▶" else "重置",
                onClick = { swStep = if (swStep < 3) swStep + 1 else 0; onClick() },
                modifier = Modifier.fillMaxWidth(),
                accent = ObsidianColors.Blue,
            )
        } else {
            FilterChipPill(
                text = "条件 x < 0 当前为：${if (condTrue) "true" else "false"}（点我切换）",
                selected = condTrue,
                onClick = { condTrue = !condTrue; onClick() },
                accent = if (condTrue) ObsidianColors.Green else ObsidianColors.Red,
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ObsidianCard(Modifier.weight(1f), containerColor = ObsidianColors.CardHigh, contentPadding = PaddingValues(12.dp)) {
                    Text("while (条件)", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = ObsidianColors.Sky)
                    Spacer(Modifier.height(4.dp))
                    Text(if (condTrue) "执行循环体" else "执行 0 次", fontSize = 15.sp, fontWeight = FontWeight.Black, color = ObsidianColors.TextPrimary)
                    Text("先判断后执行", fontSize = 10.sp, color = ObsidianColors.TextMuted)
                }
                ObsidianCard(Modifier.weight(1f), containerColor = ObsidianColors.CardHigh, borderColor = ObsidianColors.Amber.copy(0.45f), contentPadding = PaddingValues(12.dp)) {
                    Text("do { } while;", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = ObsidianColors.Amber)
                    Spacer(Modifier.height(4.dp))
                    Text(if (condTrue) "执行循环体" else "至少 1 次！", fontSize = 15.sp, fontWeight = FontWeight.Black, color = ObsidianColors.Green)
                    Text("先执行后判断", fontSize = 10.sp, color = ObsidianColors.TextMuted)
                }
            }
        }
    }
}

@Composable
private fun ArrayDimsLab(onClick: () -> Unit, onGem: () -> Unit, onError: () -> Unit) {
    val values = remember { mutableStateListOf(1, 2, 3, 4, 5, 6) }
    var selR by remember { mutableIntStateOf(0) }
    var selC by remember { mutableIntStateOf(1) }
    var errText by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            "t.length = 2 行 · t[0].length = 3 列 · 选中 t[$selR][$selC] = ${values[selR * 3 + selC]}",
            fontSize = 12.sp,
            fontFamily = FontFamily.Monospace,
            color = ObsidianColors.Sky,
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (r in 0..1) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (c in 0..2) {
                        val selected = selR == r && selC == c
                        val idx = r * 3 + c
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .squircleClip(16.dp)
                                .squircleBackground(
                                    if (selected) ObsidianColors.Amber.copy(alpha = 0.22f) else ObsidianColors.CardHigh,
                                    16.dp,
                                )
                                .squircleBorder(
                                    if (selected) 1.5.dp else 1.dp,
                                    if (selected) ObsidianColors.Amber else ObsidianColors.InnerHighlight,
                                    16.dp,
                                )
                                .clickable {
                                    selR = r
                                    selC = c
                                    errText = ""
                                    onClick()
                                }
                                .padding(vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text("[$r][$c]", fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = ObsidianColors.TextMuted)
                            Text("${values[idx]}", fontSize = 18.sp, fontWeight = FontWeight.Black, color = ObsidianColors.TextPrimary)
                        }
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ObsidianButton(
                text = "当前格 +10",
                onClick = {
                    val idx = selR * 3 + selC
                    values[idx] = values[idx] + 10
                    errText = ""
                    onGem()
                },
                modifier = Modifier.weight(1f),
                accent = ObsidianColors.Blue,
            )
            ObsidianButton(
                text = "越界 t[0][3]",
                onClick = {
                    errText = "ArrayIndexOutOfBoundsException: Index 3 out of bounds for length 3"
                    onError()
                },
                accent = ObsidianColors.Red.copy(alpha = 0.28f),
                textColor = ObsidianColors.Red,
            )
        }
        if (errText.isNotEmpty()) {
            CodeBlockCard(code = errText, label = "运行时异常")
        }
    }
}

@Composable
private fun CollectionsLab(onClick: () -> Unit, onGem: () -> Unit) {
    val bag = remember { mutableStateListOf("宝石", "药水") }
    var power by remember { mutableIntStateOf(95) }
    val loot = listOf("长剑", "圣盾", "符文", "金币")

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ObsidianCard(containerColor = ObsidianColors.CardHigh, contentPadding = PaddingValues(12.dp)) {
            Text("ArrayList<String> · size() = ${bag.size}", fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = ObsidianColors.Green)
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                bag.forEachIndexed { idx, it -> PillTag("$idx:$it", ObsidianColors.Green, fontSize = 11.sp) }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ObsidianButton("bag.add()", { bag.add(loot[bag.size % loot.size]); onGem() }, Modifier.weight(1f), accent = ObsidianColors.Green, textColor = ObsidianColors.Background, minHeight = 38.dp)
                ObsidianButton("remove", { if (bag.isNotEmpty()) bag.removeAt(bag.lastIndex); onClick() }, accent = ObsidianColors.Card, minHeight = 38.dp)
            }
        }
        ObsidianCard(containerColor = ObsidianColors.CardHigh, contentPadding = PaddingValues(12.dp)) {
            Text("HashMap<String, Integer> · power.get(\"亚瑟\") = $power", fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = ObsidianColors.Sky)
            Spacer(Modifier.height(8.dp))
            ObsidianButton("put(\"亚瑟\", +10) O(1) 更新", { power += 10; onGem() }, Modifier.fillMaxWidth(), accent = ObsidianColors.Blue, minHeight = 38.dp)
        }
    }
}

@Composable
private fun BinarySearchLab(onClick: () -> Unit, onGem: () -> Unit, onError: () -> Unit) {
    val arr = listOf(7, 15, 23, 31, 42, 56, 88)
    var target by remember { mutableIntStateOf(42) }
    var left by remember { mutableIntStateOf(0) }
    var right by remember { mutableIntStateOf(arr.lastIndex) }
    var mid by remember { mutableStateOf<Int?>(null) }
    var done by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(15, 42, 88, 50).forEach { t ->
                FilterChipPill("找 $t", target == t, {
                    target = t; left = 0; right = arr.lastIndex; mid = null; done = ""; onClick()
                }, accent = ObsidianColors.Amber)
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            arr.forEachIndexed { idx, v ->
                val isFound = mid == idx && v == target
                val isMid = mid == idx
                val outside = idx < left || idx > right
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .squircleClip(10.dp)
                        .squircleBackground(
                            when {
                                isFound -> ObsidianColors.Green.copy(0.28f)
                                isMid -> ObsidianColors.Amber.copy(0.26f)
                                outside -> Color.White.copy(0.02f)
                                else -> ObsidianColors.CardHigh
                            },
                            10.dp,
                        )
                        .squircleBorder(
                            1.dp,
                            when {
                                isFound -> ObsidianColors.Green
                                isMid -> ObsidianColors.Amber
                                else -> ObsidianColors.InnerHighlight
                            },
                            10.dp,
                        )
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("$idx", fontSize = 9.sp, color = ObsidianColors.TextTertiary)
                    Text("$v", fontSize = 12.sp, fontWeight = FontWeight.Black, color = if (outside) ObsidianColors.TextTertiary else ObsidianColors.TextPrimary)
                    Text(
                        when {
                            isMid -> "M"
                            idx == left -> "L"
                            idx == right -> "R"
                            else -> " "
                        },
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = ObsidianColors.Amber,
                    )
                }
            }
        }
        Text(
            done.ifEmpty { "当前区间 [$left, $right]" },
            fontSize = 12.sp,
            color = if (done.startsWith("找到")) ObsidianColors.Green else ObsidianColors.TextSecondary,
        )
        ObsidianButton(
            text = if (done.isNotEmpty()) "重新开始" else "折半一步 ▶",
            onClick = {
                if (done.isNotEmpty()) {
                    left = 0; right = arr.lastIndex; mid = null; done = ""; onClick()
                } else if (left > right) {
                    done = "未找到 $target（返回 -1）"; onError()
                } else {
                    val m = left + (right - left) / 2
                    mid = m
                    when {
                        arr[m] == target -> { done = "找到 $target！下标 mid = $m"; onGem() }
                        arr[m] < target -> { left = m + 1; onClick() }
                        else -> { right = m - 1; onClick() }
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun MemoryStackHeapLab(onClick: () -> Unit, onGem: () -> Unit) {
    var h1 by remember { mutableStateOf<String?>(null) }
    var h2 by remember { mutableStateOf<String?>(null) }
    var arthurHp by remember { mutableIntStateOf(100) }
    var hasAngela by remember { mutableStateOf(false) }
    var total by remember { mutableIntStateOf(0) }
    var log by remember { mutableStateOf("按 ① → ⑤ 点击，观察栈/堆/静态区变化") }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ObsidianCard(Modifier.weight(1f), containerColor = ObsidianColors.CardHigh, borderColor = ObsidianColors.Sky.copy(0.4f), contentPadding = PaddingValues(10.dp)) {
                Text("栈 Stack", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ObsidianColors.Sky)
                Spacer(Modifier.height(4.dp))
                Text(h1?.let { "h1→$it" } ?: "（空）", fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = ObsidianColors.TextPrimary)
                h2?.let { Text("h2→$it", fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = ObsidianColors.Green) }
            }
            ObsidianCard(Modifier.weight(1.25f), containerColor = ObsidianColors.CardHigh, borderColor = ObsidianColors.Green.copy(0.4f), contentPadding = PaddingValues(10.dp)) {
                Text("堆 Heap", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ObsidianColors.Green)
                Spacer(Modifier.height(4.dp))
                if (h1 != null) Text("@1A4 亚瑟 hp=$arthurHp", fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = ObsidianColors.Amber)
                if (hasAngela) Text("@2B8 安琪拉 hp=80", fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = ObsidianColors.Green)
                if (h1 == null && !hasAngela) Text("（空）", fontSize = 10.sp, color = ObsidianColors.TextTertiary)
            }
            ObsidianCard(Modifier.weight(0.9f), containerColor = ObsidianColors.CardHigh, borderColor = ObsidianColors.Amber.copy(0.4f), contentPadding = PaddingValues(10.dp)) {
                Text("静态区", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ObsidianColors.Amber)
                Spacer(Modifier.height(4.dp))
                Text("total=$total", fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = ObsidianColors.TextPrimary)
            }
        }
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChipPill("① new 亚瑟", h1 != null, { h1 = "@1A4"; total = 1; arthurHp = 100; log = "堆创建 @1A4，栈 h1 保存地址"; onClick() }, accent = ObsidianColors.Blue)
            FilterChipPill("② h2 = h1", h2 == "@1A4", { if (h1 != null) { h2 = "@1A4"; log = "只复制了地址！h1 与 h2 指向同一对象"; onClick() } }, accent = ObsidianColors.Sky)
            FilterChipPill("③ h2.hp=50", arthurHp == 50, { if (h2 == "@1A4") { arthurHp = 50; log = "同指 @1A4，所以 h1.hp 也变成 50！"; onGem() } }, accent = ObsidianColors.Amber)
            FilterChipPill("④ h2=new 安琪拉", hasAngela, { hasAngela = true; h2 = "@2B8"; total = 2; log = "h2 指向新对象 @2B8，亚瑟不受影响"; onClick() }, accent = ObsidianColors.Green)
            FilterChipPill("⑤ total++", false, { total++; log = "static 变量全局共享，当前 total=$total"; onGem() }, accent = ObsidianColors.Purple)
        }
        Text(log, fontSize = 12.sp, color = ObsidianColors.Amber)
    }
}

@Composable
private fun OopPolymorphismLab(onClick: () -> Unit, onGem: () -> Unit, onError: () -> Unit) {
    var pet by remember { mutableStateOf("Dog") }
    var phase by remember { mutableIntStateOf(0) } // 0 idle, 1 compile, 2 run
    var err by remember { mutableStateOf("") }

    LaunchedEffect(phase) {
        if (phase == 1) {
            delay(480)
            phase = 2
            onGem()
        }
    }

    val speak = when (pet) {
        "Dog" -> "汪汪！（执行 Dog.speak）"
        "Cat" -> "喵呜！（执行 Cat.speak）"
        else -> "叽喳！（执行 Bird.speak）"
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Animal a = new $pet();", fontSize = 13.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = ObsidianColors.Pink)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Dog", "Cat", "Bird").forEach { k ->
                FilterChipPill("new $k()", pet == k, { pet = k; phase = 0; err = ""; onClick() }, accent = ObsidianColors.Amber)
            }
            FilterChipPill("new Animal()", false, { err = "编译报错：Animal 是抽象类，不能直接 new 实例化！"; onError() }, accent = ObsidianColors.Red)
        }
        if (err.isNotEmpty()) {
            Text(err, fontSize = 12.sp, color = ObsidianColors.Red)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ObsidianCard(Modifier.weight(1f), containerColor = ObsidianColors.CardHigh, borderColor = if (phase >= 1) ObsidianColors.Sky else ObsidianColors.InnerHighlight, contentPadding = PaddingValues(12.dp)) {
                Text("① 编译期（看左边）", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ObsidianColors.Sky)
                Text("检查 Animal 是否有 speak() ${if (phase >= 1) "✓" else ""}", fontSize = 11.sp, color = ObsidianColors.TextSecondary)
            }
            ObsidianCard(Modifier.weight(1f), containerColor = ObsidianColors.CardHigh, borderColor = if (phase >= 2) ObsidianColors.Green else ObsidianColors.InnerHighlight, contentPadding = PaddingValues(12.dp)) {
                Text("② 运行期（看右边）", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ObsidianColors.Green)
                Text(if (phase >= 2) speak else "等待调用…", fontSize = 11.sp, color = ObsidianColors.TextSecondary)
            }
        }
        ObsidianButton("调用 a.speak() ▶", { err = ""; phase = 1; onClick() }, Modifier.fillMaxWidth(), accent = ObsidianColors.Blue)
    }
}

@Composable
private fun ExceptionFlowLab(onClick: () -> Unit, onGem: () -> Unit, onError: () -> Unit) {
    var scenario by remember { mutableIntStateOf(1) } // 0 normal, 1 divzero, 2 ret
    var step by remember { mutableIntStateOf(0) }
    val steps = remember(scenario) {
        when (scenario) {
            0 -> listOf("try: 10 / 2 = 5（无异常）", "try: 继续执行下一行 ✓", "finally: 一定会执行释放资源！")
            1 -> listOf("try: 10 / 0 → 抛出 ArithmeticException!", "catch: 跳过 try 剩余行，接住异常！", "finally: 一定会执行释放资源！")
            else -> listOf("try: 暂存 return 1", "finally: 哪怕有 return 也要先执行我！", "方法最终返回 1！")
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChipPill("正常 10/2", scenario == 0, { scenario = 0; step = 0; onClick() }, accent = ObsidianColors.Green)
            FilterChipPill("除零 10/0", scenario == 1, { scenario = 1; step = 0; onClick() }, accent = ObsidianColors.Red)
            FilterChipPill("try return", scenario == 2, { scenario = 2; step = 0; onClick() }, accent = ObsidianColors.Amber)
        }
        CodeBlockCard(
            code = "try { ${when (scenario) { 0 -> "int x = 10 / 2;"; 1 -> "int x = 10 / 0;"; else -> "return 1;" }} }\ncatch (ArithmeticException e) { print(\"接住\"); }\nfinally { print(\"必执行!\"); }",
            label = if (step == 0) "点击下方逐步执行" else steps[step - 1],
        )
        ObsidianButton(
            text = if (step < steps.size) "逐步执行 ▶ (${step + 1}/${steps.size})" else "重置再看",
            onClick = {
                if (step < steps.size) {
                    step++
                    when {
                        scenario == 1 && step == 2 -> onError()
                        step == steps.size -> onGem()
                        else -> onClick()
                    }
                } else {
                    step = 0; onClick()
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun StringPoolLab(onClick: () -> Unit, onGem: () -> Unit, onError: () -> Unit) {
    var s1 by remember { mutableStateOf(true) }
    var s2 by remember { mutableStateOf(false) }
    var s3 by remember { mutableStateOf(false) }
    var start by remember { mutableStateOf(0f) }
    var end by remember { mutableStateOf(2f) }
    val word = "Hello"
    val si = start.toInt().coerceIn(0, 4)
    val ei = end.toInt().coerceIn(si, 5)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ObsidianCard(Modifier.weight(1f), containerColor = ObsidianColors.CardHigh, borderColor = ObsidianColors.Sky.copy(0.45f), contentPadding = PaddingValues(10.dp)) {
                Text("常量池", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ObsidianColors.Sky)
                Text("@P1 \"Java\" ← ${if (s1) "s1 " else ""}${if (s2) "s2" else ""}", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = ObsidianColors.TextPrimary)
            }
            ObsidianCard(Modifier.weight(1f), containerColor = ObsidianColors.CardHigh, borderColor = ObsidianColors.Red.copy(0.45f), contentPadding = PaddingValues(10.dp)) {
                Text("堆内存", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ObsidianColors.Red)
                Text(if (s3) "@H9 \"Java\" ← s3" else "（空）", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = ObsidianColors.TextPrimary)
            }
        }
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChipPill("s2=\"Java\"", s2, { s1 = true; s2 = true; onGem() }, accent = ObsidianColors.Green)
            FilterChipPill("s3=new String(\"Java\")", s3, { s1 = true; s3 = true; onError() }, accent = ObsidianColors.Red)
        }
        if (s2 || s3) {
            Text(
                buildString {
                    if (s2) append("s1==s2: true（同址）  ")
                    if (s3) append("s1==s3: false · equals: true")
                },
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                color = ObsidianColors.Amber,
            )
        }
        ObsidianCard(containerColor = ObsidianColors.CardHigh, contentPadding = PaddingValues(12.dp)) {
            Text(
                "\"$word\".substring($si, $ei) = \"${word.substring(si, ei)}\"  左闭右开 [$si, $ei)",
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                color = ObsidianColors.Amber,
            )
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                word.forEachIndexed { i, ch ->
                    val hit = i in si until ei
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .squircleClip(10.dp)
                            .squircleBackground(if (hit) ObsidianColors.Amber.copy(0.25f) else ObsidianColors.Card, 10.dp)
                            .squircleBorder(1.dp, if (hit) ObsidianColors.Amber else ObsidianColors.InnerHighlight, 10.dp)
                            .padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("$i", fontSize = 9.sp, color = ObsidianColors.TextTertiary)
                        Text("$ch", fontSize = 13.sp, fontWeight = FontWeight.Black, color = if (hit) ObsidianColors.Amber else ObsidianColors.TextMuted)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text("start = $si", fontSize = 10.sp, color = ObsidianColors.TextMuted)
            Slider(value = start, onValueChange = { start = it; if (end < it) end = it }, valueRange = 0f..4f)
            Text("end = $ei", fontSize = 10.sp, color = ObsidianColors.TextMuted)
            Slider(value = end, onValueChange = { end = it.coerceAtLeast(start) }, valueRange = 0f..5f)
        }
    }
}

@Composable
private fun IoStreamsLab(onClick: () -> Unit, onGem: () -> Unit) {
    var mode by remember { mutableIntStateOf(0) }
    var idx by remember { mutableIntStateOf(0) }
    var closed by remember { mutableStateOf(false) }
    val chunks = if (mode == 0) listOf("0x48 (H)", "0x69 (i)", "0xE4 0xBD 0xA0 (你)", "-1 (EOF)") else listOf("\"Hi 你好\"", "\"Java IO\"", "null (结束)")

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChipPill("字节流 (8-bit)", mode == 0, { mode = 0; idx = 0; closed = false; onClick() }, accent = ObsidianColors.Sky)
            FilterChipPill("BufferedReader", mode == 1, { mode = 1; idx = 0; closed = false; onClick() }, accent = ObsidianColors.Sky)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            ObsidianCard(Modifier.weight(1f), containerColor = ObsidianColors.CardHigh, contentPadding = PaddingValues(10.dp)) {
                Text("a.txt", fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = ObsidianColors.TextPrimary, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
            ObsidianCard(Modifier.weight(1.4f), containerColor = ObsidianColors.Sky.copy(0.14f), borderColor = ObsidianColors.Sky.copy(0.45f), contentPadding = PaddingValues(10.dp)) {
                Text(if (idx > 0) chunks[idx - 1] else "管道就绪", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = ObsidianColors.Sky, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
            ObsidianCard(Modifier.weight(1f), containerColor = ObsidianColors.CardHigh, contentPadding = PaddingValues(10.dp)) {
                Text(if (closed) "已 close" else "读 $idx 块", fontSize = 11.sp, color = if (closed) ObsidianColors.Green else ObsidianColors.Amber, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
        }
        ObsidianButton(
            text = when {
                idx < chunks.size -> "读取下一块 ▶"
                !closed -> "调用 close() 关流"
                else -> "重置"
            },
            onClick = {
                when {
                    idx < chunks.size -> { idx++; onClick() }
                    !closed -> { closed = true; onGem() }
                    else -> { idx = 0; closed = false; onClick() }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun JdbcPipelineLab(onClick: () -> Unit, onGem: () -> Unit, onError: () -> Unit) {
    var autoCommit by remember { mutableStateOf(true) }
    var cA by remember { mutableIntStateOf(1000) }
    var cB by remember { mutableIntStateOf(1000) }
    var pA by remember { mutableIntStateOf(1000) }
    var pB by remember { mutableIntStateOf(1000) }
    var rsRow by remember { mutableIntStateOf(0) }
    var status by remember { mutableStateOf("当前 autoCommit=true，建议先关闭自动提交") }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ObsidianCard(Modifier.weight(1f), containerColor = ObsidianColors.CardHigh, contentPadding = PaddingValues(10.dp)) {
                Text("已落盘数据", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ObsidianColors.Green)
                Text("张三: $cA${if (rsRow == 1) " ◀" else ""}", fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = ObsidianColors.TextPrimary)
                Text("李四: $cB${if (rsRow == 2) " ◀" else ""}", fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = ObsidianColors.TextPrimary)
            }
            ObsidianCard(Modifier.weight(1f), containerColor = ObsidianColors.CardHigh, contentPadding = PaddingValues(10.dp)) {
                Text("事务暂存区", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ObsidianColors.Amber)
                Text("张三: $pA", fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = ObsidianColors.TextSecondary)
                Text("李四: $pB", fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = ObsidianColors.TextSecondary)
            }
        }
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChipPill("① setAutoCommit(false)", !autoCommit, { autoCommit = false; pA = cA; pB = cB; status = "已开启事务保护"; onClick() }, accent = ObsidianColors.Sky)
            FilterChipPill("② 转账 200", false, {
                if (autoCommit) { cA -= 200; cB += 200; pA = cA; pB = cB; status = "自动提交直接落盘！" }
                else { pA -= 200; pB += 200; status = "暂存成功，等待 commit 或 rollback" }
                onGem()
            }, accent = ObsidianColors.Blue)
            FilterChipPill("③ commit()", false, { if (!autoCommit) { cA = pA; cB = pB; autoCommit = true; status = "commit 成功！永久写入数据库"; onGem() } }, accent = ObsidianColors.Green)
            FilterChipPill("③ rollback()", false, { if (!autoCommit) { pA = cA; pB = cB; autoCommit = true; status = "rollback 触发！已瞬间回滚"; onError() } }, accent = ObsidianColors.Red)
            FilterChipPill("rs.next()", false, { rsRow = (rsRow + 1) % 4; onClick() }, accent = ObsidianColors.Purple)
        }
        Text(status, fontSize = 11.sp, color = ObsidianColors.Amber)
    }
}

@Composable
private fun SwingLayoutsLab(onClick: () -> Unit, onGem: () -> Unit) {
    var layout by remember { mutableIntStateOf(0) } // 0 Border, 1 Flow, 2 Grid
    var clicks by remember { mutableIntStateOf(0) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChipPill("BorderLayout", layout == 0, { layout = 0; onClick() }, accent = ObsidianColors.Purple)
            FilterChipPill("FlowLayout", layout == 1, { layout = 1; onClick() }, accent = ObsidianColors.Purple)
            FilterChipPill("GridLayout", layout == 2, { layout = 2; onClick() }, accent = ObsidianColors.Purple)
        }
        when (layout) {
            0 -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SwingCell("NORTH (顶部)", ObsidianColors.Sky, Modifier.fillMaxWidth())
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    SwingCell("WEST", ObsidianColors.Amber, Modifier.weight(1f))
                    SwingCell("CENTER", ObsidianColors.Green, Modifier.weight(1.6f))
                    SwingCell("EAST", ObsidianColors.Amber, Modifier.weight(1f))
                }
                SwingCell("SOUTH (底部)", ObsidianColors.Purple, Modifier.fillMaxWidth())
            }
            1 -> Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SwingCell("Btn1", ObsidianColors.Sky, Modifier.weight(1f))
                SwingCell("Btn2", ObsidianColors.Green, Modifier.weight(1f))
                SwingCell("Btn3", ObsidianColors.Amber, Modifier.weight(1f))
            }
            else -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    SwingCell("1", ObsidianColors.Sky, Modifier.weight(1f))
                    SwingCell("2", ObsidianColors.Sky, Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    SwingCell("3", ObsidianColors.Green, Modifier.weight(1f))
                    SwingCell("4", ObsidianColors.Green, Modifier.weight(1f))
                }
            }
        }
        ObsidianButton(
            text = "触发 JButton ActionEvent（已点击 $clicks 次）",
            onClick = { clicks++; onGem() },
            modifier = Modifier.fillMaxWidth(),
            accent = ObsidianColors.Purple,
        )
    }
}

@Composable
private fun SwingCell(label: String, color: Color, modifier: Modifier) {
    Box(
        modifier = modifier
            .squircleClip(10.dp)
            .squircleBackground(color.copy(alpha = 0.18f), 10.dp)
            .squircleBorder(1.dp, color.copy(alpha = 0.45f), 10.dp)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = color)
    }
}
