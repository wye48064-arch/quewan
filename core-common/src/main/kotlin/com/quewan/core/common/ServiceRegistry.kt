package com.quewan.core.common

import java.util.ServiceLoader

/**
 * 手写聚合清单注册表。
 *
 * 通过 java.util.ServiceLoader 读取各 feature 的
 * `META-INF/services/com.quewan.core.common.FeatureInitializer` 清单文件，
 * 在运行时聚合所有 feature 初始化器——app 壳无需 import 任何 feature 类。
 */
object ServiceRegistry {

    /** 加载全部 feature 初始化器（清单文件缺失的模块自然不会被收集）。 */
    fun loadFeatureInitializers(): List<FeatureInitializer> =
        ServiceLoader.load(FeatureInitializer::class.java).toList()
}
