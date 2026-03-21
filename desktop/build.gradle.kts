import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    kotlin("jvm") version "2.1.0"
    id("org.jetbrains.compose") version "1.7.1"
    id("org.jetbrains.kotlin.plugin.compose") version "2.1.0"
}

group = "com.orion.vehiclediagnostics"
version = "1.0.0"

repositories {
    mavenCentral()
    google()
    maven("https://maven.pkg.jetbrains.space/public/p/compose/dev")
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation(compose.components.resources)

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.9.0")

    // Retrofit + OkHttp for AI
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")
    implementation("com.google.code.gson:gson:2.11.0")

    // Serial port for USB OBD on desktop (jSerialComm)
    implementation("com.fazecast:jSerialComm:2.11.0")
}

compose.desktop {
    application {
        mainClass = "com.orion.desktop.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Msi, TargetFormat.Exe)
            packageName = "ORION"
            packageVersion = "1.0.0"
            description = "ORION — Onboard Real-time Intelligence & Optimization Network"
            copyright = "© 2025 ORION Diagnostics"
            vendor = "ORION"

            windows {
                menuGroup = "ORION"
                upgradeUuid = "6A5E7B3D-2C1F-4A8E-9D3B-5F2E8C4A7B1D"
                dirChooser = true
                perUserInstall = true
                shortcut = true
                iconFile.set(project.file("src/main/resources/orion_icon.ico"))
            }
        }
    }
}
