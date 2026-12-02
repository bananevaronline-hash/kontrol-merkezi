plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.kemal.ajanda"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.kemal.ajanda"
        minSdk = 30
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }

    // Sabit imza: her derlemede aynı anahtar kullanılır,
    // böylece yeni sürüm eskisinin üstüne kaldırmadan kurulur.
    signingConfigs {
        getByName("debug") {
            storeFile = file("kontrol.keystore")
            storePassword = "kontrol123"
            keyAlias = "kontrol"
            keyPassword = "kontrol123"
        }
    }

    buildTypes {
        getByName("debug") {
            signingConfig = signingConfigs.getByName("debug")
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
