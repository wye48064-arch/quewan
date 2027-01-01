package com.quewan.feature.bookshelf

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.quewan.core.common.FeatureInitializer
import com.quewan.core.model.RouteKey

/** 书库路由图扩展：由 app 壳在 NavHost 上通过聚合注册表回调。 */
fun NavGraphBuilder.bookshelfGraph(navController: NavController) {
    composable(route = RouteKey.BOOKSHELF) {
        BookshelfScreen(
            onOpenSettings = { navController.navigate(RouteKey.SETTINGS) },
        )
    }
}

/**
 * 书库 feature 初始化器。
 * 通过 META-INF/services 清单注册进 core-common 的聚合注册表，
 * app 壳无需 import 本类的任何符号。
 */
class BookshelfInitializer : FeatureInitializer {
    override val featureId: String = "bookshelf"

    override fun NavGraphBuilder.buildGraph(navController: NavController) {
        bookshelfGraph(navController)
    }
}
