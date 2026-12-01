package com.shopkeeper.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Records the code paths of a typical session (cold start, the product list, scrolling and
 * searching) into the app's Baseline Profile, which Play uses to compile them ahead of time.
 *
 * Run with a phone or emulator connected (API 28+; API 33+ needs no root):
 *   ./gradlew :app:generateBaselineProfile
 * The result is written to app/src/main/generated/baselineProfiles/.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {

    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() = rule.collect(
        packageName = targetAppId(),
        // Also used as a Startup Profile, which lays out startup code together in the DEX files.
        includeInStartupProfile = true
    ) {
        pressHome()
        startActivityAndWait()
        enterDemoModeIfNeeded()
        waitForProductList()
        scrollProductList()
        searchProducts()
    }
}
