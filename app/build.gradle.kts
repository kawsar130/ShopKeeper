import java.io.File
import java.io.FileInputStream
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.google.services)
    alias(libs.plugins.firebase.crashlytics)
    alias(libs.plugins.hilt.android)
    alias(libs.plugins.roborazzi)
    alias(libs.plugins.baselineprofile)
    alias(libs.plugins.kover)
}

val keystoreConfigFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties()
if (keystoreConfigFile.exists()) {
    FileInputStream(keystoreConfigFile).use { keystoreProperties.load(it) }
}
val requireReleaseSigning = providers.gradleProperty("requireReleaseSigning")
    .map { it.toBoolean() }
    .getOrElse(false)

android {
    namespace = "com.shopkeeper"
    // Compose 1.13 needs API 37.1+ to compile against; targetSdk (runtime behavior) stays 36.
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.shopkeeper"
        minSdk = 24
        targetSdk = 36
        versionCode = 2
        versionName = "1.1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
        manifestPlaceholders["appName"] = "ShopKeeper"
    }

    signingConfigs {
        getByName("debug") {
            storeFile = file("${rootProject.rootDir}/keystore/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        create("release") {
            // Each value comes from the environment (CI) or keystore.properties (local), keyed by
            // the environment variable name so a failure can say exactly what is missing.
            val signingValues = linkedMapOf(
                "KEYSTORE_FILE" to "storeFile",
                "KEYSTORE_PASSWORD" to "storePassword",
                "KEY_ALIAS" to "keyAlias",
                "KEY_PASSWORD" to "keyPassword"
            ).mapValues { (envName, propertyName) ->
                System.getenv(envName)?.takeIf { it.isNotBlank() }
                    ?: keystoreProperties.getProperty(propertyName)?.takeIf { it.isNotBlank() }
            }
            val missing = signingValues.filterValues { it == null }.keys
            val releaseStoreFile = signingValues["KEYSTORE_FILE"]?.let {
                if (File(it).isAbsolute) File(it) else rootProject.file(it)
            }

            // The release workflow passes -PrequireReleaseSigning=true: a real release must never
            // be signed with the public debug key. Other builds (CI's R8 check, local
            // assembleProdRelease) still fall back to the debug key below.
            if (requireReleaseSigning) {
                if (missing.isNotEmpty()) {
                    throw GradleException(
                        "Release signing secrets missing: ${missing.joinToString()}. Set them as " +
                            "environment variables or in keystore.properties, or drop " +
                            "-PrequireReleaseSigning=true for a debug-signed test build."
                    )
                }
                if (releaseStoreFile?.isFile != true) {
                    throw GradleException("Release keystore not found: $releaseStoreFile")
                }
            }

            if (missing.isEmpty()) {
                storeFile = releaseStoreFile
                storePassword = signingValues.getValue("KEYSTORE_PASSWORD")
                keyAlias = signingValues.getValue("KEY_ALIAS")
                keyPassword = signingValues.getValue("KEY_PASSWORD")
            } else {
                // Debug-key fallback for local and CI test builds that have no release keystore.
                storeFile = file("${rootProject.rootDir}/keystore/debug.keystore")
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
            }
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debug")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("release")
            configure<com.google.firebase.crashlytics.buildtools.gradle.CrashlyticsExtension> {
                mappingFileUploadEnabled = false
            }
        }
    }

    flavorDimensions += "environment"
    productFlavors {
        create("dev") {
            dimension = "environment"
            applicationIdSuffix = ".dev"
            versionNameSuffix = "-dev"
            manifestPlaceholders["appName"] = "ShopKeeper Dev"
        }
        create("prod") {
            dimension = "environment"
            manifestPlaceholders["appName"] = "ShopKeeper"
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "META-INF/DEPENDENCIES"
            excludes += "META-INF/LICENSE"
            excludes += "META-INF/LICENSE.txt"
            excludes += "META-INF/license.txt"
            excludes += "META-INF/NOTICE"
            excludes += "META-INF/NOTICE.txt"
            excludes += "META-INF/notice.txt"
            excludes += "META-INF/ASL2.0"
            excludes += "META-INF/INDEX.LIST"
            excludes += "META-INF/io.netty.versions.properties"
        }
    }
    sourceSets {
        getByName("androidTest").assets.srcDirs("$projectDir/schemas")
        // Robolectric reads assets from the app variant, not the test source set, so the
        // migration tests need the schemas in debug builds (never in release).
        getByName("debug").assets.srcDirs("$projectDir/schemas")
        // Tests that run both on the JVM (Robolectric) and on a device, such as the migrations.
        getByName("test").kotlin.directories += "src/sharedTest/java"
        getByName("androidTest").kotlin.directories += "src/sharedTest/java"
    }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }
    androidResources {
        generateLocaleConfig = true
    }
    lint {
        // Any new warning fails the build. Issues that existed when this was turned on are listed in
        // lint-baseline.xml; fix them and regenerate it (./gradlew updateLintBaselineProdDebug) so
        // the list only shrinks.
        warningsAsErrors = true
        abortOnError = true
        checkDependencies = true
        baseline = file("lint-baseline.xml")
        // These depend on what was released today, not on this code, so with warningsAsErrors they
        // would fail builds at random. Dependabot raises updates; targetSdk is raised on purpose.
        disable += setOf("NewerVersionAvailable", "GradleDependency", "AndroidGradlePluginVersion", "OldTargetApi")
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        // Strong skipping is the default with the Kotlin 2 Compose compiler.
        optIn.addAll(
            "androidx.compose.material3.ExperimentalMaterial3Api",
            "kotlinx.coroutines.ExperimentalCoroutinesApi"
        )
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

composeCompiler {
    // Types the compiler may treat as stable, so an equal value never redraws a composable.
    stabilityConfigurationFiles.add(layout.projectDirectory.file("compose_compiler_config.conf"))

    // Stability and skipping reports, only when asked (docs/architecture/testing.md):
    // ./gradlew :app:compileProdDebugKotlin --rerun -PcomposeCompilerReports=true
    if (providers.gradleProperty("composeCompilerReports").orNull == "true") {
        reportsDestination = layout.buildDirectory.dir("compose_compiler")
        metricsDestination = layout.buildDirectory.dir("compose_compiler")
    }
}

baselineProfile {
    // Record only when asked (./gradlew :app:generateBaselineProfile), never as part of a build.
    automaticGenerationDuringBuild = false
    variants {
        // Only dev has a producer: :baselineprofile never installs (and then uninstalls) the real
        // com.shopkeeper app. Dev's profile is written to src/main, so prod (same code) uses it too.
        create("dev") {
            from(project(":baselineprofile"))
            mergeIntoMain = true
        }
    }
}

roborazzi {
    outputDir.set(file("src/test/snapshots/images"))
}

dependencies {
    // AndroidX & Core
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    // Installs the Baseline Profile on sideloaded builds and lets Macrobenchmark apply it.
    implementation(libs.androidx.profileinstaller)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)

    // Compose BOM & UI
    val composeBom = platform(libs.androidx.compose.bom)
    implementation(composeBom)
    androidTestImplementation(composeBom)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material3.adaptive)
    implementation(libs.androidx.compose.material3.navigation.suite)
    implementation(libs.androidx.compose.material.icons.extended)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    // Navigation
    implementation(libs.androidx.navigation.compose)
    // @Serializable destinations (ui/navigation/Destinations.kt)
    implementation(libs.kotlinx.serialization.core)
    // ImmutableList/ImmutableMap in UiState classes (ADR-0007 part 2)
    implementation(libs.kotlinx.collections.immutable)

    // Room Database (Offline Cache)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // Dagger Hilt
    implementation(libs.dagger.hilt.android)
    ksp(libs.dagger.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)

    // WorkManager & Hilt Work
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)

    // Modern Credential Manager & Google ID Option
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.google.identity.googleid)

    // Firebase (Auth, Cloud Firestore & Crashlytics). BoM 34+ ships the Kotlin APIs in the main modules (no -ktx).
    val firebaseBom = platform(libs.firebase.bom)
    implementation(firebaseBom)
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.crashlytics)

    // LeakCanary (Debug builds only)
    debugImplementation(libs.leakcanary.android)

    // Coroutines
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)

    // DataStore (Settings & User Session)
    implementation(libs.androidx.datastore.preferences)

    // Testing
    testImplementation(libs.junit)
    testImplementation(libs.mockk)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
    testImplementation(libs.androidx.arch.core.testing)
    testImplementation(libs.androidx.room.testing)
    testImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.room.testing)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.espresso.core)

    // Screenshot Testing (Roborazzi & Robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit.rule)
    testImplementation(libs.robolectric)
    // Architecture rules (ArchitectureRulesTest) read the Kotlin sources
    testImplementation(libs.konsist)
    testImplementation(libs.androidx.compose.ui.test.junit4)
    // TestNavHostController for the navigation test
    testImplementation(libs.androidx.navigation.testing)
    // TestLifecycleOwner for ObserveEffectsTest
    testImplementation(libs.androidx.lifecycle.runtime.testing)
}

