plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.devtools.ksp")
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

    // Slim test APKs: ship only arm64 (all modern phones). The fat 4-ABI
    // universal APK is for Play releases later.
    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a")
            isUniversalApk = false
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
        buildConfig = true
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.18.0")
    implementation("androidx.appcompat:appcompat:1.8.0")
    implementation("androidx.drawerlayout:drawerlayout:1.2.0")
    implementation("com.google.android.material:material:1.14.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.4")

    // Room — always encrypted via SQLCipher (see DatabaseProvider).
    implementation("androidx.room:room-runtime:2.8.5")
    implementation("androidx.room:room-ktx:2.8.5")
    ksp("androidx.room:room-compiler:2.8.5")

    // SQLCipher — encrypted DB. android-database-sqlcipher is the maintained
    // artifact; SQLiteDatabase.loadLibs() must run before opening the DB.
    // (sqlcipher-android:4.19.1 never loads its native lib — UnsatisfiedLinkError.)
    implementation("net.zetetic:android-database-sqlcipher:4.5.4")

    // Play Billing 8.x (framework §8: Billing Library 8.0+ required).
    implementation("com.android.billingclient:billing-ktx:8.3.0")

    // On-device BERT intent classification (smart v2). ONNX Runtime +
    // Kotlin WordPiece tokenizer (BertClassifier); keyword scaffold remains
    // as the fallback when the model is missing or fails.
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.22.0")
}
