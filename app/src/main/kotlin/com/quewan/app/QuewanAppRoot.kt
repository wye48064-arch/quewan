package com.quewan.app

import android.os.Build
import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.quewan.app.ui.SearchScreen
import com.quewan.app.ui.SettingsScreen
import com.quewan.core.common.FeatureInitializer
import com.quewan.core.common.ServiceRegistry
import com.quewan.core.model.RouteKey
import com.quewan.core.storage.SettingsRepository
import com.quewan.core.ui.component.BottomTab
import com.quewan.core.ui.component.QuewanBottomBar
import com.quewan.core.ui.theme.QuewanTheme
import kotlin.math.abs

/**
 * 玻璃引擎选择（设置页切换，DataStore 持久化，切换后整棵 UI 树按所选引擎重建）。
 *
 * - GLASMIO：Glasmio 正式方案（MeiloX 同款玻璃；默认，仅 API 31+ 生效，31 以下自动回落 BACKDROP）；
 * - BACKDROP：Kyant Backdrop 自研玻璃（低版本回退 / 对比用，全 API 降级链）。
 */
enum class GlassEngine(
    val stored: String,
    val displayName: String,
    val description: String,
) {
    BACKDROP(
        stored = SettingsRepository.ENGINE_BACKDROP,
        displayName = "Backdrop（低版本回退）",
        description = "Kyant Backdrop + GlassSurface；API 26-30 等低版本自动回退到此引擎",
    ),
    GLASMIO(
        stored = SettingsRepository.ENGINE_GLASMIO,
        displayName = "Glasmio（当前方案）",
        description = "MeiloX 同款玻璃底栏；API 31+ 生效（33+ 完整 AGSL 折射），低版本自动回落 Backdrop",
    );

    companion object {
        fun fromStored(value: String?): GlassEngine =
            entries.firstOrNull { it.stored == value } ?: BACKDROP
    }
}

/** 路由 → 底栏选中 tab 映射（Backdrop 版与 Glasmio 版共用）。 */
internal fun bottomTabForRoute(route: String?): BottomTab? = when (route) {
    RouteKey.BOOKSHELF -> BottomTab.BOOKSHELF
    RouteKey.AUDIO -> BottomTab.AUDIO
    RouteKey.VIDEO -> BottomTab.VIDEO
    else -> null
}

/** 底栏主胶囊可对应的顶层三库路由集合。 */
private val TopLevelTabRoutes = setOf(RouteKey.BOOKSHELF, RouteKey.AUDIO, RouteKey.VIDEO)

/** 顶层三库的左右滑动顺序（左滑下一个、右滑上一个），与底栏 items 顺序一致。 */
private val TabOrder = listOf(RouteKey.BOOKSHELF, RouteKey.AUDIO, RouteKey.VIDEO)

/** 滑动切库判定：拖动距离阈值（占屏宽比例）——拖过 22% 才切库（短拖不误触）。 */
private const val SwipeDistanceFraction = 0.22f

/** 滑动切库判定：松手水平速度阈值（px/s，约 300dp/s @xhdpi 以上）——快速轻扫也能切。 */
private const val SwipeVelocityThresholdPx = 900f

/** 底栏切库弹性动效类型（由点击瞬间状态决定，随 motionEventId 下发给 Glasmio 底栏播放）。 */
enum class TabMotion {
    /** 不播放（搜索件点击、设置→库、重复点击当前 tab、系统返回等）。 */
    NONE,

    /** 三库互切 · 落地轻弹：scale 1→0.975→1、translationY 0→+2dp→0，Spring(0.72, 520)。 */
    LANDING,

    /** 搜索→库 · 弹入：scale 0.93→1（spring 过冲一次）、translationY +4dp→0，Spring(0.68, 420)。 */
    POP_IN,
}

