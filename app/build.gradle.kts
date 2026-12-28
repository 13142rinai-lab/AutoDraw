plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.autodraw.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.autodraw.app"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    // 统一 Java 编译目标版本为 17
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // 统一 Kotlin 编译目标版本为 17
    kotlinOptions {
        jvmTarget = "17"
    }
}
