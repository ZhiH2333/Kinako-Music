plugins {
    alias(libs.plugins.android.application)
    // Align AGP's built-in Kotlin with the Compose compiler without applying a second plugin.
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.compose.compiler)
}

android {
    namespace = "com.example.music"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.example.music"
        minSdk = 23
        targetSdk = 36
        versionCode = 1
        versionName = "0.1"
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(libs.activity.compose)
    implementation(libs.media3.exoplayer)
    implementation(libs.mochi.compose)
    implementation(libs.mochi.icons)
    testImplementation(libs.junit)
}
