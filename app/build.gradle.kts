plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.dagger.hilt.android")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.awracyber.play"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.awracyber.play.tv"
        minSdk = 24
        targetSdk = 34
        versionCode = (project.findProperty("appVersionCode") as String?)?.toIntOrNull() ?: 27
        versionName = (project.findProperty("appVersionName") as String?) ?: "1.0.26"
        buildConfigField("String", "GITHUB_REPO", "\"marid4/NexSpinTV\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64")
        }
    }

    signingConfigs {
        create("release") {
            val ksPath = System.getenv("KEYSTORE_PATH")
            val localKs = file("release.keystore")
            if (!ksPath.isNullOrBlank() && file(ksPath).exists()) {
                storeFile = file(ksPath)
                storePassword = System.getenv("KEYSTORE_PASSWORD") ?: "awracyber123"
                keyAlias = System.getenv("KEY_ALIAS") ?: "awracyber"
                keyPassword = System.getenv("KEY_PASSWORD") ?: "awracyber123"
            } else if (localKs.exists()) {
                storeFile = localKs
                storePassword = System.getenv("KEYSTORE_PASSWORD") ?: "awracyber123"
                keyAlias = System.getenv("KEY_ALIAS") ?: "awracyber"
                keyPassword = System.getenv("KEY_PASSWORD") ?: "awracyber123"
            } else {
                val debugConfig = signingConfigs.getByName("debug")
                storeFile = debugConfig.storeFile
                storePassword = debugConfig.storePassword
                keyAlias = debugConfig.keyAlias
                keyPassword = debugConfig.keyPassword
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            isMinifyEnabled = false
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
    }

    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "/META-INF/services/javax.script.ScriptEngineFactory"
        }
    }
}

dependencies {
    // Core AndroidX & Lifecycle
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.6")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.6")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")
    implementation("androidx.activity:activity-compose:1.9.3")

    // Jetpack Compose BOM + Material 3
    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    implementation(composeBom)
    androidTestImplementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.animation:animation")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")

    // Navigation Compose
    implementation("androidx.navigation:navigation-compose:2.8.3")

    // Hilt
    implementation("com.google.dagger:hilt-android:2.52")
    ksp("com.google.dagger:hilt-compiler:2.52")
    implementation("androidx.hilt:hilt-navigation-compose:1.2.0")

    // Media3 ExoPlayer & Session
    val media3Version = "1.4.1"
    implementation("androidx.media3:media3-exoplayer:$media3Version")
    implementation("androidx.media3:media3-exoplayer-hls:$media3Version")
    implementation("androidx.media3:media3-ui:$media3Version")
    implementation("androidx.media3:media3-session:$media3Version")
    implementation("androidx.media3:media3-common:$media3Version")

    // Room + KSP
    val roomVersion = "2.6.1"
    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    ksp("androidx.room:room-compiler:$roomVersion")

    // DataStore Preferences
    implementation("androidx.datastore:datastore-preferences:1.1.1")

    // YouTube Native Stream Extractor (NewPipeExtractor) + Desugaring
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs_nio:2.1.2")
    implementation("com.github.teamnewpipe:NewPipeExtractor:v0.26.4")

    // yt-dlp Android Engine (youtubedl-android)
    val ytdlVersion = "0.18.1"
    implementation("io.github.junkfood02.youtubedl-android:library:$ytdlVersion")
    implementation("io.github.junkfood02.youtubedl-android:ffmpeg:$ytdlVersion")

    // Networking & HTML Scraper
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jsoup:jsoup:1.18.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-guava:1.9.0")

    // Image Loading
    implementation("io.coil-kt:coil-compose:2.7.0")

    // QR Code Generation (TV Companion Pairing)
    implementation("com.google.zxing:core:3.5.3")

    // Testing
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
}

configurations.all {
    resolutionStrategy {
        force(
            "androidx.core:core:1.13.1",
            "androidx.core:core-ktx:1.13.1",
            "androidx.core:core-splashscreen:1.0.1",
            "androidx.activity:activity:1.9.3",
            "androidx.activity:activity-ktx:1.9.3",
            "androidx.activity:activity-compose:1.9.3",
            "androidx.lifecycle:lifecycle-runtime-ktx:2.8.6",
            "androidx.lifecycle:lifecycle-runtime-compose:2.8.6",
            "androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6",
            "androidx.lifecycle:lifecycle-viewmodel-compose-android:2.8.6",
            "androidx.navigation:navigation-compose:2.8.3",
            "androidx.navigation:navigation-compose-android:2.8.3",
            "androidx.hilt:hilt-navigation-compose:1.2.0",
            "androidx.media3:media3-exoplayer:1.4.1",
            "androidx.media3:media3-exoplayer-hls:1.4.1",
            "androidx.media3:media3-ui:1.4.1",
            "androidx.media3:media3-session:1.4.1",
            "androidx.media3:media3-common:1.4.1",
            "androidx.media3:media3-extractor:1.4.1",
            "androidx.media3:media3-container:1.4.1",
            "androidx.media3:media3-datasource:1.4.1",
            "androidx.media3:media3-decoder:1.4.1",
            "androidx.media3:media3-database:1.4.1",
            "androidx.transition:transition:1.5.1",
            "com.squareup.okhttp3:okhttp:4.12.0",
            "androidx.compose.ui:ui:1.7.4",
            "androidx.compose.ui:ui-android:1.7.4",
            "androidx.compose.ui:ui-graphics:1.7.4",
            "androidx.compose.ui:ui-graphics-android:1.7.4",
            "androidx.compose.ui:ui-text:1.7.4",
            "androidx.compose.ui:ui-text-android:1.7.4",
            "androidx.compose.ui:ui-tooling:1.7.4",
            "androidx.compose.ui:ui-tooling-android:1.7.4",
            "androidx.compose.ui:ui-tooling-data:1.7.4",
            "androidx.compose.ui:ui-tooling-data-android:1.7.4",
            "androidx.compose.foundation:foundation:1.7.4",
            "androidx.compose.foundation:foundation-android:1.7.4",
            "androidx.compose.foundation:foundation-layout:1.7.4",
            "androidx.compose.foundation:foundation-layout-android:1.7.4",
            "androidx.compose.animation:animation:1.7.4",
            "androidx.compose.animation:animation-android:1.7.4",
            "androidx.compose.animation:animation-core:1.7.4",
            "androidx.compose.animation:animation-core-android:1.7.4",
            "androidx.compose.runtime:runtime:1.7.4",
            "androidx.compose.runtime:runtime-saveable:1.7.4",
            "androidx.compose.runtime:runtime-saveable-android:1.7.4"
        )
    }
}
