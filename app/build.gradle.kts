import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "app.montjoie"
    compileSdk = 36

    defaultConfig {
        applicationId = "app.montjoie"
        minSdk = 26
        targetSdk = 36
        versionCode = 4
        versionName = "0.4.0"
        manifestPlaceholders["appLabel"] = "@string/app_name"
    }

    // Release signing is configured outside the repo, in ~/.gradle/gradle.properties:
    //   montjoie.release.storeFile / storePassword / keyAlias / keyPassword
    // Without them, release builds are produced unsigned.
    val releaseStoreFile = providers.gradleProperty("montjoie.release.storeFile").orNull
    signingConfigs {
        if (releaseStoreFile != null) {
            create("release") {
                storeFile = file(releaseStoreFile)
                storePassword = providers.gradleProperty("montjoie.release.storePassword").get()
                keyAlias = providers.gradleProperty("montjoie.release.keyAlias").get()
                keyPassword = providers.gradleProperty("montjoie.release.keyPassword").get()
            }
        }
    }

    // The summit list is read a tile at a time from the APK, so it's stored uncompressed (its
    // tiles are compressed one by one).
    androidResources {
        noCompress += "bin"
    }

    buildTypes {
        debug {
            // Installs next to the release app, with a distinct launcher label.
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            manifestPlaceholders["appLabel"] = "Montjoie Dev"
        }
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        // kotlin.time.Instant, used with kotlinx-datetime, is stable from Kotlin 2.3.
        optIn.add("kotlin.time.ExperimentalTime")
    }
}

dependencies {
    implementation(project(":shared"))
    implementation(libs.kotlinx.datetime)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.datastore.preferences)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
}

// The logic's tests live in the shared module; run them, and check that it compiles without any
// JVM API, with the app's own.
tasks.matching { it.name == "testDebugUnitTest" }.configureEach {
    dependsOn(":shared:jvmTest", ":shared:compileKotlinJs")
}