/**
 * 底栏选中态状态机（两引擎共用，点击即定选中 + 导航中屏蔽中间帧）。
 *
 * 为什么不再用"纯路由派生 selectedKey"：点击 tab 时 navigateToTab 先 popBackStack
 * 关覆盖页、再 navigate 目标库，两调用间 currentRoute 会短暂回到栈底书库——若
 * selectedKey 跟随派生，透镜会先动画到书库（左侧）再滑向目标库，肉眼表现为
 * "从左边闪一下再滑到音库/影库"。改为显式状态：
 * - 点击瞬间：selectedKey 直接定为目标，透镜一次到位；
 * - pendingTarget 非空期间：忽略路由中间帧（不改 selectedKey）；
 * - 路由落位到目标 / 无 pending 的真实落位（系统返回等）：才同步 selectedKey。
 *
 * pendingTarget 兜底：若导航被拒导致落到了非 tab/search/settings 的其它二级页，
 * 清 pending 防止长期滞留吞掉后续路由同步。
 */
@Stable
internal class BottomBarSelectionState(
    private val navController: NavHostController,
    initialSelectedKey: String,
) {
    /** 底栏当前选中 key：三库路由 / RouteKey.SEARCH（搜索件）/ 其它保持来源值。 */
    var selectedKey: String by mutableStateOf(initialSelectedKey)
        private set

    /** 点击后待落位的目标路由；非空期间路由中间帧不参与 selectedKey 同步。 */
    var pendingTarget: String? by mutableStateOf<String?>(null)
        private set

    /** 本次点击应播的底栏动效类型（与 [motionEventId] 成对写入）。 */
    var pendingMotion: TabMotion by mutableStateOf(TabMotion.NONE)
        private set

    /**
     * 动效事件 id（单调递增）：Glasmio 底栏以它为 LaunchedEffect key 触发/打断弹性动效。
     * 用递增 id 而非一次性布尔标记：key(searchExitEpoch) 重建出的新实例内部
     * lastHandledId 从 0 开始，仍能识别到"来了新事件"并补播 POP_IN；
     * 已播过的事件不会因重组重播（id <= lastHandled 直接跳过）。
     */
    var motionEventId: Int by mutableStateOf(0)
        private set

    /**
     * "离开搜索页进库"重置纪元：仅在 `selectedKey == SEARCH` 时点 tab 递增。
     * Glasmio 底栏在 Compose 侧以 `key(searchExitEpoch)` 包裹——纪元变化即整体重建
     * 底栏子树（宿主/主题不动），Glasmio 内部 NavigationTabMotion 以新 selectedIndex
     * 为初始中心（无旧位置），透镜直接出现在目标库、不扫过中间 tab 的帧。
     * 库↔库、设置页→库不递增：保留 Glasmio 原有的自然滑动。
     */
    var searchExitEpoch: Int by mutableStateOf(0)
        private set

    /** 点击三库 tab：先定目标（透镜一次到位 + 播放对应弹性动效），再关覆盖页 + 标准 tab 导航。 */
    fun onTabClick(route: String) {
        val prevKey = selectedKey
        val topRoute = navController.currentBackStackEntry?.destination?.route
        val motion = when {
            // 搜索 → 库：弹入 + 重置纪元（key 重建底栏，透镜首帧即目标库）
            prevKey == RouteKey.SEARCH -> {
                searchExitEpoch++
                TabMotion.POP_IN
            }
            // 设置页 → 库 / 重复点当前 tab：不加动效（设置页保留连续滑动）
            topRoute == RouteKey.SETTINGS || prevKey == route -> TabMotion.NONE
            // 三库互切：落地轻弹
            prevKey in TopLevelTabRoutes -> TabMotion.LANDING
            else -> TabMotion.NONE
        }
        pendingMotion = motion
        motionEventId++
        pendingTarget = route
        selectedKey = route
        navigateToTab(navController, route)
    }

    /**
     * 手指左右滑动切库：左滑（delta = +1）去下一个库、右滑（delta = -1）回上一个库。
     *
     * 与点击 tab 完全同路径——落位才切选中（拖动过程不改 selectedKey，透镜不扫中间项）、
     * 复用 [onTabClick] 的 LANDING 轻弹与 navigateToTab（覆盖页 pop + saveState 语义不变）。
     * 守卫：非顶层三库路由（设置/搜索等覆盖页）不响应；导航中（pendingTarget 非空）忽略连滑；
     * 边界（库首右滑 / 库尾左滑）静默；目标路由不存在（对应 feature 被删）不动作。
     */
    fun onSwipeTab(delta: Int) {
        val topRoute = navController.currentBackStackEntry?.destination?.route
        if (topRoute !in TopLevelTabRoutes) return
        if (pendingTarget != null) return
        val index = TabOrder.indexOf(selectedKey)
        if (index < 0) return
        val target = TabOrder.getOrNull(index + delta) ?: return
        if (navController.graph.findNode(target) == null) return
        onTabClick(target)
    }

    /**
     * 点击搜索钮：已在搜索页则直接返回（狂点不叠栈、不触发重复转场）。
     *
     * 仅 Backdrop 版使用（跳 SEARCH 路由）；Glasmio 版搜索改为底栏就地展开
     * （GlasmioFloatingSearch，不跳路由），不走本方法。
     */
    fun onSearchClick() {
        val topRoute = navController.currentBackStackEntry?.destination?.route
        if (topRoute == RouteKey.SEARCH) return
        pendingTarget = RouteKey.SEARCH
        selectedKey = RouteKey.SEARCH
        navController.navigate(RouteKey.SEARCH) { launchSingleTop = true }
    }

    /** 路由变化回调：区分"导航中间帧"与"真实落位"。 */
    fun onRouteChanged(currentRoute: String?) {
        val target = pendingTarget
        if (target != null) {
            when {
                // 导航到位：清 pending（目标即当前选中，无需再同步）
                currentRoute == target -> pendingTarget = null
                // 中间帧（pop 回栈底 tab / 覆盖页）：忽略，不动 selectedKey
                currentRoute == null ||
                    currentRoute in TopLevelTabRoutes ||
                    currentRoute == RouteKey.SEARCH ||
                    currentRoute == RouteKey.SETTINGS -> Unit
                // 落在其它二级页：导航未命中目标，清 pending 防滞留
                else -> pendingTarget = null
            }
            return
        }
        // 无 pending 的真实落位（系统返回 / 二级页返回 / 首次进入等）
        when {
            currentRoute != null && currentRoute in TopLevelTabRoutes -> selectedKey = currentRoute
            currentRoute == RouteKey.SEARCH -> selectedKey = RouteKey.SEARCH
            // SETTINGS 及其它二级页：保持当前选中（来源库 / 搜索件高亮）
            else -> Unit
        }
    }
}

