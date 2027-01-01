package com.quewan.app

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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

/**
 * 玻璃引擎选择（设置页切换，DataStore 持久化，切换后整棵 UI 树按所选引擎重建）。
 *
 * - BACKDROP：Kyant Backdrop 自研玻璃（GlassSurface 统一输出与降级）；
 * - GLASMIO：Glasmio 对比版（MeiloX 同款玻璃；仅 API 31+ 生效，31 以下自动回落 BACKDROP）。
 */
enum class GlassEngine(
    val stored: String,
    val displayName: String,
    val description: String,
) {
    BACKDROP(
        stored = SettingsRepository.ENGINE_BACKDROP,
        displayName = "Backdrop（自研）",
        description = "Kyant Backdrop + GlassSurface：blur/lens 参数可调，API 26+ 全降级链",
    ),
    GLASMIO(
        stored = SettingsRepository.ENGINE_GLASMIO,
        displayName = "Glasmio（对比版）",
        description = "MeiloX 同款玻璃底栏，AGSL 折射；仅 API 31+ 生效，低版本自动回落 Backdrop",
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

/**
 * app 根布局（S2 引擎化）：按设置页所选玻璃引擎装配两套根结构，
 * 内容层 NavHost 抽为 [QuewanNavHost] 共享，两引擎复用同一批页面。
 */
@Composable
fun QuewanAppRoot(settingsRepository: SettingsRepository) {
    // 引擎持久值：DataStore 流驱动；设置页写入后本 composable 重组，整树切换引擎
    val storedEngine by settingsRepository.glassEngineFlow
        .collectAsState(initial = GlassEngine.BACKDROP.stored)
    val engine = GlassEngine.fromStored(storedEngine)

    // Glasmio 依赖 API 31+（AGSL 折射需 33）：更低版本一律回落 Backdrop 版
    val effectiveEngine = if (Build.VERSION.SDK_INT >= 31) engine else GlassEngine.BACKDROP

    when (effectiveEngine) {
        GlassEngine.BACKDROP -> BackdropAppRoot(settingsRepository)
        GlassEngine.GLASMIO -> GlasmioAppRoot(settingsRepository)
    }
}

/** Backdrop 引擎版根结构：NavHost 为玻璃采样源，底栏由 core-ui.GlassSurface 输出。 */
@Composable
private fun BackdropAppRoot(settingsRepository: SettingsRepository) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    // 底栏显隐扩展点：沉浸式路由（阅读/播放页，前缀由 core-model.RouteKey 维护）隐藏底栏
    val showBottomBar = !RouteKey.isImmersiveRoute(currentRoute)
    val selectedTab = bottomTabForRoute(currentRoute)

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
            settingsRepository = settingsRepository,
            featureInitializers = featureInitializers,
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop),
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
                onTabSelected = { tab -> navigateToTab(navController, tab.route) },
                onSearchClick = {
                    navController.navigate(RouteKey.SEARCH) { launchSingleTop = true }
                },
                isSearchSelected = currentRoute == RouteKey.SEARCH,
            )
        }
    }
}

/** 两引擎共享的内容层：注册 feature 路由图 + 搜索/设置页。app 不 import 任何 feature 类。 */
@Composable
internal fun QuewanNavHost(
    navController: NavHostController,
    settingsRepository: SettingsRepository,
    featureInitializers: List<FeatureInitializer>,
    modifier: Modifier = Modifier,
) {
    NavHost(
        navController = navController,
        startDestination = RouteKey.BOOKSHELF,
        modifier = modifier,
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
        composable(route = RouteKey.SETTINGS) {
            SettingsScreen(
                settingsRepository = settingsRepository,
                onBack = { navController.popBackStack() },
            )
        }
    }
}

/** tab 点击导航：回到栈底并恢复状态（两引擎共用语义）。 */
internal fun navigateToTab(navController: NavHostController, route: String) {
    navController.navigate(route) {
        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
