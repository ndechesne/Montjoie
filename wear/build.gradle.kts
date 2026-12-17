import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// The Wear OS app: a compass with the summits around, standalone (no phone needed). It uses the
// shared module's logic and the phone app's summit list.
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "app.montjoie.wear"
    compileSdk = 36

    defaultConfig {
        // Same ID as the phone app, so both belong to one store listing.
        applicationId = "app.montjoie"
        minSdk = 30
        targetSdk = 36
        // The phone's version code plus 1000, so the two APKs never share one.
        versionCode = 1004
        versionName = "0.4.0"
        manifestPlaceholders["appLabel"] = "@string/app_name"
    }

    // Same release signing as the phone app (see app/build.gradle.kts).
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

    // The summit list of the phone app, read a tile at a time from the APK, so stored
    // uncompressed. The star catalogue and licences stay out: the watch has no sky map.
    sourceSets.getByName("main").assets.srcDir("../app/src/main/assets")
    androidResources {
        noCompress += "bin"
        ignoreAssetsPatterns += listOf("sky", "licenses")
    }

    buildTypes {
        debug {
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
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        optIn.add("kotlin.time.ExperimentalTime")
    }
}

dependencies {
    implementation(project(":shared"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.wear.compose.material3)
}
