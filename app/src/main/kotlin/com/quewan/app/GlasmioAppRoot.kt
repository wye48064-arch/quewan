package com.quewan.app

import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import io.github.neoruaa.glasmio.core.GlasmioTheme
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
 * - 搜索改为 MeiloX / iOS 26 式"底栏就地变搜索框"：点搜索件置 searchActive，
 *   同一 [rememberGlasmioSearchTransition] 时钟 p 驱动三段接力（不叠影）：
 *   ①p 0→0.30 底栏向左收拢淡出；②p 0.30→0.70 左侧紧凑胶囊（当前库）从左弹出落位；
 *   ③p 0.70→1 搜索框 [GlasmioFloatingSearch] 铺满；反向收起自然反演，无路由跳变；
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

    // 紧凑胶囊实测宽度（px）：搜索框左侧让位量动态计算，保证与胶囊恒定 8dp 间隙
    // （胶囊含"图标+库名"，宽度随文字/字体缩放变化，不能写死 44dp 常量）
    var compactCapsuleWidthPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    // GlasmioFloatingSearch 内部 sideMargin：键盘弹起 8dp / 收起 20dp（源 floatingSearchSideMargin）
    val searchFieldSideMargin = if (WindowInsets.ime.getBottom(density) > 0) 8.dp else 20.dp
    val compactCapsuleWidthDp = with(density) { compactCapsuleWidthPx.toDp() }
    // 搜索框起 padding = 左缘 16 + 胶囊宽 + 间隙 8 − 库内 sideMargin（库内还会再加 sideMargin）
    val searchFieldStartInset = (16.dp + compactCapsuleWidthDp + 8.dp - searchFieldSideMargin)
        .coerceAtLeast(0.dp)

    GlasmioTheme {
        // 共享过渡时钟（spring ζ=1, k=195 ≈ 0.45s）：p=0 普通底栏 → p=1 搜索态
        val searchTransition = rememberGlasmioSearchTransition(searchActive)
        // 统一"缩进"驱动 c = max(搜索过渡进度 p, 滚动收缩进度 scrollNavState.compactProgress)：
        // 搜索与滚动共用同一套收拢公式（两路互斥：searchActive 时 scrollNavState.enabled=false）。
        // derivedStateOf 只在跨阈值时触发重组；帧内 alpha/scale/translation 在 graphicsLayer 里读 c
        val collapseProgress: State<Float> = remember(searchTransition, scrollNavState) {
            derivedStateOf {
                maxOf(
                    searchTransition.progressState.value,
                    scrollNavState.compactProgress.value,
                )
            }
        }
        // 阶段 B 才组合紧凑胶囊（c>0.30）
        val showCompactCapsule by remember(collapseProgress) {
            derivedStateOf { collapseProgress.value > CompactCapsuleEnterStart }
        }
        // 底栏不可见期（c>0.30，即 alpha 已归 0）：屏蔽其点击，避免点到"隐形的三标签"
        // （滚动收缩到紧凑胶囊时同样生效；c 回落 ≤0.30 底栏可见即恢复可点）
        val barObscured by remember(collapseProgress) {
            derivedStateOf { collapseProgress.value > SearchBarCollapseEnd }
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
                //    搜索过渡"三段接力"第 1 段（p 0→0.30）：底栏向左收拢（左缘为轴）并淡出——
                //    比旧版整段 alpha=1-p 提前退场，给胶囊让出画面时段，消除叠影；
                //    绘制阶段读 progressState 不触发重组；搜索期间消费指针屏蔽点击
                //    （避免搜索态下点原底栏区跳页）。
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
                            // 距左右屏缘 16dp、距底部安全区 8dp（与 Backdrop 版规范对齐）
                            modifier = Modifier
                                .padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
                                .graphicsLayer {
                                    // 阶段 A（c 0→0.30，c=max(搜索进度, 滚动收缩进度)）：
                                    // 底栏向左收拢并淡出（轴=左缘中点，scaleX 1→0.65、
                                    // scaleY 1→0.92），0.30 前 alpha 归 0；
                                    // c>0.30 的 scale 为不可见终值残量，回落到 0 时同曲线反演
                                    val c = collapseProgress.value.coerceIn(0f, 1f)
                                    alpha = 1f - (c / SearchBarCollapseEnd).coerceIn(0f, 1f)
                                    scaleX = 1f - 0.35f * c
                                    scaleY = 1f - 0.08f * c
                                    transformOrigin = TransformOrigin(0f, 0.5f)
                                },
                        )
                    }
                }

                // 2) 紧凑胶囊（当前选中的库，accent 图标+文字）：
                //    三段接力第 2 段（c 0.30→0.70）：从左弹出落位（alpha 0→1、scale 0.80→1、
                //    translationX −10dp→0），c≤0.30 不组合不拦截触摸；
                //    c 由 max(搜索进度, 滚动收缩进度) 合成 —— 滚动收缩时同一胶囊、同一公式。
                //    onClick：搜索态 → 收起搜索；滚动紧凑态 → scrollNavState.expand() 回弹展开。
                //    定位与搜索框共用底边基线（IME 避让只在有键盘时生效，滚动紧凑态 IME=0）。
                SearchCompactCapsuleSlot(
                    visible = showCompactCapsule,
                    progressState = collapseProgress,
                    tab = bottomTabForRoute(bottomBarState.selectedKey) ?: BottomTab.BOOKSHELF,
                    onClick = {
                        if (searchActive) collapseSearch() else scrollNavState.expand()
                    },
                    onWidthChanged = { compactCapsuleWidthPx = it },
                    modifier = Modifier.align(Alignment.BottomStart),
                )

                // 3) 底部附件槽（S3 迷你播放条接入点；S1/S2 传 null 不占位）：
                //    纵向栈的上一层 —— 位于底栏行上方（底栏 58dp + 底留白 8dp + 行间 8dp），
                //    横向 16dp 与底栏对齐。层级语义：内容 < 底栏行 < 附件槽；
                //    紧凑胶囊/搜索框永远在底栏行内水平收拢，不向上侵占音条区域
                //    （缩进停在搜索区与音条之间，不遮挡音条）。
                if (bottomAccessory != null) {
                    Column(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(bottom = BottomBarRowHeight + 16.dp)
                            .padding(horizontal = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        bottomAccessory()
                    }
                }

                // 4) 浮动搜索层（位于底栏行之上）：搜索激活（searchActive）时搜索框自搜索件
                //    位置向左展开；autoFocus=false —— 展开时不自动聚焦弹键盘，
                //    用户点击输入框后由 Glasmio 内置输入框自行聚焦弹 IME。
                //    收起搜索（searchActive=false）与滚动收缩互不影响（c 驱动各自收拢/回位）。
                //    start padding 动态 = 16(左缘) + 胶囊实测宽 + 8(间隙) − 库内 sideMargin，
                //    展开后的输入框与紧凑胶囊恒定 8dp 间隙（键盘弹起/收起两种 margin 下都对）。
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
                        .padding(start = searchFieldStartInset),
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
 * Glasmio 版底栏：导航胶囊（书库/音库/影库）+ 独立 trailing 搜索件。
 *
 * - detachTrailingItem = true：搜索件始终为独立 icon-only 玻璃胶囊（MeiloX 悬浮搜索同款）；
 * - [compactProgress] 固定传恒 0 的展开态：统一收拢驱动 c>0.30 时底栏由调用方淡出收拢
 *   （搜索过渡或滚动收缩共用同一套公式），左侧紧凑胶囊改由调用方自绘（SearchCompactCapsule）——
 *   实测 Glasmio 原生 compact 形态在 detachTrailingItem + BottomNavigationContact 组合下
 *   真机不绘制（FullTabContent 已按 compactState 淡出、但紧凑胶囊不可见），
 *   故不走原生收拢路径；Glasmio 内部 compactItem ?: selectedItem 仍保证一旦可见即显示当前库；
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
 * 搜索过渡三段接力阈值（p = searchTransition.progressState.value，0=普通底栏，1=搜索态）。
 * 单向（展开）分时段接力；反向（收起）自然反演，无两层同时在场的叠影：
 * - 阶段 A [0, 0.30]：三标签底栏向左收拢（左缘为轴）并淡出，alpha 在 0.30 归 0；
 * - 阶段 B [0.30, 0.70]：左侧紧凑胶囊从左弹出落位（本文件 SearchCompactCapsuleSlot）；
 * - 阶段 C [0.70, 1.00]：搜索框（GlasmioFloatingSearch 自身进度，库内实现不改）完整铺开。
 */
private const val SearchBarCollapseEnd = 0.30f
private const val CompactCapsuleEnterStart = 0.30f
private const val CompactCapsuleEnterEnd = 0.70f

/**
 * Glasmio 竖屏底栏行高度（NavigationBarSurfaceHeight = 58dp）。
 * 用于底部附件槽（S3 迷你播放条）的纵向避让：附件槽底距 = 底栏行高 + 底留白 8dp + 行间 8dp。
 */
private val BottomBarRowHeight = 58.dp

/**
 * 紧凑胶囊定位槽：与 GlasmioFloatingSearch 的搜索框**共用同一底边基线**，
 * 并按三段接力的阶段 B（p 0.30→0.70）做"从左弹出落位"入场。
 *
 * 基线来自 GlasmioFloatingSearch 源码（GlasmioFloatingSearch.kt / GlasmioPageSafeArea.kt）：
 * 搜索框底部 inset = max(navigationBars ∪ displayCutout, 20dp[PortraitLayoutSideMargin],
 * ime + 8dp)。搜索框直接以该 inset 做 toolbarPadding 底距；本槽用等价的 windowInsetsPadding
 * 包住胶囊 → 键盘弹起时胶囊随 IME 上浮与搜索框并排同水平线，收起时一起回落。
 *
 * 动效（全部在 graphicsLayer 绘制块里读 p，帧内零重组；[visible] 由外层
 * derivedStateOf(p > CompactCapsuleEnterStart) 提供，只在跨阈值时重组）：
 * alpha = ((p-0.30)/0.40).coerceIn(0,1)；scale = lerp(0.80, 1, 同值)；
 * translationX = lerp(-10dp, 0, 同值)。p≤0.30 不组合、不拦截触摸。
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
    val baselineInsets = WindowInsets.navigationBars
        .union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Bottom)
        .union(WindowInsets(bottom = 20.dp)) // GlasmioAdaptiveNavigationDefaults.PortraitLayoutSideMargin
        .union(imeInsets.add(WindowInsets(bottom = 8.dp)))
        .only(WindowInsetsSides.Bottom)
    if (visible) {
        SearchCompactCapsule(
            tab = tab,
            onClick = onClick,
            modifier = modifier
                .windowInsetsPadding(baselineInsets)
                .padding(start = 16.dp)
                .onGloballyPositioned { onWidthChanged(it.size.width) }
                .graphicsLayer {
                    // 阶段 B：p 0.30→0.70，从左弹出落位；反向收起时同公式自然反演
                    val b = ((progressState.value - CompactCapsuleEnterStart) /
                        (CompactCapsuleEnterEnd - CompactCapsuleEnterStart)).coerceIn(0f, 1f)
                    alpha = b
                    val s = 0.80f + 0.20f * b
                    scaleX = s
                    scaleY = s
                    translationX = -(10.dp.toPx()) * (1f - b)
                    transformOrigin = TransformOrigin(0.5f, 0.5f)
                },
        )
    }
}

/**
 * 搜索态左侧紧凑胶囊（当前选中的库）：Glasmio 玻璃材质（GlassSurface · RegularSmall），
 * 44dp 高、22dp 圆角，图标+文字 accent 色；点击收起搜索。
 *
 * 背景：Glasmio 原生 compact 形态（compactProgress → 主栏收拢）在我们的
 * detachTrailingItem + BottomNavigationContact 组合下真机不绘制（tags 已淡出但胶囊不可见），
 * 故搜索激活时底栏整体淡出，由本胶囊顶上——材质与展开态底栏同源（同为 Glasmio 玻璃），
 * 位置由 SearchCompactCapsuleSlot 与搜索框同基线定位（左 16dp、随 IME 上浮）。
 */
@Composable
private fun SearchCompactCapsule(
    tab: BottomTab,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = QuewanTheme.colors
    GlassSurface(
        modifier = modifier.height(44.dp),
        shape = RoundedCornerShape(22.dp),
        material = NavigationGlassMaterial.RegularSmall,
        contentAlignment = Alignment.Center,
        onClick = onClick,
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = tab.icon,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = colors.accent,
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = tab.label,
                style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                color = colors.accent,
            )
        }
    }
}
