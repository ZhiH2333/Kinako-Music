plugins {
    alias(libs.plugins.android.application)
    // Align AGP's built-in Kotlin with the Compose compiler without applying a second plugin.
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.example.music"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.example.music"
        minSdk = 24
        targetSdk = 36
        versionCode = 2
        versionName = "0.2"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // Opt in for sideloading on ARM64 phones. Default builds keep all ABIs.
        if (providers.gradleProperty("kinakoArm64Only").orNull == "true") {
            ndk { abiFilters.add("arm64-v8a") }
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    lint {
        disable += "UnsafeOptInUsageError"
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    sourceSets {
        getByName("androidTest").assets.srcDir("$projectDir/schemas")
    }

    packaging {
        // Trade extraction at install time for a smaller standalone download.
        if (providers.gradleProperty("kinakoArm64Only").orNull == "true") {
            jniLibs.useLegacyPackaging = true
        }
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "META-INF/DEPENDENCIES"
            excludes += "kinako-grok/**"
            excludes += "**/*.html"
        }
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.session)
    implementation(libs.media3.datasource)
    implementation(libs.media3.common)
    implementation(libs.nextlib.media3ext)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.datastore.preferences)
    implementation(libs.documentfile)
    implementation(libs.jaudiotagger)
    implementation(libs.nanohttpd)
    implementation(libs.jcifs.ng)
    implementation(libs.mochi.compose)
    implementation(libs.mochi.icons)
    implementation(project(":shared"))
    debugImplementation(project(":provider-netease"))
    testImplementation(libs.junit)
    testImplementation(libs.coroutines.test)
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.compose.ui:ui-test-junit4:1.8.3")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.46.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.46.1")
    debugImplementation("androidx.compose.ui:ui-test-manifest:1.8.3")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.uiautomator:uiautomator:2.3.0")
}

// Native Android rendering uses a separate worker JVM. Declare its evidence so that
// deleting the PNGs invalidates the test task even when the XML reports remain.
tasks.withType<Test>().configureEach {
    maxHeapSize = "1800m"
    if (name == "testDebugUnitTest") outputs.dir(layout.buildDirectory.dir("screens"))
}
