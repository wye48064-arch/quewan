package com.quewan.app

import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.glass.GlasmioBackdropHost
import io.github.neoruaa.glasmio.glass.LocalGlassBackdrop
import io.github.neoruaa.glasmio.icons.SfSymbol
import io.github.neoruaa.glasmio.scaffold.GlasmioAdaptiveNavigationDefaults
import io.github.neoruaa.glasmio.scaffold.GlasmioFloatingSearch
import io.github.neoruaa.glasmio.ui.GlasmioNavigationBarStyle
import io.github.neoruaa.glasmio.scaffold.GlasmioNavigationBarWithTrailingItem
import io.github.neoruaa.glasmio.scaffold.glasmioNavigationBarBottomMargin
import io.github.neoruaa.glasmio.scaffold.glasmioNavigationScrollHint
import io.github.neoruaa.glasmio.scaffold.rememberGlasmioNavigationScrollState
import io.github.neoruaa.glasmio.scaffold.rememberGlasmioSearchTransition
import io.github.neoruaa.glasmio.ui.GlasmioNavigationIcon
import io.github.neoruaa.glasmio.ui.GlasmioTabItem
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.quewan.core.common.ServiceRegistry
import com.quewan.core.model.RouteKey
import com.quewan.core.storage.SettingsRepository
import com.quewan.core.ui.component.BottomTab
import com.quewan.core.ui.component.PageScrollBus
import com.quewan.core.ui.theme.QuewanTheme
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Glasmio 引擎根结构（最终定案：照搬 Glasmio 官方 sample 的底栏 + 搜索写法）。
 *
 * 对照 sample（refs/glasmio-sample/MainActivity.kt）：
 * - `rememberGlasmioSearchTransition`（sample L436）→ GlasmioTheme 内；
 * - `GlasmioFloatingSearch`（sample L537）→ 参数逐项照抄（active/query/onQueryChange/onSearch/
 *   onDismiss/placeholder/cancelLabel/transition/sourceBoundsInWindow/results），
 *   业务差异仅一处：handleBack=true（我们的搜索是 state 而非路由，需拦物理返回键收起搜索；
 *   autoFocus 用库默认 true —— 点搜索钮即展开并弹键盘，用户拍板）；
 * - 底栏退场（相对 sample L742-768 的修正，消叠影）：p 0→0.30 内
 *   `alpha = 1 − p/0.30` 快速归零、`scale = 1 − 0.05·(p/0.30)`；p≥0.30 后底栏从组合移除；
 *   关闭时 p 回落到 <0.30 才回来淡入（同公式反向）；搜索条展开与键盘保持库内行为；
 * - `SampleBottomBar`（sample L940-974）→ [GlasmioBottomBar]：`GlasmioNavigationBarWithTrailingItem`
 *   原样参数（items/trailingItem/selectedKey/onSelected/onReselect/onExpand/compactProgress/
 *   style=Portrait/detachTrailingItem=true/backdrop/onItemBoundsChanged）+ 原样 modifier 链
 *   `fillMaxWidth().padding(horizontal=PortraitLayoutSideMargin).padding(bottom=bottomMargin)
 *   .glasmioNavigationScrollHint(scrollHintProgress).windowInsetsPadding(windowInsets)`；
 *   其中 `windowInsets = WindowInsets.navigationBars.union(displayCutout.only(Bottom))`、
 *   `bottomMargin = glasmioNavigationBarBottomMargin(windowInsets)`（sample L508-512）——
 *   不再有任何自算 inset/自创几何（旧双弹簧/中心锚/48-28-12/SongDock 全部删除）；
 * - 宿主 = [GlasmioBackdropHost]（sampledContent = 共享内容层 [QuewanNavHost]，
 *   overlayContent = 底栏 + 浮动搜索），与 sample 的 sampled/overlay 双槽位一致。
 *
 * 业务映射（sample → quewan）：
 * - sample 4 tab → 书库/音库/影库 3 tab（BottomTab）+ trailing 搜索圆；
 * - SfSymbol + sample 配色 → iconOverrides 注入现有 material 图标 + QuewanTheme accent；
 * - 选中态 = [BottomBarSelectionState]（selectedKey 驱动，切 tab 走 onTabClick → navigateToTab）；
 * - 滚动最小化本版不做：compactProgress / scrollHintProgress 传恒 0（Glasmio 原生 compact
 *   在我们 detachTrailingItem + Contact 组合下真机不绘制，此前已实证，后续再接）。
 *
 * 引擎可用性：仅 API 31+ 由 [QuewanAppRoot] 分流进入，31 以下自动回落 Backdrop 版。
 */
