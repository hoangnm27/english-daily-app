plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.android.kotlin.multiplatform.library")
    id("com.google.devtools.ksp")
    id("androidx.room")
}

room { schemaDirectory("$projectDir/schemas") }

// Platform-free core shared by the Android app and, from phase 4, the iOS app:
// content models, scoring, spaced repetition, the daily plan and the pronunciation maths.
kotlin {
    compilerOptions { freeCompilerArgs.add("-Xexpect-actual-classes") }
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
            api("androidx.room:room-runtime:2.8.5")
            api("androidx.datastore:datastore-preferences-core:1.1.1")
            api("org.jetbrains.kotlinx:kotlinx-datetime:0.7.1")
            api("com.squareup.okio:okio:3.17.0")
        }
        iosMain.dependencies {
            implementation("androidx.sqlite:sqlite-bundled:2.6.2")
        }
        androidMain.dependencies {
            implementation("androidx.datastore:datastore-preferences:1.1.1")
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
            implementation("com.squareup.okio:okio-fakefilesystem:3.17.0")
        }
        getByName("androidHostTest").dependencies { implementation(kotlin("test-junit")) }
    }
}

dependencies {
    listOf("kspAndroid", "kspIosArm64", "kspIosSimulatorArm64").forEach { add(it, "androidx.room:room-compiler:2.8.5") }
}

// KSP does not yet add its Android output to the compilation of the new Android KMP library plugin.
kotlin.sourceSets.getByName("androidMain").kotlin.srcDir("build/generated/ksp/android/androidMain/kotlin")
tasks.matching { it.name == "compileAndroidMain" }.configureEach { dependsOn("kspAndroidMain") }
