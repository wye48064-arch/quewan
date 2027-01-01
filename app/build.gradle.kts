plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.quewan.app"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.quewan.app"
        // S1 按 D1 决策 minSdk 26：API 33+ 完整玻璃折射，31-32 磨砂降级，26-30 半透明基底
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildTypes {
        debug {
        }
        release {
            // 测试用：release 挂 debug 签名以便本地安装做性能对比（正式发布前改用 release keystore）
            signingConfig = signingConfigs.getByName("debug")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }
}

dependencies {
    // 核心层（app 只 import core-*，不 import 任何 feature 类）
    implementation(project(":core-model"))
    implementation(project(":core-common"))
    implementation(project(":core-ui"))
    implementation(project(":core-storage"))
    // app 壳直接使用 layerBackdrop 将 NavHost 内容区声明为玻璃采样源（GlassSurface 所需）
    implementation(libs.backdrop)
    // 玻璃对比引擎（Glasmio 版底栏，设置页可切换；仅 API 31+ 生效，低版本回落 Backdrop 版）
    // 注意：其 AAR minSdk=31，app manifest 已用 tools:overrideLibrary 放开合并，运行时按 API 分流
    implementation(libs.glasmio.ui)
    implementation(libs.glasmio.scaffold)

    // feature 模块：仅参与打包与 META-INF/services 清单合并，
    // 删除 feature 时同步注释掉对应行（连同 settings.gradle.kts 的 include）即可隔离编译
    implementation(project(":feature-bookshelf"))
    implementation(project(":feature-audio"))
    implementation(project(":feature-video"))
    // S2 Legado 复刻：Step 0 spike 验证（namespace io.legado.app）
    implementation(project(":feature-legado-book"))

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.compose.ui)
    // 搜索/设置页图标（与 core-ui 同理走 BOM 管理的扩展集）
    implementation("androidx.compose.material:material-icons-extended")
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.material3)

    debugImplementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
