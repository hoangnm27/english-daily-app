plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.kotlin.multiplatform.library")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.compose")
}

// Compose Multiplatform UI shared by the Android app and the iOS app: theme, components, the adult screens,
// navigation and the platform interfaces they call (docs/plans/phase-4a-ios-app.md).
kotlin {
    androidLibrary {
        namespace = "com.hoangnm27.englishdaily.ui"
        compileSdk = 36
        minSdk = 26
        androidResources { enable = true }
        withHostTestBuilder {}
    }
    listOf(iosArm64(), iosSimulatorArm64()).forEach {
        it.binaries.framework { baseName = "BikidUi"; isStatic = true }
    }
    sourceSets {
        commonMain.dependencies {
            api(project(":shared"))
            // Compose Multiplatform 1.11.1: on Android these resolve to Jetpack Compose 1.11.2, Material 3 1.4.0,
            // navigation-compose 2.9.4 and lifecycle 2.10.0, the versions 3.13.0 ships.
            api("org.jetbrains.compose.runtime:runtime:1.11.1")
            api("org.jetbrains.compose.foundation:foundation:1.11.1")
            api("org.jetbrains.compose.ui:ui:1.11.1")
            api("org.jetbrains.compose.material3:material3:1.9.0")
            api("org.jetbrains.compose.components:components-resources:1.11.1")
            api("org.jetbrains.compose.material:material-icons-extended:1.7.3")
            api("org.jetbrains.androidx.navigation:navigation-compose:2.9.1")
            api("org.jetbrains.androidx.lifecycle:lifecycle-runtime-compose:2.10.0-alpha06")
        }
        // BackHandler on Android; the same version the app uses.
        androidMain.dependencies { implementation("androidx.activity:activity-compose:1.9.3") }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
            implementation("com.squareup.okio:okio-fakefilesystem:3.17.0")
        }
        getByName("androidHostTest").dependencies { implementation(kotlin("test-junit")) }
        // The compose UI test of the Tiến bộ tab runs on the iOS simulator only (:ui:iosSimulatorArm64Test in CI);
        // commonTest, and with it the JVM host tests, stay free of it.
        // The default hierarchy creates the shared iosTest set after this block runs, hence matching.
        matching { it.name == "iosTest" }.configureEach { dependencies { implementation("org.jetbrains.compose.ui:ui-test:1.11.1") } }
    }
}

compose.resources { packageOfResClass = "com.hoangnm27.englishdaily.ui.res"; publicResClass = true }
