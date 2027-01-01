package com.quewan.feature.audio

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.quewan.core.common.FeatureInitializer
import com.quewan.core.model.RouteKey

/** 音库路由图扩展：由 app 壳在 NavHost 上通过聚合注册表回调。 */
fun NavGraphBuilder.audioGraph(navController: NavController) {
    composable(route = RouteKey.AUDIO) {
        AudioScreen(
            onOpenSettings = { navController.navigate(RouteKey.SETTINGS) },
        )
    }
}

/**
 * 音库 feature 初始化器。
 * 通过 META-INF/services 清单注册进 core-common 的聚合注册表，
 * app 壳无需 import 本类的任何符号。
 */
class AudioInitializer : FeatureInitializer {
    override val featureId: String = "audio"

    override fun NavGraphBuilder.buildGraph(navController: NavController) {
        audioGraph(navController)
    }
}
