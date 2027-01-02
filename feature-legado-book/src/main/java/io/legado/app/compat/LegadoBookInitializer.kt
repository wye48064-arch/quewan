// S2 Step 1C：legado 书库 feature 初始化器 —— 通过 META-INF/services 注册进 core-common 聚合注册表，
// app 壳不 import 本类；沿用 S1 的 RouteKey.BOOKSHELF 路由 key（底栏/滑动切库/startDestination 全绑定它）。
package io.legado.app.compat

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.quewan.core.common.FeatureInitializer
import com.quewan.core.model.RouteKey
import io.legado.app.shelf.BookSettingsScreen
import io.legado.app.shelf.LegadoBookshelfScreen

class LegadoBookInitializer : FeatureInitializer {

    override val featureId: String = "legado-book"

    override fun NavGraphBuilder.buildGraph(navController: NavController) {
        composable(route = RouteKey.BOOKSHELF) {
            LegadoBookshelfScreen(
                onOpenSettings = { navController.navigate(RouteKey.SETTINGS) },
            )
        }
        // S2.3：书库设置二级页（设置页「书库设置」入口进入；返回 popBackStack 回设置页）
        composable(route = RouteKey.BOOK_SETTINGS) {
            BookSettingsScreen(
                onBack = { navController.popBackStack() },
            )
        }
    }
}
