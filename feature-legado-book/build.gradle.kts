// S2 Step 1：legado 复刻模块（namespace 固定 io.legado.app，与 legado-new 源码根包名一致，不得改成 com.quewan.*）
// 1A-1 起：数据层（9 entity / 9 dao + Room v1）+ LegadoInitProvider 建库；Step 0 spike 已清掉
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.ksp)
    alias(libs.plugins.kotlin.compose)
    id("org.jetbrains.kotlin.plugin.parcelize")
}

android {
    namespace = "io.legado.app"
    compileSdk { version = release(37) { minorApiLevel = 2 } }
    defaultConfig {
        minSdk = 26
        // 1B：jsoup/glide 引用 JSR-305 注解类，release R8 需要 dontwarn（见 consumer-rules.pro）
        consumerProguardFiles("consumer-rules.pro")
        // legado-new 的 AppConfig.getPrefUserAgent() 会拼 BuildConfig.Cronet_Main_Version（本项目无 Cronet，给占位常量）
        buildConfigField("String", "Cronet_Main_Version", "\"120.0.0.0\"")
    }
    buildFeatures {
        viewBinding = true
        // 1B：legado 有 <layout> 布局（dataBinding 生成布局绑定类），阅读器/目录用到
        dataBinding = true
        buildConfig = true
        compose = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.incremental", "true")
    arg("room.expandProjection", "true")
}

dependencies {
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.annotation)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    // 1A-1 数据层新增：gson（Book/BookChapter variable 的 Gson 字段）、splitties-appctx（appCtx 注入）、
    // lifecycle-livedata-core（BookGroupDao.show 返回 LiveData）、coroutines（Dao 返回 Flow）
    implementation(libs.gson)
    implementation(libs.splitties.appctx)
    implementation(libs.androidx.lifecycle.livedata.core)
    implementation(libs.kotlinx.coroutines.core)
    // 1A-2 解析面：jsoup（EpubFile/EncodingDetect）、commons-text（StringEscapeUtils）、
    // documentfile（LocalBook/BookHelp 的 SAF 文件）、splitties-systemservices（FileDocExtensions downloadManager）
    implementation(libs.jsoup)
    implementation(libs.commons.text)
    implementation(libs.androidx.documentfile)
    implementation(libs.splitties.systemservices)
    // 1B 阅读器 + 目录（照搬 legado 正文本体所需的 6 个依赖，全部 Google / Maven Central）
    implementation(libs.androidx.material)
    implementation(libs.androidx.recyclerview)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.viewpager2)
    implementation(libs.androidx.preference.ktx)
    implementation(libs.splitties.views)
    implementation(libs.splitties.activities)
    // 1B 追加（用户拍板）：图片加载统一 Glide（对齐 legado；canvasrecorder/ImageProvider 用 runtime 即可）
    implementation(libs.glide)
    implementation(libs.androidx.collection)
    implementation(project(":modules:book"))
    implementation(project(":modules:rhino"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    // 1C：Compose 书架（Legado 样式 + 玻璃按钮）——feature → core-* 单向依赖，feature 间零依赖
    implementation(project(":core-model"))
    implementation(project(":core-common"))
    implementation(project(":core-ui"))
    implementation(project(":core-storage"))
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.ui.graphics)
    implementation("androidx.compose.material:material-icons-extended")
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)
    // 1C：液态玻璃按钮（Glasmio 0.1.8，与 app 底栏同源材质；书架页内嵌 GlasmioBackdropHost 供 backdrop）
    implementation(libs.glasmio.ui)
    implementation(libs.glasmio.scaffold)
}
