package com.javacombat.app.ui.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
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
import com.javacombat.app.ui.theme.AppIcons
import com.javacombat.app.ui.theme.ObsidianAmbientBackdrop
import com.javacombat.app.ui.theme.ObsidianColors
import com.javacombat.app.ui.theme.ObsidianMotion
import com.javacombat.app.ui.theme.rememberBlurBackdrop
import com.javacombat.app.ui.trial.TrialScreen
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Badge
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.material.GlassEdgeStrokes
import top.yukonga.miuix.kmp.material.GlassMaterials
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.squircle.squircleBackground
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.MiuixPopupHost

private data class NavTabMeta(
    val tab: AppTab,
    val icon: ImageVector,
    val accent: Color,
)

private val NAV_TABS: List<NavTabMeta> by lazy {
    listOf(
        NavTabMeta(AppTab.MAP, AppIcons.Home, ObsidianColors.Blue),
        NavTabMeta(AppTab.MICRO, AppIcons.Notes, ObsidianColors.Sky),
        NavTabMeta(AppTab.ARENA, AppIcons.GridView, ObsidianColors.Green),
        NavTabMeta(AppTab.TRIAL, AppIcons.Tasks, ObsidianColors.Amber),
        NavTabMeta(AppTab.GRIMOIRE, AppIcons.Layers, ObsidianColors.Purple),
    )
}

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

    val selectedIdx = NAV_TABS.indexOfFirst { it.tab == currentTab }.coerceAtLeast(0)
    val activeAccent = NAV_TABS[selectedIdx].accent
    val animatedAccent by animateColorAsState(
        targetValue = activeAccent,
        animationSpec = ObsidianMotion.standardTween(380),
        label = "activeNavAccent",
    )

    val navBackdrop = rememberBlurBackdrop(ObsidianColors.Background)
    val toastShape = remember { GlassShape(99.dp) }
    val toastMaterial = remember { GlassMaterials.puredThinGlass(isDark = true) }

    val glassItems = remember(dueQuestions.size) {
        val dueCount = dueQuestions.size
        NAV_TABS.map { meta ->
            GlassNavigationItem(
                icon = meta.icon,
                label = meta.tab.label,
                contentDescription = meta.tab.label,
                badge = if (meta.tab == AppTab.GRIMOIRE && dueCount > 0) {
                    {
                        Badge(containerColor = ObsidianColors.Red) {
                            Text(
                                text = if (dueCount > 99) "99+" else "$dueCount",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                        }
                    }
                } else {
                    null
                },
            )
        }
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
            // Live backdrop sampling layer — excludes floating GlassNavigationBar & toast to prevent self-sampling
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (navBackdrop != null) Modifier.layerBackdrop(navBackdrop) else Modifier),
            ) {
                ObsidianAmbientBackdrop(accentColor = activeAccent)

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
                            val fromIdx = NAV_TABS.indexOfFirst { it.tab == initialState }.coerceAtLeast(0)
                            val toIdx = NAV_TABS.indexOfFirst { it.tab == targetState }.coerceAtLeast(0)
                            val forward = toIdx >= fromIdx
                            val enter = slideInHorizontally(ObsidianMotion.standardTween(340)) {
                                if (forward) it / 7 else -it / 7
                            } + scaleIn(ObsidianMotion.standardTween(340), initialScale = 0.94f) +
                                fadeIn(ObsidianMotion.standardTween(260))
                            val exit = slideOutHorizontally(ObsidianMotion.standardTween(260)) {
                                if (forward) -it / 9 else it / 9
                            } + scaleOut(ObsidianMotion.standardTween(260), targetScale = 0.96f) +
                                fadeOut(ObsidianMotion.standardTween(190))
                            enter togetherWith exit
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

            // HyperOS 4 Liquid-Glass Floating Navigation Bar with finger-tracking horizontal drag
            GlassNavigationBar(
                items = glassItems,
                selectedIndex = selectedIdx,
                onSelect = { idx ->
                    val target = NAV_TABS.getOrNull(idx)?.tab ?: return@GlassNavigationBar
                    viewModel.selectTab(target, view)
                },
                backdrop = navBackdrop,
                visible = ready && !imeOpen,
                height = 60.dp,
                defaultWindowInsetsPadding = true,
                material = GlassNavigationBarDefaults.material(),
                stroke = GlassEdgeStrokes.MiddleDark,
                shadow = GlassShadows.Float,
                indicatorColor = Color.White.copy(alpha = 0.14f),
                indicatorPressedColor = Color.White.copy(alpha = 0.28f),
                selectedColor = animatedAccent,
                unselectedColor = Color(0xE8F5F6FA),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            )

            // Liquid-glass top toast notification
            AnimatedVisibility(
                visible = toastMessage != null,
                enter = slideInVertically(ObsidianMotion.standardTween(260)) { -it } +
                    scaleIn(ObsidianMotion.standardTween(260), initialScale = 0.86f) +
                    fadeIn(ObsidianMotion.standardTween(220)),
                exit = slideOutVertically(ObsidianMotion.standardTween(190)) { -it } +
                    scaleOut(ObsidianMotion.standardTween(190), targetScale = 0.90f) +
                    fadeOut(ObsidianMotion.standardTween(160)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 12.dp, start = 20.dp, end = 20.dp),
            ) {
                Box(
                    modifier = Modifier
                        .glassPanel(
                            backdrop = navBackdrop,
                            shape = toastShape,
                            material = toastMaterial,
                            stroke = GlassEdgeStrokes.MiddleDark,
                            shadow = GlassShadows.Float,
                            shading = false,
                            fallback = Modifier
                                .squircleClip(99.dp)
                                .squircleBackground(Color(0xEE1C2030), 99.dp)
                                .squircleBorder(1.dp, ObsidianColors.SpecularTop, 99.dp),
                        )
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
