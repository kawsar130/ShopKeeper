package com.shopkeeper.baselineprofile

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Cold start until the product list is on screen, with and without the Baseline Profile.
 * timeToInitialDisplay is the first frame; timeToFullDisplay comes from reportFullyDrawn(),
 * which the app calls once the list (or sign-in) replaces the splash screen.
 *
 *   ./gradlew :baselineprofile:connectedDevBenchmarkReleaseAndroidTest
 */
@RunWith(AndroidJUnit4::class)
class StartupBenchmark {

    @get:Rule
    val rule = MacrobenchmarkRule()

    /** Like a fresh install before any background compilation: everything is interpreted or JIT-compiled. */
    @Test
    fun startupWithoutPrecompilation() = startup(CompilationMode.None())

    /** Like an install from Play, which applies the Baseline Profile. */
    @Test
    fun startupWithBaselineProfile() = startup(CompilationMode.Partial(BaselineProfileMode.Require))

    private fun startup(compilationMode: CompilationMode) {
        var sessionReady = false
        rule.measureRepeated(
            packageName = targetAppId(),
            metrics = listOf(StartupTimingMetric()),
            compilationMode = compilationMode,
            startupMode = StartupMode.COLD,
            iterations = 10,
            setupBlock = {
                if (!sessionReady) {
                    // First iteration only: leave sign-in through Demo Mode so starts open the list.
                    startActivityAndWait()
                    enterDemoModeIfNeeded()
                    waitForProductList()
                    sessionReady = true
                }
                pressHome()
            }
        ) {
            startActivityAndWait()
            waitForProductList()
        }
    }
}
