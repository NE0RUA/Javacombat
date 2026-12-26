package com.javacombat.app.ui.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.javacombat.app.ui.arena.ArenaScreen
import com.javacombat.app.ui.grimoire.GrimoireScreen
import com.javacombat.app.ui.map.MapScreen
import com.javacombat.app.ui.micro.MicroLessonScreen
import com.javacombat.app.ui.theme.ObsidianAmbientBackdrop
import com.javacombat.app.ui.theme.ObsidianColors
import com.javacombat.app.ui.theme.ObsidianMotion
import com.javacombat.app.ui.trial.TrialScreen
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.GridView
import top.yukonga.miuix.kmp.icon.extended.Home
import top.yukonga.miuix.kmp.icon.extended.Layers
import top.yukonga.miuix.kmp.icon.extended.Notes
import top.yukonga.miuix.kmp.icon.extended.Tasks
import top.yukonga.miuix.kmp.squircle.squircleBackground
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.MiuixPopupHost

private data class NavTabMeta(
    val tab: AppTab,
    val icon: ImageVector,
    val accent: Color,
)

private val NAV_TABS = listOf(
    NavTabMeta(AppTab.MAP, MiuixIcons.Home, ObsidianColors.Blue),
    NavTabMeta(AppTab.MICRO, MiuixIcons.Notes, ObsidianColors.Sky),
    NavTabMeta(AppTab.ARENA, MiuixIcons.GridView, ObsidianColors.Green),
    NavTabMeta(AppTab.TRIAL, MiuixIcons.Tasks, ObsidianColors.Amber),
    NavTabMeta(AppTab.GRIMOIRE, MiuixIcons.Layers, ObsidianColors.Purple),
)

@Composable
fun JavaCombatApp(viewModel: AppViewModel) {
    val ready by viewModel.ready.collectAsState()
    val currentTab by viewModel.currentTab.collectAsState()
    val showAssistant by viewModel.showAssistant.collectAsState()
    val dueQuestions by viewModel.dueQuestions.collectAsState()
    val toastMessage by viewModel.toastMessage.collectAsState()
    val view = LocalView.current

    val imeBottomPx = WindowInsets.ime.getBottom(LocalDensity.current)
    val imeOpen = imeBottomPx > 120

    val activeAccent = remember(currentTab) {
        NAV_TABS.firstOrNull { it.tab == currentTab }?.accent ?: ObsidianColors.Blue
    }

    LaunchedEffect(imeOpen) {
        viewModel.setArenaImeVisible(imeOpen)
    }

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(2300)
            viewModel.consumeToast()
        }
    }

    // Predictive-friendly system back handling: dismiss assistant sheet first, then return to Map
    BackHandler(enabled = showAssistant || currentTab != AppTab.MAP) {
        if (showAssistant) {
            viewModel.setAssistantVisible(false, view)
        } else if (currentTab != AppTab.MAP) {
            viewModel.selectTab(AppTab.MAP, view)
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = ObsidianColors.Background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        popupHost = { MiuixPopupHost() },
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            ObsidianAmbientBackdrop(accentColor = activeAccent)

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .displayCutoutPadding(),
            ) {
                if (!ready) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            InfiniteProgressIndicator(color = ObsidianColors.Amber, size = 32.dp)
                            Spacer(Modifier.height(14.dp))
                            Text(
                                "正在载入离线题库与战场引擎…",
                                fontSize = 13.sp,
                                color = ObsidianColors.TextSecondary,
                            )
                        }
                    }
                } else {
                    AnimatedContent(
                        targetState = currentTab,
                        transitionSpec = {
                            fadeIn(ObsidianMotion.standardTween(240)) togetherWith
                                fadeOut(ObsidianMotion.standardTween(160))
                        },
                        modifier = Modifier.fillMaxSize(),
                        label = "tabContent",
                    ) { tab ->
                        when (tab) {
                            AppTab.MAP -> MapScreen(viewModel)
                            AppTab.MICRO -> MicroLessonScreen(viewModel)
                            AppTab.ARENA -> ArenaScreen(viewModel)
                            AppTab.TRIAL -> TrialScreen(viewModel)
                            AppTab.GRIMOIRE -> GrimoireScreen(viewModel)
                        }
                    }
                }
            }

            // Floating Frosted Bottom Navigation Bar with spring-physics sliding capsule indicator
            AnimatedVisibility(
                visible = ready && !imeOpen,
                enter = slideInVertically(ObsidianMotion.standardTween(260)) { it } + fadeIn(),
                exit = slideOutVertically(ObsidianMotion.standardTween(180)) { it } + fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                FloatingFrostedNavBar(
                    currentTab = currentTab,
                    dueCount = dueQuestions.size,
                    onSelect = { tab -> viewModel.selectTab(tab, view) },
                )
            }

            // Subtle top glass toast notification
            AnimatedVisibility(
                visible = toastMessage != null,
                enter = slideInVertically(ObsidianMotion.standardTween(220)) { -it } + fadeIn(),
                exit = slideOutVertically(ObsidianMotion.standardTween(180)) { -it } + fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 12.dp, start = 20.dp, end = 20.dp),
            ) {
                Box(
                    modifier = Modifier
                        .squircleClip(99.dp)
                        .squircleBackground(Color(0xEE1C2030), 99.dp)
                        .squircleBorder(1.dp, ObsidianColors.SpecularTop, 99.dp)
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = toastMessage ?: "",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ObsidianColors.TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Global draggable assistant sheet — ALWAYS mounted for smooth animation
            BeginnerAssistantSheet(
                show = showAssistant,
                currentTab = currentTab,
                onDismiss = { viewModel.setAssistantVisible(false, view) },
                onJumpMicro = { viewModel.openMicro(1) },
                onJumpArena = { viewModel.openArena("arena-1-1") },
                onJumpGrimoire = { viewModel.selectTab(AppTab.GRIMOIRE, view) },
            )
        }
    }
}

