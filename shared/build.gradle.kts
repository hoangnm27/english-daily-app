plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.android.kotlin.multiplatform.library")
}

// Platform-free core shared by the Android app and, from phase 4, the iOS app:
// content models, scoring, spaced repetition, the daily plan and the pronunciation maths.
kotlin {
    androidLibrary {
        namespace = "com.hoangnm27.englishdaily.shared"
        compileSdk = 36
        minSdk = 26
        withHostTestBuilder {}
    }
    iosArm64()
    iosSimulatorArm64()

    sourceSets {
        commonMain.dependencies {
            api("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
        }
        commonTest.dependencies { implementation(kotlin("test")) }
        getByName("androidHostTest").dependencies { implementation(kotlin("test-junit")) }
    }
}
