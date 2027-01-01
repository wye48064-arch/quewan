// 根构建脚本：只声明插件版本，不在根项目应用
buildscript {
    dependencies {
        // S2 Legado：AGP 9.0~9.5 会把 KSP 运行时下限钉在 2.2.10-2.0.2，
        // 需在此显式抬高到 2.3.10，否则 Room 注解处理与 AGP 内置 Kotlin 不匹配。
        classpath("com.google.devtools.ksp:symbol-processing-gradle-plugin:2.3.10")
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
}
