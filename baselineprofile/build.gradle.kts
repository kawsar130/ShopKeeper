/*
 * Generates the app's Baseline Profile and measures startup with Macrobenchmark.
 *
 * Only the `dev` flavor exists here on purpose. Generating or benchmarking installs the target
 * app and uninstalls it afterwards; for `prod` that would be com.shopkeeper, the real (signed-in)
 * app on a connected phone. Both flavors run the same code, so the profile recorded on
 * com.shopkeeper.dev is merged into the app's `main` source set and used by `prod` too.
 *
 *   ./gradlew :app:generateBaselineProfile          # record the profile (phone connected)
 *   ./gradlew :baselineprofile:connectedDevBenchmarkReleaseAndroidTest   # startup benchmarks
 */
plugins {
    alias(libs.plugins.android.test)
    alias(libs.plugins.baselineprofile)
}

android {
    namespace = "com.shopkeeper.baselineprofile"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        // Baseline Profile generation needs API 28+ (API 33+ without root).
        minSdk = 28
        targetSdk = 36
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    targetProjectPath = ":app"

    flavorDimensions += "environment"
    productFlavors {
        create("dev") {
            dimension = "environment"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

baselineProfile {
    useConnectedDevices = true
}

dependencies {
    implementation(libs.androidx.test.ext.junit)
    implementation(libs.androidx.test.uiautomator)
    implementation(libs.androidx.benchmark.macro.junit4)
}

// Pass the tested app's id (com.shopkeeper.dev) to the tests.
androidComponents {
    onVariants { variant ->
        val artifactsLoader = variant.artifacts.getBuiltArtifactsLoader()
        variant.instrumentationRunnerArguments.put(
            "targetAppId",
            variant.testedApks.map { artifactsLoader.load(it)?.applicationId }
        )
    }
}