@Composable
fun GlasmioAppRoot() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    // 与 Backdrop 版一致：沉浸式路由隐藏底栏
    val showBottomBar = !RouteKey.isImmersiveRoute(currentRoute)
    // 选中态状态机（与 Backdrop 版共用同一套逻辑）：点击即定 selectedKey，中间帧不参与同步
    val bottomBarState = rememberBottomBarSelectionState(navController, currentRoute)

    // 聚合注册表收集各 feature 初始化器（ServiceLoader，运行时发现，无 feature 类 import）
    val featureInitializers = remember { ServiceRegistry.loadFeatureInitializers() }

    // 搜索态（不跳路由）：点搜索圆只展开搜索条/淡出底栏；搜索期间 selectedKey 保持当前库不变
    var searchActive by rememberSaveable { mutableStateOf(false) }
    // 搜索聚焦：搜索条 morph 中 requestFocus 会落空 → 分三步：80ms 后让库内 autoFocus 触发
    // focusRequester.requestFocus()，180ms 后再显式 keyboard.show() + WindowInsetsController.show(ime()) 兜底，
    // 保证每次点搜索（含收起后再点/冷启动首点）都弹键盘。
    var searchFocusArmed by remember { mutableStateOf(false) }
    val searchView = LocalView.current
    val searchKeyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(searchActive) {
        if (searchActive) {
            searchFocusArmed = false
            delay(80)
            searchFocusArmed = true
            delay(180)
            runCatching { searchKeyboard?.show() }
            runCatching { ViewCompat.getWindowInsetsController(searchView)?.show(WindowInsetsCompat.Type.ime()) }
        } else {
            searchFocusArmed = false
            runCatching { searchKeyboard?.hide() }
        }
    }
    var query by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(""))
    }
    // 搜索圆窗口 bounds：搜索条 morph 起点（sample L437 + onItemBoundsChanged 回传）
    var searchSourceBounds by remember { mutableStateOf<Rect?>(null) }
    val collapseSearch: () -> Unit = {
        searchActive = false
        query = TextFieldValue("")
    }
    // 离开三库 tab（进设置/书库设置等非 tab 路由）时自动收起搜索，避免搜索框残留
    LaunchedEffect(currentRoute) {
        if (searchActive && bottomTabForRoute(currentRoute) == null) {
            searchActive = false
            query = TextFieldValue("")
        }
    }

    // sample L508-512：底栏安全 inset 与底部留白（库官方算法，替代之前的自算 inset）
    val bottomSafeInsets = WindowInsets.navigationBars
        .union(WindowInsets.displayCutout.only(WindowInsetsSides.Bottom))
    val bottomBarMargin = glasmioNavigationBarBottomMargin(bottomSafeInsets)

    // sample L437：滚动收缩状态机（数据源 = PageScrollBus 当前可见页的 ScrollState，
    // EmptyLibraryScreen 已登记自己的 rememberScrollState；搜索态/非 tab 页禁用）。
    // 这套 compactProgress 与底部附件槽（音条）无关 —— 没有音条同样收缩，照 sample 直连即可。
    val isTabRoute = bottomTabForRoute(currentRoute) != null
    val pageScroll = PageScrollBus.scrollState
    val navigationScrollState = rememberGlasmioNavigationScrollState(
        scrollState = pageScroll,
        enabled = isTabRoute && !searchActive,
    )

    GlasmioTheme {
        // sample L436：共享搜索过渡时钟（ζ1/k195 ≈0.45s）
        val searchTransition = rememberGlasmioSearchTransition(searchActive)
        // 底栏快速退场窗口（p≥0.30 底栏 alpha 已归 0 并从组合移除）：
        // 组合期只在跨 0.30 阈值时重组一次（derivedStateOf 结果不变不通知）；
        // 帧内 alpha/scale 在 graphicsLayer 绘制块里读 p —— 过渡期整树零重组。
        val barComposed by remember(searchTransition) {
            derivedStateOf { searchTransition.progressState.value < SearchBarExitEnd }
        }

        GlasmioBackdropHost(
            modifier = Modifier.fillMaxSize(),
            sampledContent = { _ ->
                // 采样层补不透明底色：转场瞬间页面尚未完全覆盖时不许露黑底；
                // sample L612：内容容器挂 nestedScroll（库仅观察滚动、不消费 drag），
                // 页面内滚动冒泡给 Glasmio 滚动状态机触发底栏收缩/恢复
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(QuewanTheme.colors.background)
                        .nestedScroll(navigationScrollState.nestedScrollConnection),
                ) {
                    QuewanNavHost(
                        navController = navController,
                        featureInitializers = featureInitializers,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            },
            overlayContent = { _ ->
                // 底栏"快速先退场"（相对 sample alpha=1−p 的修正）：
                // - p<0.30 内 alpha = 1−p/0.30 面归零（约全过渡 30% 时长≈135ms），scale 轻缩 1→0.95；
                // - p≥0.30（alpha 已 0）后直接从组合移除：不再绘制/采样双层玻璃（消除叠影 +
                //   过渡期只渲染"搜索条+键盘"两层，帧率收益点）；关闭时 p 回落到 <0.30 才回来淡入。
                // - 搜索期间保留指针屏蔽（防误触隐形底栏）。
                // S2.3：底栏显隐加淡入淡出+轻滑（设置/书库设置页隐藏底栏，避免挡设置项）
                AnimatedVisibility(
                    visible = showBottomBar && barComposed,
                    modifier = Modifier.align(Alignment.BottomCenter),
                    enter = fadeIn(tween(180)) + slideInVertically(tween(200)) { it / 3 },
                    exit = fadeOut(tween(140)) + slideOutVertically(tween(160)) { it / 3 },
                ) {
                    GlasmioBottomBar(
                        selectedKey = bottomBarState.selectedKey,
                        pendingMotion = bottomBarState.pendingMotion,
                        motionEventId = bottomBarState.motionEventId,
                        compactProgress = navigationScrollState.compactProgress,
                        scrollHintProgress = navigationScrollState.scrollHintProgress,
                        windowInsets = bottomSafeInsets,
                        bottomMargin = bottomBarMargin,
                        bounceEnabled = !searchActive,
                        onRouteSelected = { route ->
                            // 切 tab 顺手 expand 复位：不把收缩态带进新库
                            navigationScrollState.expand()
                            bottomBarState.onTabClick(route)
                        },
                        onExpand = navigationScrollState::expand,
                        onSearchClick = {
                            // 守卫：已激活则忽略（快速连点无副作用，不触发任何路由跳转）
                            if (!searchActive) searchActive = true
                        },
                        onItemBoundsChanged = { key, bounds ->
                            if (key == RouteKey.SEARCH) searchSourceBounds = bounds
                        },
                        modifier = Modifier
                            .then(
                                if (searchActive) {
                                    Modifier.pointerInput(Unit) {
                                        awaitPointerEventScope {
                                            while (true) {
                                                awaitPointerEvent(PointerEventPass.Initial)
                                                    .changes.forEach { it.consume() }
                                            }
                                        }
                                    }
                                } else {
                                    Modifier
                                },
                            )
                            .graphicsLayer {
                                // 快速退场：alpha = 1 − p/0.30（p≥0.30 时 0，且此时已移出组合）、
                                // scale = 1 − 0.05·(p/0.30)（轻微缩小，pivot 右上；不再有 0.92 大缩放）
                                val p = searchTransition.progressState.value.coerceIn(0f, 1f)
                                val fade = (p / SearchBarExitEnd).coerceIn(0f, 1f)
                                alpha = 1f - fade
                                val scale = 1f - 0.05f * fade
                                scaleX = scale
                                scaleY = scale
                                transformOrigin = TransformOrigin(1f, 1f)
                            },
                    )
                }

                // 搜索激活时模态拦截：全屏透明层在 Initial pass 吃掉指针事件 → 底层书卡/齿轮不可点
                // （放在 FloatingSearch 之前 = z 序在其下，不影响搜索条/取消钮/结果区交互）
                if (searchActive) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                awaitPointerEventScope {
                                    while (true) {
                                        awaitPointerEvent(PointerEventPass.Initial)
                                            .changes.forEach { it.consume() }
                                    }
                                }
                            },
                    )
                }

                // sample L537-552 原样：GlasmioFloatingSearch（自搜索圆 bounds 向左展开，
                // 库内自带 IME 避让/右锚 morph/取消钮/结果层）。
                // 业务差异仅 handleBack=true（搜索是 state 非路由，物理返回先收起搜索）；
                // autoFocus = true（恢复默认：点搜索钮即展开并弹键盘，用户拍板）。
                GlasmioFloatingSearch(
                    active = searchActive,
                    query = query,
                    onQueryChange = { query = it },
                    onSearch = { /* S1 无真实搜索 */ },
                    onDismiss = collapseSearch,
                    placeholder = "搜索书·音·影",
                    cancelLabel = "取消",
                    transition = searchTransition,
                    sourceBoundsInWindow = searchSourceBounds,
                    autoFocus = searchFocusArmed,
                    handleBack = true,
                    results = { padding ->
                        // S1 结果占位：仅 query 非空且 active 时由库内调用
                        Box(
                            Modifier
                                .fillMaxSize()
                                .padding(padding),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "搜索将在 S2 接入",
                                style = TextStyle(fontSize = 14.sp),
                                color = QuewanTheme.colors.onSurfaceVariant,
                            )
                        }
                    },
                ) {
                    // 原页面由 sampledContent 层的 NavHost 渲染，本槽位留空（空查询时透明，不接管触摸）
                }
            },
        )
    }
}

