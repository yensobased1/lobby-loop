plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val ksFile = System.getenv("LL_KEYSTORE")

android {
    namespace = "com.yensobased.lobbyloop"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.yensobased.lobbyloop"
        minSdk = 29            // Android 10, same as Fortnite's minimum
        targetSdk = 35
        versionCode = 2
        versionName = "1.1.0"
    }

    signingConfigs {
        if (ksFile != null) {
            create("release") {
                storeFile = file(ksFile)
                storePassword = System.getenv("LL_KEYSTORE_PASS")
                keyAlias = System.getenv("LL_KEY_ALIAS")
                keyPassword = System.getenv("LL_KEYSTORE_PASS")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = if (ksFile != null) signingConfigs.getByName("release") else signingConfigs.getByName("debug")
        }
    }
    // one APK per CPU type keeps the download small on cheap phones
    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a")
            isUniversalApk = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    // on-device text reader (works offline, model inside the APK)
    implementation("com.google.mlkit:text-recognition:16.0.1")
}
