plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.example.ps4jbtoolkit"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.example.ps4jbtoolkit"
        minSdk = 26
        targetSdk = 35
        versionCode = 8
        versionName = "4.4"
    }
}
