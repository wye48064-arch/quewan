package com.quewan.app

import android.view.ViewTreeObserver
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowInsetsCompat
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.quewan.app.songdock.SongDock
import com.quewan.app.songdock.SongDockCircleSize
import com.quewan.app.songdock.SongDockExpandedHeight
import com.quewan.core.common.ServiceRegistry
import com.quewan.core.model.RouteKey
import com.quewan.core.storage.SettingsRepository
import com.quewan.core.ui.component.BottomTab
import com.quewan.core.ui.component.PageScrollBus
import com.quewan.core.ui.theme.QuewanTheme
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.LocalGlassDimensions
import io.github.neoruaa.glasmio.glass.GlasmioBackdropHost
import io.github.neoruaa.glasmio.scaffold.GlasmioFloatingSearch
import io.github.neoruaa.glasmio.scaffold.rememberGlasmioNavigationScrollState
import io.github.neoruaa.glasmio.scaffold.rememberGlasmioSearchTransition
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * Glasmio 引擎根结构（正式方案；底栏主体已替换为松果 SONG dock）。
 *
 * 组装（S2 最新）：
 * - [GlasmioBackdropHost] 双槽位：sampledContent = 共享内容层 [QuewanNavHost]，
 *   overlayContent = 松果 dock（[SongDock]）+ 音条附件槽 + 浮动搜索；
 * - 底栏主体 = 松果 [SongDock]（移植自 Songguo-SONG · GPL-3.0，来源与简化点见 SongDock.kt）：
 *   3 库标签胶囊 + 右侧搜索圆钮；**真实几何收缩**（胶囊宽 lerp(expandedWidth→54dp, collapse)、
 *   行高 lerp(60dp→54dp, verticalCollapse)），不再对玻璃做整层 graphicsLayer 缩放（卡顿根因）；
 *   内容按松果 smoothstep 淡出：未选中 1-smoothstep(c,.08,.60)、标签 1-smoothstep(c,0,.65)、
 *   整行 1-smoothstep(c,.55,.95)、选中图标在圆内 smoothstep(c,.55,1) 接管；
 * - 收缩驱动 = 松果双弹簧（搜索触发）：横向 spring(.96, 1080 开 / 480 关)、
 *   纵向 spring(.96, 240 开 / 960 关)；关闭反向自动反演；
 * - 锚点 = **中心线对齐**（21:02 修正）：dock 置于固定 [SongDockExpandedHeight] 槽内 Center 对齐 →
 *   高度 60→54 变化时垂直中心 C0 = NormalRowBottom + 30dp 恒定（底距 8 → 11）；
 *   搜索条（48dp）同中心 → 底距 = C0 − 24dp = 14dp（库内基线经 offset 补偿）；
 * - 搜索条仍为 [GlasmioFloatingSearch]（右锚向左展开、48 高、autoFocus=false、IME 基线）；
 * - 滚动最小化：保留 0.86× + 下沉 5dp（底边锚定、小比例缩放；与搜索互斥）；
 * - 搜索与滚动互斥（searchActive 时滚动状态机 enabled=false）；无路由跳变；
 * - 引擎可用性：仅 API 31+ 由 [QuewanAppRoot] 分流进入，31 以下自动回落 Backdrop 版。
 *
 * @param bottomAccessory 底部附件槽（S3 迷你播放条接入点）：位于底栏行上方 8dp 的独立一行，
 *   S1/S2 传 null 不占位。层级语义：页面内容 < 底栏行 < 附件槽；
 *   滚动最小化只发生在底栏行内，不遮挡音条。
 */