tasks.matching { it.name.startsWith("uploadCrashlyticsMappingFile") }.configureEach {
    mustRunAfter(tasks.matching { it.name.contains("GoogleServices") })
}

// Test coverage (Kover). qualityGate runs koverVerifyDataLayer and koverVerifyViewModels, which
// fail if line coverage of com.shopkeeper.data or com.shopkeeper.ui.viewmodel drops below its
// floor. The floors are the measured coverage rounded down: raise them when coverage goes up,
// never lower them. Full report: ./gradlew :app:koverHtmlReportProdDebug

// Generated code and theme tokens are not counted. A variant's own filters replace the shared
// ones, so every variant applies this.
fun kotlinx.kover.gradle.plugin.dsl.KoverReportFiltersConfig.excludeGeneratedCode() {
    excludes {
        // Hilt and Dagger, Room, Compose singletons, BuildConfig and R.
        classes(
            "*Hilt_*",
            "*_HiltModules*",
            "*_Factory",
            "*_Factory\$*",
            "*_MembersInjector",
            "*_Provide*Factory*",
            "hilt_aggregated_deps.*",
            "dagger.hilt.internal.*",
            "*_Impl",
            "*_Impl\$*",
            "*ComposableSingletons*",
            "*.BuildConfig",
            "*.R",
            "*.R\$*"
        )
        // Theme tokens are values, not logic.
        packages("com.shopkeeper.ui.theme")
        annotatedBy("androidx.compose.ui.tooling.preview.Preview")
    }
}

kover {
    currentProject {
        // The same unit test run as prodDebug, reported for one layer each.
        copyVariant("dataLayer", "prodDebug")
        copyVariant("viewModels", "prodDebug")
    }
    reports {
        filters { excludeGeneratedCode() }
        variant("dataLayer") {
            filters {
                excludeGeneratedCode()
                includes { packages("com.shopkeeper.data") }
            }
            // Measured 50.44% (513 of 1017 lines) on 2026-12-08.
            verify { rule("Data layer line coverage") { minBound(52) } }
        }
        variant("viewModels") {
            filters {
                excludeGeneratedCode()
                includes { packages("com.shopkeeper.ui.viewmodel") }
            }
            // Measured 98.47% on 2026-12-08.
            verify { rule("ViewModel line coverage") { minBound(98) } }
        }
    }
}
