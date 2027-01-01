// 复制自 legado-new/modules/rhino（原为 Groovy 脚本，此处改写为 Kotlin DSL + 版本目录）
// 31 个 .kt 位于 src/main/java（legado 原布局），由 AGP 9 内置 Kotlin 编译
plugins { alias(libs.plugins.android.library) }

android {
    namespace = "com.script"
    compileSdk { version = release(37) { minorApiLevel = 2 } }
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
    // 原版用 submodule 里的 rhino-1.7.14.jar，此处改用 Maven org.mozilla:rhino
    api(libs.mozilla.rhino)
    implementation(libs.kotlinx.coroutines.core)
    // 仅 RhinoClassShutter 用到 okio；避免 okhttp 的 AAR 清单把 INTERNET 权限合并进 app（Step 2 书源联网时再显式引入 okhttp + 声明 INTERNET）
    implementation(libs.okio)
    implementation(libs.androidx.collection)
}
