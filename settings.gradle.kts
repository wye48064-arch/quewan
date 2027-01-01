// quewan —— 书影音聚合 S1 框架壳
// 隔离编译说明：如需删除某个 feature 模块单独编译，
// 1) 注释掉下方对应 include 行；2) 注释掉 app/build.gradle.kts 中对应依赖行；
// 3) 注释掉 app/src/main/resources/META-INF/services/com.quewan.core.common.FeatureInitializer 中对应行。
// app 壳只 import core-* 与 java.util.ServiceLoader，不 import 任何 feature 类，
// 因此删除 feature 模块不影响 app 与其余 core 模块编译。

pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "quewan"

// 壳与核心层
include(":app")
include(":core-model")
include(":core-common")
include(":core-ui")
include(":core-storage")
// 书库纯 Kotlin 内核（txt/epub 解析；无 Android 依赖，JVM 可单测）
include(":core-book")

// feature 模块（彼此零依赖，仅依赖 core-*）
include(":feature-bookshelf")
include(":feature-audio")
include(":feature-video")
