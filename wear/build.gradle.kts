plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.serialization)
}

// Rovnaká verzia ako aplikácia v telefóne (app/build.gradle.kts).
val appVersion = rootProject.file("app/build.gradle.kts").readLines()
    .first { it.startsWith("val appVersion = ") }.substringAfter('"').substringBefore('"')
val (vMajor, vMinor, vPatch) = appVersion.split(".").map { it.toInt() }

base.archivesName.set("MY-Clock-Weather-Wear-$appVersion")

android {
    // Rovnaké applicationId ako telefón – Data Layer spojí iba aplikácie s rovnakým id a podpisom.
    namespace = "sk.bucala.flipweather.wear"
    compileSdk = 35

    defaultConfig {
        applicationId = "sk.bucala.flipweather"
        minSdk = 30
        targetSdk = 34
        // Iný versionCode než telefón (Play by inak hlásil konflikt) – +1 000 000.
        versionCode = 1_000_000 + vMajor * 10000 + vMinor * 100 + vPatch
        versionName = appVersion
    }

    val releaseKeystore = System.getenv("SIGNING_KEYSTORE_FILE")?.let { file(it) }?.takeIf { it.exists() }
    signingConfigs {
        if (releaseKeystore != null) {
            create("release") {
                storeFile = releaseKeystore
                storePassword = System.getenv("SIGNING_STORE_PASSWORD")
                keyAlias = System.getenv("SIGNING_KEY_ALIAS")
                keyPassword = System.getenv("SIGNING_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation(libs.wear.tiles)
    implementation(libs.wear.protolayout)
    implementation(libs.wear.protolayout.expression)
    implementation(libs.concurrent.futures)
    implementation(libs.play.services.wearable)
    implementation(libs.kotlinx.serialization.json)
}
