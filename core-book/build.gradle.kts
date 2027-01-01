plugins {
    alias(libs.plugins.android.library)
}

// core-book：书库纯 Kotlin 内核（txt/epub 解析、后续分页布局）。
// 约束：不依赖 Android SDK 与 Compose，全部 JVM 可单测（./gradlew :core-book:testDebugUnitTest）。
android {
    namespace = "com.quewan.core.book"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        minSdk = 26
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
