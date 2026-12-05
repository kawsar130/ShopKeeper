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
}

// The quality gates. Use these two names everywhere (CI, the pre-push hook, docs, PR template)
// instead of listing tasks by hand. firestore.rules is tested separately: firestore-tests/.

// Everything CI checks on the app.
tasks.register("qualityGate") {
    group = "verification"
    description = "Unit tests with screenshot verification, Android Lint and the R8 release build: what CI runs."
    dependsOn(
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
    description = "Unit tests and Android Lint: the fast subset of qualityGate, run before every push."
    dependsOn(":app:testProdDebugUnitTest", ":app:lintProdDebug")
}
