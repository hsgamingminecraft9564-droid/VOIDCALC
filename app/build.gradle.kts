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
        versionCode = 1
        versionName = "0.1.0"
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
        release {
            isMinifyEnabled = false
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
