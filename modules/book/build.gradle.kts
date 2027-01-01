// 复制自 legado-new/modules/book（原为 Groovy 脚本，此处改写为 Kotlin DSL + 版本目录）
// 纯 Java 模块（78 个 .java，0 个 .kt）：AGP 9 内置 Kotlin 下显式关闭 Kotlin 编译
plugins { alias(libs.plugins.android.library) }

android {
    namespace = "me.ag2s"
    compileSdk { version = release(37) { minorApiLevel = 2 } }
    enableKotlin = false   // 纯 Java 模块
    defaultConfig {
        minSdk = 26
        consumerProguardFiles("consumer-rules.pro")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    lint { checkDependencies = true }
}

dependencies {
    implementation(libs.androidx.annotation)
}
