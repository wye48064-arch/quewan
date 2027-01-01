// S2 Step 0 spike：验证 AGP 9.5.3 内置 Kotlin + KSP + Room / viewBinding / AppCompat / legado 库模块依赖
// namespace 必须保持 io.legado.app（legado-new 源码根包名，不得改为 com.quewan.*）
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.ksp)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "io.legado.app"
    compileSdk { version = release(37) { minorApiLevel = 2 } }
    defaultConfig { minSdk = 26 }
    buildFeatures {
        viewBinding = true
        // dataBinding 已加测通过（AGP 9.5.3 可用），但 legado-new 实测 0 处使用，Step 1 不需要，故不开启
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
    implementation(project(":modules:book"))
    implementation(project(":modules:rhino"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
}
