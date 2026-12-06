plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.test) apply false
    alias(libs.plugins.baselineprofile) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.google.services) apply false
    alias(libs.plugins.firebase.crashlytics) apply false
    alias(libs.plugins.hilt.android) apply false
    alias(libs.plugins.roborazzi) apply false
    alias(libs.plugins.spotless)
}

// Formatting for every Kotlin source and build script in the repository. ktlint reads its rules
// from .editorconfig. ./gradlew spotlessApply fixes what it can; spotlessCheck fails on the rest.
spotless {
    val excluded = listOf("**/build/**", "**/generated/**", ".gradle/**", ".kotlin/**", ".claude/**")
    // .editorconfig is the one place for ktlint settings (the IDE reads it too). Spotless reads
    // max_line_length from it but ignores ktlint_* keys such as disabled rules, so pass those on.
    val editorConfig = rootProject.file(".editorconfig")
    val ktlintSettings = editorConfig.readLines()
        .map { it.trim() }
        .filter { it.startsWith("ktlint_") && "=" in it }
        .associate { it.substringBefore("=").trim() to it.substringAfter("=").trim() }
    kotlin {
        target("**/*.kt")
        targetExclude(excluded)
        ktlint(libs.versions.ktlint.get()).setEditorConfigPath(editorConfig).editorConfigOverride(ktlintSettings)
    }
    kotlinGradle {
        target("**/*.kts")
        targetExclude(excluded)
        ktlint(libs.versions.ktlint.get()).setEditorConfigPath(editorConfig).editorConfigOverride(ktlintSettings)
    }
}

// The quality gates. Use these two names everywhere (CI, the pre-push hook, docs, PR template)
// instead of listing tasks by hand. firestore.rules is tested separately: firestore-tests/.

// Everything CI checks on the app.
tasks.register("qualityGate") {
    group = "verification"
    description = "Formatting, unit tests with screenshot verification, Android Lint and the R8 release build: what CI runs."
    dependsOn(
        "spotlessCheck",
        ":app:testProdDebugUnitTest",
        // Runs the same unit tests once, in verify mode, comparing every screenshot to its golden.
        ":app:verifyRoborazziProdDebug",
        ":app:lintProdDebug",
        ":app:assembleProdRelease"
    )
}

// The fast local subset, run by the pre-push hook.
tasks.register("quickCheck") {
    group = "verification"
    description = "Formatting, unit tests and Android Lint: the fast subset of qualityGate, run before every push."
    dependsOn("spotlessCheck", ":app:testProdDebugUnitTest", ":app:lintProdDebug")
}
