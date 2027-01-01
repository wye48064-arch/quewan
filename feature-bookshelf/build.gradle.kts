plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.quewan.feature.bookshelf"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        minSdk = 26
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(project(":core-model"))
    implementation(project(":core-common"))
    implementation(project(":core-ui"))
    // S2-2 书库内核：txt/epub 解析（纯 Kotlin，JVM 可单测）
    implementation(project(":core-book"))

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.navigation.compose)
    // S2-1 书架：SAF 文件选择器（rememberLauncherForActivityResult）
    implementation(libs.androidx.activity.compose)
    // S2-1 书架图标（MenuBook / Sort / Add / Check 在扩展图标集）
    implementation("androidx.compose.material:material-icons-extended")
}