@Composable
private fun FloatingFrostedNavBar(
    currentTab: AppTab,
    dueCount: Int,
    onSelect: (AppTab) -> Unit,
) {
    val selectedIdx = NAV_TABS.indexOfFirst { it.tab == currentTab }.coerceAtLeast(0)
    val selectedAccent by animateColorAsState(
        targetValue = NAV_TABS[selectedIdx].accent,
        animationSpec = ObsidianMotion.standardTween(280),
        label = "navAccent",
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .squircleClip(32.dp)
            .squircleBackground(ObsidianColors.GlassBar, 32.dp)
            .squircleBorder(1.dp, Color.White.copy(alpha = 0.14f), 32.dp)
            .padding(horizontal = 6.dp, vertical = 6.dp),
    ) {
        val tabWidth = maxWidth / NAV_TABS.size
        val indicatorOffset by animateDpAsState(
            targetValue = tabWidth * selectedIdx,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
            label = "navIndicatorX",
        )

        // Sliding illuminated capsule behind active tab
        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(tabWidth)
                .height(52.dp)
                .squircleClip(24.dp)
                .squircleBackground(selectedAccent.copy(alpha = 0.17f), 24.dp)
                .squircleBorder(1.dp, selectedAccent.copy(alpha = 0.34f), 24.dp),
        )

        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NAV_TABS.forEach { meta ->
                val selected = meta.tab == currentTab
                val tint by animateColorAsState(
                    targetValue = if (selected) meta.accent else ObsidianColors.TextMuted,
                    animationSpec = ObsidianMotion.standardTween(220),
                    label = "tabTint",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelect(meta.tab) },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box {
                            Icon(
                                imageVector = meta.icon,
                                contentDescription = meta.tab.label,
                                tint = tint,
                                modifier = Modifier.size(21.dp),
                            )
                            if (meta.tab == AppTab.GRIMOIRE && dueCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(start = 12.dp)
                                        .squircleClip(99.dp)
                                        .squircleBackground(ObsidianColors.Red, 99.dp)
                                        .padding(horizontal = 4.dp, vertical = 1.dp),
                                ) {
                                    Text(
                                        text = if (dueCount > 99) "99+" else "$dueCount",
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Black,
                                        color = Color.White,
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = meta.tab.label,
                            fontSize = 10.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = tint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
