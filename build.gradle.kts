plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp.plugin) apply false
    kotlin("plugin.serialization") version libs.versions.kotlin apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.hilt) apply false
}

buildscript {
    repositories {
        maven { url = uri("https://jitpack.io") }
        google()
        mavenCentral()
    }
    dependencies {
        classpath(libs.buildkeys)
    }
}

subprojects {
    if (path == ":app") {
        plugins.withId("com.android.application") {
            val javaEngineLicenseAssets = layout.buildDirectory.dir("generated/java-engine-license-assets")
            val copyJavaEngineLicense = tasks.register<Copy>("copyJavaEngineLicense") {
                from(rootProject.file("engines/cubiq/LICENSE"))
                into(javaEngineLicenseAssets.map { it.dir("licenses") })
                rename { "Elder-Java-Engine-GPL-3.0.txt" }
            }
            tasks.matching { it.name == "preBuild" }.configureEach {
                dependsOn(copyJavaEngineLicense)
            }

            extensions.configure<com.android.build.api.variant.ApplicationAndroidComponentsExtension>(
                "androidComponents"
            ) {
                finalizeDsl { android ->
                    android.defaultConfig.apply {
                        applicationId = "com.elder.launcher.beta"
                        versionCode = 1
                        versionName = "1.0-BETA"
                    }

                    android.sourceSets.getByName("main").apply {
                        java.directories.add(rootProject.file("app/src/main/java").absolutePath)
                        java.directories.add(
                            rootProject.file("engines/bedrock-own/src/main/java").absolutePath
                        )
                        res.directories.add(rootProject.file("app/src/main/res").absolutePath)
                        assets.directories.add(javaEngineLicenseAssets.get().asFile.absolutePath)
                    }
                    android.sourceSets.getByName("debug").manifest.srcFile(
                        rootProject.file("app/src/integrated/AndroidManifest.xml")
                    )
                    android.sourceSets.getByName("release").manifest.srcFile(
                        rootProject.file("app/src/integrated/AndroidManifest.xml")
                    )
                }
            }
        }
    }
}
