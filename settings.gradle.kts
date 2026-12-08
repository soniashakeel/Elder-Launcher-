pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "0.8.0"
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
    versionCatalogs {
        create("libs") {
            from(files("engines/cubiq/gradle/libs.versions.toml"))
        }
    }
}

rootProject.name = "ElderLauncherBeta"
include(":app")
project(":app").projectDir = file("engines/cubiq/CubiqLauncher")

include(":LWJGL", ":LWJGL:patches", ":LWJGL:lwjgl-3.3.3", ":LWJGL:lwjgl-3.4.1")
project(":LWJGL").projectDir = file("engines/cubiq/LWJGL")
project(":LWJGL:patches").projectDir = file("engines/cubiq/LWJGL/patches")
project(":LWJGL:lwjgl-3.3.3").projectDir = file("engines/cubiq/LWJGL/3.3.3")
project(":LWJGL:lwjgl-3.4.1").projectDir = file("engines/cubiq/LWJGL/3.4.1")

include(":LayerController", ":ColorPicker", ":CardGrid", ":Terracotta", ":InputMap", ":Guide")
project(":LayerController").projectDir = file("engines/cubiq/LayerController")
project(":ColorPicker").projectDir = file("engines/cubiq/ColorPicker")
project(":CardGrid").projectDir = file("engines/cubiq/CardGrid")
project(":Terracotta").projectDir = file("engines/cubiq/Terracotta")
project(":InputMap").projectDir = file("engines/cubiq/InputMap")
project(":Guide").projectDir = file("engines/cubiq/Guide")