@Composable
fun GlasmioAppRoot(
    settingsRepository: SettingsRepository,
    bottomAccessory: (@Composable () -> Unit)? = null,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    // 与 Backdrop 版一致：沉浸式路由隐藏底栏
    val showBottomBar = !RouteKey.isImmersiveRoute(currentRoute)
    // 选中态状态机（与 Backdrop 版共用同一套逻辑）：点击即定 selectedKey，中间帧不参与同步
    val bottomBarState = rememberBottomBarSelectionState(navController, currentRoute)

    // 聚合注册表收集各 feature 初始化器（ServiceLoader，运行时发现，无 feature 类 import）
    val featureInitializers = remember { ServiceRegistry.loadFeatureInitializers() }

    // 搜索态（不跳路由）：激活时松果 dock 收缩为左圆 + 搜索条就地展开；
    // 搜索期间 selectedKey 保持当前库不变。
    var searchActive by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(""))
    }
    // 搜索钮窗口 bounds：搜索条 morph 起点（来自 SongDock 右圆钮实测）
    var searchSourceBounds by remember { mutableStateOf<Rect?>(null) }
    val collapseSearch: () -> Unit = {
        searchActive = false
        query = TextFieldValue("")
    }

    // 滚动收缩（Glasmio 官方驱动）：绑定当前可见页的滚动容器（PageScrollBus，空态页登记）
    val isTabRoute = bottomTabForRoute(currentRoute) != null
    val pageScroll = PageScrollBus.scrollState
    val scrollNavState = rememberGlasmioNavigationScrollState(
        scrollState = pageScroll,
        enabled = isTabRoute && !searchActive,
    )
    // 滚动最小化 q：自控 spring（拆解表 §5: stiffness 380 / damping 30 ≈ ζ0.77，~0.18-0.20s）
    val scrollMinimizeTarget = if (scrollNavState.isCompact && !searchActive) 1f else 0f
    val scrollMinimizeQ: State<Float> = animateFloatAsState(
        targetValue = scrollMinimizeTarget,
        animationSpec = spring(dampingRatio = 0.77f, stiffness = 380f),
        label = "scrollMinimizeQ",
    )

    // ---- 系统导航条 inset（dock / 搜索条 / 附件槽的共同底基线来源）----
    // 20:xx 修复"贴底压手势条"：不再依赖 modifier.navigationBarsPadding 的隐式生效，
    // 直接读 WindowInsets 并自算 padding；若 overlay 宿主下 Compose 分发的值为 0
    // （真机表现为贴底压手势条），回退读根视图 rootWindowInsets（只读，不装监听器，
    // 不覆盖 Compose 自身的 insets 分发；用 OnGlobalLayoutListener 在布局后刷新）。
    val density = LocalDensity.current
    val composeNavPx = WindowInsets.navigationBars
        .union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Bottom)
        .getBottom(density)
    val rootView = LocalView.current
    var rootNavPx by remember { mutableIntStateOf(0) }
    DisposableEffect(rootView) {
        fun readRoot() {
            val wi = rootView.rootWindowInsets ?: return
            val px = WindowInsetsCompat.toWindowInsetsCompat(wi, rootView)
                .getInsets(
                    WindowInsetsCompat.Type.navigationBars() or
                        WindowInsetsCompat.Type.displayCutout(),
                ).bottom
            if (px != rootNavPx) rootNavPx = px
        }
        readRoot()
        val observer = ViewTreeObserver.OnGlobalLayoutListener { readRoot() }
        rootView.viewTreeObserver.addOnGlobalLayoutListener(observer)
        onDispose { rootView.viewTreeObserver.removeOnGlobalLayoutListener(observer) }
    }
    val navInsetPx = maxOf(composeNavPx, rootNavPx)
    val navInsetDp = with(density) { navInsetPx.toDp() }

    // ---- 搜索条几何补偿（中心线锚定后的新基线）----
    // 库内 sideMargin：键盘弹起 8dp / 收起 20dp（源 floatingSearchSideMargin）
    val imeBottomPx = WindowInsets.ime.getBottom(density)
    val searchFieldSideMargin = if (imeBottomPx > 0) 8.dp else 20.dp
    // 右距目标 16dp（与 dock 容器 padding 对齐）：收起态整体右移 (20−16)=4dp 补偿
    val fieldRightCompensation =
        if (imeBottomPx > 0) 0.dp else (searchFieldSideMargin - SearchBarRightInset).coerceAtLeast(0.dp)
    // 垂直：搜索条 resting 基线 = navInset + SearchBarRestingBottom(14dp，= C0 − 48/2)；
    // 库内 resting = max(navInset, 20dp)，故补偿 Δ = 目标 − 库内；键盘态 Δ=0（跟随 IME）
    val fieldVerticalCompensation = with(density) {
        if (imeBottomPx > 0) {
            0.dp
        } else {
            val target = navInsetPx + SearchBarRestingBottom.roundToPx()
            val internalBaseline = maxOf(navInsetPx, 20.dp.roundToPx())
            (internalBaseline - target).toDp()
        }
    }
    // 搜索条左缘 = 左距 16 + 收缩圆 54 + 间隙 12 = 82dp（扣除库内 sideMargin 与右移补偿）
    val searchFieldStartInset = (NormalRowSideInset + SongDockCircleSize + SearchBarGap -
        searchFieldSideMargin - fieldRightCompensation).coerceAtLeast(0.dp)

    GlasmioTheme {
        // 库内搜索条自身过渡（GlasmioFloatingSearch 的 morph 时钟，ζ1/k195 ≈0.45s 不可参数化）
        val searchTransition = rememberGlasmioSearchTransition(searchActive)

        // 松果（SONG）双弹簧收缩（SongChromeScrollMotion 同参）：
        // 横向 h：打开 spring(ζ.96, 1080) / 关闭 spring(ζ.96, 480)——横向先收；
        // 纵向 v：打开 spring(ζ.96, 240) / 关闭 spring(ζ.96, 960)——纵向明显滞后；
        // 阻尼≈临界、无过冲；由 SongDock 的 layout 回调在布局阶段读值（不重组）。
        val hProgress = remember { Animatable(if (searchActive) 1f else 0f) }
        val vProgress = remember { Animatable(if (searchActive) 1f else 0f) }
        LaunchedEffect(searchActive) {
            coroutineScope {
                launch {
                    hProgress.animateTo(
                        targetValue = if (searchActive) 1f else 0f,
                        animationSpec = spring(
                            dampingRatio = SearchCollapseDamping,
                            stiffness = if (searchActive) {
                                SearchCollapseHStiffnessOpen
                            } else {
                                SearchCollapseHStiffnessClose
                            },
                            visibilityThreshold = 0.0015f,
                        ),
                    )
                }
                launch {
                    vProgress.animateTo(
                        targetValue = if (searchActive) 1f else 0f,
                        animationSpec = spring(
                            dampingRatio = SearchCollapseDamping,
                            stiffness = if (searchActive) {
                                SearchCollapseVStiffnessOpen
                            } else {
                                SearchCollapseVStiffnessClose
                            },
                            visibilityThreshold = 0.0015f,
                        ),
                    )
                }
            }
        }

        GlasmioBackdropHost(
            modifier = Modifier.fillMaxSize(),
            sampledContent = { _ ->
                // 采样层补不透明底色：转场瞬间页面尚未完全覆盖时不许露黑底；
                // nestedScroll 挂在 NavHost 祖先层（仅观察、不消费 drag）
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(QuewanTheme.colors.background)
                        .nestedScroll(scrollNavState.nestedScrollConnection),
                ) {
                    QuewanNavHost(
                        navController = navController,
                        settingsRepository = settingsRepository,
                        featureInitializers = featureInitializers,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            },
            overlayContent = { _ ->
                // 1) 松果 dock 底栏（真实几何收缩 + 中心线锚定；玻璃不再整层 scale）。
                //    搜索态：dock 指针被下方 pointerInput 屏蔽（收缩终点=左侧 54dp 圆）。
                AnimatedVisibility(
                    visible = showBottomBar,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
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
                        ),
                    enter = fadeIn() + slideInVertically { it },
                    exit = fadeOut() + slideOutVertically { it },
                ) {
                    SongDock(
                        selectedTab = bottomTabForRoute(bottomBarState.selectedKey),
                        collapse = { hProgress.value },
                        verticalCollapse = { vProgress.value },
                        onTabSelected = { tab ->
                            // 切 tab 顺手展开复位：不把滚动收缩态带进新库
                            scrollNavState.expand()
                            bottomBarState.onTabClick(tab.route)
                        },
                        onSearchClick = {
                            // 守卫：已激活忽略（连点无副作用）；滚动收缩态先 expand 再开搜索
                            if (!searchActive) {
                                scrollNavState.expand()
                                searchActive = true
                            }
                        },
                        onSearchBoundsChanged = { searchSourceBounds = it },
                        pendingMotion = bottomBarState.pendingMotion,
                        motionEventId = bottomBarState.motionEventId,
                        // 常态：左右 16dp、底距 = 系统导航条 inset + 8dp
                        //（中心线锚定由 SongDock 内部 60dp 固定槽承担）
                        modifier = Modifier
                            .padding(
                                start = NormalRowSideInset,
                                end = NormalRowSideInset,
                                bottom = navInsetDp + NormalRowBottom,
                            )
                            .graphicsLayer {
                                // 滚动最小化（保留 0.86×/下沉 5dp/底边锚定；幅度小、非搜索路径）：
                                // scale 1-0.14q、translationY +5dp·q、pivot (0.5,1)
                                val q = scrollMinimizeQ.value.coerceIn(0f, 1f)
                                val s = 1f - 0.14f * q
                                scaleX = s
                                scaleY = s
                                translationY = 5.dp.toPx() * q
                                transformOrigin = TransformOrigin(0.5f, 1f)
                            },
                    )
                }

                // 2) 底部附件槽（S3 迷你播放条；几何按拆解表 §3：高 48dp、圆角 24dp、
                //    与底栏行间隙 8dp、宽与 dock 整行齐平）。常态底距 = 8 + 60 + 8 = 76dp；
                //    搜索收缩时行高 60→54（中心不变→行顶下移 (60−54)/2 = 3dp）→ 音条同步下移 3dp。
                if (bottomAccessory != null) {
                    Column(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(
                                bottom = navInsetDp + NormalRowBottom +
                                    SongDockExpandedHeight + BottomAccessoryGap,
                            )
                            .padding(horizontal = NormalRowSideInset)
                            .graphicsLayer {
                                // 绘制阶段读 v：行高收缩带来的行顶位移 = (H0 − H)/2 = 3dp·v
                                val v = vProgress.value.coerceIn(0f, 1f)
                                translationY = ((SongDockExpandedHeight - SongDockCircleSize) / 2)
                                    .toPx() * v
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        bottomAccessory()
                    }
                }

                // 3) 浮动搜索条（位于 dock 之上）：autoFocus=false（点输入框才弹键盘）；
                //    48dp 高（覆盖 LocalGlassDimensions.iconButtonSize）；右锚展开为库内行为；
                //    start 动态让位 + offset 补偿 = 与收缩圆间隙 12dp、底边同中心线（14dp）。
                CompositionLocalProvider(
                    LocalGlassDimensions provides
                        LocalGlassDimensions.current.copy(iconButtonSize = SearchBarHeight),
                ) {
                    GlasmioFloatingSearch(
                        active = searchActive,
                        query = query,
                        onQueryChange = { query = it },
                        onSearch = { /* S1 无真实搜索：键盘已由库内收起，结果区显示占位提示 */ },
                        onDismiss = collapseSearch,
                        placeholder = "搜索书·音·影",
                        cancelLabel = "取消",
                        handleBack = true,
                        autoFocus = false, // 点搜索钮只展开不弹键盘；点输入框后由库内输入框自行聚焦
                        transition = searchTransition,
                        sourceBoundsInWindow = searchSourceBounds,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = searchFieldStartInset)
                            .offset(x = fieldRightCompensation, y = fieldVerticalCompensation),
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
                }
            },
        )
    }
}