/**
 * 创建并驱动 [BottomBarSelectionState]（两引擎根组件共用）：
 * 初值按首次落位路由推导（进程重建/深链进入也能拿到合理高亮），
 * 路由每次变化交给状态机判定中间帧还是真实落位。
 */
@Composable
internal fun rememberBottomBarSelectionState(
    navController: NavHostController,
    currentRoute: String?,
): BottomBarSelectionState {
    val state = remember(navController) {
        val initial = when {
            currentRoute != null && currentRoute in TopLevelTabRoutes -> currentRoute
            currentRoute == RouteKey.SEARCH -> RouteKey.SEARCH
            else -> RouteKey.BOOKSHELF
        }
        BottomBarSelectionState(navController, initial)
    }
    // 同时以 pendingTarget 为 key：点击"当前已选中的 tab"时 currentRoute 不变，
    // 仅靠 currentRoute 做 key 不会重跑 effect，pending 会滞留
    LaunchedEffect(currentRoute, state.pendingTarget) {
        state.onRouteChanged(currentRoute)
    }
    return state
}

/**
 * app 根布局（S2 引擎化）：按设置页所选玻璃引擎装配两套根结构，
 * 内容层 NavHost 抽为 [QuewanNavHost] 共享，两引擎复用同一批页面。
 */
@Composable
fun QuewanAppRoot() {
    // S2.3：删除用户可切换的玻璃引擎（误触会崩且进不了 App）→ 固定默认 Glasmio，
    // 仅按 API 回落（Glasmio 依赖 API 31+，低版本自动走 Backdrop 版）。
    val effectiveEngine = if (Build.VERSION.SDK_INT >= 31) GlassEngine.GLASMIO else GlassEngine.BACKDROP
    when (effectiveEngine) {
        GlassEngine.BACKDROP -> BackdropAppRoot()
        GlassEngine.GLASMIO -> GlasmioAppRoot()
    }
}

