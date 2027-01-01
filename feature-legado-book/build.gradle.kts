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
        // legado-new 的 AppConfig.getPrefUserAgent() 会拼 BuildConfig.Cronet_Main_Version（本项目无 Cronet，给占位常量）
        buildConfigField("String", "Cronet_Main_Version", "\"120.0.0.0\"")
    }
    buildFeatures {
        viewBinding = true
        // dataBinding 已实测可用，但 legado-new 实测 0 处使用，不需要，故不开启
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
    implementation(project(":modules:book"))
    implementation(project(":modules:rhino"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
}
