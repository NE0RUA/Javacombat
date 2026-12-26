package com.javacombat.app.ui.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.javacombat.app.data.StaticKnowledgeData
import com.javacombat.app.ui.theme.ObsidianButton
import com.javacombat.app.ui.theme.ObsidianCard
import com.javacombat.app.ui.theme.ObsidianColors
import com.javacombat.app.ui.theme.PillTag
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.TabRow
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Close
import top.yukonga.miuix.kmp.icon.extended.Search
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet

/**
 * Draggable Miuix Bottom Sheet housing contextual page guide, the full 31-entry searchable
 * Java symbol dictionary from BeginnerGuideWidget.vue, and 8 high-frequency exam pitfalls.
 * Always mounted unconditionally so Miuix slide/dismiss animations work cleanly.
 */
@Composable
fun BeginnerAssistantSheet(
    show: Boolean,
    currentTab: AppTab,
    onDismiss: () -> Unit,
    onJumpMicro: () -> Unit,
    onJumpArena: () -> Unit,
    onJumpGrimoire: () -> Unit,
) {
    val view = LocalView.current
    var innerTab by remember { mutableIntStateOf(1) } // Default directly to symbol dictionary
    var query by remember { mutableStateOf("") }

    val filteredDict = remember(query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) StaticKnowledgeData.SYMBOL_DICTIONARY
        else StaticKnowledgeData.SYMBOL_DICTIONARY.filter {
            it.term.lowercase().contains(q) ||
                it.alias.lowercase().contains(q) ||
                it.analog.lowercase().contains(q) ||
                it.desc.lowercase().contains(q)
        }
    }

    val (guideTitle, guideSteps) = remember(currentTab) {
        when (currentTab) {
            AppTab.MAP -> "修行大陆 · 推荐路线" to listOf(
                "按主线圣殿顺序推进：先看 60s 微课 → 再闯 2D 战场 → 再做真题试炼。",
                "顶部可直接查看 21 套真题模考卷与 38 道实训参考代码。",
                "随时点击右上角「?」打开随身助教，秒查 31 条 Java 符号与关键词。",
            )
            AppTab.MICRO -> "微课精讲 · 手势操作" to listOf(
                "左右滑动可在「第 1 页 · 互动示范」与「第 2 页 · 考点精讲」之间流畅切换。",
                "第 1 页的流程图、数组矩阵、栈/堆内存与多态面板都支持直接点击交互。",
                "点击右上角「收藏」可将卡片收录进魔典，方便考前快速翻看。",
            )
            AppTab.ARENA -> "2D 战场 · 三阶代码" to listOf(
                "零基础先留在「Lv.1 积木」，点击大号按钮拼装顺序，告别误触拖拽。",
                "熟练后切到「Lv.2 填空」或「Lv.3 代码」，键盘上方固定有快捷 Java 符号栏。",
                "运行报错别慌！会自动弹起中文诊断卡片，匹配 24 条常见新手报错规则。",
            )
            AppTab.TRIAL -> "真题试炼 · 战术法术" to listOf(
                "支持按单元、题型、错题队列筛选，也可直接加载 21 套全真模考卷。",
                "原卷代码截图支持点击全屏、双指缩放与双击放大 2.5 倍。",
                "底部 3 张法术卡（排错透镜/语法圣典/时光回溯）每题限用 1 次，不适用不扣次数。",
            )
            AppTab.GRIMOIRE -> "封印魔典 · FSRS 雷达" to listOf(
                "9 大主线单元热力矩阵直观展示薄弱题型，红/灰区域优先攻克。",
                "底部可切换错题队列、收藏考点与薄弱排行，点击即可一键重刷。",
                "清空错题需二次确认，且绝对保留 XP、通关记录与已收藏考点。",
            )
        }
    }

    OverlayBottomSheet(
        show = show,
        title = "随身助教 · 离线速查",
        backgroundColor = ObsidianColors.SheetBg,
        onDismissRequest = onDismiss,
        endAction = {
            IconButton(onClick = onDismiss) {
                Icon(MiuixIcons.Close, contentDescription = "关闭", tint = ObsidianColors.TextSecondary)
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 320.dp, max = 560.dp)
                .padding(bottom = 16.dp),
        ) {
            TabRow(
                tabs = listOf("本页指引", "符号词典(${StaticKnowledgeData.SYMBOL_DICTIONARY.size})", "易错速查"),
                selectedTabIndex = innerTab,
                onTabSelected = { innerTab = it },
                modifier = Modifier.fillMaxWidth(),
                minWidth = 84.dp,
                maxWidth = 140.dp,
            )
            Spacer(Modifier.height(12.dp))

            when (innerTab) {
                0 -> {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f, fill = false),
                    ) {
                        item {
                            ObsidianCard(containerColor = ObsidianColors.CardHigh) {
                                Text(guideTitle, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = ObsidianColors.Amber)
                                Spacer(Modifier.height(10.dp))
                                guideSteps.forEachIndexed { idx, step ->
                                    Row(modifier = Modifier.padding(bottom = 8.dp)) {
                                        PillTag("${idx + 1}", ObsidianColors.Amber, fontSize = 10.sp)
                                        Spacer(Modifier.width(8.dp))
                                        Text(step, fontSize = 12.sp, lineHeight = 18.sp, color = ObsidianColors.TextSecondary)
                                    }
                                }
                            }
                        }
                        item {
                            ObsidianButton(
                                text = "前往第一关 · 2D 战场",
                                onClick = {
                                    onDismiss()
                                    onJumpArena()
                                },
                                modifier = Modifier.fillMaxWidth(),
                                accent = ObsidianColors.Green,
                            )
                        }
                        item {
                            ObsidianButton(
                                text = "查看微课精讲卡片",
                                onClick = {
                                    onDismiss()
                                    onJumpMicro()
                                },
                                modifier = Modifier.fillMaxWidth(),
                                accent = ObsidianColors.Blue,
                            )
                        }
                    }
                }

                1 -> {
                    TextField(
                        value = query,
                        onValueChange = { query = it },
                        label = "搜符号或关键词，如 ;  void  for  char",
                        useLabelAsPlaceholder = true,
                        singleLine = true,
                        leadingIcon = {
                            Icon(
                                MiuixIcons.Search,
                                contentDescription = null,
                                tint = ObsidianColors.TextMuted,
                                modifier = Modifier.padding(start = 10.dp).size(18.dp),
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        items(filteredDict, key = { it.term }) { item ->
                            ObsidianCard(
                                containerColor = ObsidianColors.CardHigh,
                                contentPadding = PaddingValues(12.dp),
                                cornerRadius = 16.dp,
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    PillTag(item.term, ObsidianColors.Amber, fontSize = 11.sp)
                                    Text(item.alias, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ObsidianColors.Green)
                                }
                                Spacer(Modifier.height(6.dp))
                                Text("类比：${item.analog}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = ObsidianColors.TextPrimary)
                                Spacer(Modifier.height(3.dp))
                                Text(item.desc, fontSize = 11.sp, lineHeight = 16.sp, color = ObsidianColors.TextSecondary)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = item.example,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = ObsidianColors.Sky,
                                )
                            }
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f, fill = false),
                    ) {
                        items(StaticKnowledgeData.EXAM_PITFALLS.withIndex().toList()) { (idx, pf) ->
                            ObsidianCard(
                                containerColor = ObsidianColors.CardHigh,
                                contentPadding = PaddingValues(12.dp),
                                cornerRadius = 14.dp,
                            ) {
                                Row {
                                    Text(
                                        "${idx + 1}. ",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Black,
                                        color = ObsidianColors.Red,
                                    )
                                    Text(
                                        pf,
                                        fontSize = 12.sp,
                                        lineHeight = 18.sp,
                                        color = ObsidianColors.TextSecondary,
                                    )
                                }
                            }
                        }
                        item {
                            Spacer(Modifier.height(4.dp))
                            ObsidianButton(
                                text = "打开封印魔典查看热力矩阵",
                                onClick = {
                                    onDismiss()
                                    onJumpGrimoire()
                                },
                                modifier = Modifier.fillMaxWidth(),
                                accent = ObsidianColors.Amber,
                                textColor = ObsidianColors.Background,
                            )
                        }
                    }
                }
            }
        }
    }
}