/** Backdrop 引擎版根结构：NavHost 为玻璃采样源，底栏由 core-ui.GlassSurface 输出。 */
@Composable
private fun BackdropAppRoot() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    // 底栏显隐扩展点：沉浸式路由（阅读/播放页，前缀由 core-model.RouteKey 维护）隐藏底栏
    val showBottomBar = !RouteKey.isImmersiveRoute(currentRoute)
    // 选中态状态机（两引擎共用）：点击即定选中 + 导航中屏蔽中间帧，
    // 设置页保持来源库高亮，再也不传 null/空串（见 BottomBarSelectionState）
    val bottomBarState = rememberBottomBarSelectionState(navController, currentRoute)
    val selectedTab = bottomTabForRoute(bottomBarState.selectedKey)

    // 聚合注册表收集各 feature 初始化器（ServiceLoader，运行时发现，无 feature 类 import）
    val featureInitializers = remember { ServiceRegistry.loadFeatureInitializers() }

    // 液态玻璃采样源：先铺底色再记录内容，避免玻璃边缘透出透明像素；
    // state 包装底色，深浅色切换时取到最新值
    val backgroundColor = QuewanTheme.colors.background
    val backgroundColorState = rememberUpdatedState(backgroundColor)
    val backdrop = rememberLayerBackdrop {
        drawRect(backgroundColorState.value)
        drawContent()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(backgroundColor),
    ) {
        QuewanNavHost(
            navController = navController,
            featureInitializers = featureInitializers,
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop),
            // 左右滑动切库：Backdrop 引擎同样可用（搜索在 Backdrop 版是独立路由，
            // 由 onSwipeTab 内部「非顶层三库路由不响应」天然挡住）
            onSwipeTab = bottomBarState::onSwipeTab,
        )

        // 悬浮玻璃底栏：仅顶层路由显示，沉浸式页自动隐藏
        AnimatedVisibility(
            visible = showBottomBar,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding(),
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
        ) {
            QuewanBottomBar(
                backdrop = backdrop,
                selectedTab = selectedTab,
                onTabSelected = { tab -> bottomBarState.onTabClick(tab.route) },
                onSearchClick = { bottomBarState.onSearchClick() },
                isSearchSelected = bottomBarState.selectedKey == RouteKey.SEARCH,
            )
        }
    }
}

/**
 * 两引擎共享的内容层：注册 feature 路由图 + 搜索/设置页。app 不 import 任何 feature 类。
 *
 * 转场统一为轻量淡入淡出（120ms）：默认滑动/共享轴转场在大面积内容重采样
 * （Glasmio 双层录制 / Backdrop layerBackdrop）时容易闪黑帧，fade 最短路径最稳。
 */
