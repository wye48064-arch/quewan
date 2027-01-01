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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.quewan.app.ui.SearchScreen
import com.quewan.app.ui.SettingsScreen
import com.quewan.core.common.ServiceRegistry
import com.quewan.core.model.RouteKey
import com.quewan.core.storage.SettingsRepository
import com.quewan.core.ui.component.BottomTab
import com.quewan.core.ui.component.QuewanBottomBar
import com.quewan.core.ui.theme.QuewanTheme

/**
 * app 根布局：
 * - 内容区（NavHost）作为玻璃采样源，纯色干净、不含玻璃；
 * - 玻璃只出现在悬浮层（底栏），由 core-ui.GlassSurface 统一输出与降级。
 */
@Composable
fun QuewanAppRoot(settingsRepository: SettingsRepository) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    // 底栏显隐扩展点：沉浸式路由（阅读/播放页，前缀由 core-model.RouteKey 维护）隐藏底栏
    val showBottomBar = !RouteKey.isImmersiveRoute(currentRoute)
    val selectedTab = when (currentRoute) {
        RouteKey.BOOKSHELF -> BottomTab.BOOKSHELF
        RouteKey.AUDIO -> BottomTab.AUDIO
        RouteKey.VIDEO -> BottomTab.VIDEO
        else -> null
    }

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
        NavHost(
            navController = navController,
            startDestination = RouteKey.BOOKSHELF,
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop),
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
                onTabSelected = { tab ->
                    navController.navigate(tab.route) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                onSearchClick = {
                    navController.navigate(RouteKey.SEARCH) { launchSingleTop = true }
                },
            )
        }
    }
}
