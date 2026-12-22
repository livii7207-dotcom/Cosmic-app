pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
    plugins {
        kotlin("jvm") version "2.5.0"
        id("org.jetbrains.kotlin.plugin.compose") version "2.5.0"
        id("org.jetbrains.compose") version "1.13.0"
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "ORION"
include(":app")
include(":desktop")
