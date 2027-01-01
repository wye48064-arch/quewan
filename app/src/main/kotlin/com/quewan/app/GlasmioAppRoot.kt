package com.quewan.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.glass.GlasmioBackdropHost
import io.github.neoruaa.glasmio.icons.SfSymbol
import io.github.neoruaa.glasmio.scaffold.GlasmioNavigationBarWithTrailingItem
import io.github.neoruaa.glasmio.ui.GlasmioNavigationIcon
import io.github.neoruaa.glasmio.ui.GlasmioTabItem
import com.quewan.core.common.ServiceRegistry
import com.quewan.core.model.RouteKey
import com.quewan.core.storage.SettingsRepository
import com.quewan.core.ui.component.BottomTab
import com.quewan.core.ui.theme.QuewanTheme

/**
 * Glasmio 引擎根结构（正式方案 · MeiloX 同款玻璃；默认引擎）。
 *
 * 组装差异（vs Backdrop 版）：
 * - [GlasmioBackdropHost] 双槽位结构替代 layerBackdrop 方案：
 *   sampledContent 放共享内容层 [QuewanNavHost]（两引擎复用同一 NavHost），
 *   overlayContent 放 Glasmio 自带玻璃底栏；
 * - 底栏用 [GlasmioNavigationBarWithTrailingItem]（导航胶囊 + 独立 trailing 搜索件），
 *   材质/折射/选中透镜/按压形变全部由 Glasmio 内部渲染；
 * - 三 tab 用现有 material 图标经 iconOverrides 注入（不依赖 SF Symbols 字形命名猜测）；
 * - 引擎可用性：仅 API 31+ 由 [QuewanAppRoot] 分流进入，31 以下自动回落 Backdrop 版；
 * - 主题融合：外层仍是 QuewanTheme（自有页面 token 不变），GlasmioTheme 只包裹
 *   Glasmio 宿主与底栏，两套颜色体系并行、不求完美统一。
 */
@Composable
fun GlasmioAppRoot(settingsRepository: SettingsRepository) {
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

    GlasmioTheme {
        GlasmioBackdropHost(
            modifier = Modifier.fillMaxSize(),
            sampledContent = { _ ->
                // 采样层补不透明底色：转场瞬间页面尚未完全覆盖时不许露黑底
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(QuewanTheme.colors.background),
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
                // 悬浮玻璃底栏：仅顶层路由显示，沉浸式页自动隐藏
                AnimatedVisibility(
                    visible = showBottomBar,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding(),
                    enter = fadeIn() + slideInVertically { it },
                    exit = fadeOut() + slideOutVertically { it },
                ) {
                    // 搜索页→库：selectedKey 从 SEARCH 切到库时，Glasmio 内部弹簧的旧中心
                    // 仍停在搜索前的上一个主栏选中项（书库），从旧中心 moveTo 新中心途中
                    // 会扫过中间 tab（如音库）若干帧。key(searchExitEpoch) 纪元变化时
                    // 只重建底栏子树（GlasmioTheme/GlasmioBackdropHost 不动，不闪屏），
                    // 新子树以目标库为初始中心，透镜第一帧即在目标库。
                    // 库↔库 / 设置页→库：纪元不变，保留 Glasmio 自然滑动。
                    key(bottomBarState.searchExitEpoch) {
                        GlasmioBottomBar(
                            selectedKey = bottomBarState.selectedKey,
                            onRouteSelected = { route -> bottomBarState.onTabClick(route) },
                            onSearchClick = { bottomBarState.onSearchClick() },
                            // 距左右屏缘 16dp、距底部安全区 8dp（与 Backdrop 版规范对齐）
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                        )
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
 * - compactProgress 固定 0f：quewan 无可折叠滚动头，保持展开态；
 * - [selectedKey] 必为 items 或 trailingItem 的合法 key（由 BottomBarSelectionState 保证），
 *   绝不传空串——Glasmio 内部按 key 匹配选中项与透镜状态机，未知 key 会导致选中态失步；
 *   Glasmio 对"selectedKey 不在 items（=搜索页选中 trailing item）"有 hasSelection 守卫，
 *   主胶囊无选中、搜索件转 accent，属预期；
 * - tabItems / searchItem / iconOverrides 全部 remember 固化：
 *   避免每次重组新建条目对象导致 Glasmio 内部选中透镜/动效状态被重置（液态效果闪断）。
 */
@Composable
private fun GlasmioBottomBar(
    selectedKey: String,
    onRouteSelected: (String) -> Unit,
    onSearchClick: () -> Unit,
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

    // quewan 无可折叠滚动头：固定展开态（compactProgress = 0）
    val compactProgress: State<Float> = remember { mutableStateOf(0f) }

    GlasmioNavigationBarWithTrailingItem(
        items = tabItems,
        trailingItem = searchItem,
        selectedKey = selectedKey,
        onSelected = { key ->
            if (key == RouteKey.SEARCH) onSearchClick() else onRouteSelected(key)
        },
        onExpand = { /* 无滚动收展交互，保持展开态 */ },
        compactProgress = compactProgress,
        modifier = modifier,
        detachTrailingItem = true,
        iconOverrides = iconOverrides,
    )
}
