package com.quewan.app

import android.provider.Settings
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.LocalGlassDimensions
import io.github.neoruaa.glasmio.glass.GlassSurface
import io.github.neoruaa.glasmio.glass.GlasmioBackdropHost
import io.github.neoruaa.glasmio.glass.NavigationGlassMaterial
import io.github.neoruaa.glasmio.icons.SfSymbol
import io.github.neoruaa.glasmio.scaffold.GlasmioFloatingSearch
import io.github.neoruaa.glasmio.scaffold.GlasmioNavigationBarWithTrailingItem
import io.github.neoruaa.glasmio.scaffold.rememberGlasmioNavigationScrollState
import io.github.neoruaa.glasmio.scaffold.rememberGlasmioSearchTransition
import io.github.neoruaa.glasmio.ui.GlasmioNavigationIcon
import io.github.neoruaa.glasmio.ui.GlasmioTabItem
import com.quewan.core.common.ServiceRegistry
import com.quewan.core.model.RouteKey
import com.quewan.core.storage.SettingsRepository
import com.quewan.core.ui.component.BottomTab
import com.quewan.core.ui.component.PageScrollBus
import com.quewan.core.ui.theme.QuewanTheme
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * Glasmio 引擎根结构（正式方案 · MeiloX 同款玻璃；默认引擎）。
 *
 * 组装差异（vs Backdrop 版）：
 * - [GlasmioBackdropHost] 双槽位结构替代 layerBackdrop 方案：
 *   sampledContent 放共享内容层 [QuewanNavHost]（两引擎复用同一 NavHost），
 *   overlayContent 放底栏 + 浮动搜索（搜索不跳路由，见下）；
 * - 底栏用 [GlasmioNavigationBarWithTrailingItem]（导航胶囊 + 独立 trailing 搜索件），
 *   材质/折射/选中透镜/按压形变全部由 Glasmio 内部渲染；
 * - 搜索改为 MeiloX / iOS 26 式"底栏就地变搜索框"（拆解表 §4/§5）：
 *   点搜索件置 searchActive，同一 [rememberGlasmioSearchTransition] 时钟 p 驱动：
 *   搜索收缩改为松果（SONG）双弹簧：横向 spring(.96,1080) 先收窄、纵向 spring(.96,240) 滞后
 *   变矮（真几何以底边左锚 scale 近似），收成左侧 48dp 圆钮后交棒（alpha smoothstep .70→.95）；
 *   关闭反向（横向 480 / 纵向 960）；底距 8→2dp 随纵向位移；
 * - 滚动最小化（拆解表 §4/§5）：整条底栏 0.86× + 下沉 5dp（底边锚定、alpha 恒 1），
 *   自控 spring（stiffness 380 / damping 30），上滑或点缩小的底栏恢复；
 * - 搜索与滚动互斥（searchActive 时滚动状态机 enabled=false）；无路由跳变；
 * - 三 tab 用现有 material 图标经 iconOverrides 注入（不依赖 SF Symbols 字形命名猜测）；
 * - 引擎可用性：仅 API 31+ 由 [QuewanAppRoot] 分流进入，31 以下自动回落 Backdrop 版；
 * - 主题融合：外层仍是 QuewanTheme（自有页面 token 不变），GlasmioTheme 只包裹
 *   Glasmio 宿主与底栏，两套颜色体系并行、不求完美统一。
 *
 * @param bottomAccessory 底部附件槽（S3 迷你播放条接入点）：位于底栏行上方 8dp 的独立一行，
 *   S1/S2 传 null 不占位。层级语义：页面内容 < 底栏行（三标签/搜索区）< 附件槽，
 *   紧凑胶囊永远是"底栏行"内水平收拢，不会向上侵占音条区域。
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
    // 选中态状态机（与 Backdrop 版共用同一套逻辑）：
    // 点击瞬间即定 selectedKey（透镜一次到位），导航中间帧不参与同步，
    // 设置页保持来源库高亮；永不传空串。
    val bottomBarState = rememberBottomBarSelectionState(navController, currentRoute)

    // 聚合注册表收集各 feature 初始化器（ServiceLoader，运行时发现，无 feature 类 import）
    val featureInitializers = remember { ServiceRegistry.loadFeatureInitializers() }

    // 搜索态（不跳路由）：激活时底栏胶囊收拢为紧凑胶囊（显示当前库）+ 搜索框就地展开。
    // 搜索期间 selectedKey 保持当前库不变（不退化为 SEARCH、不跳回书库）。
    var searchActive by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(""))
    }
    // 搜索件在窗口中的实际 bounds：作为搜索框 morph 的起点（未捕获到时库内退回右缘方块起点）
    var searchSourceBounds by remember { mutableStateOf<Rect?>(null) }
    val collapseSearch: () -> Unit = {
        searchActive = false
        query = TextFieldValue("")
    }
    // 底栏自身的 compactProgress 保持恒 0（普通展开态）：搜索改为底栏淡出 + 自绘紧凑胶囊
    // （见 overlayContent 注释；Glasmio 的 compact 形态在我们的 detachTrailingItem+Contact
    // 组合下真机不可见，已按备选方案实现，三库互切动效不受影响）
    val idleCompactProgress: State<Float> = remember { mutableStateOf(0f) }

    // 滚动收缩（Glasmio 官方驱动）：绑定当前可见页的滚动容器（PageScrollBus，空态页登记）。
    // enabled 条件：顶层三库页 + 非搜索态（搜索过渡与滚动收缩互斥，任一时刻只有一路驱动收缩）。
    val isTabRoute = bottomTabForRoute(currentRoute) != null
    val pageScroll = PageScrollBus.scrollState
    val scrollNavState = rememberGlasmioNavigationScrollState(
        scrollState = pageScroll,
        enabled = isTabRoute && !searchActive,
    )

    // 滚动最小化（拆解表 §4/§5）：库只给 isCompact 布尔，弹簧自控——
    // stiffness 380 / damping 30 ⇒ ζ=30/(2·√380)≈0.77，等效 response≈0.18~0.20s 无可见过冲
    val scrollMinimizeTarget = if (scrollNavState.isCompact && !searchActive) 1f else 0f
    val scrollMinimizeQ: State<Float> = animateFloatAsState(
        targetValue = scrollMinimizeTarget,
        animationSpec = spring(dampingRatio = 0.77f, stiffness = 380f),
        label = "scrollMinimizeQ",
    )

    // 搜索圆钮（48dp）实测宽度（px）：搜索条左侧让位量动态计算，保证恒定 12dp 间隙；
    // 未测量前（搜索圆钮尚未入场）用设计尺寸 SearchBubbleSize 兜底，避免让位量首帧跳变
    var compactCapsuleWidthPx by remember { mutableIntStateOf(0) }
    // 常态底栏整行实测宽度（px）：松果收缩 targetScaleX = 48dp / 行宽（真几何插值用 scale 近似）
    var barRowWidthPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    // GlasmioFloatingSearch 内部 sideMargin：键盘弹起 8dp / 收起 20dp（源 floatingSearchSideMargin）
    val imeBottomPx = WindowInsets.ime.getBottom(density)
    val searchFieldSideMargin = if (imeBottomPx > 0) 8.dp else 20.dp
    // 新版基线（21:02 拆解表）：搜索态右侧目标 18dp → 收起态给搜索层整体右移 2dp 补偿（20−18）
    val fieldRightCompensation =
        if (imeBottomPx > 0) 0.dp else (searchFieldSideMargin - SearchBarRightInset).coerceAtLeast(0.dp)
    // 搜索态整行底距：常态 8dp → 搜索态 2dp（整行下行 6dp）。
    // 库内搜索条 resting 基线 = max(navBars∪cutout, 20dp[PortraitLayoutSideMargin], ime+8dp)；
    // 这里把搜索层整体下移 Δ = (navBars∪cutout + 2dp) − max(navBars∪cutout, 20dp)，
    // 圆钮槽用等价 windowInsetsPadding（见 SearchCompactCapsuleSlot）→ 两态同线；
    // 键盘态 Δ=0，两方均以 IME 基线为准（IME+8dp）。
    val sysBottomPx = WindowInsets.navigationBars
        .union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Bottom)
        .getBottom(density)
    val fieldVerticalCompensation = with(density) {
        if (imeBottomPx > 0) {
            0.dp
        } else {
            val target = sysBottomPx + SearchRowBottom.roundToPx()
            val internalBaseline = maxOf(sysBottomPx, 20.dp.roundToPx())
            (target - internalBaseline).toDp()
        }
    }
    val compactCapsuleWidthDp =
        if (compactCapsuleWidthPx > 0) with(density) { compactCapsuleWidthPx.toDp() } else SearchBubbleSize
    // 搜索条起 padding = 左距 28 + 圆钮宽 48 + 间隙 12 − 库内 sideMargin − 右移补偿
    // （库内还会再加 sideMargin；右移补偿只改右距、不改变左缘目标：缺省 88dp）
    val searchFieldStartInset = (SearchBubbleLeftInset + compactCapsuleWidthDp + SearchBarGap -
        searchFieldSideMargin - fieldRightCompensation).coerceAtLeast(0.dp)

    GlasmioTheme {
        // 共享过渡时钟（Glasmio 内置 spring ζ=1, k=195 ≈0.45s，驱动 FloatingSearch 搜索条自身）
        val searchTransition = rememberGlasmioSearchTransition(searchActive)
        val searchProgress: State<Float> = searchTransition.progressState

        // 松果（SONG）双弹簧收缩（SongChromeScrollMotion 同参）：
        // 横向 spring(ζ .96, k 1080 打开 / 480 关闭)——横向先收；
        // 纵向 spring(ζ .96, k 240 打开 / 960 关闭)——纵向明显滞后；
        // 阻尼≈临界、无过冲；Animatable 绘制层读值零重组，且自动尊重系统动画关闭。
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
        // 收缩合成进度 c = max(h, v)：绘制阶段读值；门控用 derived（仅跨阈值重组）
        val searchShrinkProgress: State<Float> = remember(hProgress, vProgress) {
            derivedStateOf { maxOf(hProgress.value, vProgress.value) }
        }
        // 圆钮在收缩收尾段接管（c > 0.55 才组合；b=smoothstep(c, .55, 1)）
        val showSearchBubble by remember(searchShrinkProgress) {
            derivedStateOf { searchShrinkProgress.value > SearchBubbleHandoffStart }
        }
        // 交棒淡出段（c > 0.70，底栏 alpha 开始 0.70→0.95 smoothstep 淡出）：
        // 屏蔽其点击，避免点到"隐形的三标签"；c 回落 ≤0.70 底栏恢复可点
        val barObscured by remember(searchShrinkProgress) {
            derivedStateOf { searchShrinkProgress.value > SearchBarFadeStart }
        }

        GlasmioBackdropHost(
            modifier = Modifier.fillMaxSize(),
            sampledContent = { _ ->
                // 采样层补不透明底色：转场瞬间页面尚未完全覆盖时不许露黑底；
                // nestedScroll 挂在 NavHost 的祖先层（仅观察、不消费 drag），
                // 让页面内滚动冒泡给 Glasmio 滚动状态机触发底栏收缩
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
                // 1) 悬浮玻璃底栏（位于浮动搜索层之下）：仅顶层路由显示，沉浸式页自动隐藏。
                //    拆解表 + 松果双弹簧：搜索收缩（h/v 两弹簧，底边左锚，真缩放，
                //    终态=左侧 48dp 圆位后 smoothstep 交棒淡出）；
                //    滚动最小化（q 0→1）= 整条 0.86× + 下沉 5dp（alpha 恒 1，不再消失换胶囊）。
                //    底栏不可见期（searchActive || barObscured=c>0.70）消费指针屏蔽误触。
                AnimatedVisibility(
                    visible = showBottomBar,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .then(
                            if (searchActive || barObscured) {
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
                    // 离开搜索路由进库：key(searchExitEpoch) 重置底栏运动状态（仅 Backdrop 版
                    // 还有 SEARCH 路由会触发；Glasmio 版搜索不跳路由，纪元不递增，逻辑保留无害）。
                    // 库↔库 / 设置页→库：纪元不变，保留 Glasmio 自然滑动。
                    key(bottomBarState.searchExitEpoch) {
                        GlasmioBottomBar(
                            selectedKey = bottomBarState.selectedKey,
                            pendingMotion = bottomBarState.pendingMotion,
                            motionEventId = bottomBarState.motionEventId,
                            compactProgress = idleCompactProgress,
                            onRouteSelected = { route ->
                                // 切 tab 顺手展开复位：不把滚动收缩态带进新库
                                scrollNavState.expand()
                                bottomBarState.onTabClick(route)
                            },
                            onSearchClick = {
                                // 守卫：已激活则忽略（快速连点无副作用，不触发任何路由跳转）；
                                // 若底栏处于滚动收缩态先 expand 再开搜索（c=max 平滑接力不闪）
                                if (!searchActive) {
                                    scrollNavState.expand()
                                    searchActive = true
                                }
                            },
                            // 紧凑态点胶囊：收起搜索恢复三标签（当前方案下紧凑态不显示，回调保留）
                            onCompactExpand = collapseSearch,
                            onItemBoundsChanged = { key, bounds ->
                                if (key == RouteKey.SEARCH) searchSourceBounds = bounds
                            },
                            // 距左右屏缘 16dp、距底部安全区 8dp（常态基线；搜索态由收缩位移接管）
                            modifier = Modifier
                                .padding(
                                    start = NormalRowSideInset,
                                    end = NormalRowSideInset,
                                    bottom = NormalRowBottom,
                                )
                                .onGloballyPositioned { barRowWidthPx = it.size.width }
                                .graphicsLayer {
                                    // 松果（SONG）双弹簧收缩（底边左锚 (0,1)，真几何插值以 scale 近似）：
                                    //  横向：scaleX → 1-(1-48dp/行宽)·h（横向快 1080，先收窄）
                                    //  纵向：scaleY → 1-(1-48/58)·v（纵向慢 240，明显滞后变矮）
                                    //  位移：左缘 16→28dp（+12dp·h）、底距 8→2dp（+6dp·v 下移）→
                                    //        终态视觉正好落在左侧 48dp 圆钮位置
                                    //  交棒：alpha 只在 c=max(h,v) 0.70→0.95 smoothstep 淡出
                                    //  （收缩本体全程可见，仅最后 5% 交给真圆钮，不再"直接淡掉"）
                                    //  滚动最小化叠乘：0.86×、下沉 5dp（与搜索互斥，同帧乘法叠加即可）
                                    val h = hProgress.value.coerceIn(0f, 1f)
                                    val v = vProgress.value.coerceIn(0f, 1f)
                                    val c = maxOf(h, v)
                                    val q = scrollMinimizeQ.value.coerceIn(0f, 1f)
                                    val rowW = barRowWidthPx.toFloat()
                                    val targetSX = if (rowW > SearchBubbleSize.toPx()) {
                                        SearchBubbleSize.toPx() / rowW
                                    } else {
                                        0.15f
                                    }
                                    val targetSY = SearchBubbleSize.toPx() /
                                        BottomBarRowHeight.toPx()
                                    scaleX = (1f - (1f - targetSX) * h) * (1f - 0.14f * q)
                                    scaleY = (1f - (1f - targetSY) * v) * (1f - 0.14f * q)
                                    translationX =
                                        (SearchBubbleLeftInset - NormalRowSideInset).toPx() * h
                                    translationY =
                                        (NormalRowBottom - SearchRowBottom).toPx() * v +
                                            5.dp.toPx() * q
                                    alpha = 1f - smoothstep(c, SearchBarFadeStart, SearchBarFadeEnd)
                                    // 搜索：左底锚（收向左下目标位）；滚动：中底锚（下沉、底部对齐）
                                    transformOrigin =
                                        if (c > 0f) TransformOrigin(0f, 1f) else TransformOrigin(0.5f, 1f)
                                },
                        )
                    }
                }

                // 2) 搜索态左侧圆钮（拆解表新版：48dp、距屏左 28dp、仅当前选中项图标（内 scale 0.86）、
                //    accent 色、玻璃圆）：松果式"收缩收尾接管"——
                //    门控 c=max(h,v)>0.55 组合；b=smoothstep(c,.55,1)；alpha=b；
                //    scale=lerp(0.86,1,b)；translationX=0（位置即收缩终点，不再弹入）；底边锚 (0.5,1)。
                //    底边与搜索条同一基线（IME 避让由 Slot 承担）。点击收起搜索恢复三标签。
                SearchCompactCapsuleSlot(
                    visible = showSearchBubble,
                    progressState = searchShrinkProgress,
                    tab = bottomTabForRoute(bottomBarState.selectedKey) ?: BottomTab.BOOKSHELF,
                    onClick = {
                        if (searchActive) collapseSearch() else scrollNavState.expand()
                    },
                    onWidthChanged = { compactCapsuleWidthPx = it },
                    modifier = Modifier.align(Alignment.BottomStart),
                )

                // 3) 底部附件槽（S3 迷你播放条接入点；拆解表 §3 几何：宽 = 底栏整行
                //    （左右 16dp 齐平）、高 48dp、圆角 24dp、与底栏行间隙 8dp；S1/S2 传 null 不占位）：
                //    纵向栈的上一层 —— 位于底栏行上方（底栏 58dp + 底留白 8dp + 行间 8dp），
                //    横向 16dp 与底栏对齐。层级语义：内容 < 底栏行 < 附件槽；
                //    滚动最小化（0.86× 下沉 5dp）只发生在底栏行内 → 与音条 8dp 间隙保持、
                //    永不遮挡音条。S3 传入内容直接用 BottomAccessoryHeight/CornerRadius。
                if (bottomAccessory != null) {
                    Column(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(bottom = NormalRowBottom + BottomBarRowHeight + 8.dp)
                            .padding(horizontal = 16.dp)
                            .graphicsLayer {
                                // 搜索态整行（48 高、底距 2dp）比常态（58 高、8dp）顶边低 16dp：
                                // 音条随之下移 16dp（底距 74dp → 58dp），与行间距恒定 8dp
                                val p = searchProgress.value.coerceIn(0f, 1f)
                                translationY = (SearchRowDrop + (BottomBarRowHeight - SearchBarHeight))
                                    .toPx() * p
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        bottomAccessory()
                    }
                }

                // 4) 浮动搜索层（位于底栏行之上）：搜索激活时搜索条自搜索件位置向左展开；
                //    autoFocus=false —— 展开时不自动聚焦弹键盘，用户点输入框后由库内自行聚焦。
                //    库侧限制：内部 morph spring（ζ=1,k=195≈0.45s）不可参数化，目标 0.30s
                //    由底栏侧映射区间近似；搜索条高按新版 §3 为 48dp —— 通过覆盖
                //    LocalGlassDimensions.iconButtonSize=48.dp 让库内 searchHeight 取 48dp。
                //    start padding 动态 = 左距 28 + 圆钮实测宽(48) + 间隙 12 − 库内 sideMargin
                //    − 右移补偿；右距目标 18dp（收起态 +2 补偿）。展开后与圆钮恒定 12dp 间隙
                //    （键盘弹起/收起两种 margin 下都对）；整行底距 2dp（常态 8dp，下行 6dp）。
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
                            // 基线/右距补偿：搜索态整行下移 6dp（底距 2dp）、右侧目标 18dp；
                            // 键盘态两者补偿均为 0，仍跟随库内 IME+8dp 基线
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

/**
 * Glasmio 版底栏：导航胶囊（书库/音库/影库）+ 独立 trailing 搜索件。
 *
 * - detachTrailingItem = true：搜索件始终为独立 icon-only 玻璃胶囊（MeiloX 悬浮搜索同款）；
 * - [compactProgress] 固定传恒 0 的展开态：底栏行自身不收缩，搜索收缩由调用方做
 *   "松果双弹簧收缩 + smoothstep 交棒 48dp 圆钮"（详见 SearchCollapseDamping 常量注释），
 *   滚动最小化由调用方做 "整条 0.86× + 下沉 5dp（底边锚定）"（拆解表 §4）——
 *   实测 Glasmio 原生 compact 形态在 detachTrailingItem + BottomNavigationContact 组合下
 *   真机不绘制（FullTabContent 已按 compactState 淡出、但紧凑胶囊不可见），故不走原生收拢路径；
 * - [selectedKey] 必为 items 或 trailingItem 的合法 key（由 BottomBarSelectionState 保证），
 *   绝不传空串——Glasmio 内部按 key 匹配选中项与透镜状态机，未知 key 会导致选中态失步；
 * - tabItems / searchItem / iconOverrides 全部 remember 固化：
 *   避免每次重组新建条目对象导致 Glasmio 内部选中透镜/动效状态被重置（液态效果闪断）；
 * - 切库弹性动效（花点睛规格）只走 graphicsLayer（scale + translationY），不改 layout、无重排：
 *   由 [pendingMotion] + [motionEventId] 驱动——递增 id 保证 key(reborn) 重建后的新实例
 *   仍能识别并播放 POP_IN，已播事件不重播；pivot 取整体约 40% 宽处 ≈ 主胶囊中心；
 *   因 GlasmioNavigationBarWithTrailingItem 是一体组件，外层 Modifier 会连带右侧搜索件
 *   轻微同缩（幅度 ≤4%，视觉可接受），pivot 偏左已尽量减少搜索件位移。
 */
@Composable
private fun GlasmioBottomBar(
    selectedKey: String,
    pendingMotion: TabMotion,
    motionEventId: Int,
    compactProgress: State<Float>,
    onRouteSelected: (String) -> Unit,
    onSearchClick: () -> Unit,
    onCompactExpand: () -> Unit,
    onItemBoundsChanged: ((String, Rect) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val tabItems = remember {
        listOf(
            GlasmioTabItem(BottomTab.BOOKSHELF.route, BottomTab.BOOKSHELF.label, SfSymbol.House),
            GlasmioTabItem(BottomTab.AUDIO.route, BottomTab.AUDIO.label, SfSymbol.Layers),
            GlasmioTabItem(BottomTab.VIDEO.route, BottomTab.VIDEO.label, SfSymbol.InfoCircle),
        )
    }
    val searchItem = remember { GlasmioTabItem(RouteKey.SEARCH, "搜索", SfSymbol.Search) }

    // 用现有 material 实心图标渲染（symbol 仅作无 override 时的占位），
    // tint 由底栏按选中态下发：主 tab 选中 accent / 未选中内容色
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

    // ---- 切库弹性动效（花点睛规格，仅 graphicsLayer，不动 layout）----
    // scale: 主胶囊缩放（同时作用于 scaleX/scaleY，不做非等比）；bobOffsetYDp: 纵向位移（单位 dp）
    val animationsEnabled = rememberAnimationsEnabled()
    val bobScale = remember { Animatable(1f) }
    val bobOffsetYDp = remember { Animatable(0f) }
    // 已处理的事件 id：key(searchExitEpoch) 重建出的新实例从 0 起，可补播 POP_IN
    var handledMotionId by remember { mutableIntStateOf(0) }

    LaunchedEffect(motionEventId) {
        // 首次组合（id=0）或重放已处理事件：跳过
        if (motionEventId <= handledMotionId) return@LaunchedEffect
        handledMotionId = motionEventId
        when (pendingMotion) {
            // b) 搜索→库 · 弹入：scale 0.93→1（spring 自带一次过冲）、translationY +4dp→0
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
            // a) 三库互切 · 落地轻弹：scale 1→0.975→1、translationY 0→+2dp→0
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
            // c) 设置→库 / 搜索件点击 / 返回等：不动
            TabMotion.NONE -> Unit
        }
    }

    GlasmioNavigationBarWithTrailingItem(
        items = tabItems,
        trailingItem = searchItem,
        selectedKey = selectedKey,
        onSelected = { key ->
            if (key == RouteKey.SEARCH) onSearchClick() else onRouteSelected(key)
        },
        onExpand = onCompactExpand,
        compactProgress = compactProgress,
        onItemBoundsChanged = onItemBoundsChanged,
        modifier = modifier.graphicsLayer {
            scaleX = bobScale.value
            scaleY = bobScale.value
            translationY = bobOffsetYDp.value.dp.toPx()
            // pivot 取整体约 40% 宽处 ≈ 主胶囊中心（搜索件同缩但位移最小）
            transformOrigin = TransformOrigin(pivotFractionX = 0.4f, pivotFractionY = 0.5f)
        },
        detachTrailingItem = true,
        iconOverrides = iconOverrides,
    )
}

/**
 * 系统动画开关（开发者选项 / 无障碍"动画时长缩放"= 0）时直接落终态，不播放弹性动效。
 * Compose 的 spring 默认已尊重 MotionDurationScale，这里显式再判一次更稳。
 */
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

/**
 * 搜索收缩：松果 SONG 双弹簧方案（SongChromeScrollMotion 同参，替换旧的 p 分段方案）。
 *
 * - 横向 h：打开 spring(ζ .96, k 1080) / 关闭 spring(ζ .96, k 480) —— 横向先收；
 * - 纵向 v：打开 spring(ζ .96, k 240) / 关闭 spring(ζ .96, k 960) —— 纵向明显滞后；
 *   阻尼≈临界、无过冲，收缩单调。
 * - 几何（底边左锚 (0,1)）：scaleX 1→48dp/行宽（h）、scaleY 1→48/58（v）、
 *   tx +12dp·h（左缘 16→28）、ty +6dp·v（底距 8→2）→ 终态视觉=左侧 48dp 圆位；
 * - 内容过渡用 smoothstep：底栏 alpha = 1 - smoothstep(c, .70, .95)（c=max(h,v)），
 *   圆钮接棒 b = smoothstep(c, .55, 1)（scale 0.86→1、alpha 0→1、tx=0）。
 * - 搜索条本体仍由 GlasmioFloatingSearch（右锚向左展开，库内进度不可参数化）。
 */
private const val SearchCollapseDamping = 0.96f
private const val SearchCollapseHStiffnessOpen = 1080f
private const val SearchCollapseHStiffnessClose = 480f
private const val SearchCollapseVStiffnessOpen = 240f
private const val SearchCollapseVStiffnessClose = 960f
private const val SearchBarFadeStart = 0.70f       // 交棒淡出开始（smoothstep 0.70→0.95）
private const val SearchBarFadeEnd = 0.95f
private const val SearchBubbleHandoffStart = 0.55f // 圆钮接管门控与入场起点

/** 松果 chromeSmoothPhase 同款：smoothstep((v-start)/(end-start))，收敛到 [0,1]。 */
private fun smoothstep(v: Float, start: Float, end: Float): Float {
    val t = ((v - start) / (end - start)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/**
 * 拆解表新版（21:02）搜索态几何：
 * - 左侧搜索圆钮 48dp（仅当前选中项图标，图标内 scale≈0.86），距屏左 28dp；
 * - 搜索条高 48dp（覆盖 Glasmio iconButtonSize），距屏右 18dp（收起态经 2dp 右移补偿）；
 * - 圆钮与搜索条间隙 12dp；
 * - 搜索态整行底距 2dp（常态 8dp）→ 整行下行 6dp（SearchRowDrop）；
 * - 搜索态整体比常态矮：常态行 58dp → 搜索行 48dp（SearchBarHeight）。
 */
private val SearchBubbleSize = 48.dp
private val SearchBarHeight = 48.dp
private val SearchBubbleLeftInset = 28.dp
private val SearchBarRightInset = 18.dp
private val SearchBarGap = 12.dp
private val NormalRowBottom = 8.dp
private val SearchRowBottom = 2.dp
private val SearchRowDrop = NormalRowBottom - SearchRowBottom // 6dp 下行
private val NormalRowSideInset = 16.dp                       // 常态底栏左右边距（收缩前左缘）

/**
 * Glasmio 竖屏底栏行高度（NavigationBarSurfaceHeight = 58dp）。
 * 用于底部附件槽（S3 迷你播放条）的纵向避让：附件槽底距 = 底栏行高 + 底留白 8dp + 行间 8dp。
 */
private val BottomBarRowHeight = 58.dp

/**
 * S3 迷你播放条几何（拆解表 §3）：高 48dp、圆角 24dp、与底栏行间隙 8dp、
 * 宽度与"主胶囊+搜索圆钮"整行齐平（左右各 16dp，由附件槽 padding 保证）。
 */
internal val BottomAccessoryHeight = 48.dp
internal val BottomAccessoryCornerRadius = 24.dp

/**
 * 搜索圆钮定位槽：与 GlasmioFloatingSearch 的搜索条**共用同一底边基线**，
 * 并按松果式接管曲线（c=max(h,v) 0.55→1）淡入落位（位置即收缩终点，不再弹入）。
 *
 * 基线来自 GlasmioFloatingSearch 源码（GlasmioFloatingSearch.kt / GlasmioPageSafeArea.kt）：
 * 搜索框底部 inset = max(navigationBars ∪ displayCutout, 20dp[PortraitLayoutSideMargin],
 * ime + 8dp)。搜索框直接以该 inset 做 toolbarPadding 底距；本槽用等价的 windowInsetsPadding
 * 包住圆钮 → 键盘弹起时圆钮随 IME 上浮与搜索条并排同水平线，收起时一起回落。
 *
 * 动效（全部在 graphicsLayer 绘制块里读 c，帧内零重组；[visible] 由外层
 * derivedStateOf(c > SearchBubbleHandoffStart=0.55) 提供，只在跨阈值时重组）：
 * b = smoothstep(c, .55, 1)；alpha = b；scale = lerp(0.86, 1, b)；translationX = 0；
 * transformOrigin = (0.5, 1) 底线锚定。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchCompactCapsuleSlot(
    visible: Boolean,
    progressState: State<Float>,
    tab: BottomTab,
    onClick: () -> Unit,
    onWidthChanged: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val imeInsets = WindowInsets.ime
    // 底边基线（新版）：常态 = navigationBars∪displayCutout + 2dp（搜索态整行底距 2dp）；
    // 键盘态 = ime + 8dp（与库内 searchBottomInsets 一致）。
    // 注：不再有旧的 20dp floors —— 库内 resting 基线被 offset 补偿到 +2dp 与这里对齐。
    val baselineInsets = WindowInsets.navigationBars
        .union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Bottom)
        .add(WindowInsets(bottom = SearchRowBottom))
        .union(imeInsets.add(WindowInsets(bottom = 8.dp)))
        .only(WindowInsetsSides.Bottom)
    if (visible) {
        SearchCompactCapsule(
            tab = tab,
            onClick = onClick,
            modifier = modifier
                .windowInsetsPadding(baselineInsets)
                .padding(start = SearchBubbleLeftInset)
                .onGloballyPositioned { onWidthChanged(it.size.width) }
                .graphicsLayer {
                    // 圆钮接手段（松果式）：c=max(h,v) 0.55→1，b=smoothstep(c,.55,1)；
                    // alpha=b；scale=lerp(0.86,1,b)（圆内图标 0.86 感起步）；
                    // translationX=0（位置就是收缩终点）；底线锚定 (0.5,1)
                    val b = smoothstep(progressState.value, SearchBubbleHandoffStart, 1f)
                    alpha = b
                    val s = 0.86f + 0.14f * b
                    scaleX = s
                    scaleY = s
                    transformOrigin = TransformOrigin(0.5f, 1f)
                },
        )
    }
}

/**
 * 搜索态左侧圆钮（拆解表新版：48dp 圆形玻璃钮、距屏左 28dp、仅当前选中库图标（内 scale 0.86），
 * Glasmio GlassSurface 材质（RegularSmall，与底栏同源）；点击收起搜索恢复三标签。
 *
 * 背景：Glasmio 原生 compact 形态（compactProgress → 主栏收拢）在我们的
 * detachTrailingItem + BottomNavigationContact 组合下真机不绘制，
 * 故搜索态由主胶囊向左缩放淡出 + 本圆钮接棒（底边同一基线）。
 */
@Composable
private fun SearchCompactCapsule(
    tab: BottomTab,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = QuewanTheme.colors
    GlassSurface(
        modifier = modifier.size(SearchBubbleSize),
        shape = RoundedCornerShape(SearchBubbleSize / 2),
        material = NavigationGlassMaterial.RegularSmall,
        contentAlignment = Alignment.Center,
        onClick = onClick,
    ) {
        Icon(
            imageVector = tab.icon,
            contentDescription = tab.label,
            // 图标在 48dp 圆内 scale≈0.86（拆解表新版）
            modifier = Modifier
                .size(20.dp)
                .graphicsLayer {
                    scaleX = 0.86f
                    scaleY = 0.86f
                },
            tint = colors.accent,
        )
    }
}
