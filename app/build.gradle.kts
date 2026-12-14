plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.example.customcalculator"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.example.customcalculator"
        minSdk = 21          // Android 5.0 Lollipop, per the compatibility specification
        targetSdk = 35       // check the current Google Play target requirement before release
        // Each GitHub build gets a higher version number, so Android accepts it as an update.
        versionCode = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1
        versionName = "0.1." + (System.getenv("GITHUB_RUN_NUMBER") ?: "0")
    }

    // One fixed signing key for every build, so each new APK installs over the previous one and keeps its data.
    // The key sits in the private repository. Replace it before publishing on a store.
    signingConfigs {
        create("fixed") {
            storeFile = file("keystore/voidcalc-personal.jks")
            storePassword = "voidcalc-personal"
            keyAlias = "voidcalc"
            keyPassword = "voidcalc-personal"
        }
    }

    // store: the public edition. Contains only fonts cleared for public distribution.
    // personal: adds fonts licensed for personal use only. Never publish or share this build.
    flavorDimensions += "edition"
    productFlavors {
        create("store") {
            dimension = "edition"
        }
        create("personal") {
            dimension = "edition"
            applicationIdSuffix = ".personal"   // installs beside the store build
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("fixed")
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("fixed")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.kotlinx.coroutines.core)
    testImplementation(libs.junit)
}
