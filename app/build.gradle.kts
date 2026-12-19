plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.elder.launcher.beta"
    compileSdk = 37

    sourceSets.getByName("main").java.srcDir("../engines/bedrock-own/src/main/java")

    defaultConfig {
        applicationId = "com.elder.launcher.beta"
        minSdk = 23
        targetSdk = 37
        versionCode = 1
        versionName = "1.0-BETA"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}
