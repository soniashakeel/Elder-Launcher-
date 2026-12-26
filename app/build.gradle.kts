import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy
import org.gradle.api.tasks.testing.Test
import org.gradle.api.tasks.testing.logging.TestExceptionFormat

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
}

android {
  namespace = "com.elderlauncher"
  compileSdk { version = release(36) { minorApiLevel = 0 } }

  defaultConfig {
    applicationId = "com.elderlauncher"
    minSdk = 24
    targetSdk = 36
    versionCode = 2
    versionName = "0.1.6-debug"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  // Do not remove or modify these signingConfigs. They are necessary for building, installing,
  // and updating Android apps in AI Studio.
  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("KEYSTORE_PASSWORD") ?: System.getenv("STORE_PASSWORD")
      keyAlias = System.getenv("KEY_ALIAS") ?: "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
    create("debugConfig") {
      storeFile = file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      isCrunchPngs = false
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("release")
    }
    debug {
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("debugConfig")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  val ndkCandidatePaths = listOfNotNull(
    System.getenv("ANDROID_NDK_HOME"),
    System.getenv("ANDROID_NDK_ROOT"),
    System.getenv("ANDROID_SDK_ROOT")?.let { "$it/ndk/25.2.9519653" },
    System.getenv("ANDROID_HOME")?.let { "$it/ndk/25.2.9519653" }
  )
  val hasLocalNdk = ndkCandidatePaths.any { file(it).isDirectory }
  val isReleaseBuildRequested = gradle.startParameter.taskNames.any { taskName ->
    val shortName = taskName.substringAfterLast(':')
    shortName.contains("Release") && (
      shortName.startsWith("assemble") ||
        shortName.startsWith("bundle") ||
        shortName.startsWith("package")
      )
  }
  if (hasLocalNdk) {
    ndkVersion = "25.2.9519653"
    externalNativeBuild {
      ndkBuild {
        path = file("src/main/jni/Android.mk")
      }
    }
  } else if (isReleaseBuildRequested) {
    throw GradleException(
      "Release builds require Android NDK 25.2.9519653 to compile native JNI bridges " +
        "(set ANDROID_NDK_HOME, ANDROID_NDK_ROOT, or install ndk;25.2.9519653 under ANDROID_SDK_ROOT/ANDROID_HOME)."
    )
  } else {
    logger.warn(
      "WARNING: Android NDK 25.2.9519653 not found locally. This debug build is UI-only and will NOT " +
        "compile native .so bridges (CubiqEngineRuntime / ZLBridge). Install ndk;25.2.9519653 for full runtime builds."
    )
  }

  if (isReleaseBuildRequested) {
    val releaseKeystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
    val releaseStorePassword = System.getenv("KEYSTORE_PASSWORD") ?: System.getenv("STORE_PASSWORD")
    val releaseKeyAlias = System.getenv("KEY_ALIAS")
    val releaseKeyPassword = System.getenv("KEY_PASSWORD")
    val missingSigning = buildList {
      if (!file(releaseKeystorePath).isFile) {
        add("KEYSTORE_PATH (decoded from KEYSTORE_BASE64; missing file: $releaseKeystorePath)")
      }
      if (releaseStorePassword.isNullOrBlank()) add("KEYSTORE_PASSWORD")
      if (releaseKeyAlias.isNullOrBlank()) add("KEY_ALIAS")
      if (releaseKeyPassword.isNullOrBlank()) add("KEY_PASSWORD")
    }
    if (missingSigning.isNotEmpty()) {
      throw GradleException(
        "Release build requires signing credentials. Missing: ${missingSigning.joinToString(", ")}"
      )
    }
  }
  packaging {
    jniLibs {
      useLegacyPackaging = true
      pickFirsts += listOf(
        "**/libbytehook.so",
        "**/libc++_shared.so",
        "**/libopenal.so",
        "**/libSDL2.so"
      )
    }
  }
  buildFeatures {
    compose = true
    buildConfig = true
    prefab = true
  }
  testOptions { unitTests { isIncludeAndroidResources = true } }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

tasks.withType<Test>().configureEach {
  testLogging {
    exceptionFormat = TestExceptionFormat.FULL
    showCauses = true
    showStackTraces = true
  }
}

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
  ignoreList.add("FIREBASE_APPCHECK_DEBUG_TOKEN")
}

googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN }

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  implementation(platform(libs.androidx.compose.bom))
  // implementation(platform(libs.firebase.bom))
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  // implementation(libs.androidx.camera.camera2)
  // implementation(libs.androidx.camera.core)
  // implementation(libs.androidx.camera.lifecycle)
  // implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  // implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  // implementation(libs.androidx.navigation.compose)
  // implementation(libs.androidx.room.ktx)
  // implementation(libs.androidx.room.runtime)
  implementation(libs.coil.compose)
  // implementation(libs.converter.moshi)
  // implementation(libs.firebase.ai)
  // Uncomment to use Firestore:
  // implementation(libs.firebase.firestore)

  // Uncomment ALL FOUR of the following dependencies together to use Firebase Auth and Google
  // Sign-In via Credential Manager:
  // implementation(libs.firebase.auth)
  // implementation(libs.androidx.credentials)
  // implementation(libs.androidx.credentials.play.services)
  // implementation(libs.googleid)
  // implementation(libs.firebase.appcheck.recaptcha)
  // implementation(libs.firebase.appcheck.debug)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.bytehook)
  implementation(libs.tukaani.xz)
  // Drop upstream Cubiq/Zalith LWJGL & renderer AARs/JARs directly into app/libs/
  implementation(fileTree(mapOf("dir" to "libs", "include" to listOf("*.jar", "*.aar"))))
  // implementation(libs.logging.interceptor)
  // implementation(libs.moshi.kotlin)
  // implementation(libs.okhttp)
  // implementation(libs.play.services.location)
  // implementation(libs.retrofit)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  // "ksp"(libs.androidx.room.compiler)
  // "ksp"(libs.moshi.kotlin.codegen)
}
