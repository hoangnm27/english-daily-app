import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.hoangnm27.englishdaily"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.hoangnm27.englishdaily"
        minSdk = 26
        targetSdk = 36
        // versionCode = major * 10000 + minor * 100 + patch, so it always grows with versionName.
        versionCode = 31000
        versionName = "3.10.0"
        ndk { abiFilters += listOf("arm64-v8a") }
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Room writes each database version's schema here; migration tests read them back.
    ksp { arg("room.schemaLocation", "$projectDir/schemas") }
    sourceSets { getByName("androidTest").assets.srcDir("$projectDir/schemas") }

    lint {
        abortOnError = true
        checkDependencies = false
        baseline = file("lint-baseline.xml")
    }
    testOptions { unitTests.isReturnDefaultValues = true }

    // Release key: from keystore.properties (local, never committed) or BIKID_* environment variables (CI).
    // Without either, release builds are left unsigned instead of falling back to the debug key.
    val keyProps = Properties().apply {
        rootProject.file("keystore.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
    }
    fun key(name: String, env: String): String? = keyProps.getProperty(name) ?: System.getenv(env)
    val storePath = key("storeFile", "BIKID_KEYSTORE")
    signingConfigs {
        if (storePath != null) create("release") {
            storeFile = file(storePath)
            storePassword = key("storePassword", "BIKID_KEYSTORE_PASSWORD")
            keyAlias = key("keyAlias", "BIKID_KEY_ALIAS")
            keyPassword = key("keyPassword", "BIKID_KEY_PASSWORD")
        }
    }

    buildTypes {
        // The debug build installs next to the real app, so test runs never touch the learner's data.
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-dev"
            // x86_64 too, so instrumented tests can run on the emulator instead of the learner's phone.
            ndk { abiFilters += listOf("x86_64") }
        }
        release {
            // R8 shrinks and optimizes code; resource shrinking drops unused drawables and strings.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
        }
        // Same code and R8 settings as release, but installs next to the real app, so a release
        // candidate can be tested on a phone without touching the learner's data.
        create("staging") {
            initWith(getByName("release"))
            applicationIdSuffix = ".staging"
            versionNameSuffix = "-staging"
            matchingFallbacks += listOf("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
    buildFeatures { compose = true; buildConfig = true }
    androidResources { noCompress += listOf("json") }
}

dependencies {
    implementation(project(":shared"))
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.navigation:navigation-compose:2.8.5")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation("androidx.glance:glance-appwidget:1.1.1")
    // Installs the baseline profile on devices where Play is not the installer (sideloaded APKs).
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")
    implementation("androidx.room:room-runtime:2.8.5")
    implementation("androidx.room:room-ktx:2.8.5")
    ksp("androidx.room:room-compiler:2.8.5")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    // On-device AI: Gemini Nano when the device supports it, else a local open model via MediaPipe
    implementation("com.google.mlkit:genai-prompt:1.0.0")
    implementation("com.google.mediapipe:tasks-genai:0.10.35")
    // Phoneme-level pronunciation scoring (wav2vec2 CTC model, downloaded on demand)
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.32.0")
    debugImplementation("androidx.compose.ui:ui-tooling")

    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.room:room-testing:2.8.5")
}
