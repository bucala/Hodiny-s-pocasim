import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// Jediné miesto s verziou – pri vydaní stačí zmeniť toto a doplniť CHANGELOG.md.
val appVersion = "1.6.0"
val (vMajor, vMinor, vPatch) = appVersion.split(".").map { it.toInt() }

// Názov APK: MY-Clock-Weather-1.0.0-release.apk
base.archivesName.set("MY-Clock-Weather-$appVersion")

android {
    namespace = "sk.bucala.flipweather"
    compileSdk = 35

    defaultConfig {
        applicationId = "sk.bucala.flipweather"
        minSdk = 26
        targetSdk = 35
        // versionCode = major·10000 + minor·100 + patch (1.0.0 → 10000)
        versionCode = vMajor * 10000 + vMinor * 100 + vPatch
        versionName = appVersion

        // Voliteľný fallback OpenWeatherMap: do local.properties pridaj `owm.apiKey=...`
        val localProps = Properties().apply {
            rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
        }
        buildConfigField("String", "OWM_API_KEY", "\"${localProps.getProperty("owm.apiKey", "")}\"")
    }

    // Podpis vydania: keystore z premenných prostredia (GitHub Secrets alebo lokálne),
    // inak debug kľúč – APK sa dá nainštalovať, ale nie je na zverejnenie v obchode.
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
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.play.services.location)
    implementation(libs.play.services.wearable)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