// ---- 常量（集中可调） ----

/** 常态底栏左右边距与底距（dock 容器 padding）。 */
private val NormalRowSideInset = 16.dp
private val NormalRowBottom = 8.dp

/** 搜索条几何：高 48dp、与收缩圆间隙 12dp、右距 16dp（对齐 dock 容器 padding）。 */
private val SearchBarHeight = 48.dp
private val SearchBarGap = 12.dp
private val SearchBarRightInset = 16.dp

/**
 * 中心线锚定（21:02 修正）：
 * - 常态行高 [SongDockExpandedHeight]=60dp、底距 8dp → 垂直中心 C0 = 38dp（相对导航条底）；
 * - 收缩态行高 [SongDockCircleSize]=54dp、中心不变 → 底距 = 38 − 27 = 11dp；
 * - 搜索条 48dp 同中心 → 底距 = 38 − 24 = 14dp（SearchBarRestingBottom）。
 */
private val SongDockCenterOffset = NormalRowBottom + SongDockExpandedHeight / 2
private val SearchBarRestingBottom = SongDockCenterOffset - SearchBarHeight / 2

/** 音条附件槽与底栏行间隙（拆解表 §3）。 */
private val BottomAccessoryGap = 8.dp

/** S3 迷你播放条几何常量（拆解表 §3）：高 48dp、圆角 24dp。 */
internal val BottomAccessoryHeight = 48.dp
internal val BottomAccessoryCornerRadius = 24.dp

/**
 * 搜索收缩：松果 SONG 双弹簧（SongChromeScrollMotion 同参）。
 * 横向 h：打开 spring(ζ .96, k 1080) / 关闭 spring(ζ .96, k 480)——横向先收；
 * 纵向 v：打开 spring(ζ .96, k 240) / 关闭 spring(ζ .96, k 960)——纵向明显滞后；
 * 阻尼≈临界无过冲；几何/淡出全部在 [SongDock] 内部按 collapse/verticalCollapse 计算。
 */
private const val SearchCollapseDamping = 0.96f
private const val SearchCollapseHStiffnessOpen = 1080f
private const val SearchCollapseHStiffnessClose = 480f
private const val SearchCollapseVStiffnessOpen = 240f
private const val SearchCollapseVStiffnessClose = 960f
