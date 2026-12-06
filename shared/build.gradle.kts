import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// The logic shared with other platforms: maths, astronomy, formatting, summits and the sky.
// Common Kotlin only; each platform passes in what it does natively (number symbols, zlib).
plugins {
    alias(libs.plugins.kotlin.multiplatform)
}

kotlin {
    jvm {
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }
    // Not shipped: compiling for JavaScript too makes sure commonMain uses no JVM API, since
    // the iOS targets can only be built on a Mac.
    js {
        nodejs()
    }

    compilerOptions {
        // kotlin.time.Instant, used with kotlinx-datetime, is stable from Kotlin 2.3.
        optIn.add("kotlin.time.ExperimentalTime")
    }

    sourceSets {
        commonMain.dependencies {
            api(libs.kotlinx.datetime)
        }
        jvmTest.dependencies {
            implementation(libs.junit)
        }
    }
}
