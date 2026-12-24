import java.util.Base64

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.hilt)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.ais.vehiclediagnostics"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.orion.vehiclediagnostics"
        minSdk = 26
        targetSdk = 36
        versionCode = 100
        versionName = "1.0.100"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        resourceConfigurations += listOf("en", "es", "fr", "de", "pt")

        // No Gemini key or Google base URL in the app: ORION cloud
        // calls the Cosmic Supabase proxy (supabase/functions/
        // orion-proxy), which holds GEMINI_API_KEY as a server
        // secret. See docs/orion-proxy-setup.md.
        buildConfigField("String", "AI_MODEL", "\"gemini-2.5-flash\"")
        // Google sign-in (Credential Manager) uses Liv's own Google
        // Cloud WEB client ID as the build default, so no Codemagic
        // env var is needed. A client ID is a public identifier, not
        // a secret. GOOGLE_WEB_CLIENT_ID env / gradle.properties can
        // still override it.
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"${System.getenv("GOOGLE_WEB_CLIENT_ID") ?: project.findProperty("GOOGLE_WEB_CLIENT_ID") ?: "163879363887-vu206hehf1itm0evqrrue0foj2sethl6.apps.googleusercontent.com"}\"")
        // Cosmic account server = Liv's Supabase project. The
        // publishable key is made to ship in client apps; RLS
        // (supabase/schema.sql) protects each account's rows.
        // NEVER put the service-role/secret key here.
        buildConfigField("String", "SUPABASE_URL", "\"${System.getenv("SUPABASE_URL") ?: project.findProperty("SUPABASE_URL") ?: "https://azhqheldbqndxdeymtlv.supabase.co"}\"")
        buildConfigField("String", "SUPABASE_PUBLISHABLE_KEY", "\"${System.getenv("SUPABASE_PUBLISHABLE_KEY") ?: project.findProperty("SUPABASE_PUBLISHABLE_KEY") ?: "sb_publishable_iQrLnNLuh0rxmPv9_QnCgg_JGDUqqwu"}\"")
    }

    // One APK per ABI: app-arm64-v8a-release.apk for phones,
    // app-x86_64-release.apk for the Codemagic emulator preview.
    // Same versionCode; each device/emulator installs its own.
    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "x86_64")
            isUniversalApk = false
        }
    }

    signingConfigs {
        // Release signing is wired to environment variables so no keystore or
        // password is ever committed to the repo. See RELEASE_CHECKLIST.md:
        // a keystore must be created (with Liv's approval) and uploaded to
        // Codemagic before a signed release build can run. Without those
        // variables set, assembleRelease produces an unsigned APK and the
        // signing step fails with a clear error. Debug builds are unaffected.
        create("release") {
            storeFile = file(System.getenv("KEYSTORE_PATH") ?: "keystore/release.keystore")
            storePassword = System.getenv("KEYSTORE_PASSWORD")
            keyAlias = System.getenv("KEY_ALIAS")
            keyPassword = System.getenv("KEY_PASSWORD")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            isDebuggable = true
            //applicationIdSuffix = ".debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }


    // Kotlin 2.3.21 (was 2.1.0) so LiteRT-LM 0.20.0 metadata is readable;
    // -Xskip-metadata-version-check + kotlin-metadata-jvm 2.4.21 for Hilt 2.54.
    // AGP/Gradle/Hilt unchanged. Bytecode target stays Java 17.
    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "/META-INF/*.kotlin_module"
            excludes += "kotlin/**"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        freeCompilerArgs.addAll(
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
            "-opt-in=kotlinx.coroutines.ExperimentalCoroutinesApi",
            "-opt-in=androidx.compose.foundation.ExperimentalFoundationApi",
            
        )
    }
}

dependencies {
    // AndroidX Core
    implementation(libs.androidx.core.ktx)
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)

    // Compose
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)

    // Navigation
    implementation(libs.androidx.navigation.compose)

    // Hilt
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    ksp("org.jetbrains.kotlin:kotlin-metadata-jvm:2.5.0")
    implementation(libs.hilt.navigation.compose)

    // Coroutines
    implementation(libs.kotlinx.coroutines.android)

    // Networking (AI)
    implementation(libs.retrofit)
    implementation(libs.retrofit.gson)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.gson)

    // DataStore
    implementation(libs.datastore.preferences)

    // Permissions
    implementation(libs.accompanist.permissions)

    // Camera VIN scan (CameraX + ML Kit)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.mlkit.text.recognition)
    implementation(libs.mlkit.barcode.scanning)

    // Charts

    // Home widget (Glance), Google/passkey sign-in (Credential
    // Manager), Baseline Profile installer, foldable hinge awareness
    implementation(libs.glance.appwidget)
    implementation(libs.glance.material3)
    implementation(libs.credentials)
    implementation(libs.credentials.play.services.auth)
    implementation(libs.googleid)
    implementation(libs.profileinstaller)
    implementation(libs.window)

    // On-device ORION (LiteRT-LM, pinned; model downloaded on tap, not in APK)
    implementation("com.google.ai.edge.litertlm:litertlm-android:0.21.0")

    // Testing
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
}

// ─────────────────────────────────────────────────────────────────────────────
// App icon artwork (base64 decode)
//
// Liv's launcher icon PNG is committed as base64 text
// (app/icon/ic_launcher_art.png.b64) because the tooling used to push code to
// this repo is text-only and cannot commit binary files. This task decodes it
// into src/main/res/drawable-nodpi/ic_launcher_art.png before resources are
// processed, so a clean checkout builds with no committed PNG. The generated
// PNG is gitignored; the adaptive-icon XML references it as
// @drawable/ic_launcher_art.
//
// To remove this once the PNG can be committed directly: commit
// ic_launcher_art.png itself, then delete this block, the .b64 file, and the
// .gitignore entry.
// ─────────────────────────────────────────────────────────────────────────────
val decodeLauncherIcon by tasks.registering {
    val encoded = layout.projectDirectory.file("icon/ic_launcher_art.png.b64")
    val decoded = layout.projectDirectory.file("src/main/res/drawable-nodpi/ic_launcher_art.png")
    inputs.file(encoded)
    outputs.file(decoded)
    doLast {
        val base64 = encoded.asFile.readText().filterNot { it.isWhitespace() }
        val bytes = try {
            Base64.getDecoder().decode(base64)
        } catch (e: IllegalArgumentException) {
            throw GradleException(
                "Failed to base64-decode ${encoded.asFile.path}; the committed icon artwork is corrupt.",
                e
            )
        }
        val pngSignature = byteArrayOf(-119, 80, 78, 71, 13, 10, 26, 10)
        if (bytes.size < pngSignature.size ||
            !bytes.copyOfRange(0, pngSignature.size).contentEquals(pngSignature)
        ) {
            throw GradleException(
                "Decoded ${encoded.asFile.path} is not a PNG; refusing to write ${decoded.asFile.path}."
            )
        }
        decoded.asFile.parentFile.mkdirs()
        decoded.asFile.writeBytes(bytes)
    }
}

tasks.named("preBuild") {
    dependsOn(decodeLauncherIcon)
}