/**
 * sample `SampleBottomBar`（MainActivity.kt L940-974）逐项照抄 + 业务映射：
 * - `GlasmioNavigationBarWithTrailingItem` 参数与 modifier 链原样
 *   （fillMaxWidth → padding(horizontal=PortraitLayoutSideMargin) → padding(bottom=bottomMargin)
 *    → glasmioNavigationScrollHint → windowInsetsPadding(windowInsets)）；
 * - items = 书库/音库/影库；trailingItem = 搜索（onSelected 拦截 SEARCH → onSearchClick）；
 * - iconOverrides 注入现有 material 图标（替代 SfSymbol 字形）；
 * - 切库轻弹（bob）沿用 c003b13 真机验证版本（LANDING/POP_IN，由 pendingMotion+motionEventId 驱动）。
 */
@Composable
private fun GlasmioBottomBar(
    selectedKey: String,
    pendingMotion: TabMotion,
    motionEventId: Int,
    compactProgress: State<Float>,
    scrollHintProgress: State<Float>,
    windowInsets: WindowInsets,
    bottomMargin: Dp,
    bounceEnabled: Boolean,
    onRouteSelected: (String) -> Unit,
    onExpand: () -> Unit,
    onSearchClick: () -> Unit,
    onItemBoundsChanged: ((String, Rect) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val items = remember {
        listOf(
            GlasmioTabItem(BottomTab.BOOKSHELF.route, BottomTab.BOOKSHELF.label, SfSymbol.House),
            GlasmioTabItem(BottomTab.AUDIO.route, BottomTab.AUDIO.label, SfSymbol.Layers),
            GlasmioTabItem(BottomTab.VIDEO.route, BottomTab.VIDEO.label, SfSymbol.InfoCircle),
        )
    }
    val searchItem = remember { GlasmioTabItem(RouteKey.SEARCH, "搜索", SfSymbol.Search) }

    val iconOverrides: Map<String, GlasmioNavigationIcon> = remember {
        mapOf(
            BottomTab.BOOKSHELF.route to { itemModifier, iconSize, tint ->
                Icon(Icons.Filled.Home, contentDescription = null, modifier = itemModifier.size(iconSize), tint = tint)
            },
            BottomTab.AUDIO.route to { itemModifier, iconSize, tint ->
                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = itemModifier.size(iconSize), tint = tint)
            },
            BottomTab.VIDEO.route to { itemModifier, iconSize, tint ->
                Icon(Icons.Filled.Star, contentDescription = null, modifier = itemModifier.size(iconSize), tint = tint)
            },
            RouteKey.SEARCH to { itemModifier, iconSize, tint ->
                Icon(Icons.Filled.Search, contentDescription = null, modifier = itemModifier.size(iconSize), tint = tint)
            },
        )
    }

    // 切库轻弹（c003b13 真机验证版：LANDING 0.975/2dp、POP_IN 0.93/4dp；系统关闭动画直接落终态）
    val animationsEnabled = rememberAnimationsEnabled()
    val bobScale = remember { Animatable(1f) }
    val bobOffsetYDp = remember { Animatable(0f) }
    var handledMotionId by remember { mutableIntStateOf(0) }
    LaunchedEffect(motionEventId, bounceEnabled) {
        // 搜索过渡期间抑制轻弹（避免与搜索淡出叠加的 graphicsLayer 动画，稳帧率）
        if (!bounceEnabled) {
            bobScale.snapTo(1f)
            bobOffsetYDp.snapTo(0f)
            return@LaunchedEffect
        }
        if (motionEventId <= handledMotionId) return@LaunchedEffect
        handledMotionId = motionEventId
        when (pendingMotion) {
            TabMotion.POP_IN -> {
                if (!animationsEnabled) {
                    bobScale.snapTo(1f)
                    bobOffsetYDp.snapTo(0f)
                    return@LaunchedEffect
                }
                val spec = spring<Float>(dampingRatio = 0.68f, stiffness = 420f)
                coroutineScope {
                    launch {
                        bobScale.snapTo(0.93f)
                        bobScale.animateTo(1f, spec)
                    }
                    launch {
                        bobOffsetYDp.snapTo(4f)
                        bobOffsetYDp.animateTo(0f, spec)
                    }
                }
            }
            TabMotion.LANDING -> {
                if (!animationsEnabled) {
                    bobScale.snapTo(1f)
                    bobOffsetYDp.snapTo(0f)
                    return@LaunchedEffect
                }
                val spec = spring<Float>(dampingRatio = 0.72f, stiffness = 520f)
                coroutineScope {
                    launch {
                        bobScale.snapTo(1f)
                        bobScale.animateTo(0.975f, spec)
                        bobScale.animateTo(1f, spec)
                    }
                    launch {
                        bobOffsetYDp.snapTo(0f)
                        bobOffsetYDp.animateTo(2f, spec)
                        bobOffsetYDp.animateTo(0f, spec)
                    }
                }
            }
            TabMotion.NONE -> Unit
        }
    }

    GlasmioNavigationBarWithTrailingItem(
        items = items,
        trailingItem = searchItem,
        selectedKey = selectedKey,
        onSelected = { key ->
            if (key == RouteKey.SEARCH) onSearchClick() else onRouteSelected(key)
        },
        onReselect = { key ->
            if (key != RouteKey.SEARCH) onRouteSelected(key)
        },
        onExpand = onExpand,
        compactProgress = compactProgress,
        style = GlasmioNavigationBarStyle.Portrait,
        detachTrailingItem = true,
        backdrop = LocalGlassBackdrop.current,
        onItemBoundsChanged = onItemBoundsChanged,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = GlasmioAdaptiveNavigationDefaults.PortraitLayoutSideMargin)
            .padding(bottom = bottomMargin)
            .glasmioNavigationScrollHint(scrollHintProgress)
            .windowInsetsPadding(windowInsets)
            .graphicsLayer {
                scaleX = bobScale.value
                scaleY = bobScale.value
                translationY = bobOffsetYDp.value.dp.toPx()
                transformOrigin = TransformOrigin(pivotFractionX = 0.4f, pivotFractionY = 0.5f)
            },
        iconOverrides = iconOverrides,
    )
}

/**
 * 底栏搜索退场窗口：p≥0.30 时底栏 alpha 已归 0 并从组合移除
 * （相对 sample alpha=1−p 整段淡出的修正——先退净底栏再让搜索条/键盘在其上完整展开，
 *  消除"三标签半透明 + 搜索条 + 键盘"三层叠影；同时过渡期少渲染一层玻璃，利于帧率）。
 * 0.25~0.35 内可调：值越小底栏退得越快、留给搜索条的窗口越干净。
 */
private const val SearchBarExitEnd = 0.30f

/** 系统动画开关（ANIMATOR_DURATION_SCALE=0）时轻弹直接落终态。 */
@Composable
private fun rememberAnimationsEnabled(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) != 0f
        }.getOrDefault(true)
    }
}