@Composable
internal fun QuewanNavHost(
    navController: NavHostController,
    featureInitializers: List<FeatureInitializer>,
    modifier: Modifier = Modifier,
    /** 是否允许左右滑动切库（搜索展开/非三库页由调用方置 false，手势彻底不响应）。 */
    swipeEnabled: Boolean = true,
    /** 滑动越阈回调：+1 = 左滑（下一个库），-1 = 右滑（上一个库）。 */
    onSwipeTab: (Int) -> Unit = {},
) {
    // lambda 用 rememberUpdatedState 包一层：手势协程长期存活时也能拿到最新回调/状态
    val swipeEnabledState = rememberUpdatedState(swipeEnabled)
    val onSwipeTabState = rememberUpdatedState(onSwipeTab)
    val swipeModifier = Modifier.pointerInput(swipeEnabled) {
        if (!swipeEnabledState.value) return@pointerInput
        var totalDx = 0f
        var velocityX = 0f
        var dragStartAt = 0L
        var lastEventTime = 0L
        detectHorizontalDragGestures(
            onDragStart = {
                totalDx = 0f
                velocityX = 0f
                dragStartAt = SystemClock.uptimeMillis()
                lastEventTime = dragStartAt
            },
            onHorizontalDrag = { change, dragAmount ->
                change.consume()
                totalDx += dragAmount
                val t = change.uptimeMillis
                if (t > lastEventTime) {
                    // 指数平滑速度（px/s），避免单帧抖动误判 fling
                    velocityX = 0.6f * velocityX + 0.4f * (dragAmount / (t - lastEventTime) * 1000f)
                    lastEventTime = t
                }
            },
            onDragEnd = {
                if (!swipeEnabledState.value) return@detectHorizontalDragGestures
                // 平均速度兜底：极快轻扫（事件少、只有 slop 越界那一个 move）时平滑速度不可靠
                val elapsed = (lastEventTime - dragStartAt).coerceAtLeast(1L)
                val avgVelocityX = totalDx / elapsed * 1000f
                val speed = maxOf(abs(velocityX), abs(avgVelocityX))
                val threshold = size.width * SwipeDistanceFraction
                if (abs(totalDx) >= threshold || speed >= SwipeVelocityThresholdPx) {
                    onSwipeTabState.value(if (totalDx < 0f) +1 else -1)
                }
            },
            onDragCancel = { },
        )
    }
    NavHost(
        navController = navController,
        startDestination = RouteKey.BOOKSHELF,
        modifier = modifier.then(swipeModifier),
        enterTransition = { fadeIn(animationSpec = tween(120)) },
        exitTransition = { fadeOut(animationSpec = tween(120)) },
        popEnterTransition = { fadeIn(animationSpec = tween(120)) },
        popExitTransition = { fadeOut(animationSpec = tween(120)) },
    ) {
        // 逐个回调 feature 的 NavGraphBuilder 扩展，注册各自路由图
        // 注意：buildGraph 是"成员扩展函数"，需 with(initializer) 同时提供
        // dispatch receiver（initializer）与 extension receiver（外层 NavGraphBuilder）
        featureInitializers.forEach { initializer ->
            with(initializer) { buildGraph(navController) }
        }

        composable(route = RouteKey.SEARCH) {
            SearchScreen(
                onBack = { navController.popBackStack() },
                onOpenSettings = { navController.navigate(RouteKey.SETTINGS) },
            )
        }
        // 设置页：进入/退出用「右滑入 + 淡入」过渡（非 tab 页，底栏已隐藏），避免硬跳
        composable(
            route = RouteKey.SETTINGS,
            enterTransition = {
                slideInHorizontally(animationSpec = tween(220)) { it / 6 } + fadeIn(tween(200))
            },
            exitTransition = { fadeOut(tween(160)) },
            popEnterTransition = { fadeIn(tween(200)) },
            popExitTransition = {
                slideOutHorizontally(animationSpec = tween(200)) { it / 6 } + fadeOut(tween(160))
            },
        ) {
            SettingsScreen(
                onBack = { navController.popBackStack() },
                onOpenBookSettings = { navController.navigate(RouteKey.BOOK_SETTINGS) },
            )
        }
    }
}

/**
 * tab 点击导航：回到栈底并恢复状态（两引擎共用语义）。
 *
 * 关键约束（S2 回归修复"设置页/搜索页被恢复覆栈"）：
 * 搜索页 / 设置页是全局覆盖页，**不允许被存入任何 tab 的保存栈**。
 * 原实现直接走 `popUpTo(start){saveState=true}`，会把"书库→设置"整条栈存进书库 tab
 * 的恢复槽，之后点回书库时 restoreState 把它整条恢复出来 → 落到设置页；
 * 且恢复过程中 currentRoute 与底栏 selectedKey 过渡失配 → 出现"双蓝残留"。
 *
 * 修复方式：先逐层 popBackStack 把栈顶所有覆盖页（search/settings，含
 * search→settings 这类叠加链）关掉且不保存，再执行标准 tab 导航；
 * 切 tab 永远落到目标库库首页，覆盖页状态不残留、透镜从当前库直接滑向目标库。
 */
internal fun navigateToTab(navController: NavHostController, route: String) {
    // 逐层关闭栈顶覆盖页（popBackStack 同步更新 currentBackStackEntry，可循环判定）
    while (true) {
        val topRoute = navController.currentBackStackEntry?.destination?.route
        if (topRoute == RouteKey.SEARCH || topRoute == RouteKey.SETTINGS) {
            if (!navController.popBackStack()) break
        } else {
            break
        }
    }
    navController.navigate(route) {
        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
