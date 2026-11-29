plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.elder.launcher.beta"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.elder.launcher.beta"
        minSdk = 23
        targetSdk = 28
        versionCode = 1
        versionName = "1.0-BETA"
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}
