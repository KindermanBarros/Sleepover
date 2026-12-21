plugins {
    id("com.google.gms.google-services") version "4.6.0"
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.kinderman.sleepover"
    compileSdk {
        version = release(libs.versions.compileSdk.get().toInt()) { minorApiLevel = 1 }
    }

    defaultConfig {
        resValue("string", "omdb_key", providers.gradleProperty("OMDB_API_KEY").orElse("").get())
        applicationId = "com.kinderman.sleepover"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = 37
        versionCode = 2
        versionName = "1.1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    providers.environmentVariable("SLEEPOVER_CI_KEYSTORE").orNull?.let { path ->
        signingConfigs.getByName("debug") {
            storeFile = file(path)
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        resValues = true
        compose = true
    }
}

dependencies {
    implementation("io.coil-kt:coil:2.7.0")
    implementation(project(":core:designsystem"))
    implementation(project(":feature:home"))

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.runtime)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.koin.android)
    implementation(libs.koin.compose.navigation3)

    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation("com.google.firebase:firebase-auth:24.2.0")
    androidTestImplementation("com.google.firebase:firebase-firestore:26.6.0")
    androidTestImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.10.2")
    debugImplementation(libs.androidx.compose.ui.tooling)
}
