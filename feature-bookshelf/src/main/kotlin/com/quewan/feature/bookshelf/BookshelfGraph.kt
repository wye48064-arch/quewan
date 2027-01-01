package com.quewan.feature.bookshelf

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.quewan.core.common.FeatureInitializer
import com.quewan.core.model.RouteKey

/** 书籍详情路由（`book/{bookId}`）：非沉浸式，保留底栏。 */
private const val ROUTE_BOOK_DETAIL = "book/{bookId}"

/** 书库路由图扩展：由 app 壳在 NavHost 上通过聚合注册表回调。 */
fun NavGraphBuilder.bookshelfGraph(navController: NavController) {
    composable(route = RouteKey.BOOKSHELF) {
        BookshelfScreen(
            onOpenSettings = { navController.navigate(RouteKey.SETTINGS) },
            onOpenBook = { bookId -> navController.navigate("book/$bookId") },
        )
    }
    composable(
        route = ROUTE_BOOK_DETAIL,
        arguments = listOf(navArgument("bookId") { type = NavType.StringType }),
    ) { entry ->
        BookDetailScreen(
            bookId = entry.arguments?.getString("bookId").orEmpty(),
            onBack = { navController.popBackStack() },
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
