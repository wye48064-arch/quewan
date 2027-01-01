package com.quewan.core.common

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder

/**
 * feature 模块接入 app 壳的统一契约。
 *
 * 每个 feature 提供一个 [FeatureInitializer] 实现，并通过
 * `META-INF/services/com.quewan.core.common.FeatureInitializer` 注册；
 * app 壳经 [ServiceRegistry]（java.util.ServiceLoader）聚合收集。
 *
 * 边界约束：
 * - app 只 import core-*，不 import 任何 feature 类；
 * - feature 之间零依赖，仅依赖 core-*；
 * - 删除任一 feature 模块（include + 依赖行）后工程仍可编译。
 */
interface FeatureInitializer {

    /** feature 唯一标识，用于调试与日志。 */
    val featureId: String

    /**
     * 由 app 壳在 NavHost 的 [NavGraphBuilder] 上回调，
     * feature 在此注册自己的路由图。
     */
    fun NavGraphBuilder.buildGraph(navController: NavController)
}
