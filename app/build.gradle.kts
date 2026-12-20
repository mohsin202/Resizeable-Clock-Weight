plugins {
    id("com.android.application")
}

android {
    namespace = "mohsin.clock.resizeable"
    compileSdk = 37                 // Android 17

    defaultConfig {
        applicationId = "mohsin.clock.resizeable"
        minSdk = 22                 // Android 5.1
        targetSdk = 37              // Android 17
        versionCode = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionName = "1.0"
    }
    // One fixed signing key, so every new APK installs OVER the old one (no uninstall needed).
    signingConfigs {
        getByName("debug") {
            storeFile = file("glassclock.jks")
            storePassword = "glassclock"
            keyAlias = "glassclock"
            keyPassword = "glassclock"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
}
