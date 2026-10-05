plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.kapt")
}

android {
    namespace = "com.loadlift"
    compileSdk = 36

    defaultConfig {
        minSdk = 29
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0-phase1"
    }

    // One codebase, two listings (framework §3.5 / decision 2026-10-05).
    flavorDimensions += "market"
    productFlavors {
        create("parent") {
            dimension = "market"
            applicationId = "com.loadlift"
        }
        create("child") {
            dimension = "market"
            applicationId = "com.loadlift.family"
            // Phase 3: geofencing + family entry point live in src/child/.
        }
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
        }
        getByName("debug") {
            applicationIdSuffix = ".debug"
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
        viewBinding = true
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.18.0")
    implementation("androidx.appcompat:appcompat:1.8.0")
    implementation("com.google.android.material:material:1.14.0")

    // Room — always encrypted via SQLCipher (see DatabaseProvider).
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    kapt("androidx.room:room-compiler:2.6.1")

    // SQLCipher (net.zetetic:sqlcipher-android, 16KB-page ready for the 2027 native-lib rule).
    implementation("net.zetetic:sqlcipher-android:4.19.1")

    // Play Billing 8.x (framework §8: Billing Library 8.0+ required).
    implementation("com.android.billingclient:billing-ktx:8.3.0")

    // On-device classification (framework §3.2). Wired up in Phase 2.
    implementation("com.google.mlkit:entity-extraction:16.0.0-beta6")
}
